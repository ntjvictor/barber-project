package com.barber.backend.service;

import com.barber.backend.entity.Barbearia;
import com.barber.backend.entity.SituacaoBarbearia;
import com.barber.backend.exception.ApiException;
import com.barber.backend.pagamento.ContaAsaasService;
import com.barber.backend.repository.BarbeariaRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.List;
import java.util.stream.Stream;

/**
 * Exclui uma barbearia PARA SEMPRE, com tudo dela (agendamentos, clientes, financeiro, fotos...).
 *
 * Travas de segurança:
 *  - só o super admin chega aqui (rota /api/admin/**);
 *  - a barbearia precisa estar SUSPENSA antes (uma ativa nunca é apagada por um clique errado);
 *  - é preciso digitar o endereço (slug) da barbearia para confirmar;
 *  - barbearia com DOMÍNIO PRÓPRIO (cliente de verdade) não some na hora: fica agendada por 7 dias,
 *    dá para cancelar, e reativar também cancela. Sem domínio (teste) é apagada na hora.
 */
@Service
public class ExclusaoBarbeariaService {

    private static final Logger log = LoggerFactory.getLogger(ExclusaoBarbeariaService.class);

    /** Quanto tempo uma barbearia com domínio próprio espera antes de ser apagada. */
    public static final java.time.Duration PRAZO = java.time.Duration.ofDays(7);

    /**
     * Tabelas com dados de uma barbearia (coluna barbearia_id), na ordem em que são apagadas.
     * Se uma entidade nova com @TenantId for criada, a tabela dela PRECISA entrar aqui
     * (o teste ExclusaoBarbeariaTest confere isso no banco de teste).
     */
    public static final List<String> TABELAS = List.of(
            "registros_atividade",
            "movimentos_credito",
            "recebimentos_planos",
            "assinaturas",
            "vendas_produtos",
            "agendamentos",
            "despesas",
            "bloqueios",
            "horarios_funcionamento",
            "password_reset_tokens",
            "produtos",
            "promocoes",
            "planos",
            "servicos",
            "users",
            "barbearia_fotos");

    private final BarbeariaRepository barbeariaRepository;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transacao;
    private final ContaAsaasService contaAsaasService;
    private final UploadService uploadService;
    private final java.time.Clock clock;

    public ExclusaoBarbeariaService(BarbeariaRepository barbeariaRepository, JdbcTemplate jdbc,
                                    TransactionTemplate transacao, ContaAsaasService contaAsaasService,
                                    UploadService uploadService, java.time.Clock clock) {
        this.clock = clock;
        this.barbeariaRepository = barbeariaRepository;
        this.jdbc = jdbc;
        this.transacao = transacao;
        this.contaAsaasService = contaAsaasService;
        this.uploadService = uploadService;
    }

    /** Pedido de exclusão: apaga na hora (teste, sem domínio) ou agenda para daqui a 7 dias (com domínio). */
    public com.barber.backend.dto.plataforma.ExclusaoResposta excluir(Long id, String confirmacao, Long superAdminId) {
        Barbearia b = buscar(id);
        if (b.getSituacao() != SituacaoBarbearia.SUSPENSA) {
            throw ApiException.invalido("Para excluir, suspenda a barbearia antes. (Isso evita apagar uma barbearia ativa por engano.)");
        }
        if (confirmacao == null || !confirmacao.trim().equalsIgnoreCase(b.getSlug())) {
            throw ApiException.invalido("Para confirmar, digite exatamente o endereço da barbearia: " + b.getSlug());
        }

        boolean temDominio = b.getDominio() != null && !b.getDominio().isBlank();
        if (temDominio) {
            if (b.getExclusaoAgendadaPara() == null) {
                b.setExclusaoAgendadaPara(clock.instant().plus(PRAZO));
                barbeariaRepository.save(b);
                log.warn("Exclusão da barbearia {} ({}) AGENDADA para {} pelo super admin {}",
                        id, b.getSlug(), b.getExclusaoAgendadaPara(), superAdminId);
            }
            return new com.barber.backend.dto.plataforma.ExclusaoResposta(false, b.getExclusaoAgendadaPara());
        }

        apagarDeVez(b, "super admin " + superAdminId);
        return new com.barber.backend.dto.plataforma.ExclusaoResposta(true, null);
    }

    /** Desiste de uma exclusão agendada. */
    public void cancelar(Long id) {
        Barbearia b = buscar(id);
        b.setExclusaoAgendadaPara(null);
        barbeariaRepository.save(b);
    }

    /** De hora em hora: apaga as barbearias cujo prazo de 7 dias venceu (e que continuam suspensas). */
    @org.springframework.scheduling.annotation.Scheduled(fixedDelay = 3_600_000, initialDelay = 120_000)
    public void excluirVencidas() {
        java.time.Instant agora = clock.instant();
        for (Barbearia b : barbeariaRepository.findAll()) {
            if (b.getExclusaoAgendadaPara() != null && !agora.isBefore(b.getExclusaoAgendadaPara())
                    && b.getSituacao() == SituacaoBarbearia.SUSPENSA) {
                try {
                    apagarDeVez(b, "prazo de 7 dias vencido");
                } catch (RuntimeException e) {
                    log.error("Falha ao excluir a barbearia {} ({})", b.getId(), b.getSlug(), e);
                }
            }
        }
    }

    private Barbearia buscar(Long id) {
        return barbeariaRepository.findById(id)
                .orElseThrow(() -> ApiException.naoEncontrado("Barbearia não encontrada."));
    }

    private void apagarDeVez(Barbearia b, String motivo) {
        Long id = b.getId();
        // Fora do banco e antes de apagar (precisa da chave Asaas que ainda está salva). Falhar aqui não impede a exclusão.
        contaAsaasService.limparAoExcluir(b);

        // Tudo numa transação só: se qualquer parte falhar, nada é apagado.
        transacao.executeWithoutResult(status -> {
            jdbc.update("delete from plano_servicos where plano_id in (select id from planos where barbearia_id = ?)", id);
            jdbc.update("delete from promocao_dias where promocao_id in (select id from promocoes where barbearia_id = ?)", id);
            for (String tabela : TABELAS) {
                jdbc.update("delete from " + tabela + " where barbearia_id = ?", id);
            }
            jdbc.update("delete from barbearias where id = ?", id);
        });

        apagarFotos(id);
        log.warn("Barbearia EXCLUÍDA para sempre: id {} ({} / {}) — {}", id, b.getSlug(), b.getNome(), motivo);
    }

    /** Apaga a pasta uploads/{id} (logo e fotos). Se não der, só registra: os dados já foram apagados. */
    private void apagarFotos(Long id) {
        Path pasta = uploadService.getPasta().resolve(String.valueOf(id)).normalize();
        if (!pasta.startsWith(uploadService.getPasta()) || !Files.isDirectory(pasta)) return;
        try (Stream<Path> arquivos = Files.walk(pasta)) {
            arquivos.sorted(Comparator.reverseOrder()).forEach(p -> {
                try {
                    Files.deleteIfExists(p);
                } catch (IOException e) {
                    log.warn("Não foi possível apagar {}: {}", p, e.getMessage());
                }
            });
        } catch (IOException e) {
            log.warn("Não foi possível apagar a pasta de fotos {}: {}", pasta, e.getMessage());
        }
    }
}
