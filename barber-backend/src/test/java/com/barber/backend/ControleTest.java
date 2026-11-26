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
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Contra "caixa 2": botão "cliente faltou", histórico de ações, pendências (horário sem baixa)
 * e caixa do dia por barbeiro. Tudo só o DONO vê.
 */
class ControleTest extends ApiTestSupport {

    @Autowired
    JdbcTemplate jdbc;

    String slug;
    String dono;
    String barbeiro;
    String cliente;
    long barbeiroId;
    long corte;
    LocalDate dia;

    @BeforeEach
    void preparar() throws Exception {
        slug = novoSlug();
        criarBarbearia(slug, "dono@ct.test");
        dono = login(slug, "dono@ct.test", SENHA);
        barbeiroId = json(postJson("/api/painel/barbeiros", Map.of(
                "name", "André", "email", "andre@ct.test", "comissaoPercentual", 40, "password", SENHA), dono)
                .andExpect(status().isCreated())).get("id").asLong();
        barbeiro = login(slug, "andre@ct.test", SENHA);
        corte = json(postJson("/api/painel/servicos", Map.of("nome", "Corte", "preco", 45, "duracaoMinutos", 40), dono)
                .andExpect(status().isCreated())).get("id").asLong();
        registrar(slug, "Victor", "victor@ct.test", novoCpf()).andExpect(status().isCreated());
        cliente = login(slug, "victor@ct.test", SENHA);

        dia = LocalDate.now(ZoneId.of("America/Sao_Paulo")).plusDays(7);
        if (dia.getDayOfWeek() == DayOfWeek.SUNDAY) dia = dia.plusDays(1);
    }

    private long agendar(String hora) throws Exception {
        return json(postJson("/api/agendamentos", Map.of("servicoId", corte, "barbeiroId", barbeiroId,
                "inicio", dia + "T" + hora + ":00"), cliente).andExpect(status().isCreated())).get("id").asLong();
    }

    /** Leva o horário para hoje, algumas horas atrás (já aconteceu). */
    private void jaPassou(long id, int horasAtras) {
        LocalDateTime inicio = LocalDateTime.now(ZoneId.of("America/Sao_Paulo")).minusHours(horasAtras).withSecond(0).withNano(0);
        jdbc.update("update agendamentos set inicio = ?, fim = ? where id = ?", inicio, inicio.plusMinutes(40), id);
    }

    // ---------- "Cliente faltou" ----------

    @Test
    void barbeiroMarcaFaltaDepoisDoHorarioESemComissao() throws Exception {
        long id = agendar("09:00");
        postJson("/api/equipe/agendamentos/" + id + "/faltou", Map.of(), barbeiro).andExpect(status().isBadRequest()); // ainda não começou

        jaPassou(id, 2);
        postJson("/api/equipe/agendamentos/" + id + "/faltou", Map.of(), barbeiro)
                .andExpect(status().isOk()).andExpect(jsonPath("$.status").value("FALTOU"));
        // não dá para marcar de novo
        postJson("/api/equipe/agendamentos/" + id + "/faltou", Map.of(), barbeiro).andExpect(status().isBadRequest());
    }

    @Test
    void clienteNaoMarcaFalta() throws Exception {
        long id = agendar("09:00");
        jaPassou(id, 2);
        postJson("/api/equipe/agendamentos/" + id + "/faltou", Map.of(), cliente).andExpect(status().isForbidden());
    }

    // ---------- Pagamento online não se mexe à mão ----------

    @Test
    void ninguemDesfazPagamentoOnlineAMao() throws Exception {
        long id = agendar("09:00");
        jdbc.update("update agendamentos set forma_pagamento = 'PAGO_ONLINE', pago = true where id = ?", id);
        putJson("/api/equipe/agendamentos/" + id + "/pago", Map.of("pago", false), barbeiro).andExpect(status().isBadRequest());
        putJson("/api/equipe/agendamentos/" + id + "/pago", Map.of("pago", false), dono).andExpect(status().isBadRequest());
        assertThat(jdbc.queryForObject("select pago from agendamentos where id = ?", Boolean.class, id)).isTrue();
    }

    // ---------- Histórico de ações ----------

    @Test
    void donoVeQuemMarcouEDesfezOPagoComDestaque() throws Exception {
        long id = agendar("09:00");
        putJson("/api/equipe/agendamentos/" + id + "/pago", Map.of("pago", true), barbeiro).andExpect(status().isOk());
        putJson("/api/equipe/agendamentos/" + id + "/pago", Map.of("pago", false), barbeiro).andExpect(status().isOk());

        JsonNode lista = json(getJson("/api/painel/controle/atividades", dono).andExpect(status().isOk()));
        assertThat(lista.size()).isEqualTo(2);
        JsonNode desfez = lista.get(0); // mais recente primeiro
        assertThat(desfez.get("tipo").asText()).isEqualTo("DESFEZ_PAGO");
        assertThat(desfez.get("risco").asBoolean()).isTrue();
        assertThat(desfez.get("autorNome").asText()).isEqualTo("André");
        assertThat(desfez.get("autorPapel").asText()).isEqualTo("BARBEIRO");
        assertThat(desfez.get("descricao").asText()).contains("Victor").contains("Corte");
        assertThat(lista.get(1).get("tipo").asText()).isEqualTo("MARCOU_PAGO");
        assertThat(lista.get(1).get("risco").asBoolean()).isFalse();

        // filtro "só o que merece atenção"
        assertThat(json(getJson("/api/painel/controle/atividades?soRisco=true", dono)).size()).isEqualTo(1);
        // filtro por pessoa
        assertThat(json(getJson("/api/painel/controle/atividades?autorId=" + barbeiroId, dono)).size()).isEqualTo(2);
    }

    @Test
    void cancelamentoEConclusaoFicamNoHistorico() throws Exception {
        long a = agendar("09:00");
        long b = agendar("11:00");
        postJson("/api/agendamentos/" + a + "/cancelar", Map.of(), dono).andExpect(status().isOk());
        jaPassou(b, 1);
        postJson("/api/equipe/agendamentos/" + b + "/concluir", Map.of(), barbeiro).andExpect(status().isOk());

        JsonNode lista = json(getJson("/api/painel/controle/atividades", dono));
        assertThat(lista.findValuesAsText("tipo")).containsExactlyInAnyOrder("CANCELOU", "CONCLUIU");
    }

    @Test
    void soODonoVeOControle() throws Exception {
        getJson("/api/painel/controle/atividades", barbeiro).andExpect(status().isForbidden());
        getJson("/api/painel/controle/pendencias", barbeiro).andExpect(status().isForbidden());
        getJson("/api/painel/controle/caixa", barbeiro).andExpect(status().isForbidden());
        getJson("/api/painel/controle/atividades", cliente).andExpect(status().isForbidden());
        getJson("/api/painel/controle/atividades", null).andExpect(status().isUnauthorized());
    }

    // ---------- Pendências (sem baixa) ----------

    @Test
    void horarioQuePassouSemBaixaApareceNasPendenciasDoBarbeiro() throws Exception {
        long id = agendar("09:00");
        assertThat(json(getJson("/api/painel/controle/pendencias", dono)).get("total").asInt()).isZero(); // ainda não passou

        jaPassou(id, 3);
        JsonNode p = json(getJson("/api/painel/controle/pendencias", dono).andExpect(status().isOk()));
        assertThat(p.get("total").asInt()).isEqualTo(1);
        assertThat(p.get("valor").asDouble()).isEqualTo(45.0);
        JsonNode doAndre = p.get("porBarbeiro").get(0);
        assertThat(doAndre.get("barbeiro").asText()).isEqualTo("André");
        assertThat(doAndre.get("horarios").get(0).get("cliente").asText()).isEqualTo("Victor");

        // deu baixa: some das pendências
        postJson("/api/equipe/agendamentos/" + id + "/concluir", Map.of(), barbeiro).andExpect(status().isOk());
        assertThat(json(getJson("/api/painel/controle/pendencias", dono)).get("total").asInt()).isZero();
    }

    // ---------- Caixa do dia ----------

    @Test
    void caixaDoDiaMostraOQueOBarbeiroDeviaTerRecebidoEmMaos() throws Exception {
        long concluido = agendar("09:00");
        long faltou = agendar("10:00");
        long semBaixa = agendar("11:00");
        jaPassou(concluido, 5);
        jaPassou(faltou, 4);
        jaPassou(semBaixa, 3);
        postJson("/api/equipe/agendamentos/" + concluido + "/concluir", Map.of(), barbeiro).andExpect(status().isOk());
        postJson("/api/equipe/agendamentos/" + faltou + "/faltou", Map.of(), barbeiro).andExpect(status().isOk());

        String hoje = LocalDate.now(ZoneId.of("America/Sao_Paulo")).toString();
        JsonNode caixa = json(getJson("/api/painel/controle/caixa?data=" + hoje, dono).andExpect(status().isOk()));
        assertThat(caixa.get("naBarbearia").asDouble()).isEqualTo(45.0); // só o concluído
        assertThat(caixa.get("pendentes").asInt()).isEqualTo(1);
        JsonNode andre = caixa.get("porBarbeiro").get(0);
        assertThat(andre.get("atendimentosNaBarbearia").asInt()).isEqualTo(1);
        assertThat(andre.get("faltas").asInt()).isEqualTo(1);
        assertThat(andre.get("pendentes").asInt()).isEqualTo(1);
    }
}
