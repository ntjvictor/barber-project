package com.barber.backend;

import com.barber.backend.entity.SuperAdmin;
import com.barber.backend.repository.SuperAdminRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.time.Instant;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Super admin: 3 senhas erradas bloqueiam por 30 min e derrubam as sessões abertas. Usa um super admin só deste teste. */
class SuperAdminBloqueioTest extends ApiTestSupport {

    @Autowired
    SuperAdminRepository repository;

    @Autowired
    PasswordEncoder passwordEncoder;

    static final String SENHA_ADMIN = "senha-forte-do-cofre-123";
    String email;

    @BeforeEach
    void preparar() {
        email = "cofre-" + System.nanoTime() + "@teste.test";
        SuperAdmin a = new SuperAdmin();
        a.setName("Cofre");
        a.setEmail(email);
        a.setPassword(passwordEncoder.encode(SENHA_ADMIN));
        repository.save(a);
    }

    private org.springframework.test.web.servlet.ResultActions entrar(String senha) throws Exception {
        return postJson("/api/admin/auth/login", Map.of("login", email, "password", senha), null);
    }

    @Test
    void terceiraSenhaErradaBloqueiaMesmoComASenhaCerta() throws Exception {
        for (int i = 0; i < 2; i++) entrar("errada-" + i).andExpect(status().isUnauthorized());
        entrar("errada-3").andExpect(status().isLocked());
        entrar(SENHA_ADMIN).andExpect(status().isLocked());

        SuperAdmin a = repository.findByEmail(email).orElseThrow();
        assertThat(a.getBloqueadoAte()).isAfter(Instant.now().plusSeconds(25 * 60));
    }

    @Test
    void bloqueioDerrubaQuemEstavaLogado() throws Exception {
        String token = json(entrar(SENHA_ADMIN).andExpect(status().isOk())).get("token").asText();
        getJson("/api/me", token).andExpect(status().isOk());

        Thread.sleep(1100);
        for (int i = 0; i < 3; i++) entrar("errada-" + i);

        getJson("/api/me", token).andExpect(status().isUnauthorized());
    }

    @Test
    void depoisDoTempoDeBloqueioVoltaAEntrar() throws Exception {
        for (int i = 0; i < 3; i++) entrar("errada-" + i);
        entrar(SENHA_ADMIN).andExpect(status().isLocked());

        // simula que os 30 minutos passaram
        SuperAdmin a = repository.findByEmail(email).orElseThrow();
        a.setBloqueadoAte(Instant.now().minusSeconds(1));
        repository.save(a);

        Thread.sleep(1100);
        entrar(SENHA_ADMIN).andExpect(status().isOk());
    }

    @Test
    void entrarCertoZeraAContagem() throws Exception {
        for (int i = 0; i < 2; i++) entrar("errada-" + i).andExpect(status().isUnauthorized());
        entrar(SENHA_ADMIN).andExpect(status().isOk());
        for (int i = 0; i < 2; i++) entrar("errada-" + i).andExpect(status().isUnauthorized());
        entrar(SENHA_ADMIN).andExpect(status().isOk());
    }

    @Test
    void trocarASenhaNaConfiguracaoLiberaOBloqueioEDerrubaSessoes() throws Exception {
        String antigo = json(entrar(SENHA_ADMIN).andExpect(status().isOk())).get("token").asText();
        Thread.sleep(1100);
        for (int i = 0; i < 3; i++) entrar("errada-" + i);
        entrar(SENHA_ADMIN).andExpect(status().isLocked());

        // você troca a senha no arquivo e reinicia o backend
        String nova = "senha-nova-do-cofre-456";
        new com.barber.backend.service.SuperAdminBootstrap(repository, passwordEncoder, email, nova).run(null);

        Thread.sleep(1100);
        entrar(nova).andExpect(status().isOk());
        entrar(SENHA_ADMIN).andExpect(status().isUnauthorized()); // a senha antiga não vale mais
        getJson("/api/me", antigo).andExpect(status().isUnauthorized());

        // reiniciar de novo com a mesma senha não muda nada
        Instant antes = repository.findByEmail(email).orElseThrow().getSessoesValidasDesde();
        new com.barber.backend.service.SuperAdminBootstrap(repository, passwordEncoder, email, nova).run(null);
        assertThat(repository.findByEmail(email).orElseThrow().getSessoesValidasDesde()).isEqualTo(antes);
    }
}
