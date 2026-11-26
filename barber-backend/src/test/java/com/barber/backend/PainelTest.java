package com.barber.backend;

import com.barber.backend.entity.Barbearia;
import com.barber.backend.repository.BarbeariaRepository;
import com.barber.backend.service.PasswordResetService;
import com.barber.backend.tenant.TenantContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.MediaType;
import org.springframework.mock.web.MockMultipartFile;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;

import static org.assertj.core.api.Assertions.assertThat;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.multipart;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Painel do dono: serviços, produtos, barbeiros, horários, perfil e uploads. */
class PainelTest extends ApiTestSupport {

    private static final byte[] PNG = {(byte) 0x89, 'P', 'N', 'G', '\r', '\n', 0x1A, '\n', 0, 0, 0, 13};

    @Autowired
    BarbeariaRepository barbeariaRepository;

    @Autowired
    PasswordResetService passwordResetService;

    String slugA;
    String slugB;
    String donoA;
    String donoB;

    @BeforeEach
    void preparar() throws Exception {
        slugA = novoSlug();
        slugB = novoSlug();
        criarBarbearia(slugA, "dono@a.test");
        criarBarbearia(slugB, "dono@b.test");
        donoA = login(slugA, "dono@a.test", SENHA);
        donoB = login(slugB, "dono@b.test", SENHA);
    }

    // ---------- Serviços ----------

    @Test
    void donoCriaEditaERemoveServico() throws Exception {
        long id = criarServico(donoA, "Corte");

        putJson("/api/painel/servicos/" + id, Map.of("nome", "Corte degradê", "preco", 50, "duracaoMinutos", 45), donoA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Corte degradê"));

        mvc.perform(delete("/api/painel/servicos/" + id).header("Authorization", "Bearer " + donoA))
                .andExpect(status().isNoContent());
        assertThat(json(getJson("/api/painel/servicos", donoA)).size()).isZero();
    }

    @Test
    void servicoComDadosRuinsDa400() throws Exception {
        postJson("/api/painel/servicos", Map.of("nome", "X", "preco", -1, "duracaoMinutos", 30), donoA)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("O preço não pode ser negativo."));
    }

    @Test
    void donoDaBNaoVeNemEditaNemApagaServicoDaA() throws Exception {
        long idDaA = criarServico(donoA, "Corte da A");

        assertThat(json(getJson("/api/painel/servicos", donoB)).size()).isZero();

        putJson("/api/painel/servicos/" + idDaA, Map.of("nome", "Hackeado", "preco", 1, "duracaoMinutos", 30), donoB)
                .andExpect(status().isNotFound());
        mvc.perform(delete("/api/painel/servicos/" + idDaA).header("Authorization", "Bearer " + donoB))
                .andExpect(status().isNotFound());

        // Continua intacto na A
        assertThat(json(getJson("/api/painel/servicos", donoA)).get(0).get("nome").asText()).isEqualTo("Corte da A");
    }

    // ---------- Produtos ----------

    @Test
    void produtosSaoSeparadosPorBarbearia() throws Exception {
        var r = postJson("/api/painel/produtos", Map.of("nome", "Pomada", "preco", 35.9, "estoque", 10), donoA)
                .andExpect(status().isCreated());
        long id = json(r).get("id").asLong();

        assertThat(json(getJson("/api/painel/produtos", donoB)).size()).isZero();
        putJson("/api/painel/produtos/" + id, Map.of("nome", "X", "preco", 1), donoB).andExpect(status().isNotFound());
    }

    // ---------- Barbeiros ----------

    @Test
    void donoCriaBarbeiroQueConsegueEntrar() throws Exception {
        criarBarbeiro(donoA, "joao@a.test", "senha-do-joao");

        String token = login(slugA, "joao@a.test", "senha-do-joao");
        getJson("/api/me", token).andExpect(jsonPath("$.papel").value("BARBEIRO"));
    }

    @Test
    void barbeiroNaoAcessaOPainelDoDono() throws Exception {
        criarBarbeiro(donoA, "joao@a.test", "senha-do-joao");
        String token = login(slugA, "joao@a.test", "senha-do-joao");

        getJson("/api/painel/servicos", token).andExpect(status().isForbidden());
        getJson("/api/painel/barbeiros", token).andExpect(status().isForbidden());
    }

    @Test
    void clienteNaoAcessaOPainel() throws Exception {
        registrar(slugA, "Cliente", "cli@a.test", novoCpf()).andExpect(status().isCreated());
        String token = login(slugA, "cli@a.test", SENHA);
        getJson("/api/painel/resumo", token).andExpect(status().isForbidden());
    }

    @Test
    void donoTrocaASenhaDoBarbeiro() throws Exception {
        long id = criarBarbeiro(donoA, "joao@a.test", "senha-do-joao");

        putJson("/api/painel/barbeiros/" + id + "/senha", Map.of("password", "senha-nova-123"), donoA)
                .andExpect(status().isNoContent());

        login(slugA, "joao@a.test", "senha-nova-123");
    }

    @Test
    void barbeiroDesativadoNaoEntra() throws Exception {
        long id = criarBarbeiro(donoA, "joao@a.test", "senha-do-joao");

        putJson("/api/painel/barbeiros/" + id, Map.of(
                "name", "João", "email", "joao@a.test", "comissaoPercentual", 40, "ativo", false), donoA)
                .andExpect(status().isOk());

        postJson("/api/auth/" + slugA + "/login", Map.of("login", "joao@a.test", "password", "senha-do-joao"), null)
                .andExpect(status().isForbidden());
    }

    @Test
    void barbeiroNaoRecebeLinkDeEsqueciASenha() throws Exception {
        criarBarbeiro(donoA, "joao@a.test", "senha-do-joao");
        Barbearia a = barbeariaRepository.findBySlug(slugA).orElseThrow();

        var codigo = TenantContext.executarComo(a.getId(), () -> passwordResetService.solicitar(a, "joao@a.test"));
        assertThat(codigo).isEmpty();
    }

    @Test
    void donoDaBNaoMexeNoBarbeiroDaA() throws Exception {
        long id = criarBarbeiro(donoA, "joao@a.test", "senha-do-joao");

        putJson("/api/painel/barbeiros/" + id + "/senha", Map.of("password", "invasor-123"), donoB)
                .andExpect(status().isNotFound());
        login(slugA, "joao@a.test", "senha-do-joao"); // senha antiga continua valendo
    }

    @Test
    void comissaoAcimaDe100Da400() throws Exception {
        postJson("/api/painel/barbeiros", Map.of(
                "name", "X", "email", "x@a.test", "comissaoPercentual", 150, "password", "senha-123-x"), donoA)
                .andExpect(status().isBadRequest());
    }

    // ---------- Horários e bloqueios ----------

    @Test
    void horariosVemComPadraoESalvam() throws Exception {
        var dias = json(getJson("/api/painel/horarios", donoA));
        assertThat(dias.size()).isEqualTo(7);
        assertThat(dias.get(6).get("aberto").asBoolean()).isFalse(); // domingo fechado por padrão

        List<Map<String, Object>> novos = new ArrayList<>();
        for (String d : List.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")) {
            novos.add(d.equals("SUNDAY")
                    ? Map.of("diaSemana", d, "aberto", false)
                    : Map.of("diaSemana", d, "aberto", true, "abre", "08:00", "fecha", "18:00",
                    "pausaInicio", "12:00", "pausaFim", "13:00"));
        }
        putJson("/api/painel/horarios", Map.of("dias", novos), donoA).andExpect(status().isOk());

        var salvos = json(getJson("/api/painel/horarios", donoA));
        assertThat(salvos.get(0).get("abre").asText()).startsWith("08:00");
        // A outra barbearia continua com o padrão
        assertThat(json(getJson("/api/painel/horarios", donoB)).get(0).get("abre").asText()).startsWith("09:00");
    }

    @Test
    void horarioDeFecharAntesDeAbrirDa400() throws Exception {
        List<Map<String, Object>> dias = new ArrayList<>();
        for (String d : List.of("MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY", "SUNDAY")) {
            dias.add(Map.of("diaSemana", d, "aberto", true, "abre", "18:00", "fecha", "08:00"));
        }
        putJson("/api/painel/horarios", Map.of("dias", dias), donoA)
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.error").value("Segunda: o horário de abrir precisa ser antes do de fechar."));
    }

    @Test
    void folgaPrecisaDeBarbeiroDaMesmaBarbearia() throws Exception {
        long joaoDaA = criarBarbeiro(donoA, "joao@a.test", "senha-do-joao");

        postJson("/api/painel/bloqueios", Map.of("tipo", "FOLGA", "barbeiroId", joaoDaA,
                "inicio", "2030-01-10T00:00:00", "fim", "2030-01-11T00:00:00"), donoA)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.barbeiroNome").value("João"));

        // Dono da B tentando dar folga para o barbeiro da A
        postJson("/api/painel/bloqueios", Map.of("tipo", "FOLGA", "barbeiroId", joaoDaA,
                "inicio", "2030-01-10T00:00:00", "fim", "2030-01-11T00:00:00"), donoB)
                .andExpect(status().isNotFound());

        assertThat(json(getJson("/api/painel/bloqueios", donoA)).size()).isEqualTo(1);
        assertThat(json(getJson("/api/painel/bloqueios", donoB)).size()).isZero();
    }

    // ---------- Perfil, uploads e página pública ----------

    @Test
    void uploadAceitaImagemERecusaArquivoFalso() throws Exception {
        var ok = mvc.perform(multipart("/api/painel/uploads")
                        .file(new MockMultipartFile("arquivo", "logo.png", "image/png", PNG))
                        .header("Authorization", "Bearer " + donoA))
                .andExpect(status().isCreated());
        assertThat(json(ok).get("url").asText()).matches("^/uploads/\\d+/[a-f0-9\\-]{36}\\.png$");

        // Um "PNG" que na verdade é texto
        mvc.perform(multipart("/api/painel/uploads")
                        .file(new MockMultipartFile("arquivo", "virus.png", "image/png", "<script>".getBytes()))
                        .header("Authorization", "Bearer " + donoA))
                .andExpect(status().isBadRequest());
    }

    @Test
    void perfilSalvaEApareceNaPaginaPublica() throws Exception {
        String logo = json(mvc.perform(multipart("/api/painel/uploads")
                .file(new MockMultipartFile("arquivo", "logo.png", "image/png", PNG))
                .header("Authorization", "Bearer " + donoA))).get("url").asText();
        criarServico(donoA, "Corte");

        putJson("/api/painel/barbearia", Map.of(
                "nome", "Barbearia Nova", "sobre", "Desde 2025.", "instagram", "@barbearianova",
                "whatsapp", "(31) 99999-0000", "logoUrl", logo, "fotos", List.of(),
                "prazoCancelamentoMinutos", 180, "apresentacao", "Corte clássico e barba na navalha."), donoA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.instagram").value("barbearianova"))
                .andExpect(jsonPath("$.whatsapp").value("31999990000"));

        getJson("/api/public/barbearias/" + slugA, null)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.nome").value("Barbearia Nova"))
                .andExpect(jsonPath("$.logoUrl").value(logo))
                .andExpect(jsonPath("$.apresentacao").value("Corte clássico e barba na navalha."))
                .andExpect(jsonPath("$.servicos[0].nome").value("Corte"))
                .andExpect(jsonPath("$.horarios.length()").value(7));
    }

    @Test
    void naoDaParaUsarImagemDeOutraBarbearia() throws Exception {
        String logoDaA = json(mvc.perform(multipart("/api/painel/uploads")
                .file(new MockMultipartFile("arquivo", "logo.png", "image/png", PNG))
                .header("Authorization", "Bearer " + donoA))).get("url").asText();

        putJson("/api/painel/barbearia", Map.of("nome", "B", "logoUrl", logoDaA, "prazoCancelamentoMinutos", 60), donoB)
                .andExpect(status().isBadRequest());
        putJson("/api/painel/barbearia", Map.of("nome", "B", "logoUrl", "https://site-qualquer.com/x.png",
                "prazoCancelamentoMinutos", 60), donoB)
                .andExpect(status().isBadRequest());
    }

    @Test
    void imagensDeFundoDoTopoEDoLogin() throws Exception {
        String topo = json(mvc.perform(multipart("/api/painel/uploads")
                .file(new MockMultipartFile("arquivo", "topo.png", "image/png", PNG))
                .header("Authorization", "Bearer " + donoA))).get("url").asText();
        String login = json(mvc.perform(multipart("/api/painel/uploads")
                .file(new MockMultipartFile("arquivo", "login.png", "image/png", PNG))
                .header("Authorization", "Bearer " + donoA))).get("url").asText();

        putJson("/api/painel/barbearia", Map.of("nome", "Barbearia A", "prazoCancelamentoMinutos", 120,
                "imagemTopoUrl", topo, "imagemLoginUrl", login), donoA)
                .andExpect(status().isOk());
        getJson("/api/public/barbearias/" + slugA, null)
                .andExpect(jsonPath("$.imagemTopoUrl").value(topo))
                .andExpect(jsonPath("$.imagemLoginUrl").value(login));

        // Imagem de OUTRA barbearia ou link de fora: recusado
        putJson("/api/painel/barbearia", Map.of("nome", "Barbearia B", "prazoCancelamentoMinutos", 120,
                "imagemTopoUrl", topo), donoB)
                .andExpect(status().isBadRequest());
        putJson("/api/painel/barbearia", Map.of("nome", "Barbearia A", "prazoCancelamentoMinutos", 120,
                "imagemLoginUrl", "https://site-qualquer.com/x.png"), donoA)
                .andExpect(status().isBadRequest());

        // Salvar sem as imagens volta para as padrão
        putJson("/api/painel/barbearia", Map.of("nome", "Barbearia A", "prazoCancelamentoMinutos", 120), donoA)
                .andExpect(status().isOk());
        getJson("/api/public/barbearias/" + slugA, null)
                .andExpect(jsonPath("$.imagemTopoUrl").doesNotExist());
    }

    @Test
    void paletaDeCoresComecaClassicaEODonoTroca() throws Exception {
        getJson("/api/public/barbearias/" + slugA, null).andExpect(jsonPath("$.paleta").value("CLASSICO"));

        putJson("/api/painel/barbearia", Map.of("nome", "Barbearia A", "prazoCancelamentoMinutos", 120,
                "paleta", "VERDE_GARRAFA"), donoA)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.paleta").value("VERDE_GARRAFA"));
        getJson("/api/public/barbearias/" + slugA, null).andExpect(jsonPath("$.paleta").value("VERDE_GARRAFA"));

        // Salvar sem mandar a paleta mantém a escolhida
        putJson("/api/painel/barbearia", Map.of("nome", "Barbearia A", "prazoCancelamentoMinutos", 120), donoA)
                .andExpect(jsonPath("$.paleta").value("VERDE_GARRAFA"));

        // Paleta que não existe: recusada
        putJson("/api/painel/barbearia", Map.of("nome", "Barbearia A", "prazoCancelamentoMinutos", 120,
                "paleta", "ROSA_CHOQUE"), donoA)
                .andExpect(status().isBadRequest());
    }

    @Test
    void resumoContaSoADaBarbearia() throws Exception {
        criarServico(donoA, "Corte");
        criarServico(donoA, "Barba");
        criarBarbeiro(donoA, "joao@a.test", "senha-do-joao");

        getJson("/api/painel/resumo", donoA)
                .andExpect(jsonPath("$.servicosAtivos").value(2))
                .andExpect(jsonPath("$.barbeirosAtivos").value(1));
        getJson("/api/painel/resumo", donoB)
                .andExpect(jsonPath("$.servicosAtivos").value(0))
                .andExpect(jsonPath("$.barbeirosAtivos").value(0));
    }

    @Test
    void fotoDoBarbeiroApareceNoSiteELinkDeForaERecusado() throws Exception {
        String foto = json(mvc.perform(multipart("/api/painel/uploads")
                .file(new MockMultipartFile("arquivo", "ze.png", "image/png", PNG))
                .header("Authorization", "Bearer " + donoA))).get("url").asText();

        postJson("/api/painel/barbeiros", Map.of("name", "Zé", "email", "ze@a.test", "comissaoPercentual", 40,
                "password", "senha-do-ze-1", "fotoUrl", foto), donoA)
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.fotoUrl").value(foto));
        getJson("/api/public/barbearias/" + slugA, null)
                .andExpect(jsonPath("$.profissionais[0].fotoUrl").value(foto));

        postJson("/api/painel/barbeiros", Map.of("name", "Outro", "email", "outro@a.test", "comissaoPercentual", 40,
                "password", "senha-do-outro-1", "fotoUrl", "https://site-qualquer.com/foto.png"), donoA)
                .andExpect(status().isBadRequest());

        // Dono que atende também ganha foto
        putJson("/api/painel/dono/atende", Map.of("atende", true), donoA);
        putJson("/api/painel/dono/foto", Map.of("fotoUrl", foto), donoA).andExpect(jsonPath("$.fotoUrl").value(foto));
    }

    // ---------- Ajudantes ----------

    private long criarServico(String token, String nome) throws Exception {
        var r = postJson("/api/painel/servicos", Map.of("nome", nome, "preco", 45, "duracaoMinutos", 30), token)
                .andExpect(status().isCreated());
        return json(r).get("id").asLong();
    }

    @Test
    void barbeiroBloqueadoSoVoltaQuandoODonoDefineSenhaNova() throws Exception {
        long id = criarBarbeiro(donoA, "joao@a.test", "senha-do-joao");
        for (int i = 0; i < 5; i++) {
            postJson("/api/auth/" + slugA + "/login", Map.of("login", "joao@a.test", "password", "errada-000"), null)
                    .andExpect(status().is(i < 4 ? 401 : 423));
        }
        postJson("/api/auth/" + slugA + "/login", Map.of("login", "joao@a.test", "password", "senha-do-joao"), null)
                .andExpect(status().isLocked())
                .andExpect(jsonPath("$.error").value(com.barber.backend.service.AuthService.CONTA_BLOQUEADA_BARBEIRO));

        putJson("/api/painel/barbeiros/" + id + "/senha", Map.of("password", "senha-nova-123"), donoA)
                .andExpect(status().isNoContent());
        login(slugA, "joao@a.test", "senha-nova-123");
    }

    private long criarBarbeiro(String token, String email, String senha) throws Exception {
        var r = postJson("/api/painel/barbeiros", Map.of(
                "name", "João", "email", email, "comissaoPercentual", 40, "password", senha), token)
                .andExpect(status().isCreated());
        return json(r).get("id").asLong();
    }

}
