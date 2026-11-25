package com.barber.backend;

import com.barber.backend.pagamento.AsaasClient;
import com.barber.backend.repository.BarbeariaRepository;
import com.barber.backend.service.EmailService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Conta Asaas de cada barbearia: só o dono, com senha, chave cifrada, alerta por e-mail, webhook por barbearia. */
class ContaAsaasTest extends ApiTestSupport {

    @MockitoBean
    AsaasClient asaas;

    @MockitoBean
    EmailService emailService;

    @Autowired
    BarbeariaRepository barbeariaRepository;

    String slug;
    String dono;

    @BeforeEach
    void preparar() throws Exception {
        when(asaas.lerConta(any())).thenReturn(new AsaasClient.DadosConta("Dono Teste", "dono@conta.test", null, "APPROVED"));
        when(asaas.criarWebhook(any(), any(), any(), any())).thenReturn("wh_teste");
        slug = novoSlug();
        criarBarbearia(slug, "dono@cx.test");
        dono = login(slug, "dono@cx.test", SENHA);
    }

    @Test
    void semContaConectadaNaoLigaPagamentoOnline() throws Exception {
        putJson("/api/painel/barbearia", Map.of("nome", "B", "prazoCancelamentoMinutos", 60, "aceitaPagamentoOnline", true), dono)
                .andExpect(status().isBadRequest());
        conectarAsaas(dono);
        putJson("/api/painel/barbearia", Map.of("nome", "B", "prazoCancelamentoMinutos", 60, "aceitaPagamentoOnline", true), dono)
                .andExpect(status().isOk());
    }

    @Test
    void conectarGuardaAChaveCifradaENuncaDevolveEla() throws Exception {
        String resposta = putJson("/api/painel/asaas", Map.of("apiKey", "$aact_hmlg_segredo123", "senha", SENHA), dono)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.conectada").value(true))
                .andExpect(jsonPath("$.titular").value("Dono Teste"))
                .andExpect(jsonPath("$.avisoConfigurado").value(true))
                .andReturn().getResponse().getContentAsString();
        assertThat(resposta).doesNotContain("segredo123");
        assertThat(getJson("/api/painel/asaas", dono).andReturn().getResponse().getContentAsString()).doesNotContain("segredo123");

        var b = barbeariaRepository.findBySlug(slug).orElseThrow();
        assertThat(b.getAsaasChaveCifrada()).startsWith("v1:").doesNotContain("segredo123");
        assertThat(b.getAsaasWebhookTokenHash()).hasSize(64);

        // O aviso de pagamento foi cadastrado na conta da barbearia, apontando para o nosso endereço público
        verify(asaas).criarWebhook(eq("$aact_hmlg_segredo123"), eq("https://api-de-teste.test/api/webhooks/asaas"), any(), any());
    }

    @Test
    void senhaErradaNaoTrocaAConta() throws Exception {
        putJson("/api/painel/asaas", Map.of("apiKey", "$aact_hmlg_x", "senha", "senha-errada"), dono)
                .andExpect(status().isForbidden())
                .andExpect(jsonPath("$.error").value("Senha incorreta."));
        getJson("/api/painel/asaas", dono).andExpect(jsonPath("$.conectada").value(false));
        verify(asaas, never()).lerConta(any());

        // Sem senha também não
        putJson("/api/painel/asaas", Map.of("apiKey", "$aact_hmlg_x"), dono).andExpect(status().isBadRequest());
    }

    @Test
    void cincoSenhasErradasBloqueiamODono() throws Exception {
        for (int i = 0; i < 5; i++) {
            putJson("/api/painel/asaas", Map.of("apiKey", "$aact_hmlg_x", "senha", "errada-" + i), dono)
                    .andExpect(status().is(i < 4 ? 403 : 423));
        }
        // O login aberto caiu junto com o bloqueio: nem com a senha certa dá para trocar a conta
        putJson("/api/painel/asaas", Map.of("apiKey", "$aact_hmlg_x", "senha", SENHA), dono).andExpect(status().isUnauthorized());
        postJson("/api/auth/" + slug + "/login", Map.of("login", "dono@cx.test", "password", SENHA), null)
                .andExpect(status().isLocked());
    }

    @Test
    void barbeiroEClienteNaoMexemNaConta() throws Exception {
        postJson("/api/painel/barbeiros", Map.of("name", "Zé", "email", "ze@cx.test", "comissaoPercentual", 40,
                "password", SENHA), dono).andExpect(status().isCreated());
        String barbeiro = login(slug, "ze@cx.test", SENHA);
        registrar(slug, "Cli", "cli@cx.test", novoCpf());
        String cliente = login(slug, "cli@cx.test", SENHA);

        for (String token : new String[]{barbeiro, cliente}) {
            getJson("/api/painel/asaas", token).andExpect(status().isForbidden());
            putJson("/api/painel/asaas", Map.of("apiKey", "$aact_hmlg_x", "senha", SENHA), token).andExpect(status().isForbidden());
            postJson("/api/painel/asaas/desconectar", Map.of("senha", SENHA), token).andExpect(status().isForbidden());
        }
        getJson("/api/painel/asaas", dono).andExpect(jsonPath("$.conectada").value(false));
    }

    @Test
    void todaTrocaMandaAlertaParaODono() throws Exception {
        conectarAsaas(dono);
        verify(emailService).enviarAlertaContaPagamento(eq("dono@cx.test"), any(), any(), eq("CONECTADA"), eq("Dono Teste"), any());

        conectarAsaas(dono);
        verify(emailService).enviarAlertaContaPagamento(eq("dono@cx.test"), any(), any(), eq("TROCADA"), any(), any());
        verify(asaas).apagarWebhook(any(), eq("wh_teste")); // tirou o aviso da conta antiga

        postJson("/api/painel/asaas/desconectar", Map.of("senha", "errada"), dono).andExpect(status().isForbidden());
        getJson("/api/painel/asaas", dono).andExpect(jsonPath("$.conectada").value(true));

        postJson("/api/painel/asaas/desconectar", Map.of("senha", SENHA), dono)
                .andExpect(status().isOk()).andExpect(jsonPath("$.conectada").value(false));
        verify(emailService).enviarAlertaContaPagamento(eq("dono@cx.test"), any(), any(), eq("DESCONECTADA"), any(), any());
        assertThat(barbeariaRepository.findBySlug(slug).orElseThrow().isAceitaPagamentoOnline()).isFalse();
    }

    @Test
    void avisoDePagamentoSoValeComOTokenDaPropriaBarbearia() throws Exception {
        ArgumentCaptor<String> tokenA = ArgumentCaptor.forClass(String.class);
        conectarAsaas(dono);
        verify(asaas).criarWebhook(any(), any(), any(), tokenA.capture());
        long idA = barbeariaRepository.findBySlug(slug).orElseThrow().getId();

        String slugB = novoSlug();
        criarBarbearia(slugB, "dono@cy.test");
        long idB = barbeariaRepository.findBySlug(slugB).orElseThrow().getId();

        webhook(tokenA.getValue(), "ag:" + idA + ":999999").andExpect(status().isOk());
        webhook("token-que-nao-existe-0000000000000000", "ag:" + idA + ":999999").andExpect(status().isUnauthorized());
        // O token da barbearia A não serve para mexer em pagamento da barbearia B
        webhook(tokenA.getValue(), "ag:" + idB + ":999999").andExpect(status().isUnauthorized());
        webhook(null, "ag:" + idA + ":999999").andExpect(status().isUnauthorized());
        // Cobrança que não é do sistema (criada direto no Asaas): 200 sem fazer nada, para o Asaas não pausar os avisos
        webhook("qualquer", "pedido-manual-123").andExpect(status().isOk());
    }

    private org.springframework.test.web.servlet.ResultActions webhook(String token, String ref) throws Exception {
        var req = post("/api/webhooks/asaas").contentType(MediaType.APPLICATION_JSON)
                .content(om.writeValueAsString(Map.of("event", "PAYMENT_CONFIRMED",
                        "payment", Map.of("id", "pay_x", "externalReference", ref))));
        if (token != null) req.header("asaas-access-token", token);
        return mvc.perform(req);
    }
}
