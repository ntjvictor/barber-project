package com.barber.backend.pagamento;

import com.barber.backend.entity.Barbearia;
import com.barber.backend.exception.ApiException;
import com.barber.backend.repository.BarbeariaRepository;
import com.barber.backend.security.Cripto;
import com.barber.backend.tenant.TenantContext;
import com.fasterxml.jackson.annotation.JsonIgnoreProperties;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.stereotype.Component;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;
import org.springframework.web.client.RestClientResponseException;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.Map;

/**
 * Conversa com a API do Asaas (https://docs.asaas.com).
 *
 * Usamos a "página de pagamento" do próprio Asaas (invoiceUrl): o cliente paga lá com Pix ou cartão,
 * e o nosso sistema nunca vê o número do cartão.
 *
 * Cada barbearia conecta a PRÓPRIA conta Asaas (Painel > Barbearia > Pagamentos): as cobranças são
 * criadas com a chave dela, então o dinheiro cai direto na conta dela.
 * A barbearia usada é a do TenantContext (quem está sendo atendido agora).
 */
@Component
public class AsaasClient {

    private static final Logger log = LoggerFactory.getLogger(AsaasClient.class);

    private final RestClient http;
    private final BarbeariaRepository barbeariaRepository;
    private final Cripto cripto;

    public AsaasClient(@Value("${app.asaas.base-url}") String baseUrl,
                       BarbeariaRepository barbeariaRepository,
                       Cripto cripto) {
        this.barbeariaRepository = barbeariaRepository;
        this.cripto = cripto;
        this.http = RestClient.builder()
                .baseUrl(baseUrl)
                .defaultHeader("User-Agent", "barber-saas")
                .build();
    }

    /** A barbearia atual conectou a conta Asaas dela? Sem isso, o pagamento online fica desligado. */
    public boolean configurado() {
        Long id = TenantContext.get();
        return id != null && cripto.configurado()
                && barbeariaRepository.findById(id).map(Barbearia::isAsaasConectado).orElse(false);
    }

    /** Chave Asaas da barbearia atual (decifrada só na hora de usar). */
    private String chave() {
        Long id = TenantContext.get();
        Barbearia b = id == null ? null : barbeariaRepository.findById(id).orElse(null);
        if (b == null || !b.isAsaasConectado() || !cripto.configurado()) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE, "Pagamento online indisponível no momento.");
        }
        return cripto.decifrar(b.getAsaasChaveCifrada());
    }

    // ---------- Conexão da conta (usam a chave informada, ainda não salva) ----------

    /** Confere a chave e devolve os dados do titular da conta. Chave errada: erro 400 com mensagem clara. */
    public DadosConta lerConta(String chaveInformada) {
        try {
            DadosConta d = http.get().uri("/myAccount/commercialInfo/").header("access_token", chaveInformada)
                    .retrieve().body(DadosConta.class);
            if (d == null) throw new RestClientException("resposta vazia");
            return d;
        } catch (RestClientResponseException e) {
            log.warn("Asaas recusou a chave informada: {} {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw ApiException.invalido(e.getStatusCode().value() == 401
                    ? "Chave inválida. Confira se copiou a chave inteira (começa com $aact_) e se ela é do ambiente certo (teste ou produção)."
                    : "O Asaas não aceitou esta chave. Confira se a conta está ativa.");
        } catch (RestClientException e) {
            log.error("Falha ao falar com o Asaas", e);
            throw new ApiException(HttpStatus.BAD_GATEWAY, "Não foi possível falar com o Asaas. Tente de novo em instantes.");
        }
    }

    /** Cadastra na conta da barbearia o aviso de pagamento apontando para o nosso sistema. Devolve o id. */
    public String criarWebhook(String chaveInformada, String url, String email, String authToken) {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("name", "Barber SaaS - pagamentos");
        corpo.put("url", url);
        corpo.put("email", email);
        corpo.put("enabled", true);
        corpo.put("interrupted", false);
        corpo.put("apiVersion", 3);
        corpo.put("authToken", authToken);
        corpo.put("sendType", "SEQUENTIALLY");
        corpo.put("events", java.util.List.of("PAYMENT_CREATED", "PAYMENT_CONFIRMED", "PAYMENT_RECEIVED",
                "PAYMENT_OVERDUE", "PAYMENT_DELETED", "PAYMENT_REFUNDED"));
        try {
            Resposta r = http.post().uri("/webhooks").header("access_token", chaveInformada)
                    .contentType(MediaType.APPLICATION_JSON).body(corpo).retrieve().body(Resposta.class);
            return r == null ? null : r.id();
        } catch (RestClientResponseException e) {
            log.error("Asaas recusou o webhook: {} {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "Não foi possível configurar o aviso de pagamento na sua conta Asaas. Tente de novo.");
        }
    }

    /** Apaga o aviso de pagamento (ao desconectar). Best effort. */
    public void apagarWebhook(String chaveInformada, String webhookId) {
        try {
            http.delete().uri("/webhooks/{id}", webhookId).header("access_token", chaveInformada)
                    .retrieve().toBodilessEntity();
        } catch (RestClientException e) {
            log.warn("Não foi possível apagar o webhook {} no Asaas: {}", webhookId, e.getMessage());
        }
    }

    /** Dados que mostramos ao conectar ("Conta de Fulano"). */
    @JsonIgnoreProperties(ignoreUnknown = true)
    public record DadosConta(String name, String email, String companyName, String status) {
    }

    /** Cria o cliente no Asaas e devolve o id dele (ex.: "cus_000005"). */
    public String criarCliente(String nome, String cpf, String email, String telefone, String referencia) {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("name", nome);
        corpo.put("cpfCnpj", cpf);
        corpo.put("email", email);
        if (telefone != null) corpo.put("mobilePhone", telefone.replaceAll("\\D", ""));
        corpo.put("externalReference", referencia);
        corpo.put("notificationDisabled", true); // quem avisa o cliente é o nosso sistema
        return chamar(() -> http.post().uri("/customers").header("access_token", chave()).contentType(MediaType.APPLICATION_JSON)
                .body(corpo).retrieve().body(Resposta.class)).id();
    }

    /**
     * Cria uma cobrança só na forma escolhida pelo cliente (Pix ou cartão; boleto não).
     * "referencia" volta para nós no webhook, para sabermos de qual agendamento é o pagamento.
     */
    public Cobranca criarCobranca(String clienteAsaas, BigDecimal valor, String descricao, LocalDate vencimento,
                                  String referencia, MeioPagamento meio) {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("customer", clienteAsaas);
        corpo.put("billingType", MeioPagamento.ouPix(meio).asaas());
        corpo.put("value", valor);
        corpo.put("dueDate", vencimento.toString());
        corpo.put("description", descricao);
        corpo.put("externalReference", referencia);
        Resposta r = chamar(() -> http.post().uri("/payments").header("access_token", chave()).contentType(MediaType.APPLICATION_JSON)
                .body(corpo).retrieve().body(Resposta.class));
        return new Cobranca(r.id(), r.invoiceUrl());
    }

    /**
     * Cria uma assinatura mensal (o Asaas gera uma cobrança por mês sozinho).
     * Devolve o id da assinatura e o link para pagar a primeira mensalidade.
     */
    public Cobranca criarAssinatura(String clienteAsaas, BigDecimal valor, String descricao, LocalDate primeiroVencimento,
                                    String referencia, MeioPagamento meio) {
        Map<String, Object> corpo = new HashMap<>();
        corpo.put("customer", clienteAsaas);
        corpo.put("billingType", MeioPagamento.ouPix(meio).asaas());
        corpo.put("value", valor);
        corpo.put("nextDueDate", primeiroVencimento.toString());
        corpo.put("cycle", "MONTHLY");
        corpo.put("description", descricao);
        corpo.put("externalReference", referencia);
        Resposta assinatura = chamar(() -> http.post().uri("/subscriptions").header("access_token", chave()).contentType(MediaType.APPLICATION_JSON)
                .body(corpo).retrieve().body(Resposta.class));

        // A primeira cobrança é criada junto; pegamos o link dela.
        Lista cobrancas = chamar(() -> http.get().uri("/subscriptions/{id}/payments", assinatura.id()).header("access_token", chave())
                .retrieve().body(Lista.class));
        String link = cobrancas != null && cobrancas.data() != null && !cobrancas.data().isEmpty()
                ? cobrancas.data().get(0).invoiceUrl() : null;
        return new Cobranca(assinatura.id(), link);
    }

    /** Cancela a assinatura no Asaas (não gera mais cobranças). */
    public void cancelarAssinatura(String assinaturaId) {
        chamar(() -> http.delete().uri("/subscriptions/{id}", assinaturaId).header("access_token", chave()).retrieve().body(Resposta.class));
    }

    /** Devolve o dinheiro de uma cobrança paga. */
    public void estornar(String cobrancaId) {
        chamar(() -> http.post().uri("/payments/{id}/refund", cobrancaId).header("access_token", chave()).contentType(MediaType.APPLICATION_JSON)
                .body(Map.of()).retrieve().body(Resposta.class));
    }

    /** Apaga uma cobrança que não foi paga (best effort: se falhar, só registra no log). */
    public void cancelarCobranca(String cobrancaId) {
        try {
            http.delete().uri("/payments/{id}", cobrancaId).header("access_token", chave()).retrieve().toBodilessEntity();
        } catch (RestClientException | ApiException e) {
            log.warn("Não foi possível apagar a cobrança {} no Asaas: {}", cobrancaId, e.getMessage());
        }
    }

    private <T> T chamar(java.util.function.Supplier<T> chamada) {
        try {
            return chamada.get();
        } catch (RestClientResponseException e) {
            log.error("Asaas respondeu {}: {}", e.getStatusCode(), e.getResponseBodyAsString());
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "O sistema de pagamento recusou a operação. Confira seus dados e tente de novo.");
        } catch (RestClientException e) {
            log.error("Falha ao falar com o Asaas", e);
            throw new ApiException(HttpStatus.BAD_GATEWAY,
                    "Não foi possível falar com o sistema de pagamento. Tente de novo em instantes.");
        }
    }

    public record Cobranca(String id, String linkPagamento) {
    }

    // ---------- Conferir pagamento direto no Asaas (não depende só do aviso/webhook) ----------

    /** Situações em que o dinheiro foi pago (cartão aprovado ou Pix recebido). */
    public static boolean paga(String status) {
        return "RECEIVED".equals(status) || "CONFIRMED".equals(status) || "RECEIVED_IN_CASH".equals(status);
    }

    /** Situação de uma cobrança no Asaas: PENDING, RECEIVED, CONFIRMED, OVERDUE... */
    public String statusCobranca(String cobrancaId) {
        Resposta r = chamar(() -> http.get().uri("/payments/{id}", cobrancaId).header("access_token", chave())
                .retrieve().body(Resposta.class));
        return r == null ? null : r.status();
    }

    /** As mensalidades (cobranças) de uma assinatura. */
    public java.util.List<CobrancaDetalhe> cobrancasDaAssinatura(String assinaturaId) {
        ListaDetalhe l = chamar(() -> http.get().uri("/subscriptions/{id}/payments", assinaturaId).header("access_token", chave())
                .retrieve().body(ListaDetalhe.class));
        return l == null || l.data() == null ? java.util.List.of() : l.data();
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    public record CobrancaDetalhe(String id, String status, String dueDate, BigDecimal value, String invoiceUrl) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record ListaDetalhe(java.util.List<CobrancaDetalhe> data) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Lista(java.util.List<Resposta> data) {
    }

    @JsonIgnoreProperties(ignoreUnknown = true)
    record Resposta(String id, String invoiceUrl, String status) {
    }
}
