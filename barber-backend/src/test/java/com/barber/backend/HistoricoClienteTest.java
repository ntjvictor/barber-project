package com.barber.backend;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Histórico do cliente na "Minha conta": ele pode limpar, e o que tem mais de 2 meses some sozinho.
 * Só para o cliente: o dono e o barbeiro continuam vendo tudo.
 */
class HistoricoClienteTest extends ApiTestSupport {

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
        slug = novoSlug();
        criarBarbearia(slug, "dono@h.test");
        dono = login(slug, "dono@h.test", SENHA);
        barbeiro = json(postJson("/api/painel/barbeiros", Map.of(
                "name", "João", "email", "joao@h.test", "comissaoPercentual", 40, "password", SENHA), dono)
                .andExpect(status().isCreated())).get("id").asLong();
        corte = json(postJson("/api/painel/servicos", Map.of("nome", "Corte", "preco", 45, "duracaoMinutos", 40), dono)
                .andExpect(status().isCreated())).get("id").asLong();
        registrar(slug, "Cliente", "cli@h.test", novoCpf()).andExpect(status().isCreated());
        cliente = login(slug, "cli@h.test", SENHA);

        dia = LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(7);
        if (dia.getDayOfWeek() == DayOfWeek.SUNDAY) dia = dia.plusDays(1);
    }

    private long agendar(String hora) throws Exception {
        return json(postJson("/api/agendamentos", Map.of("servicoId", corte, "barbeiroId", barbeiro,
                "inicio", dia + "T" + hora + ":00"), cliente).andExpect(status().isCreated())).get("id").asLong();
    }

    /** "Volta no tempo": o agendamento passa a ter acontecido há tantos dias (concluído). */
    private void passou(long id, int diasAtras) {
        LocalDateTime inicio = LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).minusDays(diasAtras).withHour(10).withMinute(0);
        jdbc.update("update agendamentos set inicio = ?, fim = ?, status = 'CONCLUIDO' where id = ?",
                inicio, inicio.plusMinutes(40), id);
    }

    private List<Long> idsDoCliente() throws Exception {
        List<Long> ids = new ArrayList<>();
        for (JsonNode a : json(getJson("/api/agendamentos/meus", cliente).andExpect(status().isOk()))) ids.add(a.get("id").asLong());
        return ids;
    }

    private long agendaDoDono(LocalDate data) throws Exception {
        return json(getJson("/api/equipe/agenda?data=" + data, dono).andExpect(status().isOk())).size();
    }

    @Test
    void limparHistoricoSomeSoParaOClienteEMantemOsProximos() throws Exception {
        long antigo = agendar("09:00");
        long proximo = agendar("14:00");
        passou(antigo, 10);
        LocalDate diaDoAntigo = LocalDate.now(ZoneId.of("America/Sao_Paulo")).minusDays(10);
        assertThat(idsDoCliente()).contains(antigo, proximo);

        JsonNode r = json(postJson("/api/agendamentos/meus/limpar-historico", Map.of(), cliente).andExpect(status().isOk()));
        assertThat(r.get("removidos").asInt()).isEqualTo(1);

        // Cliente: o passado sumiu, o próximo continua
        assertThat(idsDoCliente()).containsExactly(proximo);
        // Dono: continua vendo o atendimento antigo (agenda e financeiro intactos)
        assertThat(agendaDoDono(diaDoAntigo)).isEqualTo(1);
    }

    @Test
    void historicoComMaisDeDoisMesesSomeSozinhoSoParaOCliente() throws Exception {
        long recente = agendar("09:00");
        long velho = agendar("11:00");
        passou(recente, 30);  // 1 mês: ainda aparece
        passou(velho, 70);    // mais de 2 meses: some
        LocalDate diaDoVelho = LocalDate.now(ZoneId.of("America/Sao_Paulo")).minusDays(70);

        assertThat(idsDoCliente()).contains(recente).doesNotContain(velho);
        assertThat(agendaDoDono(diaDoVelho)).isEqualTo(1); // o dono ainda vê
    }

    @Test
    void limparNaoMexeNoHistoricoDeOutroCliente() throws Exception {
        long meu = agendar("09:00");
        passou(meu, 5);

        registrar(slug, "Outro", "outro@h.test", novoCpf()).andExpect(status().isCreated());
        String outro = login(slug, "outro@h.test", SENHA);
        long dele = json(postJson("/api/agendamentos", Map.of("servicoId", corte, "barbeiroId", barbeiro,
                "inicio", dia + "T15:00:00"), outro).andExpect(status().isCreated())).get("id").asLong();
        passou(dele, 5);

        postJson("/api/agendamentos/meus/limpar-historico", Map.of(), cliente).andExpect(status().isOk());

        List<Long> doOutro = new ArrayList<>();
        for (JsonNode a : json(getJson("/api/agendamentos/meus", outro))) doOutro.add(a.get("id").asLong());
        assertThat(doOutro).containsExactly(dele);
    }

    @Test
    void limparExigeLogin() throws Exception {
        postJson("/api/agendamentos/meus/limpar-historico", Map.of(), null).andExpect(status().isUnauthorized());
    }
}
