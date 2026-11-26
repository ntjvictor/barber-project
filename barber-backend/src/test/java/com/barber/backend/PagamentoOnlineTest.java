package com.barber.backend;

import com.barber.backend.pagamento.AsaasClient;
import com.barber.backend.pagamento.PagamentoService;
import com.barber.backend.repository.BarbeariaRepository;
import com.barber.backend.tenant.TenantContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.*;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Pagamento online com o Asaas simulado (os testes não falam com a internet). */
class PagamentoOnlineTest extends ApiTestSupport {

    @MockitoBean
    AsaasClient asaas;

    @Autowired
    PagamentoService pagamentoService;

    @Autowired
    BarbeariaRepository barbeariaRepository;

    @Autowired
    JdbcTemplate jdbc;

    String slug;
    String dono;
    String cliente;
    long barbeiro;
    long corte;
    LocalDate dia;

    @BeforeEach
    void preparar() throws Exception {
        when(asaas.configurado()).thenReturn(true);
        when(asaas.lerConta(any())).thenReturn(new AsaasClient.DadosConta("Dono Teste", "dono@conta.test", null, "APPROVED"));
        when(asaas.criarWebhook(any(), any(), any(), any())).thenReturn("wh_teste");
        when(asaas.criarCliente(any(), any(), any(), any(), any())).thenReturn("cus_teste");
        when(asaas.criarCobranca(any(), any(), any(), any(), any(), any()))
                .thenAnswer(inv -> new AsaasClient.Cobranca("pay_" + inv.getArgument(4, String.class).replace(":", "_"),
                        "https://pagar.test/" + inv.getArgument(4, String.class)));

        slug = novoSlug();
        criarBarbearia(slug, "dono@pg.test");
        dono = login(slug, "dono@pg.test", SENHA);
        barbeiro = json(postJson("/api/painel/barbeiros", Map.of("name", "Zé", "email", "ze@pg.test",
                "comissaoPercentual", 40, "password", SENHA), dono)).get("id").asLong();
        corte = json(postJson("/api/painel/servicos", Map.of("nome", "Corte", "preco", 50, "duracaoMinutos", 30), dono)).get("id").asLong();
        registrar(slug, "Cliente", "cli@pg.test", novoCpf());
        cliente = login(slug, "cli@pg.test", SENHA);

        dia = LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(7);
        if (dia.getDayOfWeek() == DayOfWeek.SUNDAY) dia = dia.plusDays(1);
    }

    @Test
    void semAtivarNoPainelNaoAceitaPagarOnline() throws Exception {
        agendarOnline("10:00").andExpect(status().isBadRequest());
        getJson("/api/public/barbearias/" + slug, null).andExpect(jsonPath("$.pagamentoOnline").value(false));
    }

    @Test
    void pagarOnlineCriaCobrancaEDevolveOLink() throws Exception {
        ativarPagamentoOnline();
        getJson("/api/public/barbearias/" + slug, null).andExpect(jsonPath("$.pagamentoOnline").value(true));

        agendarOnline("10:00")
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.formaPagamento").value("PAGO_ONLINE"))
                .andExpect(jsonPath("$.pago").value(false))
                .andExpect(jsonPath("$.linkPagamento").value(org.hamcrest.Matchers.startsWith("https://pagar.test/ag:")))
                .andExpect(jsonPath("$.pagarAte").isNotEmpty());

        verify(asaas).criarCliente(eq("Cliente"), any(), eq("cli@pg.test"), any(), any());
        // O horário fica reservado enquanto o cliente paga
        agendarOnline("10:00").andExpect(status().isConflict());
    }

    @Test
    void clienteEscolhePixOuCartaoESemEscolhaVaiPix() throws Exception {
        ativarPagamentoOnline();
        agendarOnline("10:00").andExpect(status().isCreated());
        verify(asaas).criarCobranca(any(), any(), any(), any(), any(), isNull());

        postJson("/api/agendamentos", Map.of("servicoId", corte, "barbeiroId", barbeiro,
                "inicio", dia + "T11:00:00", "pagarOnline", true, "meioPagamento", "CARTAO"), cliente)
                .andExpect(status().isCreated());
        verify(asaas).criarCobranca(any(), any(), any(), any(), any(), eq(com.barber.backend.pagamento.MeioPagamento.CARTAO));

        // Boleto não existe como opção
        postJson("/api/agendamentos", Map.of("servicoId", corte, "barbeiroId", barbeiro,
                "inicio", dia + "T12:00:00", "pagarOnline", true, "meioPagamento", "BOLETO"), cliente)
                .andExpect(status().isBadRequest());

        // No Asaas, cartão vira CREDIT_CARD e sem escolha vira PIX
        assertThat(com.barber.backend.pagamento.MeioPagamento.CARTAO.asaas()).isEqualTo("CREDIT_CARD");
        assertThat(com.barber.backend.pagamento.MeioPagamento.ouPix(null).asaas()).isEqualTo("PIX");
    }

    @Test
    void webhookComTokenErradoERecusado() throws Exception {
        webhook("token-errado", "PAYMENT_CONFIRMED", "pay_x", "ag:1:1").andExpect(status().isUnauthorized());
        webhook(null, "PAYMENT_CONFIRMED", "pay_x", "ag:1:1").andExpect(status().isUnauthorized());
    }

    @Test
    void webhookConfirmaOPagamento() throws Exception {
        ativarPagamentoOnline();
        var r = json(agendarOnline("10:00"));
        long id = r.get("id").asLong();
        String ref = r.get("linkPagamento").asText().replace("https://pagar.test/", "");
        String cobranca = "pay_" + ref.replace(":", "_");

        webhook(tokenWebhook, "PAYMENT_CONFIRMED", cobranca, ref).andExpect(status().isOk());
        webhook(tokenWebhook, "PAYMENT_RECEIVED", cobranca, ref).andExpect(status().isOk()); // repetido: tudo bem

        var meu = json(getJson("/api/agendamentos/meus", cliente)).get(0);
        assertThat(meu.get("id").asLong()).isEqualTo(id);
        assertThat(meu.get("pago").asBoolean()).isTrue();
        assertThat(meu.get("linkPagamento").isNull()).isTrue();
    }

    @Test
    void webhookComCobrancaQueNaoBateEIgnorado() throws Exception {
        ativarPagamentoOnline();
        var r = json(agendarOnline("10:00"));
        String ref = r.get("linkPagamento").asText().replace("https://pagar.test/", "");

        webhook(tokenWebhook, "PAYMENT_CONFIRMED", "pay_de_outra_coisa", ref).andExpect(status().isOk());
        assertThat(json(getJson("/api/agendamentos/meus", cliente)).get(0).get("pago").asBoolean()).isFalse();
    }

    @Test
    void cancelarPagoOnlinePedeEscolhaEDevolveODinheiro() throws Exception {
        ativarPagamentoOnline();
        long id = pagar(agendarOnline("10:00"));

        postJson("/api/agendamentos/" + id + "/cancelar", Map.of(), cliente).andExpect(status().isBadRequest());
        postJson("/api/agendamentos/" + id + "/cancelar", Map.of("destino", "REEMBOLSO"), cliente)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.destinoEstorno").value("REEMBOLSO"));

        verify(asaas).estornar(startsWith("pay_ag_"));
    }

    @Test
    void cancelarPagoOnlineEscolhendoCreditoViraSaldo() throws Exception {
        ativarPagamentoOnline();
        long id = pagar(agendarOnline("10:00"));

        postJson("/api/agendamentos/" + id + "/cancelar", Map.of("destino", "CREDITO"), cliente).andExpect(status().isOk());
        getJson("/api/creditos/meus", cliente).andExpect(jsonPath("$.saldo").value(50.0));
        verify(asaas, never()).estornar(any());
    }

    // ---------- Cancelamento pela equipe de um corte já pago online ----------

    @Test
    void donoCancelaPagoEscolhendoDevolverODinheiroOuCredito() throws Exception {
        ativarPagamentoOnline();
        long id1 = pagar(agendarOnline("10:00"));
        long id2 = pagar(agendarOnline("11:00"));

        // sem escolher: recusa com explicação
        postJson("/api/agendamentos/" + id1 + "/cancelar", Map.of(), dono).andExpect(status().isBadRequest());

        // devolver o dinheiro: estorna pelo Asaas
        postJson("/api/agendamentos/" + id1 + "/cancelar", Map.of("destino", "REEMBOLSO"), dono)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("CANCELADO"));
        verify(asaas).estornar("pay_ag_" + barbeariaRepository.findBySlug(slug).orElseThrow().getId() + "_" + id1);

        // dar crédito: vira saldo do cliente
        postJson("/api/agendamentos/" + id2 + "/cancelar", Map.of("destino", "CREDITO"), dono).andExpect(status().isOk());
        getJson("/api/creditos/meus", cliente).andExpect(jsonPath("$.saldo").value(50.0));
    }

    // ---------- Falta de quem já pagou online (decisão só do dono) ----------

    private void jaPassou(long id) {
        java.time.LocalDateTime inicio = java.time.LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).minusHours(2).withSecond(0).withNano(0);
        jdbc.update("update agendamentos set inicio = ?, fim = ? where id = ?", inicio, inicio.plusMinutes(30), id);
    }

    @Test
    void faltaDeQuemPagouOnlineODonoEscolheDevolverCreditoOuFicar() throws Exception {
        ativarPagamentoOnline();
        long devolver = pagar(agendarOnline("10:00"));
        long credito = pagar(agendarOnline("11:00"));
        long ficar = pagar(agendarOnline("12:00"));
        jaPassou(devolver);
        jaPassou(credito);
        jaPassou(ficar);

        postJson("/api/equipe/agendamentos/" + devolver + "/faltou", Map.of("destino", "REEMBOLSO"), dono)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("FALTOU"));
        verify(asaas).estornar(contains("_" + devolver));

        postJson("/api/equipe/agendamentos/" + credito + "/faltou", Map.of("destino", "CREDITO"), dono).andExpect(status().isOk());
        getJson("/api/creditos/meus", cliente).andExpect(jsonPath("$.saldo").value(50.0));

        postJson("/api/equipe/agendamentos/" + ficar + "/faltou", Map.of(), dono).andExpect(status().isOk());
        verify(asaas, times(1)).estornar(any()); // só o primeiro foi devolvido
        assertThat(jdbc.queryForObject("select destino_estorno from agendamentos where id = ?", String.class, ficar)).isNull();
    }

    @Test
    void barbeiroSoMarcaAFaltaNaoDevolveNemDaCredito() throws Exception {
        ativarPagamentoOnline();
        long id = pagar(agendarOnline("10:00"));
        jaPassou(id);
        String ze = login(slug, "ze@pg.test", SENHA);

        postJson("/api/equipe/agendamentos/" + id + "/faltou", Map.of("destino", "REEMBOLSO"), ze).andExpect(status().isForbidden());
        postJson("/api/equipe/agendamentos/" + id + "/faltou", Map.of("destino", "CREDITO"), ze).andExpect(status().isForbidden());
        postJson("/api/equipe/agendamentos/" + id + "/faltou", Map.of(), ze).andExpect(status().isOk());
        verify(asaas, never()).estornar(any());
    }

    @Test
    void clienteNaoMarcaFaltaNemPedeDevolucaoPorEla() throws Exception {
        ativarPagamentoOnline();
        long id = pagar(agendarOnline("10:00"));
        jaPassou(id);
        postJson("/api/equipe/agendamentos/" + id + "/faltou", Map.of("destino", "REEMBOLSO"), cliente)
                .andExpect(status().isForbidden());
        verify(asaas, never()).estornar(any());
    }

    @Test
    void barbeiroCancelaPagoSoDandoCreditoNuncaDevolveDinheiro() throws Exception {
        ativarPagamentoOnline();
        long id = pagar(agendarOnline("10:00"));
        String ze = login(slug, "ze@pg.test", SENHA);

        postJson("/api/agendamentos/" + id + "/cancelar", Map.of("destino", "REEMBOLSO"), ze).andExpect(status().isForbidden());
        verify(asaas, never()).estornar(any());

        postJson("/api/agendamentos/" + id + "/cancelar", Map.of(), ze).andExpect(status().isOk());
        getJson("/api/creditos/meus", cliente).andExpect(jsonPath("$.saldo").value(50.0));
    }

    @Test
    void desistirAntesDePagarApagaACobranca() throws Exception {
        ativarPagamentoOnline();
        long id = json(agendarOnline("10:00")).get("id").asLong();

        postJson("/api/agendamentos/" + id + "/cancelar", Map.of(), cliente).andExpect(status().isOk());
        verify(asaas).cancelarCobranca(startsWith("pay_ag_"));
    }

    @Test
    void quemNaoPagaATempoPerdeOHorario() throws Exception {
        ativarPagamentoOnline();
        long id = json(agendarOnline("10:00")).get("id").asLong();

        // Finge que o agendamento foi criado há 1 hora (o prazo é 30 min)
        jdbc.update("update agendamentos set criado_em = dateadd('HOUR', -1, criado_em) where id = ?", id);
        Long barbeariaId = barbeariaRepository.findBySlug(slug).orElseThrow().getId();
        int liberados = TenantContext.executarComo(barbeariaId, pagamentoService::expirarNaoPagos);

        assertThat(liberados).isEqualTo(1);
        assertThat(json(getJson("/api/agendamentos/meus", cliente)).get(0).get("status").asText()).isEqualTo("CANCELADO");
        agendarOnline("10:00").andExpect(status().isCreated()); // horário livre de novo
    }

    // ---------- Conferência direta no Asaas (quando o aviso/webhook não chega) ----------

    private long agendadoId(String hora) throws Exception {
        return json(agendarOnline(hora).andExpect(status().isCreated())).get("id").asLong();
    }

    @Test
    void telaDePagamentoConfirmaPerguntandoAoAsaasSemWebhook() throws Exception {
        ativarPagamentoOnline();
        long id = agendadoId("10:00");

        when(asaas.statusCobranca(any())).thenReturn("PENDING");
        postJson("/api/agendamentos/" + id + "/verificar-pagamento", Map.of(), cliente)
                .andExpect(status().isOk()).andExpect(jsonPath("$.pago").value(false));

        when(asaas.statusCobranca(any())).thenReturn("CONFIRMED"); // cartão aprovado
        postJson("/api/agendamentos/" + id + "/verificar-pagamento", Map.of(), cliente)
                .andExpect(status().isOk()).andExpect(jsonPath("$.pago").value(true));
        // dono também vê pago
        assertThat(jdbc.queryForObject("select pago from agendamentos where id = ?", Boolean.class, id)).isTrue();
    }

    @Test
    void outroClienteNaoConfereOPagamentoDeQuemNaoE() throws Exception {
        ativarPagamentoOnline();
        long id = agendadoId("10:00");
        registrar(slug, "Outro", "outro@pg.test", novoCpf());
        String outro = login(slug, "outro@pg.test", SENHA);
        postJson("/api/agendamentos/" + id + "/verificar-pagamento", Map.of(), outro).andExpect(status().isNotFound());
    }

    @Test
    void naoCancelaPorFaltaDePagamentoQuemPagouMasOAvisoNaoChegou() throws Exception {
        ativarPagamentoOnline();
        long id = agendadoId("10:00");
        jdbc.update("update agendamentos set criado_em = dateadd('HOUR', -1, criado_em) where id = ?", id);
        when(asaas.statusCobranca(any())).thenReturn("RECEIVED"); // Pix pago

        Long barbeariaId = barbeariaRepository.findBySlug(slug).orElseThrow().getId();
        int liberados = TenantContext.executarComo(barbeariaId, pagamentoService::expirarNaoPagos);

        assertThat(liberados).isZero();
        JsonNodeLike a = new JsonNodeLike(json(getJson("/api/agendamentos/meus", cliente)).get(0));
        assertThat(a.texto("status")).isEqualTo("AGENDADO");
        assertThat(a.bool("pago")).isTrue();
    }

    @Test
    void comOAsaasForaDoArNaoCancelaNinguem() throws Exception {
        ativarPagamentoOnline();
        long id = agendadoId("10:00");
        jdbc.update("update agendamentos set criado_em = dateadd('HOUR', -1, criado_em) where id = ?", id);
        when(asaas.statusCobranca(any())).thenThrow(new com.barber.backend.exception.ApiException(
                org.springframework.http.HttpStatus.BAD_GATEWAY, "fora do ar"));

        Long barbeariaId = barbeariaRepository.findBySlug(slug).orElseThrow().getId();
        assertThat(TenantContext.executarComo(barbeariaId, pagamentoService::expirarNaoPagos)).isZero();
        assertThat(json(getJson("/api/agendamentos/meus", cliente)).get(0).get("status").asText()).isEqualTo("AGENDADO");
    }

    private record JsonNodeLike(com.fasterxml.jackson.databind.JsonNode n) {
        String texto(String c) { return n.get(c).asText(); }
        boolean bool(String c) { return n.get(c).asBoolean(); }
    }

    @Test
    void falhaNoAsaasNaoDeixaAgendamentoPelaMetade() throws Exception {
        ativarPagamentoOnline();
        doThrow(new com.barber.backend.exception.ApiException(org.springframework.http.HttpStatus.BAD_GATEWAY, "fora do ar"))
                .when(asaas).criarCobranca(any(), any(), any(), any(), any(), any());

        agendarOnline("10:00").andExpect(status().isBadGateway());
        assertThat(json(getJson("/api/agendamentos/meus", cliente)).size()).isZero();
    }

    // ---------- Ajudantes ----------

    /** Token do webhook DESTA barbearia (gerado ao conectar; só ele é aceito agora). */
    private String tokenWebhook;

    private void ativarPagamentoOnline() throws Exception {
        conectarAsaas(dono);
        org.mockito.ArgumentCaptor<String> cap = org.mockito.ArgumentCaptor.forClass(String.class);
        org.mockito.Mockito.verify(asaas).criarWebhook(org.mockito.ArgumentMatchers.any(),
                org.mockito.ArgumentMatchers.any(), org.mockito.ArgumentMatchers.any(), cap.capture());
        tokenWebhook = cap.getValue();
        putJson("/api/painel/barbearia", Map.of("nome", "Barbearia", "prazoCancelamentoMinutos", 60,
                "aceitaPagamentoOnline", true), dono).andExpect(status().isOk());
    }

    private org.springframework.test.web.servlet.ResultActions agendarOnline(String hora) throws Exception {
        return postJson("/api/agendamentos", Map.of("servicoId", corte, "barbeiroId", barbeiro,
                "inicio", dia + "T" + hora + ":00", "pagarOnline", true), cliente);
    }

    /** Agenda e simula o Asaas confirmando o pagamento. Devolve o id do agendamento. */
    private long pagar(org.springframework.test.web.servlet.ResultActions agendado) throws Exception {
        var r = json(agendado.andExpect(status().isCreated()));
        String ref = r.get("linkPagamento").asText().replace("https://pagar.test/", "");
        webhook(tokenWebhook, "PAYMENT_CONFIRMED", "pay_" + ref.replace(":", "_"), ref).andExpect(status().isOk());
        return r.get("id").asLong();
    }

    private org.springframework.test.web.servlet.ResultActions webhook(String token, String evento, String cobranca, String ref)
            throws Exception {
        var req = post("/api/webhooks/asaas").contentType(MediaType.APPLICATION_JSON)
                .content(om.writeValueAsString(Map.of("event", evento,
                        "payment", Map.of("id", cobranca, "externalReference", ref, "status", "CONFIRMED"))));
        if (token != null) req.header("asaas-access-token", token);
        return mvc.perform(req);
    }
}
