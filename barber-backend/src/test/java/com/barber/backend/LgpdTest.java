package com.barber.backend;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.jdbc.core.JdbcTemplate;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** LGPD: aceite dos termos no cadastro, baixar os próprios dados e excluir a conta. */
class LgpdTest extends ApiTestSupport {

    @Autowired
    JdbcTemplate jdbc;

    String slug;
    String cpf;

    @BeforeEach
    void preparar() throws Exception {
        slug = novoSlug();
        cpf = novoCpf();
        criarBarbearia(slug, "dono@lg.test");
        registrar(slug, "Maria Souza", "maria@lg.test", cpf).andExpect(status().isCreated());
    }

    @Test
    void cadastroSemAceitarOsTermosERecusado() throws Exception {
        postJson("/api/auth/" + slug + "/register", Map.of("name", "João", "email", "joao@lg.test", "cpf", novoCpf(),
                "password", SENHA), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Para criar a conta, aceite os Termos de Uso e a Política de Privacidade."));
    }

    @Test
    void clienteBaixaOsPropriosDados() throws Exception {
        String token = login(slug, "maria@lg.test", SENHA);
        getJson("/api/me/dados", token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.cadastro.nome").value("Maria Souza"))
                .andExpect(jsonPath("$.cadastro.email").value("maria@lg.test"))
                .andExpect(jsonPath("$.cadastro.cpf").value(cpf))
                .andExpect(jsonPath("$.cadastro.termosAceitosEm").isNotEmpty())
                .andExpect(jsonPath("$.agendamentos").isArray());
    }

    @Test
    void excluirContaApagaOsDadosPessoaisEDerrubaOLogin() throws Exception {
        String token = login(slug, "maria@lg.test", SENHA);

        postJson("/api/me/excluir", Map.of("senha", "errada"), token).andExpect(status().isForbidden());
        postJson("/api/me/excluir", Map.of("senha", SENHA), token).andExpect(status().isOk());

        // Ninguém entra mais, e o login aberto caiu
        getJson("/api/me", token).andExpect(status().isUnauthorized());
        postJson("/api/auth/" + slug + "/login", Map.of("login", "maria@lg.test", "password", SENHA), null)
                .andExpect(status().isUnauthorized());

        // Nome, e-mail, CPF e telefone sumiram do banco
        var linha = jdbc.queryForMap("select name, email, cpf, phone from users where email like 'removido.%' "
                + "and barbearia_id = (select id from barbearias where slug = ?)", slug);
        assertThat(linha.get("name")).isEqualTo("Cliente removido");
        assertThat(linha.get("cpf")).isNull();
        assertThat(linha.get("phone")).isNull();
        assertThat(jdbc.queryForObject("select count(*) from users where email = 'maria@lg.test' "
                + "and barbearia_id = (select id from barbearias where slug = ?)", Integer.class, slug)).isZero();

        // O e-mail e o CPF ficam livres para um cadastro novo
        registrar(slug, "Maria Souza", "maria@lg.test", cpf).andExpect(status().isCreated());
    }

    @Test
    void donoNaoExcluiAContaPorAqui() throws Exception {
        String dono = login(slug, "dono@lg.test", SENHA);
        postJson("/api/me/excluir", Map.of("senha", SENHA), dono).andExpect(status().isForbidden());
        getJson("/api/me", dono).andExpect(status().isOk());
    }
}
