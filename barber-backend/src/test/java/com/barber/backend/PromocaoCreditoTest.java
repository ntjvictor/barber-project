package com.barber.backend;

import com.barber.backend.repository.BarbeariaRepository;
import com.barber.backend.service.CreditoService;
import com.barber.backend.tenant.TenantContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Promoções (desconto em %) e crédito do cliente. */
class PromocaoCreditoTest extends ApiTestSupport {

    @Autowired
    CreditoService creditoService;

    @Autowired
    BarbeariaRepository barbeariaRepository;

    String slug;
    String dono;
    String cliente;
    long clienteId;
    long barbeiro;
    long corte;  // R$ 50
    long barba;  // R$ 30
    LocalDate terca;
    LocalDate quarta;

    @BeforeEach
    void preparar() throws Exception {
        slug = novoSlug();
        criarBarbearia(slug, "dono@p.test");
        dono = login(slug, "dono@p.test", SENHA);
        barbeiro = json(postJson("/api/painel/barbeiros", Map.of("name", "Zé", "email", "ze@p.test",
                "comissaoPercentual", 40, "password", SENHA), dono)).get("id").asLong();
        corte = json(postJson("/api/painel/servicos", Map.of("nome", "Corte", "preco", 50, "duracaoMinutos", 30), dono)).get("id").asLong();
        barba = json(postJson("/api/painel/servicos", Map.of("nome", "Barba", "preco", 30, "duracaoMinutos", 30), dono)).get("id").asLong();

        registrar(slug, "Cliente", "cli@p.test", novoCpf());
        cliente = login(slug, "cli@p.test", SENHA);
        clienteId = json(getJson("/api/me", cliente)).get("id").asLong();

        LocalDate hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo"));
        terca = hoje.plusDays(3).with(TemporalAdjusters.next(DayOfWeek.TUESDAY));
        quarta = terca.plusDays(1);
    }

    @Test
    void promocaoDeDiaDaSemanaSoValeNesseDiaENesseServico() throws Exception {
        criarPromocao(dono, "Terça do corte", 20, corte, List.of("TUESDAY")).andExpect(status().isCreated());

        assertThat(preco(corte, terca)).isEqualByComparingTo("40.00");
        assertThat(preco(corte, quarta)).isEqualByComparingTo("50.00");
        assertThat(preco(barba, terca)).isEqualByComparingTo("30.00");
    }

    @Test
    void quandoDuasValemFicaAMaior() throws Exception {
        criarPromocao(dono, "Geral", 10, null, List.of()).andExpect(status().isCreated());
        criarPromocao(dono, "Terça", 30, null, List.of("TUESDAY")).andExpect(status().isCreated());

        getJson("/api/agenda/preco?servicoId=" + corte + "&data=" + terca, cliente)
                .andExpect(jsonPath("$.preco").value(35.0))
                .andExpect(jsonPath("$.promocaoNome").value("Terça"));
        assertThat(preco(corte, quarta)).isEqualByComparingTo("45.00");
    }

    @Test
    void agendamentoGuardaOPrecoComDesconto() throws Exception {
        criarPromocao(dono, "Terça", 20, corte, List.of("TUESDAY"));

        agendar(cliente, terca, false)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.preco").value(40.0))
                .andExpect(jsonPath("$.precoOriginal").value(50.0))
                .andExpect(jsonPath("$.promocaoNome").value("Terça"));
    }

    @Test
    void promocaoComDescontoAcimaDe90OuDatasInvertidasDa400() throws Exception {
        criarPromocao(dono, "X", 95, null, List.of()).andExpect(status().isBadRequest());
        postJson("/api/painel/promocoes", Map.of("nome", "X", "percentual", 10,
                "inicio", quarta.toString(), "fim", terca.toString()), dono).andExpect(status().isBadRequest());
    }

    @Test
    void promocoesVigentesAparecemNoSite() throws Exception {
        criarPromocao(dono, "Terça", 20, corte, List.of("TUESDAY"));
        getJson("/api/public/barbearias/" + slug, null)
                .andExpect(jsonPath("$.promocoes[0].nome").value("Terça"))
                .andExpect(jsonPath("$.promocoes[0].servicoNome").value("Corte"))
                .andExpect(jsonPath("$.politicaCancelamentoPago").value("CLIENTE_ESCOLHE"));
    }

    @Test
    void donoDeOutraBarbeariaNaoMexeNaPromocao() throws Exception {
        long id = json(criarPromocao(dono, "Terça", 20, corte, List.of())).get("id").asLong();

        String outra = novoSlug();
        criarBarbearia(outra, "dono@o.test");
        String outroDono = login(outra, "dono@o.test", SENHA);

        putJson("/api/painel/promocoes/" + id, Map.of("nome", "X", "percentual", 50,
                "inicio", terca.toString(), "fim", quarta.toString()), outroDono).andExpect(status().isNotFound());
        // Nem dá para criar promoção apontando para o serviço da outra barbearia
        criarPromocao(outroDono, "X", 10, corte, List.of()).andExpect(status().isNotFound());
    }

    // ---------- Crédito ----------

    @Test
    void creditoInsuficienteNaoPaga() throws Exception {
        agendar(cliente, terca, true).andExpect(status().isBadRequest());
    }

    @Test
    void pagarComCreditoEDevolverAoCancelar() throws Exception {
        darCredito(new BigDecimal("60.00"));

        var r = agendar(cliente, terca, true)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.pago").value(true))
                .andExpect(jsonPath("$.formaPagamento").value("CREDITO"));
        long id = json(r).get("id").asLong();

        getJson("/api/creditos/meus", cliente).andExpect(jsonPath("$.saldo").value(10.0));

        postJson("/api/agendamentos/" + id + "/cancelar", Map.of(), cliente)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.destinoEstorno").value("CREDITO"));

        getJson("/api/creditos/meus", cliente)
                .andExpect(jsonPath("$.saldo").value(60.0))
                .andExpect(jsonPath("$.movimentos.length()").value(3));
    }

    @Test
    void creditoDeUmaBarbeariaNaoApareceEmOutra() throws Exception {
        darCredito(new BigDecimal("60.00"));

        String outra = novoSlug();
        criarBarbearia(outra, "dono@o2.test");
        registrar(outra, "Cliente", "cli@p.test", novoCpf()); // mesmo e-mail, outra barbearia
        String naOutra = login(outra, "cli@p.test", SENHA);

        getJson("/api/creditos/meus", naOutra).andExpect(jsonPath("$.saldo").value(0));
    }

    // ---------- Ajudantes ----------

    private org.springframework.test.web.servlet.ResultActions criarPromocao(String token, String nome, int pct, Long servico,
                                                                             List<String> dias) throws Exception {
        var corpo = new java.util.HashMap<String, Object>();
        corpo.put("nome", nome);
        corpo.put("percentual", pct);
        corpo.put("servicoId", servico);
        corpo.put("inicio", LocalDate.now().toString());
        corpo.put("fim", LocalDate.now().plusMonths(2).toString());
        corpo.put("diasSemana", dias);
        return postJson("/api/painel/promocoes", corpo, token);
    }

    private BigDecimal preco(long servico, LocalDate dia) throws Exception {
        return json(getJson("/api/agenda/preco?servicoId=" + servico + "&data=" + dia, cliente)).get("preco").decimalValue();
    }

    private org.springframework.test.web.servlet.ResultActions agendar(String token, LocalDate dia, boolean usarCredito) throws Exception {
        return postJson("/api/agendamentos", Map.of("servicoId", corte, "barbeiroId", barbeiro,
                "inicio", dia + "T10:00:00", "usarCredito", usarCredito), token);
    }

    private void darCredito(BigDecimal valor) {
        Long id = barbeariaRepository.findBySlug(slug).orElseThrow().getId();
        TenantContext.executarComo(id, () -> creditoService.lancar(clienteId, valor, "Crédito de teste", null));
    }
}
