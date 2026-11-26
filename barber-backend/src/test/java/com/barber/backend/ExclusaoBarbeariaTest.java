package com.barber.backend;

import com.barber.backend.entity.Barbearia;
import com.barber.backend.repository.BarbeariaRepository;
import com.barber.backend.service.ExclusaoBarbeariaService;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Excluir barbearia: só suspensa, digitando o endereço.
 * Sem domínio próprio (teste) apaga na hora; com domínio espera 7 dias (dá para cancelar).
 */
class ExclusaoBarbeariaTest extends ApiTestSupport {

    @Autowired
    JdbcTemplate jdbc;

    @Autowired
    BarbeariaRepository barbeariaRepository;

    @Autowired
    ExclusaoBarbeariaService exclusaoService;

    private Long idDa(String slug) {
        return barbeariaRepository.findBySlug(slug).orElseThrow().getId();
    }

    /** Barbearia com dono, um serviço e um cliente (dados espalhados em várias tabelas). */
    private Long barbeariaComDados(String slug) throws Exception {
        String email = slug + "@dono.test";
        criarBarbearia(slug, email);
        String dono = login(slug, email, SENHA);
        postJson("/api/painel/servicos", Map.of("nome", "Corte", "preco", 40, "duracaoMinutos", 30), dono)
                .andExpect(status().isCreated());
        registrar(slug, "Cliente " + slug, slug + "@cliente.test", novoCpf()).andExpect(status().isCreated());
        return idDa(slug);
    }

    private void suspender(Long id) throws Exception {
        putJson("/api/admin/barbearias/" + id + "/situacao", Map.of("situacao", "SUSPENSA"), tokenSuperAdmin())
                .andExpect(status().isOk());
    }

    private org.springframework.test.web.servlet.ResultActions excluir(Long id, String confirmacao) throws Exception {
        return postJson("/api/admin/barbearias/" + id + "/excluir", Map.of("confirmacao", confirmacao), tokenSuperAdmin());
    }

    private long linhasDa(Long id) {
        long total = 0;
        for (String t : ExclusaoBarbeariaService.TABELAS) {
            total += jdbc.queryForObject("select count(*) from " + t + " where barbearia_id = ?", Long.class, id);
        }
        return total + jdbc.queryForObject("select count(*) from barbearias where id = ?", Long.class, id);
    }

    @Test
    void semDominioApagaNaHoraTudoDaBarbeariaESoDela() throws Exception {
        String slug = novoSlug(), outra = novoSlug();
        Long id = barbeariaComDados(slug);
        Long idOutra = barbeariaComDados(outra);
        long linhasDaOutra = linhasDa(idOutra);
        assertThat(linhasDa(id)).isGreaterThan(3);

        suspender(id);
        JsonNode r = json(excluir(id, slug).andExpect(status().isOk()));
        assertThat(r.get("excluida").asBoolean()).isTrue();

        assertThat(linhasDa(id)).isZero();
        assertThat(linhasDa(idOutra)).isEqualTo(linhasDaOutra); // a outra barbearia ficou intacta
        getJson("/api/public/plataforma/endereco-disponivel?slug=" + slug, null); // não quebra
    }

    @Test
    void naoExcluiBarbeariaAtivaNemComConfirmacaoErrada() throws Exception {
        String slug = novoSlug();
        Long id = barbeariaComDados(slug);

        excluir(id, slug).andExpect(status().isBadRequest()); // ativa
        suspender(id);
        excluir(id, "outro-endereco").andExpect(status().isBadRequest());
        excluir(id, "").andExpect(status().isBadRequest());
        assertThat(linhasDa(id)).isGreaterThan(3);
    }

    @Test
    void comDominioAgendaSeteDiasEDaParaCancelar() throws Exception {
        String slug = novoSlug();
        Long id = barbeariaComDados(slug);
        putJson("/api/admin/barbearias/" + id + "/dominio", Map.of("dominio", slug + ".com.br"), tokenSuperAdmin())
                .andExpect(status().isOk());
        suspender(id);

        JsonNode r = json(excluir(id, slug).andExpect(status().isOk()));
        assertThat(r.get("excluida").asBoolean()).isFalse();
        Instant agendada = Instant.parse(r.get("agendadaPara").asText());
        assertThat(agendada).isBetween(Instant.now().plus(6, ChronoUnit.DAYS), Instant.now().plus(8, ChronoUnit.DAYS));
        assertThat(linhasDa(id)).isGreaterThan(3); // ainda não apagou

        // Antes do prazo, a tarefa automática não apaga
        exclusaoService.excluirVencidas();
        assertThat(linhasDa(id)).isGreaterThan(3);

        // Cancelou: nada agendado
        postJson("/api/admin/barbearias/" + id + "/cancelar-exclusao", Map.of(), tokenSuperAdmin())
                .andExpect(status().isNoContent());
        assertThat(barbeariaRepository.findById(id).orElseThrow().getExclusaoAgendadaPara()).isNull();
    }

    @Test
    void depoisDosSeteDiasATarefaAutomaticaApaga() throws Exception {
        String slug = novoSlug();
        Long id = barbeariaComDados(slug);
        putJson("/api/admin/barbearias/" + id + "/dominio", Map.of("dominio", slug + ".com.br"), tokenSuperAdmin())
                .andExpect(status().isOk());
        suspender(id);
        excluir(id, slug).andExpect(status().isOk());

        // simula que os 7 dias passaram
        Barbearia b = barbeariaRepository.findById(id).orElseThrow();
        b.setExclusaoAgendadaPara(Instant.now().minusSeconds(60));
        barbeariaRepository.save(b);

        exclusaoService.excluirVencidas();
        assertThat(linhasDa(id)).isZero();
        // o domínio ficou livre
        getJson("/api/public/plataforma/dominios/" + slug + ".com.br", null).andExpect(status().isNotFound());
    }

    @Test
    void reativarCancelaAExclusaoAgendada() throws Exception {
        String slug = novoSlug();
        Long id = barbeariaComDados(slug);
        putJson("/api/admin/barbearias/" + id + "/dominio", Map.of("dominio", slug + ".com.br"), tokenSuperAdmin())
                .andExpect(status().isOk());
        suspender(id);
        excluir(id, slug).andExpect(status().isOk());

        putJson("/api/admin/barbearias/" + id + "/situacao", Map.of("situacao", "ATIVA"), tokenSuperAdmin())
                .andExpect(status().isOk());
        Barbearia b = barbeariaRepository.findById(id).orElseThrow();
        assertThat(b.getExclusaoAgendadaPara()).isNull();

        exclusaoService.excluirVencidas();
        assertThat(linhasDa(id)).isGreaterThan(3);
    }

    @Test
    void soOSuperAdminExclui() throws Exception {
        String slug = novoSlug();
        String email = slug + "@dono.test";
        criarBarbearia(slug, email);
        Long id = idDa(slug);
        suspender(id);
        // o dono não consegue nem entrar (suspensa); sem login também não
        postJson("/api/admin/barbearias/" + id + "/excluir", Map.of("confirmacao", slug), null)
                .andExpect(status().isUnauthorized());
    }

    /** Se alguém criar uma tabela nova com barbearia_id e esquecer de pôr na lista, este teste avisa. */
    @Test
    void listaDeTabelasCobreTodasAsTabelasComBarbeariaId() {
        List<String> comColuna = jdbc.queryForList(
                "select lower(table_name) from information_schema.columns where lower(column_name) = 'barbearia_id' "
                        + "and lower(table_schema) = 'public'", String.class);
        assertThat(comColuna).as("a consulta precisa achar as tabelas").contains("users", "agendamentos");
        Set<String> faltando = new HashSet<>(comColuna);
        ExclusaoBarbeariaService.TABELAS.forEach(t -> faltando.remove(t.toLowerCase(Locale.ROOT)));
        assertThat(faltando).as("tabelas com barbearia_id fora da lista de exclusão").isEmpty();
    }
}
