package com.barber.backend;

import com.fasterxml.jackson.databind.JsonNode;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import javax.imageio.ImageIO;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** App instalável (PWA): só existe para a barbearia no plano Mensal + App, ligado pelo super admin. */
class AppInstalavelTest extends ApiTestSupport {

    String slug;
    Long id;

    @BeforeEach
    void preparar() throws Exception {
        slug = novoSlug();
        criarBarbearia(slug, slug + "@dono.test");
        for (JsonNode b : json(getJson("/api/admin/plataforma", tokenSuperAdmin())).get("barbearias")) {
            if (b.get("slug").asText().equals(slug)) id = b.get("id").asLong();
        }
    }

    private void plano(String plano) throws Exception {
        putJson("/api/admin/barbearias/" + id + "/plano", Map.of("plano", plano), tokenSuperAdmin())
                .andExpect(status().isOk());
    }

    private String manifestUrl(String base) {
        return "/api/public/barbearias/" + slug + "/app/manifest?base=" + base;
    }

    @Test
    void semOPlanoDoAppNaoExisteApp() throws Exception {
        getJson("/api/public/barbearias/" + slug, null).andExpect(jsonPath("$.appInstalavel").value(false));
        getJson(manifestUrl("http://localhost:5173/" + slug), null).andExpect(status().isNotFound());
        mvc.perform(get("/api/public/barbearias/" + slug + "/app/icone-192.png").accept("image/png", "*/*"))
                .andExpect(status().isNotFound());

        plano("UNICO"); // Mensal: ainda sem app
        getJson("/api/public/barbearias/" + slug, null).andExpect(jsonPath("$.appInstalavel").value(false));
        getJson(manifestUrl("http://localhost:5173/" + slug), null).andExpect(status().isNotFound());
    }

    @Test
    void comOPlanoDoAppOSiteViraAppInstalavel() throws Exception {
        plano("MENSAL_APP");
        getJson("/api/public/barbearias/" + slug, null).andExpect(jsonPath("$.appInstalavel").value(true));

        JsonNode m = json(getJson(manifestUrl("http://localhost:5173/" + slug), null).andExpect(status().isOk()));
        assertThat(m.get("name").asText()).isEqualTo("Barbearia " + slug);
        assertThat(m.get("start_url").asText()).isEqualTo("http://localhost:5173/" + slug + "/?origem=app");
        assertThat(m.get("id").asText()).isEqualTo("http://localhost:5173/" + slug + "/");
        assertThat(m.get("scope").asText()).isEqualTo("http://localhost:5173/" + slug + "/");
        assertThat(m.get("display").asText()).isEqualTo("standalone");
        assertThat(m.get("theme_color").asText()).isEqualTo("#0a0a0a"); // paleta Clássica
        assertThat(m.get("icons").size()).isEqualTo(3);
        assertThat(m.get("icons").get(0).get("src").asText()).contains("/app/icone-192.png?v=classico-semlogo");

        // Ícone de verdade, em PNG, no tamanho pedido
        for (int t : new int[]{180, 192, 512}) {
            byte[] png = mvc.perform(get("/api/public/barbearias/" + slug + "/app/icone-" + t + ".png"))
                    .andExpect(status().isOk()).andReturn().getResponse().getContentAsByteArray();
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(png));
            assertThat(img.getWidth()).isEqualTo(t);
            assertThat(img.getHeight()).isEqualTo(t);
        }
        mvc.perform(get("/api/public/barbearias/" + slug + "/app/icone-64.png")).andExpect(status().isNotFound());
    }

    @Test
    void noDominioProprioOAppAbreNaRaiz() throws Exception {
        plano("MENSAL_APP");
        JsonNode m = json(getJson(manifestUrl("https://bardoze.com.br"), null).andExpect(status().isOk()));
        assertThat(m.get("start_url").asText()).isEqualTo("https://bardoze.com.br/?origem=app");
    }

    @Test
    void enderecoEstranhoERecusado() throws Exception {
        plano("MENSAL_APP");
        getJson(manifestUrl("javascript:alert(1)"), null).andExpect(status().isBadRequest());
        getJson(manifestUrl("ftp://x.com"), null).andExpect(status().isBadRequest());
        getJson(manifestUrl("nada"), null).andExpect(status().isBadRequest());
    }

    @Test
    void voltarParaOMensalOuSuspenderDesligaOApp() throws Exception {
        plano("MENSAL_APP");
        getJson(manifestUrl("http://localhost:5173/" + slug), null).andExpect(status().isOk());

        plano("UNICO");
        getJson(manifestUrl("http://localhost:5173/" + slug), null).andExpect(status().isNotFound());

        plano("MENSAL_APP");
        putJson("/api/admin/barbearias/" + id + "/situacao", Map.of("situacao", "SUSPENSA"), tokenSuperAdmin())
                .andExpect(status().isOk());
        getJson(manifestUrl("http://localhost:5173/" + slug), null).andExpect(status().isNotFound());
    }

    @Test
    void osDoisPlanosAparecemComOsPrecos() throws Exception {
        JsonNode planos = json(getJson("/api/public/plataforma/planos", null).andExpect(status().isOk()));
        assertThat(planos.size()).isEqualTo(2);
        assertThat(planos.get(0).get("precoMensal").asDouble()).isEqualTo(129.9);
        assertThat(planos.get(1).get("nome").asText()).isEqualTo("Mensal + App");
        assertThat(planos.get(1).get("precoMensal").asDouble()).isEqualTo(159.9);
    }
}
