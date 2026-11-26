package com.barber.backend;

import com.barber.backend.exception.ApiException;
import com.barber.backend.security.LimiteCadastro;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.time.Clock;
import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * App da plataforma: a barbearia se cadastra pelo link, fica PENDENTE,
 * e só o super admin aprova, suspende, define o plano ou recusa.
 */
class PlataformaTest extends ApiTestSupport {

    private Map<String, Object> cadastro(String slug, String email) {
        Map<String, Object> dono = new HashMap<>();
        dono.put("name", "Dono " + slug);
        dono.put("email", email);
        dono.put("cpf", novoCpf());
        dono.put("phone", "11999990000");
        dono.put("password", SENHA);
        Map<String, Object> m = new HashMap<>();
        m.put("nome", "Barbearia " + slug);
        m.put("slug", slug);
        m.put("whatsapp", "(11) 99999-0000");
        m.put("endereco", "Rua A, 10");
        m.put("dono", dono);
        m.put("aceitaTermos", true);
        return m;
    }

    private Long idDa(String slug) throws Exception {
        JsonNode lista = json(getJson("/api/admin/plataforma", tokenSuperAdmin()).andExpect(status().isOk()))
                .get("barbearias");
        for (JsonNode b : lista) {
            if (b.get("slug").asText().equals(slug)) return b.get("id").asLong();
        }
        throw new AssertionError("barbearia não listada: " + slug);
    }

    @Test
    void cadastroPeloLinkFicaPendenteAteOSuperAdminAprovar() throws Exception {
        String slug = novoSlug();
        String email = slug + "@dono.test";
        postJson("/api/public/plataforma/cadastro", cadastro(slug, email), null).andExpect(status().isCreated());

        // Pendente: site fora do ar e o dono não entra (com mensagem clara)
        getJson("/api/public/barbearias/" + slug, null).andExpect(status().isNotFound());
        var r = postJson("/api/auth/" + slug + "/login", Map.of("login", email, "password", SENHA), null)
                .andExpect(status().isForbidden());
        assertThat(json(r).get("error").asText()).contains("em análise");

        // Super admin vê o cadastro com os dados do dono
        JsonNode resumo = json(getJson("/api/admin/plataforma", tokenSuperAdmin()).andExpect(status().isOk()));
        assertThat(resumo.get("pendentes").asLong()).isGreaterThanOrEqualTo(1);
        JsonNode b = null;
        for (JsonNode x : resumo.get("barbearias")) if (x.get("slug").asText().equals(slug)) b = x;
        assertThat(b).isNotNull();
        assertThat(b.get("situacao").asText()).isEqualTo("PENDENTE");
        assertThat(b.get("dono").get("email").asText()).isEqualTo(email);
        assertThat(b.get("whatsapp").asText()).isEqualTo("11999990000");

        // Aprovou: site no ar e o dono entra
        putJson("/api/admin/barbearias/" + b.get("id").asLong() + "/situacao", Map.of("situacao", "ATIVA"), tokenSuperAdmin())
                .andExpect(status().isOk());
        getJson("/api/public/barbearias/" + slug, null).andExpect(status().isOk());
        login(slug, email, SENHA);
    }

    @Test
    void suspenderTiraDoArEDerrubaQuemJaEstavaLogado() throws Exception {
        String slug = novoSlug();
        String email = slug + "@dono.test";
        criarBarbearia(slug, email); // criada pelo super admin: já nasce ativa
        String tokenDono = login(slug, email, SENHA);
        getJson("/api/me", tokenDono).andExpect(status().isOk());

        Long id = idDa(slug);
        putJson("/api/admin/barbearias/" + id + "/situacao", Map.of("situacao", "SUSPENSA"), tokenSuperAdmin())
                .andExpect(status().isOk());

        getJson("/api/public/barbearias/" + slug, null).andExpect(status().isNotFound());
        getJson("/api/me", tokenDono).andExpect(status().isUnauthorized());
        var r = postJson("/api/auth/" + slug + "/login", Map.of("login", email, "password", SENHA), null)
                .andExpect(status().isForbidden());
        assertThat(json(r).get("error").asText()).contains("suspensa");

        // Reativou: volta tudo
        putJson("/api/admin/barbearias/" + id + "/situacao", Map.of("situacao", "ATIVA"), tokenSuperAdmin())
                .andExpect(status().isOk());
        login(slug, email, SENHA);
    }

    @Test
    void planoDefinidoPeloSuperAdminEntraNaReceita() throws Exception {
        String slug = novoSlug();
        criarBarbearia(slug, slug + "@dono.test");
        Long id = idDa(slug);
        double antes = json(getJson("/api/admin/plataforma", tokenSuperAdmin())).get("receitaMensal").asDouble();

        var r = putJson("/api/admin/barbearias/" + id + "/plano", Map.of("plano", "UNICO"), tokenSuperAdmin())
                .andExpect(status().isOk());
        assertThat(json(r).get("precoMensal").asDouble()).isEqualTo(129.9);

        double depois = json(getJson("/api/admin/plataforma", tokenSuperAdmin())).get("receitaMensal").asDouble();
        assertThat(depois - antes).isCloseTo(129.9, org.assertj.core.data.Offset.offset(0.001));
    }

    @Test
    void recusarApagaOCadastroELiberaOEndereco() throws Exception {
        String slug = novoSlug();
        postJson("/api/public/plataforma/cadastro", cadastro(slug, slug + "@dono.test"), null).andExpect(status().isCreated());
        assertThat(json(getJson("/api/public/plataforma/endereco-disponivel?slug=" + slug, null))
                .get("disponivel").asBoolean()).isFalse();

        mvc.perform(delete("/api/admin/barbearias/" + idDa(slug)).header("Authorization", "Bearer " + tokenSuperAdmin()))
                .andExpect(status().isNoContent());

        assertThat(json(getJson("/api/public/plataforma/endereco-disponivel?slug=" + slug, null))
                .get("disponivel").asBoolean()).isTrue();
    }

    @Test
    void naoDaParaRecusarBarbeariaJaAtiva() throws Exception {
        String slug = novoSlug();
        criarBarbearia(slug, slug + "@dono.test");
        mvc.perform(delete("/api/admin/barbearias/" + idDa(slug)).header("Authorization", "Bearer " + tokenSuperAdmin()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void cadastroValidaEnderecoTermosEDuplicado() throws Exception {
        String slug = novoSlug();
        var semTermos = cadastro(slug, slug + "@dono.test");
        semTermos.put("aceitaTermos", false);
        postJson("/api/public/plataforma/cadastro", semTermos, null).andExpect(status().isBadRequest());

        postJson("/api/public/plataforma/cadastro", cadastro("admin", "x@dono.test"), null).andExpect(status().isBadRequest());

        postJson("/api/public/plataforma/cadastro", cadastro(slug, slug + "@dono.test"), null).andExpect(status().isCreated());
        postJson("/api/public/plataforma/cadastro", cadastro(slug, "outro@dono.test"), null).andExpect(status().isConflict());
    }

    @Test
    void soOSuperAdminVeEMexeNasBarbearias() throws Exception {
        String slug = novoSlug();
        String email = slug + "@dono.test";
        criarBarbearia(slug, email);
        String tokenDono = login(slug, email, SENHA);
        Long id = idDa(slug);

        getJson("/api/admin/plataforma", null).andExpect(status().isUnauthorized());
        getJson("/api/admin/plataforma", tokenDono).andExpect(status().isForbidden());
        putJson("/api/admin/barbearias/" + id + "/situacao", Map.of("situacao", "SUSPENSA"), tokenDono)
                .andExpect(status().isForbidden());
        putJson("/api/admin/barbearias/" + id + "/plano", Map.of("plano", "UNICO"), tokenDono)
                .andExpect(status().isForbidden());
    }

    @Test
    void limiteDeCadastrosPorIp() {
        LimiteCadastro limite = new LimiteCadastro(Clock.systemUTC(), 2);
        limite.conferir("1.2.3.4");
        limite.conferir("1.2.3.4");
        assertThatThrownBy(() -> limite.conferir("1.2.3.4")).isInstanceOf(ApiException.class);
        limite.conferir("5.6.7.8"); // outro IP não é afetado
    }

    @Test
    void semEnderecoOSistemaCriaPeloNomeEPrimeiroNomeDoDonoSemRepetir() throws Exception {
        String marca = novoSlug(); // nome único para este teste
        String nome = "Barbeária do Zé " + marca.toUpperCase();
        String esperado = "barbearia-do-ze-" + marca + "-jose";

        for (int i = 0; i < 2; i++) {
            var req = cadastro("ignorado", marca + i + "@dono.test");
            req.remove("slug");
            req.put("nome", nome);
            @SuppressWarnings("unchecked")
            Map<String, Object> dono = (Map<String, Object>) req.get("dono");
            dono.put("name", "José Henrique");
            postJson("/api/public/plataforma/cadastro", req, null).andExpect(status().isCreated());
        }

        JsonNode lista = json(getJson("/api/admin/plataforma", tokenSuperAdmin())).get("barbearias");
        java.util.List<String> slugs = new java.util.ArrayList<>();
        for (JsonNode b : lista) if (b.get("nome").asText().equals(nome)) slugs.add(b.get("slug").asText());
        assertThat(slugs).containsExactlyInAnyOrder(esperado, esperado + "-2");
    }
}
