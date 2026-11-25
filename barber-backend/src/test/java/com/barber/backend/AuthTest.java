package com.barber.backend;

import com.barber.backend.entity.Barbearia;
import com.barber.backend.repository.BarbeariaRepository;
import com.barber.backend.service.AuthService;
import com.barber.backend.service.PasswordResetService;
import com.barber.backend.tenant.TenantContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

class AuthTest extends ApiTestSupport {

    @Autowired
    BarbeariaRepository barbeariaRepository;

    @Autowired
    PasswordResetService passwordResetService;

    String slug;
    String cpf;

    @BeforeEach
    void preparar() throws Exception {
        slug = novoSlug();
        cpf = novoCpf();
        criarBarbearia(slug, "dono@teste.test");
        registrar(slug, "Cliente Teste", "Cliente@Teste.test", cpf).andExpect(status().isCreated());
    }

    // ---------- Login ----------

    @Test
    void loginDevolveTokenESemSenhaNemCpf() throws Exception {
        var r = postJson("/api/auth/" + slug + "/login",
                Map.of("login", "cliente@teste.test", "password", SENHA), null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.token").isNotEmpty())
                .andExpect(jsonPath("$.user.papel").value("CLIENTE"))
                .andExpect(jsonPath("$.user.barbearia.slug").value(slug));

        String corpo = r.andReturn().getResponse().getContentAsString();
        assertThat(corpo).doesNotContain("password", "$2a$", "cpf", cpf);
    }

    @Test
    void loginComCpfComPontuacaoFunciona() throws Exception {
        String formatado = cpf.substring(0, 3) + "." + cpf.substring(3, 6) + "." + cpf.substring(6, 9) + "-" + cpf.substring(9);
        login(slug, formatado, SENHA);
    }

    @Test
    void senhaErradaEUsuarioInexistenteDaoAMesmaMensagem() throws Exception {
        postJson("/api/auth/" + slug + "/login", Map.of("login", "cliente@teste.test", "password", "errada"), null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value(AuthService.LOGIN_INVALIDO));

        postJson("/api/auth/" + slug + "/login", Map.of("login", "ninguem@teste.test", "password", "x"), null)
                .andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.error").value(AuthService.LOGIN_INVALIDO));
    }

    @Test
    void loginVazioDa400ENao500() throws Exception {
        postJson("/api/auth/" + slug + "/login", Map.of(), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").isNotEmpty());
    }

    @Test
    void barbeariaInexistenteDa404() throws Exception {
        postJson("/api/auth/nao-existe-mesmo/login", Map.of("login", "a@a.test", "password", "x"), null)
                .andExpect(status().isNotFound())
                .andExpect(jsonPath("$.error").value("Barbearia não encontrada."));
    }

    // ---------- Cadastro ----------

    @Test
    void cadastroValidaOsDados() throws Exception {
        registrar(slug, "Fulano", "email-ruim", novoCpf())
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("E-mail inválido."));

        registrar(slug, "Fulano", "fulano@teste.test", "111.111.111-11")
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("CPF inválido."));

        postJson("/api/auth/" + slug + "/register", Map.of(
                "name", "Fulano", "email", "fulano@teste.test", "cpf", novoCpf(), "password", "curta", "aceitaTermos", true), null)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("A senha precisa ter de 8 a 72 caracteres."));
    }

    @Test
    void cpfDuplicadoNaMesmaBarbeariaDa409() throws Exception {
        registrar(slug, "Outro", "outro@teste.test", cpf)
                .andExpect(status().isConflict());
    }

    // ---------- Token e permissões ----------

    @Test
    void rotaProtegidaSemTokenDa401() throws Exception {
        getJson("/api/me", null).andExpect(status().isUnauthorized());
        getJson("/api/me", "token-inventado").andExpect(status().isUnauthorized());
    }

    @Test
    void meDevolveQuemEstaLogado() throws Exception {
        String token = login(slug, "cliente@teste.test", SENHA);
        getJson("/api/me", token)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.email").value("cliente@teste.test"))
                .andExpect(jsonPath("$.papel").value("CLIENTE"));
    }

    @Test
    void clienteNaoVeAListaDeClientes() throws Exception {
        String token = login(slug, "cliente@teste.test", SENHA);
        getJson("/api/clientes", token).andExpect(status().isForbidden());
    }

    @Test
    void soSuperAdminAcessaAreaAdmin() throws Exception {
        String tokenDono = login(slug, "dono@teste.test", SENHA);
        getJson("/api/admin/barbearias", tokenDono).andExpect(status().isForbidden());
        getJson("/api/admin/barbearias", tokenSuperAdmin()).andExpect(status().isOk());
    }

    @Test
    void enderecoReservadoNaoPodeVirarBarbearia() throws Exception {
        postJson("/api/admin/barbearias", Map.of(
                "nome", "X", "slug", "admin",
                "dono", Map.of("name", "X", "email", "x@x.test", "password", SENHA)
        ), tokenSuperAdmin()).andExpect(status().isBadRequest());
    }

    // ---------- Esqueci a senha ----------

    @Test
    void esqueciSenhaRespondeIgualExistindoOuNaoOEmail() throws Exception {
        String a = json(postJson("/api/auth/" + slug + "/forgot-password",
                Map.of("email", "cliente@teste.test"), null).andExpect(status().isOk())).get("message").asText();
        String b = json(postJson("/api/auth/" + slug + "/forgot-password",
                Map.of("email", "ninguem@teste.test"), null).andExpect(status().isOk())).get("message").asText();
        assertThat(a).isEqualTo(b);
    }

    @Test
    void redefinirSenhaFuncionaUmaVezSo() throws Exception {
        Barbearia b = barbeariaRepository.findBySlug(slug).orElseThrow();
        String codigo = TenantContext.executarComo(b.getId(),
                () -> passwordResetService.solicitar(b, "cliente@teste.test")).orElseThrow();

        String novaSenha = "nova-senha-456";
        postJson("/api/auth/" + slug + "/reset-password", Map.of("token", codigo, "password", novaSenha), null)
                .andExpect(status().isOk());

        login(slug, "cliente@teste.test", novaSenha);
        postJson("/api/auth/" + slug + "/login", Map.of("login", "cliente@teste.test", "password", SENHA), null)
                .andExpect(status().isUnauthorized());

        // O mesmo link não vale de novo.
        postJson("/api/auth/" + slug + "/reset-password", Map.of("token", codigo, "password", "outra-senha-789"), null)
                .andExpect(status().isBadRequest());
    }

    @Test
    void linkDeUmaBarbeariaNaoFuncionaEmOutra() throws Exception {
        String outro = novoSlug();
        criarBarbearia(outro, "dono@outro.test");

        Barbearia b = barbeariaRepository.findBySlug(slug).orElseThrow();
        String codigo = TenantContext.executarComo(b.getId(),
                () -> passwordResetService.solicitar(b, "cliente@teste.test")).orElseThrow();

        postJson("/api/auth/" + outro + "/reset-password", Map.of("token", codigo, "password", "nova-senha-456"), null)
                .andExpect(status().isBadRequest());
    }

    // ---------- Bloqueio por senhas erradas ----------

    private void errarSenha(int vezes, int statusEsperado) throws Exception {
        for (int i = 0; i < vezes; i++) {
            postJson("/api/auth/" + slug + "/login", Map.of("login", "cliente@teste.test", "password", "errada-000"), null)
                    .andExpect(status().is(statusEsperado));
        }
    }

    @Test
    void quintaSenhaErradaBloqueiaAContaAteTrocarASenha() throws Exception {
        errarSenha(4, 401);
        // 5ª errada: bloqueia
        postJson("/api/auth/" + slug + "/login", Map.of("login", "cliente@teste.test", "password", "errada-000"), null)
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.error").value(AuthService.CONTA_BLOQUEADA));

        // Nem com a senha certa entra (pode ser o invasor que acertou), nem pelo CPF
        postJson("/api/auth/" + slug + "/login", Map.of("login", "cliente@teste.test", "password", SENHA), null)
                .andExpect(status().isLocked());
        postJson("/api/auth/" + slug + "/login", Map.of("login", cpf, "password", SENHA), null)
                .andExpect(status().isLocked());

        // Trocou a senha: conta liberada
        Barbearia b = barbeariaRepository.findBySlug(slug).orElseThrow();
        String codigo = TenantContext.executarComo(b.getId(),
                () -> passwordResetService.solicitar(b, "cliente@teste.test")).orElseThrow();
        postJson("/api/auth/" + slug + "/reset-password", Map.of("token", codigo, "password", "senha-nova-789"), null)
                .andExpect(status().isOk());
        login(slug, "cliente@teste.test", "senha-nova-789");
    }

    @Test
    void entrarCertoZeraAContagem() throws Exception {
        errarSenha(4, 401);
        login(slug, "cliente@teste.test", SENHA);
        errarSenha(4, 401); // ainda não bloqueia: a contagem recomeçou
        login(slug, "cliente@teste.test", SENHA);
    }

    @Test
    void usuarioInexistenteNuncaBloqueia() throws Exception {
        for (int i = 0; i < 7; i++) {
            postJson("/api/auth/" + slug + "/login", Map.of("login", "ninguem@teste.test", "password", "x-123456"), null)
                    .andExpect(status().isUnauthorized());
        }
    }

    // ---------- Logins abertos caem quando a conta é bloqueada ou a senha muda ----------

    @Test
    void quemJaEstavaLogadoCaiQuandoAContaEBloqueada() throws Exception {
        String token = login(slug, "cliente@teste.test", SENHA);
        getJson("/api/me", token).andExpect(status().isOk());

        Thread.sleep(1100); // o token guarda a hora só até os segundos
        errarSenha(4, 401);
        postJson("/api/auth/" + slug + "/login", Map.of("login", "cliente@teste.test", "password", "errada-000"), null)
                .andExpect(status().isLocked());

        // O login que já estava aberto (pode ser o invasor) não vale mais
        getJson("/api/me", token).andExpect(status().isUnauthorized());
    }

    @Test
    void trocarASenhaDerrubaOsLoginsAntigos() throws Exception {
        String antigo = login(slug, "cliente@teste.test", SENHA);
        Thread.sleep(1100);

        Barbearia b = barbeariaRepository.findBySlug(slug).orElseThrow();
        String codigo = TenantContext.executarComo(b.getId(),
                () -> passwordResetService.solicitar(b, "cliente@teste.test")).orElseThrow();
        postJson("/api/auth/" + slug + "/reset-password", Map.of("token", codigo, "password", "senha-nova-789"), null)
                .andExpect(status().isOk());

        getJson("/api/me", antigo).andExpect(status().isUnauthorized());
        String novo = login(slug, "cliente@teste.test", "senha-nova-789");
        getJson("/api/me", novo).andExpect(status().isOk());
    }
}
