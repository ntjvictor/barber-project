package com.barber.backend;

import com.barber.backend.entity.Papel;
import com.barber.backend.entity.User;
import com.barber.backend.repository.BarbeariaRepository;
import com.barber.backend.repository.UserRepository;
import com.barber.backend.tenant.TenantContext;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.util.ArrayList;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * O teste mais importante do SaaS:
 * "um usuário da barbearia A NÃO consegue ler dados da barbearia B".
 */
class IsolamentoEntreBarbeariasTest extends ApiTestSupport {

    @Autowired
    UserRepository userRepository;

    @Autowired
    BarbeariaRepository barbeariaRepository;

    String slugA;
    String slugB;
    String tokenDonoA;
    String tokenDonoB;

    @BeforeEach
    void preparar() throws Exception {
        slugA = novoSlug();
        slugB = novoSlug();
        criarBarbearia(slugA, "dono@a.test");
        criarBarbearia(slugB, "dono@b.test");

        registrar(slugA, "Ana da A", "ana@a.test", novoCpf()).andExpect(status().isCreated());
        registrar(slugB, "Bruno da B", "bruno@b.test", novoCpf()).andExpect(status().isCreated());

        tokenDonoA = login(slugA, "dono@a.test", SENHA);
        tokenDonoB = login(slugB, "dono@b.test", SENHA);
    }

    @Test
    void donoDaBarbeariaAVeSoOsClientesDaA() throws Exception {
        assertThat(nomesDosClientes(tokenDonoA)).containsExactly("Ana da A");
    }

    @Test
    void donoDaBarbeariaBVeSoOsClientesDaB() throws Exception {
        assertThat(nomesDosClientes(tokenDonoB)).containsExactly("Bruno da B");
    }

    @Test
    void contaDaBarbeariaANaoEntraNaBarbeariaB() throws Exception {
        postJson("/api/auth/" + slugB + "/login",
                java.util.Map.of("login", "ana@a.test", "password", SENHA), null)
                .andExpect(status().isUnauthorized());
    }

    @Test
    void mesmoEmailPodeTerContaEmDuasBarbeariasMasNaoDuasVezesNaMesma() throws Exception {
        registrar(slugA, "Carlos", "carlos@x.test", novoCpf()).andExpect(status().isCreated());
        registrar(slugB, "Carlos", "carlos@x.test", novoCpf()).andExpect(status().isCreated());
        registrar(slugA, "Carlos de novo", "carlos@x.test", novoCpf()).andExpect(status().isConflict());
    }

    @Test
    void semBarbeariaDefinidaOBancoNaoDevolveNada() {
        // Falha "fechada": se alguém esquecer de definir a barbearia, nada vaza.
        assertThat(userRepository.findAll()).isEmpty();
    }

    @Test
    void consultasDoBancoSoEnxergamABarbeariaAtual() {
        Long idA = barbeariaRepository.findBySlug(slugA).orElseThrow().getId();

        List<User> usuarios = TenantContext.executarComo(idA, () -> userRepository.findAll());

        assertThat(usuarios).isNotEmpty();
        assertThat(usuarios).allMatch(u -> u.getBarbeariaId().equals(idA));
        assertThat(usuarios).extracting(User::getEmail).doesNotContain("bruno@b.test", "dono@b.test");
    }

    @Test
    void naoDaParaSalvarUmUsuarioNaBarbeariaErrada() {
        Long idA = barbeariaRepository.findBySlug(slugA).orElseThrow().getId();
        Long idB = barbeariaRepository.findBySlug(slugB).orElseThrow().getId();

        User intruso = new User();
        intruso.setBarbeariaId(idB); // tentando gravar na B...
        intruso.setName("Intruso");
        intruso.setEmail("intruso@x.test");
        intruso.setPassword("x");
        intruso.setPapel(Papel.CLIENTE);

        // ...estando "dentro" da A: o Hibernate recusa.
        assertThatThrownBy(() -> TenantContext.executarComo(idA, () -> userRepository.save(intruso)))
                .isInstanceOf(RuntimeException.class);
    }

    private List<String> nomesDosClientes(String token) throws Exception {
        JsonNode lista = json(getJson("/api/clientes", token).andExpect(status().isOk()));
        List<String> nomes = new ArrayList<>();
        lista.forEach(c -> nomes.add(c.get("name").asText()));
        return nomes;
    }
}
