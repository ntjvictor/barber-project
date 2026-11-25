package com.barber.backend;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Agendamento: horários livres, conflito, prazo de cancelamento, reagendamento e permissões. */
class AgendaTest extends ApiTestSupport {

    String slug;
    String dono;
    String cliente;
    long joao;
    long pedro;
    long corte; // 40 minutos
    LocalDate dia; // um dia útil daqui a uma semana

    @BeforeEach
    void preparar() throws Exception {
        slug = novoSlug();
        criarBarbearia(slug, "dono@x.test");
        dono = login(slug, "dono@x.test", SENHA);

        joao = criarBarbeiro(dono, "joao@x.test");
        pedro = criarBarbeiro(dono, "pedro@x.test");
        corte = json(postJson("/api/painel/servicos", Map.of("nome", "Corte", "preco", 45, "duracaoMinutos", 40), dono)
                .andExpect(status().isCreated())).get("id").asLong();

        registrar(slug, "Cliente", "cli@x.test", novoCpf()).andExpect(status().isCreated());
        cliente = login(slug, "cli@x.test", SENHA);

        dia = LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(7);
        if (dia.getDayOfWeek() == DayOfWeek.SUNDAY) dia = dia.plusDays(1);
    }

    // ---------- Horários livres ----------

    @Test
    void horariosRespeitamFuncionamentoEDuracao() throws Exception {
        List<String> h = horarios(joao, dia);
        assertThat(h).first().isEqualTo("09:00");
        // Fecha 19:00 e o corte dura 40 min: o último início possível é 18:00 (de 30 em 30).
        assertThat(h).last().isEqualTo("18:00");
    }

    @Test
    void domingoFechadoNaoTemHorario() throws Exception {
        LocalDate domingo = dia.with(java.time.temporal.TemporalAdjusters.next(DayOfWeek.SUNDAY));
        assertThat(horarios(joao, domingo)).isEmpty();
    }

    @Test
    void pausaDeAlmocoTiraOsHorariosQueEncostamNela() throws Exception {
        List<Map<String, Object>> dias = new ArrayList<>();
        for (DayOfWeek d : DayOfWeek.values()) {
            dias.add(d == DayOfWeek.SUNDAY
                    ? Map.of("diaSemana", d.name(), "aberto", false)
                    : Map.of("diaSemana", d.name(), "aberto", true, "abre", "09:00", "fecha", "19:00",
                    "pausaInicio", "12:00", "pausaFim", "13:00"));
        }
        putJson("/api/painel/horarios", Map.of("dias", dias), dono).andExpect(status().isOk());

        List<String> h = horarios(joao, dia);
        // 11:30 + 40 min = 12:10, encosta na pausa
        assertThat(h).contains("11:00", "13:00").doesNotContain("11:30", "12:00", "12:30");
    }

    @Test
    void folgaDoBarbeiroTiraOsHorariosSoDele() throws Exception {
        postJson("/api/painel/bloqueios", Map.of("tipo", "FOLGA", "barbeiroId", joao,
                "inicio", dia + "T00:00:00", "fim", dia.plusDays(1) + "T00:00:00"), dono)
                .andExpect(status().isCreated());

        assertThat(horarios(joao, dia)).isEmpty();
        assertThat(horarios(pedro, dia)).isNotEmpty();
    }

    // ---------- Agendar ----------

    @Test
    void agendarOcupaOHorarioENaoDeixaMarcarDuasVezes() throws Exception {
        agendar(cliente, joao, "10:00").andExpect(status().isCreated())
                .andExpect(jsonPath("$.servicoNome").value("Corte"))
                .andExpect(jsonPath("$.barbeiroNome").value("João"));

        // 10:00 e 10:30 encostam no corte das 10:00 às 10:40
        assertThat(horarios(joao, dia)).doesNotContain("10:00", "10:30").contains("09:00", "11:00");

        // Outro cliente tentando o mesmo horário com o mesmo barbeiro
        registrar(slug, "Outro", "outro@x.test", novoCpf()).andExpect(status().isCreated());
        String outro = login(slug, "outro@x.test", SENHA);
        agendar(outro, joao, "10:00").andExpect(status().isConflict());
        agendar(outro, joao, "10:30").andExpect(status().isConflict());

        // Com outro barbeiro, pode
        agendar(outro, pedro, "10:00").andExpect(status().isCreated());
    }

    @Test
    void naoDaParaAgendarForaDoHorarioOuNoPassado() throws Exception {
        agendar(cliente, joao, "10:15").andExpect(status().isConflict()); // fora do intervalo de 30 min
        agendar(cliente, joao, "18:30").andExpect(status().isConflict()); // terminaria depois de fechar
        postJson("/api/agendamentos", Map.of("servicoId", corte, "barbeiroId", joao,
                "inicio", LocalDate.now().minusDays(1) + "T10:00:00"), cliente)
                .andExpect(status().isConflict());
    }

    @Test
    void agendarExigeLogin() throws Exception {
        postJson("/api/agendamentos", Map.of("servicoId", corte, "barbeiroId", joao, "inicio", dia + "T10:00:00"), null)
                .andExpect(status().isUnauthorized());
    }

    // ---------- Cancelar e reagendar ----------

    @Test
    void clienteCancelaDentroDoPrazoEOHorarioVoltaAFicarLivre() throws Exception {
        long id = json(agendar(cliente, joao, "10:00").andExpect(status().isCreated())).get("id").asLong();

        postJson("/api/agendamentos/" + id + "/cancelar", Map.of(), cliente)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("CANCELADO"));

        assertThat(horarios(joao, dia)).contains("10:00");
    }

    @Test
    void depoisDoPrazoSoOClienteNaoPodeCancelar() throws Exception {
        // Prazo de 7 dias; agendamento daqui a ~3 dias -> prazo já passou
        putJson("/api/painel/barbearia", Map.of("nome", "X", "prazoCancelamentoMinutos", 10080), dono).andExpect(status().isOk());
        LocalDate perto = LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(3);
        if (perto.getDayOfWeek() == DayOfWeek.SUNDAY) perto = perto.plusDays(1);

        long id = json(postJson("/api/agendamentos", Map.of("servicoId", corte, "barbeiroId", joao,
                "inicio", perto + "T10:00:00"), cliente).andExpect(status().isCreated())).get("id").asLong();

        postJson("/api/agendamentos/" + id + "/cancelar", Map.of(), cliente).andExpect(status().isBadRequest());
        postJson("/api/agendamentos/" + id + "/cancelar", Map.of(), dono).andExpect(status().isOk());
    }

    @Test
    void reagendarLiberaOHorarioAntigo() throws Exception {
        long id = json(agendar(cliente, joao, "10:00")).get("id").asLong();

        putJson("/api/agendamentos/" + id + "/reagendar", Map.of("barbeiroId", pedro, "inicio", dia + "T15:00:00"), cliente)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.barbeiroNome").value("João")) // os dois se chamam João nos testes
                .andExpect(jsonPath("$.inicio").value(dia + "T15:00:00"));

        assertThat(horarios(joao, dia)).contains("10:00");
        assertThat(horarios(pedro, dia)).doesNotContain("15:00");
    }

    @Test
    void meusAgendamentosNaoMostramDadosDoCliente() throws Exception {
        agendar(cliente, joao, "10:00").andExpect(status().isCreated());
        JsonNode meus = json(getJson("/api/agendamentos/meus", cliente).andExpect(status().isOk()));
        assertThat(meus.size()).isEqualTo(1);
        assertThat(meus.get(0).get("cliente").isNull()).isTrue();
        assertThat(meus.get(0).get("podeAlterar").asBoolean()).isTrue();
    }

    // ---------- Equipe ----------

    @Test
    void barbeiroVeSoASuaAgendaEDonoVeTodas() throws Exception {
        agendar(cliente, joao, "10:00").andExpect(status().isCreated());
        agendar(cliente, pedro, "14:00").andExpect(status().isCreated());

        String tokenJoao = login(slug, "joao@x.test", SENHA);
        JsonNode agendaJoao = json(getJson("/api/equipe/agenda?data=" + dia, tokenJoao).andExpect(status().isOk()));
        assertThat(agendaJoao.size()).isEqualTo(1);
        assertThat(agendaJoao.get(0).get("cliente").get("nome").asText()).isEqualTo("Cliente");

        assertThat(json(getJson("/api/equipe/agenda?data=" + dia, dono)).size()).isEqualTo(2);
        assertThat(json(getJson("/api/equipe/agenda?data=" + dia + "&barbeiroId=" + pedro, dono)).size()).isEqualTo(1);

        getJson("/api/equipe/agenda?data=" + dia, cliente).andExpect(status().isForbidden());
    }

    @Test
    void barbeiroMarcaPagoMasNaoMexeNoAgendamentoDeOutro() throws Exception {
        long id = json(agendar(cliente, joao, "10:00")).get("id").asLong();
        String tokenJoao = login(slug, "joao@x.test", SENHA);
        String tokenPedro = login(slug, "pedro@x.test", SENHA);

        putJson("/api/equipe/agendamentos/" + id + "/pago", Map.of("pago", true), tokenJoao)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.pago").value(true));
        putJson("/api/equipe/agendamentos/" + id + "/pago", Map.of("pago", false), tokenPedro)
                .andExpect(status().isNotFound());

        // Ainda não aconteceu: não dá para concluir
        postJson("/api/equipe/agendamentos/" + id + "/concluir", Map.of(), tokenJoao).andExpect(status().isBadRequest());
    }

    @Test
    void donoQueAtendeApareceNaListaDoSite() throws Exception {
        getJson("/api/public/barbearias/" + slug, null).andExpect(jsonPath("$.profissionais.length()").value(2));

        putJson("/api/painel/dono/atende", Map.of("atende", true), dono).andExpect(jsonPath("$.atende").value(true));

        getJson("/api/public/barbearias/" + slug, null).andExpect(jsonPath("$.profissionais.length()").value(3));
    }

    @Test
    void removerBarbeiro() throws Exception {
        // Com horário marcado não deixa
        agendar(cliente, joao, "10:00").andExpect(status().isCreated());
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/painel/barbeiros/" + joao)
                .header("Authorization", "Bearer " + dono)).andExpect(status().isConflict());

        // Sem horários, remove: some da lista, do site e não entra mais
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/painel/barbeiros/" + pedro)
                .header("Authorization", "Bearer " + dono)).andExpect(status().isNoContent());
        assertThat(json(getJson("/api/painel/barbeiros", dono)).size()).isEqualTo(1);
        getJson("/api/public/barbearias/" + slug, null).andExpect(jsonPath("$.profissionais.length()").value(1));
        postJson("/api/auth/" + slug + "/login", Map.of("login", "pedro@x.test", "password", SENHA), null)
                .andExpect(status().isUnauthorized());

        // O e-mail fica livre para um novo cadastro
        postJson("/api/painel/barbeiros", Map.of("name", "Pedro", "email", "pedro@x.test",
                "comissaoPercentual", 40, "password", SENHA), dono).andExpect(status().isCreated());
    }

    // ---------- Isolamento ----------

    @Test
    void clienteDeOutraBarbeariaNaoAgendaNemCancelaAqui() throws Exception {
        long id = json(agendar(cliente, joao, "10:00")).get("id").asLong();

        String outraSlug = novoSlug();
        criarBarbearia(outraSlug, "dono@y.test");
        registrar(outraSlug, "Intruso", "intruso@y.test", novoCpf()).andExpect(status().isCreated());
        String intruso = login(outraSlug, "intruso@y.test", SENHA);

        // Barbeiro e serviço daqui não existem na barbearia do intruso
        postJson("/api/agendamentos", Map.of("servicoId", corte, "barbeiroId", joao, "inicio", dia + "T11:00:00"), intruso)
                .andExpect(status().isNotFound());
        postJson("/api/agendamentos/" + id + "/cancelar", Map.of(), intruso).andExpect(status().isNotFound());
        assertThat(json(getJson("/api/agendamentos/meus", intruso)).size()).isZero();
    }

    // ---------- Ajudantes ----------

    private long criarBarbeiro(String token, String email) throws Exception {
        return json(postJson("/api/painel/barbeiros", Map.of(
                "name", "João", "email", email, "comissaoPercentual", 40, "password", SENHA), token)
                .andExpect(status().isCreated())).get("id").asLong();
    }

    private List<String> horarios(long barbeiro, LocalDate data) throws Exception {
        JsonNode r = json(getJson("/api/agenda/horarios?servicoId=" + corte + "&barbeiroId=" + barbeiro + "&data=" + data, cliente)
                .andExpect(status().isOk()));
        List<String> lista = new ArrayList<>();
        r.forEach(n -> lista.add(n.asText().substring(0, 5)));
        return lista;
    }

    private org.springframework.test.web.servlet.ResultActions agendar(String token, long barbeiro, String hora) throws Exception {
        return postJson("/api/agendamentos", Map.of("servicoId", corte, "barbeiroId", barbeiro, "inicio", dia + "T" + hora + ":00"), token);
    }
}
