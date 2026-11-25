package com.barber.backend.pagamento;

import com.barber.backend.tenant.TenantContext;
import com.fasterxml.jackson.databind.JsonNode;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * Recebe os avisos do Asaas ("o pagamento X foi confirmado").
 * Rota aberta (o Asaas não tem login), protegida pelo token secreto no cabeçalho "asaas-access-token".
 */
@RestController
@RequestMapping("/api/webhooks/asaas")
public class WebhookAsaasController {

    private static final Logger log = LoggerFactory.getLogger(WebhookAsaasController.class);

    private final PagamentoService pagamentoService;
    private final com.barber.backend.service.PlanoService planoService;
    private final ContaAsaasService contaAsaasService;

    public WebhookAsaasController(PagamentoService pagamentoService,
                                  com.barber.backend.service.PlanoService planoService,
                                  ContaAsaasService contaAsaasService) {
        this.contaAsaasService = contaAsaasService;
        this.pagamentoService = pagamentoService;
        this.planoService = planoService;
    }

    @PostMapping
    public ResponseEntity<Map<String, String>> receber(
            @RequestHeader(value = "asaas-access-token", required = false) String recebido,
            @RequestBody JsonNode corpo) {

        String evento = corpo.path("event").asText("");
        JsonNode pagamento = corpo.path("payment");
        String cobrancaId = pagamento.path("id").asText("");
        String referencia = pagamento.path("externalReference").asText("");

        // Referência: "ag:{barbeariaId}:{agendamentoId}" (corte avulso) ou "as:{barbeariaId}:{assinaturaId}" (plano).
        String[] partes = referencia.split(":");
        if (partes.length == 3 && (partes[0].equals("ag") || partes[0].equals("as")) && !cobrancaId.isBlank()) {
            try {
                Long barbeariaId = Long.valueOf(partes[1]);
                Long id = Long.valueOf(partes[2]);
                // Só o token DA PRÓPRIA barbearia da referência é aceito (cadastrado na conta Asaas dela ao conectar).
                // Não existe token "geral" da plataforma: assim ninguém confirma pagamento de outra barbearia.
                if (!contaAsaasService.tokenValido(barbeariaId, recebido)) {
                    return ResponseEntity.status(401).body(Map.of("error", "Token inválido."));
                }
                if (partes[0].equals("ag")) {
                    TenantContext.executarComo(barbeariaId, () -> pagamentoService.aplicarEvento(evento, cobrancaId, id));
                } else {
                    String venc = pagamento.path("dueDate").asText("");
                    java.time.LocalDate vencimento = venc.isBlank() ? null : java.time.LocalDate.parse(venc);
                    java.math.BigDecimal valor = pagamento.hasNonNull("value") ? pagamento.get("value").decimalValue() : null;
                    // Mensalidade nova no Pix: guardamos o link para o cliente pagar pelo site.
                    // (No cartão não precisa: o Asaas cobra sozinho.)
                    String link = "CREDIT_CARD".equals(pagamento.path("billingType").asText(""))
                            ? null : pagamento.path("invoiceUrl").asText(null);
                    TenantContext.executarComo(barbeariaId,
                            () -> planoService.aplicarEvento(evento, id, vencimento, cobrancaId, valor, link));
                }
            } catch (NumberFormatException | java.time.format.DateTimeParseException e) {
                log.warn("Webhook Asaas com referência inválida: {}", referencia);
            }
        } else {
            // Cobrança que não é nossa (ex.: o dono criou direto no Asaas). Respondemos 200 sem fazer nada,
            // senão o Asaas fica reenviando e pode pausar os avisos da conta da barbearia.
            log.info("Webhook Asaas sem ação: evento {} referência '{}'", evento, referencia);
        }

        // Sempre 200 para avisos válidos: se respondermos erro, o Asaas fica reenviando e pode pausar a fila.
        return ResponseEntity.ok(Map.of("status", "recebido"));
    }
}
