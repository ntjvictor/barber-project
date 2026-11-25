package com.barber.backend;

import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Ajudantes usados pelos testes: chamar a API, criar barbearias, fazer login... */
@SpringBootTest
@AutoConfigureMockMvc
abstract class ApiTestSupport {

    static final String SENHA = "senha-de-teste-123";
    private static final AtomicInteger SEQ = new AtomicInteger(214365870);

    @Autowired
    MockMvc mvc;

    @Autowired
    ObjectMapper om;

    /** Endereço aleatório, para um teste não atrapalhar o outro. */
    static String novoSlug() {
        return "b" + UUID.randomUUID().toString().replace("-", "").substring(0, 10);
    }

    /** Gera um CPF válido (com os dígitos verificadores certos). */
    static String novoCpf() {
        String base = String.valueOf(SEQ.incrementAndGet());
        int[] d = new int[11];
        for (int i = 0; i < 9; i++) d[i] = base.charAt(i) - '0';
        for (int pos = 9; pos < 11; pos++) {
            int soma = 0;
            for (int i = 0; i < pos; i++) soma += d[i] * (pos + 1 - i);
            int resto = 11 - (soma % 11);
            d[pos] = resto >= 10 ? 0 : resto;
        }
        StringBuilder sb = new StringBuilder();
        for (int x : d) sb.append(x);
        return sb.toString();
    }

    ResultActions postJson(String url, Object body, String token) throws Exception {
        MockHttpServletRequestBuilder req = post(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(om.writeValueAsString(body));
        if (token != null) req.header("Authorization", "Bearer " + token);
        return mvc.perform(req);
    }

    ResultActions putJson(String url, Object body, String token) throws Exception {
        MockHttpServletRequestBuilder req = org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put(url)
                .contentType(MediaType.APPLICATION_JSON)
                .content(om.writeValueAsString(body));
        if (token != null) req.header("Authorization", "Bearer " + token);
        return mvc.perform(req);
    }

    ResultActions getJson(String url, String token) throws Exception {
        MockHttpServletRequestBuilder req = get(url);
        if (token != null) req.header("Authorization", "Bearer " + token);
        return mvc.perform(req);
    }

    JsonNode json(ResultActions r) throws Exception {
        return om.readTree(r.andReturn().getResponse().getContentAsString(StandardCharsets.UTF_8));
    }

    String tokenSuperAdmin() throws Exception {
        var r = postJson("/api/admin/auth/login",
                Map.of("login", "root@teste.test", "password", "senha-do-super-admin-de-teste"), null)
                .andExpect(status().isOk());
        return json(r).get("token").asText();
    }

    void criarBarbearia(String slug, String donoEmail) throws Exception {
        postJson("/api/admin/barbearias", Map.of(
                "nome", "Barbearia " + slug,
                "slug", slug,
                "dono", Map.of("name", "Dono " + slug, "email", donoEmail, "password", SENHA)
        ), tokenSuperAdmin()).andExpect(status().isCreated());
    }

    ResultActions registrar(String slug, String nome, String email, String cpf) throws Exception {
        return postJson("/api/auth/" + slug + "/register", Map.of(
                "name", nome, "email", email, "cpf", cpf, "phone", "11999990000", "password", SENHA,
                "aceitaTermos", true
        ), null);
    }

    String login(String slug, String login, String senha) throws Exception {
        var r = postJson("/api/auth/" + slug + "/login", Map.of("login", login, "password", senha), null)
                .andExpect(status().isOk());
        return json(r).get("token").asText();
    }

    /** Conecta a conta Asaas da barbearia pelo painel (o AsaasClient de teste precisa responder lerConta). */
    void conectarAsaas(String tokenDono) throws Exception {
        putJson("/api/painel/asaas", Map.of("apiKey", "$aact_hmlg_teste", "senha", SENHA), tokenDono)
                .andExpect(status().isOk());
    }
}
