package com.barber.backend;

import com.barber.backend.pagamento.AsaasClient;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Planos mensais: assinar, ativar pelo webhook, usar no agendamento, limite por mês, suspender e cancelar. */
class PlanoTest extends ApiTestSupport {

    @MockitoBean
    AsaasClient asaas;

    String slug;
    String dono;
    String cliente;
    String tokenWebhook;   // token do webhook desta barbearia (gerado ao conectar o Asaas)
    long barbeiro;
    long corte;
    long barba;
    long plano;      // 2 cortes por mês
    LocalDate dia;   // dia útil daqui a uma semana

    @BeforeEach
    void preparar() throws Exception {
        when(asaas.configurado()).thenReturn(true);
        when(asaas.lerConta(any())).thenReturn(new AsaasClient.DadosConta("Dono Teste", "dono@conta.test", null, "APPROVED"));
        when(asaas.criarWebhook(any(), any(), any(), any())).thenReturn("wh_teste");
        when(asaas.criarCliente(any(), any(), any(), any(), any())).thenReturn("cus_teste");
        when(asaas.criarAssinatura(any(), any(), any(), any(), any(), any()))
                .thenReturn(new AsaasClient.Cobranca("sub_teste", "https://pagar.test/plano"));

        slug = novoSlug();
        criarBarbearia(slug, "dono@pl.test");
        dono = login(slug, "dono@pl.test", SENHA);
        conectarAsaas(dono);
        org.mockito.ArgumentCaptor<String> capToken = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(asaas).criarWebhook(any(), any(), any(), capToken.capture());
        tokenWebhook = capToken.getValue();
        putJson("/api/painel/barbearia", Map.of("nome", "B", "prazoCancelamentoMinutos", 60, "aceitaPagamentoOnline", true), dono)
                .andExpect(status().isOk());
        barbeiro = json(postJson("/api/painel/barbeiros", Map.of("name", "Zé", "email", "ze@pl.test",
                "comissaoPercentual", 40, "password", SENHA), dono)).get("id").asLong();
        corte = json(postJson("/api/painel/servicos", Map.of("nome", "Corte", "preco", 50, "duracaoMinutos", 30), dono)).get("id").asLong();
        barba = json(postJson("/api/painel/servicos", Map.of("nome", "Barba", "preco", 30, "duracaoMinutos", 30), dono)).get("id").asLong();
        plano = json(postJson("/api/painel/planos", Map.of("nome", "Mensal", "preco", 90, "usosPorMes", 2,
                "servicoIds", List.of(corte)), dono).andExpect(status().isCreated())).get("id").asLong();

        registrar(slug, "Cliente", "cli@pl.test", novoCpf());
        cliente = login(slug, "cli@pl.test", SENHA);

        // Um dia útil daqui a uma semana, mas no MESMO mês do calendário que mais 1 dia (para testar o limite)
        dia = LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(7);
        while (dia.getDayOfWeek() == DayOfWeek.SUNDAY || dia.getDayOfWeek() == DayOfWeek.SATURDAY
                || dia.plusDays(1).getMonthValue() != dia.getMonthValue()) {
            dia = dia.plusDays(1);
        }
    }

    @Test
    void planoApareceNoSite() throws Exception {
        getJson("/api/public/barbearias/" + slug, null)
                .andExpect(jsonPath("$.planos[0].nome").value("Mensal"))
                .andExpect(jsonPath("$.planos[0].servicoNomes[0]").value("Corte"));
    }

    @Test
    void assinarFicaPendenteAteOPagamentoCair() throws Exception {
        long assinatura = assinar();
        getJson("/api/assinatura", cliente)
                .andExpect(jsonPath("$.status").value("PENDENTE"))
                .andExpect(jsonPath("$.linkPagamento").value("https://pagar.test/plano"));

        // Pendente ainda não pode usar
        agendarComPlano(corte, "10:00").andExpect(status().isBadRequest());

        pagarMensalidade(assinatura);
        getJson("/api/assinatura", cliente)
                .andExpect(jsonPath("$.status").value("ATIVA"))
                .andExpect(jsonPath("$.validaAte").isNotEmpty());
    }

    @Test
    void usarOPlanoNoAgendamento() throws Exception {
        pagarMensalidade(assinar());

        agendarComPlano(corte, "10:00")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.formaPagamento").value("PLANO"))
                .andExpect(jsonPath("$.pago").value(true))
                .andExpect(jsonPath("$.preco").value(0))
                .andExpect(jsonPath("$.precoOriginal").value(50.0));
    }

    @Test
    void planoNaoCobreServicoForaDoPlano() throws Exception {
        pagarMensalidade(assinar());
        agendarComPlano(barba, "10:00").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Este serviço não faz parte do seu plano."));
    }

    @Test
    void limiteDeUsosPorMes() throws Exception {
        pagarMensalidade(assinar());
        agendarComPlano(corte, "10:00").andExpect(status().isCreated());
        agendarComPlano(corte, "11:00").andExpect(status().isCreated());
        agendarComPlano(corte, "12:00").andExpect(status().isBadRequest()); // 3º no mesmo mês

        getJson("/api/assinatura", cliente).andExpect(jsonPath("$.usosPorMes").value(2));
    }

    @Test
    void cancelarUmCorteDoPlanoDevolveOUso() throws Exception {
        pagarMensalidade(assinar());
        long id = json(agendarComPlano(corte, "10:00")).get("id").asLong();
        agendarComPlano(corte, "11:00").andExpect(status().isCreated());

        postJson("/api/agendamentos/" + id + "/cancelar", Map.of(), cliente).andExpect(status().isOk());
        agendarComPlano(corte, "12:00").andExpect(status().isCreated());
    }

    @Test
    void pagamentoVencidoSuspendeOPlano() throws Exception {
        long assinatura = assinar();
        pagarMensalidade(assinatura);
        webhook("PAYMENT_OVERDUE", "pay_" + slug + "_2", "as:" + barbeariaId() + ":" + assinatura, LocalDate.now().plusMonths(1));

        getJson("/api/assinatura", cliente).andExpect(jsonPath("$.status").value("SUSPENSA"));
        agendarComPlano(corte, "10:00").andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Seu plano está suspenso por falta de pagamento."));
    }

    @Test
    void mensalidadeNovaNoPixApareceParaPagarENoCartaoNao() throws Exception {
        long assinatura = assinar();
        pagarMensalidade(assinatura);
        getJson("/api/assinatura", cliente).andExpect(jsonPath("$.linkPagamento").doesNotExist());

        String ref = "as:" + barbeariaId() + ":" + assinatura;
        webhookCriada("pay_" + slug + "_c", ref, "CREDIT_CARD", "https://pagar.test/cartao");
        getJson("/api/assinatura", cliente).andExpect(jsonPath("$.linkPagamento").doesNotExist());

        webhookCriada("pay_" + slug + "_p", ref, "PIX", "https://pagar.test/pix-mes-2");
        getJson("/api/assinatura", cliente).andExpect(jsonPath("$.linkPagamento").value("https://pagar.test/pix-mes-2"));
    }

    @Test
    void assinarComCartaoMandaCartaoParaOAsaas() throws Exception {
        postJson("/api/planos/" + plano + "/assinar", Map.of("meioPagamento", "CARTAO"), cliente)
                .andExpect(status().isCreated());
        verify(asaas).criarAssinatura(any(), any(), any(), any(), any(),
                eq(com.barber.backend.pagamento.MeioPagamento.CARTAO));
    }

    private void webhookCriada(String cobranca, String ref, String tipo, String link) throws Exception {
        mvc.perform(post("/api/webhooks/asaas").contentType(MediaType.APPLICATION_JSON)
                        .header("asaas-access-token", tokenWebhook)
                        .content(om.writeValueAsString(Map.of("event", "PAYMENT_CREATED", "payment", Map.of(
                                "id", cobranca, "externalReference", ref, "billingType", tipo, "invoiceUrl", link,
                                "dueDate", LocalDate.now().plusMonths(1).toString())))))
                .andExpect(status().isOk());
    }

    @Test
    void cancelarOPlanoValeAteOFimDoPeriodoPago() throws Exception {
        pagarMensalidade(assinar());

        postJson("/api/assinatura/cancelar", Map.of(), cliente)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADA"));
        verify(asaas).cancelarAssinatura("sub_teste");

        // Ainda dentro do mês pago: continua usando
        agendarComPlano(corte, "10:00").andExpect(status().isCreated());
        // Mas depois do fim do período, não
        LocalDate depois = LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusMonths(1).plusDays(3);
        if (depois.getDayOfWeek() == DayOfWeek.SUNDAY) depois = depois.plusDays(1);
        postJson("/api/agendamentos", Map.of("servicoId", corte, "barbeiroId", barbeiro,
                "inicio", depois + "T10:00:00", "usarPlano", true), cliente).andExpect(status().isBadRequest());
    }

    @Test
    void naoDaParaAssinarDoisPlanos() throws Exception {
        assinar();
        postJson("/api/planos/" + plano + "/assinar", Map.of(), cliente).andExpect(status().isConflict());
    }

    @Test
    void donoVeOsAssinantes() throws Exception {
        pagarMensalidade(assinar());
        getJson("/api/painel/assinaturas", dono)
                .andExpect(jsonPath("$[0].cliente").value("Cliente"))
                .andExpect(jsonPath("$[0].status").value("ATIVA"));
        getJson("/api/painel/assinaturas", cliente).andExpect(status().isForbidden());
    }

    @Test
    void outraBarbeariaNaoUsaEsteplano() throws Exception {
        String outra = novoSlug();
        criarBarbearia(outra, "dono@pl2.test");
        registrar(outra, "Intruso", "intruso@pl2.test", novoCpf());
        String intruso = login(outra, "intruso@pl2.test", SENHA);

        postJson("/api/planos/" + plano + "/assinar", Map.of(), intruso).andExpect(status().isNotFound());
    }

    @Test
    void donoCancelaComReembolsoEOPlanoAcabaNaHora() throws Exception {
        long id = assinar();
        pagarMensalidade(id);

        postJson("/api/painel/assinaturas/" + id + "/cancelar", Map.of("reembolsar", true), dono)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADA"));
        verify(asaas).cancelarAssinatura("sub_teste");
        verify(asaas).estornar("pay_" + slug + "_1");

        // Não dá para reembolsar duas vezes, e o cliente não usa mais o plano
        postJson("/api/painel/assinaturas/" + id + "/cancelar", Map.of("reembolsar", true), dono)
                .andExpect(status().isBadRequest());
        agendarComPlano(corte, "10:00").andExpect(status().isBadRequest());
    }

    @Test
    void donoCancelaSemReembolsoEValeAteOFimDoMes() throws Exception {
        long id = assinar();
        pagarMensalidade(id);

        postJson("/api/painel/assinaturas/" + id + "/cancelar", Map.of("reembolsar", false), dono).andExpect(status().isOk());
        verify(asaas, never()).estornar(any());
        agendarComPlano(corte, "10:00").andExpect(status().isCreated());
    }

    @Test
    void planoAtivaPerguntandoAoAsaasSemWebhook() throws Exception {
        assinar();
        getJson("/api/assinatura", cliente).andExpect(jsonPath("$.status").value("PENDENTE"));

        String hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo")).toString();
        when(asaas.cobrancasDaAssinatura("sub_teste")).thenReturn(java.util.List.of(
                new AsaasClient.CobrancaDetalhe("pay_x1", "CONFIRMED", hoje, new java.math.BigDecimal("120.00"), null)));

        postJson("/api/assinatura/verificar-pagamento", Map.of(), cliente)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ATIVA"));
        // Conferir de novo não registra a mensalidade duas vezes
        postJson("/api/assinatura/verificar-pagamento", Map.of(), cliente).andExpect(status().isOk());
        org.assertj.core.api.Assertions.assertThat(jdbc.queryForObject("select count(*) from recebimentos_planos where cobranca_id = 'pay_x1'", Long.class))
                .isEqualTo(1);
    }

    // ---------- Ajudantes ----------

    private long assinar() throws Exception {
        return json(postJson("/api/planos/" + plano + "/assinar", Map.of(), cliente)
                .andExpect(status().isCreated())).get("id").asLong();
    }

    private void pagarMensalidade(long assinatura) throws Exception {
        webhook("PAYMENT_CONFIRMED", "pay_" + slug + "_1", "as:" + barbeariaId() + ":" + assinatura,
                LocalDate.now(ZoneId.of("America/Sao_Paulo")));
    }

    @org.springframework.beans.factory.annotation.Autowired
    com.barber.backend.repository.BarbeariaRepository barbeariaRepository;

    @org.springframework.beans.factory.annotation.Autowired
    org.springframework.jdbc.core.JdbcTemplate jdbc;

    private long barbeariaId() {
        return barbeariaRepository.findBySlug(slug).orElseThrow().getId();
    }

    private void webhook(String evento, String cobranca, String ref, LocalDate vencimento) throws Exception {
        mvc.perform(post("/api/webhooks/asaas").contentType(MediaType.APPLICATION_JSON)
                        .header("asaas-access-token", tokenWebhook)
                        .content(om.writeValueAsString(Map.of("event", evento, "payment", Map.of(
                                "id", cobranca, "externalReference", ref, "dueDate", vencimento.toString(),
                                "subscription", "sub_teste")))))
                .andExpect(status().isOk());
    }

    private org.springframework.test.web.servlet.ResultActions agendarComPlano(long servico, String hora) throws Exception {
        return postJson("/api/agendamentos", Map.of("servicoId", servico, "barbeiroId", barbeiro,
                "inicio", dia + "T" + hora + ":00", "usarPlano", true), cliente);
    }
}
