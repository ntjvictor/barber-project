package com.barber.backend;

import com.barber.backend.exception.ApiException;
import com.barber.backend.service.Dominios;
import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Domínio próprio: cada barbearia pode abrir no próprio endereço (ex.: bardoze.com). */
class DominioProprioTest extends ApiTestSupport {

    private Long idDa(String slug) throws Exception {
        for (JsonNode b : json(getJson("/api/admin/plataforma", tokenSuperAdmin())).get("barbearias")) {
            if (b.get("slug").asText().equals(slug)) return b.get("id").asLong();
        }
        throw new AssertionError("não listada: " + slug);
    }

    private String dominioNovo() {
        return novoSlug() + ".com.br";
    }

    @Test
    void superAdminDefineODominioEOSiteDescobreABarbeariaPorEle() throws Exception {
        String slug = novoSlug();
        criarBarbearia(slug, slug + "@dono.test");
        String dominio = dominioNovo();

        var r = putJson("/api/admin/barbearias/" + idDa(slug) + "/dominio",
                Map.of("dominio", "https://WWW." + dominio.toUpperCase() + "/agendar"), tokenSuperAdmin())
                .andExpect(status().isOk());
        assertThat(json(r).get("dominio").asText()).isEqualTo(dominio); // guardado limpo
        assertThat(json(r).get("siteUrl").asText()).isEqualTo("https://" + dominio);

        // O site aberto no domínio (com ou sem www) acha a barbearia
        assertThat(json(getJson("/api/public/plataforma/dominios/" + dominio, null).andExpect(status().isOk()))
                .get("slug").asText()).isEqualTo(slug);
        getJson("/api/public/plataforma/dominios/www." + dominio, null).andExpect(status().isOk());

        // E a página pública informa o domínio (para o endereço antigo redirecionar)
        assertThat(json(getJson("/api/public/barbearias/" + slug, null)).get("dominio").asText()).isEqualTo(dominio);

        // Cadeado https: só para domínio cadastrado
        getJson("/api/public/plataforma/dominios/permitido?domain=" + dominio, null).andExpect(status().isOk());
        getJson("/api/public/plataforma/dominios/permitido?domain=qualquer-coisa.com", null).andExpect(status().isNotFound());
    }

    @Test
    void dominioDeBarbeariaSuspensaNaoAbre() throws Exception {
        String slug = novoSlug();
        criarBarbearia(slug, slug + "@dono.test");
        Long id = idDa(slug);
        String dominio = dominioNovo();
        putJson("/api/admin/barbearias/" + id + "/dominio", Map.of("dominio", dominio), tokenSuperAdmin()).andExpect(status().isOk());

        putJson("/api/admin/barbearias/" + id + "/situacao", Map.of("situacao", "SUSPENSA"), tokenSuperAdmin()).andExpect(status().isOk());
        getJson("/api/public/plataforma/dominios/" + dominio, null).andExpect(status().isNotFound());
        getJson("/api/public/plataforma/dominios/permitido?domain=" + dominio, null).andExpect(status().isNotFound());
    }

    @Test
    void mesmoDominioNaoPodeEstarEmDuasBarbearias() throws Exception {
        String a = novoSlug(), b = novoSlug();
        criarBarbearia(a, a + "@dono.test");
        criarBarbearia(b, b + "@dono.test");
        String dominio = dominioNovo();
        putJson("/api/admin/barbearias/" + idDa(a) + "/dominio", Map.of("dominio", dominio), tokenSuperAdmin()).andExpect(status().isOk());
        putJson("/api/admin/barbearias/" + idDa(b) + "/dominio", Map.of("dominio", dominio), tokenSuperAdmin()).andExpect(status().isConflict());
    }

    @Test
    void tirarODominioVoltaParaOEnderecoDaPlataforma() throws Exception {
        String slug = novoSlug();
        criarBarbearia(slug, slug + "@dono.test");
        Long id = idDa(slug);
        String dominio = dominioNovo();
        putJson("/api/admin/barbearias/" + id + "/dominio", Map.of("dominio", dominio), tokenSuperAdmin()).andExpect(status().isOk());

        Map<String, Object> vazio = new HashMap<>();
        vazio.put("dominio", "");
        var r = putJson("/api/admin/barbearias/" + id + "/dominio", vazio, tokenSuperAdmin()).andExpect(status().isOk());
        assertThat(json(r).get("dominio").isNull()).isTrue();
        assertThat(json(r).get("siteUrl").asText()).endsWith("/" + slug);
        getJson("/api/public/plataforma/dominios/" + dominio, null).andExpect(status().isNotFound());
    }

    @Test
    void soOSuperAdminDefineDominio() throws Exception {
        String slug = novoSlug();
        String email = slug + "@dono.test";
        criarBarbearia(slug, email);
        putJson("/api/admin/barbearias/" + idDa(slug) + "/dominio", Map.of("dominio", dominioNovo()), login(slug, email, SENHA))
                .andExpect(status().isForbidden());
    }

    @Test
    void siteNoDominioProprioPodeChamarAApi() throws Exception {
        String slug = novoSlug();
        criarBarbearia(slug, slug + "@dono.test");
        String dominio = dominioNovo();
        putJson("/api/admin/barbearias/" + idDa(slug) + "/dominio", Map.of("dominio", dominio), tokenSuperAdmin()).andExpect(status().isOk());

        mvc.perform(get("/api/public/barbearias/" + slug).header("Origin", "https://www." + dominio))
                .andExpect(status().isOk())
                .andExpect(header().string("Access-Control-Allow-Origin", "https://www." + dominio));

        // Domínio que não é de nenhuma barbearia: o navegador é barrado
        mvc.perform(get("/api/public/barbearias/" + slug).header("Origin", "https://site-do-golpista.com"))
                .andExpect(status().isForbidden());
    }

    @Test
    void cadastroGuardaODominioDesejado() throws Exception {
        String slug = novoSlug();
        Map<String, Object> dono = Map.of("name", "Zé", "email", slug + "@dono.test", "cpf", novoCpf(),
                "phone", "11999990000", "password", SENHA);
        Map<String, Object> req = new HashMap<>(Map.of("nome", "Bar do Zé", "slug", slug, "whatsapp", "11999990000",
                "dono", dono, "aceitaTermos", true));
        req.put("dominioDesejado", "www.BarDoZe.com.br");
        postJson("/api/public/plataforma/cadastro", req, null).andExpect(status().isCreated());

        for (JsonNode b : json(getJson("/api/admin/plataforma", tokenSuperAdmin())).get("barbearias")) {
            if (b.get("slug").asText().equals(slug)) {
                assertThat(b.get("dominioDesejado").asText()).isEqualTo("bardoze.com.br");
                return;
            }
        }
        throw new AssertionError("não listada");
    }

    @Test
    void limpezaEValidacaoDoDominio() {
        assertThat(Dominios.validar("HTTPS://www.BarDoZe.com.br/agendar?x=1")).isEqualTo("bardoze.com.br");
        assertThat(Dominios.validar("bardoze.com:443")).isEqualTo("bardoze.com");
        assertThat(Dominios.validar("  ")).isNull();
        assertThatThrownBy(() -> Dominios.validar("sem-ponto")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> Dominios.validar("-ruim.com")).isInstanceOf(ApiException.class);
        assertThatThrownBy(() -> Dominios.validar("bar do ze.com")).isInstanceOf(ApiException.class);
    }
}
