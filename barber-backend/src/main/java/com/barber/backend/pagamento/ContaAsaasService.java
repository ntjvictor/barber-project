package com.barber.backend.pagamento;

import com.barber.backend.dto.painel.ContaAsaasDto;
import com.barber.backend.entity.Barbearia;
import com.barber.backend.exception.ApiException;
import com.barber.backend.repository.BarbeariaRepository;
import com.barber.backend.repository.UserRepository;
import com.barber.backend.security.Cripto;
import com.barber.backend.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;

/**
 * Conecta a conta Asaas da própria barbearia (Painel > Barbearia > Pagamentos).
 *
 * Ao conectar: confere a chave, guarda ela CIFRADA e cadastra na conta da barbearia o aviso
 * automático de pagamento (webhook) com um token secreto só dela.
 */
@Service
public class ContaAsaasService {

    private static final Logger log = LoggerFactory.getLogger(ContaAsaasService.class);

    private final AsaasClient asaas;
    private final BarbeariaRepository barbeariaRepository;
    private final UserRepository userRepository;
    private final Cripto cripto;
    private final com.barber.backend.service.EmailService emailService;
    /** Endereço público do backend (ex.: https://api.seusite.com). Sem ele não dá para receber avisos. */
    private final String urlPublica;
    private final boolean sandbox;

    public ContaAsaasService(AsaasClient asaas, BarbeariaRepository barbeariaRepository,
                             UserRepository userRepository, Cripto cripto,
                             com.barber.backend.service.EmailService emailService,
                             @Value("${app.api-public-url:}") String urlPublica,
                             @Value("${app.asaas.base-url}") String baseUrl) {
        this.asaas = asaas;
        this.barbeariaRepository = barbeariaRepository;
        this.userRepository = userRepository;
        this.cripto = cripto;
        this.emailService = emailService;
        this.urlPublica = urlPublica == null ? "" : urlPublica.trim().replaceAll("/+$", "");
        this.sandbox = baseUrl.contains("sandbox");
    }

    @Transactional(readOnly = true)
    public ContaAsaasDto situacao() {
        return dto(barbeariaAtual());
    }

    @Transactional
    public ContaAsaasDto conectar(String apiKey, Long feitoPor) {
        String chave = apiKey.trim();
        if (!cripto.configurado()) {
            throw ApiException.invalido("O servidor ainda não está pronto para guardar chaves (falta app.crypto.chave).");
        }
        Barbearia b = barbeariaAtual();

        AsaasClient.DadosConta conta = asaas.lerConta(chave); // chave errada para aqui, com mensagem clara

        // Já tinha outra conta conectada: tira o aviso da conta antiga.
        boolean trocou = b.isAsaasConectado();
        apagarAvisoAntigo(b);

        String token = Cripto.tokenAleatorio();
        String webhookId = null;
        if (!urlPublica.isEmpty()) {
            String email = conta.email() != null ? conta.email() : b.getEmail();
            webhookId = asaas.criarWebhook(chave, urlPublica + "/api/webhooks/asaas", email, token);
        } else {
            log.warn("{}: conta Asaas conectada SEM aviso automático (app.api-public-url vazio)", b.getSlug());
        }

        b.setAsaasChaveCifrada(cripto.cifrar(chave));
        b.setAsaasContaNome(conta.companyName() != null && !conta.companyName().isBlank() ? conta.companyName() : conta.name());
        b.setAsaasContaEmail(conta.email());
        b.setAsaasWebhookId(webhookId);
        b.setAsaasWebhookTokenHash(webhookId != null ? Cripto.sha256(token) : null);
        b.setAsaasConectadoEm(Instant.now());

        // Os clientes cadastrados no Asaas pertencem à conta antiga: serão recriados na conta nova no próximo pagamento.
        userRepository.findAll().forEach(u -> u.setAsaasCustomerId(null));

        avisarDonos(b, feitoPor, trocou ? "TROCADA" : "CONECTADA");
        log.warn("{}: conta Asaas {} por usuário {} (titular: {})", b.getSlug(), trocou ? "TROCADA" : "conectada",
                feitoPor, b.getAsaasContaNome());
        return dto(b);
    }

    @Transactional
    public ContaAsaasDto desconectar(Long feitoPor) {
        Barbearia b = barbeariaAtual();
        String titularAntigo = b.getAsaasContaNome();
        apagarAvisoAntigo(b);
        b.setAsaasChaveCifrada(null);
        b.setAsaasContaNome(null);
        b.setAsaasContaEmail(null);
        b.setAsaasWebhookId(null);
        b.setAsaasWebhookTokenHash(null);
        b.setAsaasConectadoEm(null);
        b.setAceitaPagamentoOnline(false); // sem conta, não dá para cobrar online
        userRepository.findAll().forEach(u -> u.setAsaasCustomerId(null));
        avisarDonos(b, feitoPor, "DESCONECTADA", titularAntigo);
        log.warn("{}: conta Asaas DESCONECTADA por usuário {}", b.getSlug(), feitoPor);
        return dto(b);
    }

    /** E-mail de alerta para TODOS os donos da barbearia: se não foi ele, ele fica sabendo na hora. */
    private void avisarDonos(Barbearia b, Long feitoPor, String acao) {
        avisarDonos(b, feitoPor, acao, b.getAsaasContaNome());
    }

    private void avisarDonos(Barbearia b, Long feitoPor, String acao, String titular) {
        String quem = userRepository.findById(feitoPor).map(com.barber.backend.entity.User::getName).orElse("alguém");
        userRepository.findAll().stream()
                .filter(u -> u.getPapel() == com.barber.backend.entity.Papel.DONO && u.isAtivo())
                .forEach(dono -> emailService.enviarAlertaContaPagamento(dono.getEmail(), dono.getName(),
                        b.getNome(), acao, titular, quem));
    }

    /** O token que chegou no aviso é o desta barbearia? (comparação em tempo constante via hash) */
    @Transactional(readOnly = true)
    public boolean tokenValido(Long barbeariaId, String tokenRecebido) {
        if (tokenRecebido == null || tokenRecebido.isBlank()) return false;
        return barbeariaRepository.findById(barbeariaId)
                .map(Barbearia::getAsaasWebhookTokenHash)
                .map(hash -> java.security.MessageDigest.isEqual(
                        hash.getBytes(java.nio.charset.StandardCharsets.UTF_8),
                        Cripto.sha256(tokenRecebido).getBytes(java.nio.charset.StandardCharsets.UTF_8)))
                .orElse(false);
    }

    /** Ao excluir a barbearia: tira o aviso de pagamento (webhook) que cadastramos na conta Asaas dela. */
    public void limparAoExcluir(Barbearia b) {
        apagarAvisoAntigo(b);
    }

    private void apagarAvisoAntigo(Barbearia b) {
        if (b.isAsaasConectado() && b.getAsaasWebhookId() != null) {
            try {
                asaas.apagarWebhook(cripto.decifrar(b.getAsaasChaveCifrada()), b.getAsaasWebhookId());
            } catch (RuntimeException e) {
                log.warn("{}: não foi possível apagar o aviso antigo no Asaas: {}", b.getSlug(), e.getMessage());
            }
        }
    }

    private Barbearia barbeariaAtual() {
        return barbeariaRepository.findById(TenantContext.get())
                .orElseThrow(() -> ApiException.naoEncontrado("Barbearia não encontrada."));
    }

    private ContaAsaasDto dto(Barbearia b) {
        return new ContaAsaasDto(b.isAsaasConectado(), b.getAsaasContaNome(), b.getAsaasContaEmail(),
                b.getAsaasWebhookId() != null, b.getAsaasConectadoEm(), sandbox ? "TESTE" : "PRODUCAO");
    }
}
