package com.barber.backend;

import com.barber.backend.entity.*;
import com.barber.backend.repository.AgendamentoRepository;
import com.barber.backend.repository.BarbeariaRepository;
import com.barber.backend.repository.RecebimentoPlanoRepository;
import com.barber.backend.tenant.TenantContext;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Map;

import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/**
 * Dashboard financeira com números conhecidos (tudo em março de 2025, no passado):
 *  serviços 100 + produtos 60 + planos 120 = bruto 280
 *  despesas 100 (aluguel) + 40 (compra de produto) = 140
 *  comissões 3 × 20 = 60  ->  líquido 80
 */
class FinanceiroTest extends ApiTestSupport {

    @Autowired
    AgendamentoRepository agendamentoRepository;

    @Autowired
    RecebimentoPlanoRepository recebimentoRepository;

    @Autowired
    BarbeariaRepository barbeariaRepository;

    String slug;
    String dono;
    long barbeariaId;
    long ze;
    long clienteId;
    long produto;
    long servico;

    @BeforeEach
    void preparar() throws Exception {
        slug = novoSlug();
        criarBarbearia(slug, "dono@f.test");
        dono = login(slug, "dono@f.test", SENHA);
        barbeariaId = barbeariaRepository.findBySlug(slug).orElseThrow().getId();

        ze = json(postJson("/api/painel/barbeiros", Map.of("name", "Zé", "email", "ze@f.test",
                "comissaoPercentual", 40, "password", SENHA), dono)).get("id").asLong();
        servico = json(postJson("/api/painel/servicos", Map.of("nome", "Corte", "preco", 50, "duracaoMinutos", 30), dono)).get("id").asLong();
        produto = json(postJson("/api/painel/produtos", Map.of("nome", "Pomada", "preco", 30, "estoque", 10), dono)).get("id").asLong();
        registrar(slug, "Cliente", "cli@f.test", novoCpf());
        clienteId = json(getJson("/api/me", login(slug, "cli@f.test", SENHA))).get("id").asLong();

        TenantContext.executarComo(barbeariaId, () -> {
            salvar(LocalDateTime.of(2025, 3, 10, 10, 0), "50", null, StatusAgendamento.CONCLUIDO, false, FormaPagamento.PAGAR_NA_BARBEARIA);
            salvar(LocalDateTime.of(2025, 3, 11, 10, 0), "50", null, StatusAgendamento.AGENDADO, true, FormaPagamento.PAGO_ONLINE);
            salvar(LocalDateTime.of(2025, 3, 12, 10, 0), "50", null, StatusAgendamento.CANCELADO, false, FormaPagamento.PAGAR_NA_BARBEARIA);
            salvar(LocalDateTime.of(2025, 3, 13, 10, 0), "0", "50", StatusAgendamento.CONCLUIDO, true, FormaPagamento.PLANO);

            RecebimentoPlano r = new RecebimentoPlano();
            r.setBarbeariaId(barbeariaId);
            r.setAssinaturaId(1L);
            r.setPlanoNome("Mensal");
            r.setCobrancaId("pay_" + slug);
            r.setValor(new BigDecimal("120"));
            r.setData(LocalDate.of(2025, 3, 1));
            recebimentoRepository.save(r);
        });

        postJson("/api/painel/financeiro/vendas", Map.of("produtoId", produto, "quantidade", 2, "data", "2025-03-12"), dono)
                .andExpect(status().isCreated());
        postJson("/api/painel/financeiro/despesas", Map.of("descricao", "Aluguel", "categoria", "ALUGUEL",
                "valor", 100, "data", "2025-03-05"), dono).andExpect(status().isCreated());
        postJson("/api/painel/financeiro/despesas", Map.of("descricao", "Pomadas", "categoria", "PRODUTOS",
                "valor", 40, "data", "2025-03-06", "produtoId", produto, "quantidade", 5), dono).andExpect(status().isCreated());
    }

    @Test
    void contasDoAnoBatem() throws Exception {
        getJson("/api/painel/financeiro/dashboard?periodo=ANO&data=2025-06-01", dono)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.resumo.servicos").value(100.0))
                .andExpect(jsonPath("$.resumo.produtos").value(60.0))
                .andExpect(jsonPath("$.resumo.planos").value(120.0))
                .andExpect(jsonPath("$.resumo.bruto").value(280.0))
                .andExpect(jsonPath("$.resumo.despesas").value(140.0))
                .andExpect(jsonPath("$.resumo.comissoes").value(60.0))
                .andExpect(jsonPath("$.resumo.liquido").value(80.0))
                .andExpect(jsonPath("$.resumo.atendimentos").value(3))
                .andExpect(jsonPath("$.resumo.cancelados").value(1))
                .andExpect(jsonPath("$.serie.length()").value(12))
                .andExpect(jsonPath("$.serie[2].rotulo").value("mar"))
                .andExpect(jsonPath("$.serie[2].liquido").value(80.0))
                .andExpect(jsonPath("$.barbeiros[0].nome").value("Zé"))
                .andExpect(jsonPath("$.barbeiros[0].comissao").value(60.0))
                .andExpect(jsonPath("$.planos.usosNoPeriodo").value(1));
    }

    @Test
    void visaoSemanalTemSeteDias() throws Exception {
        getJson("/api/painel/financeiro/dashboard?periodo=SEMANA&data=2025-03-12", dono)
                .andExpect(jsonPath("$.serie.length()").value(7))
                .andExpect(jsonPath("$.inicio").value("2025-03-10"))
                .andExpect(jsonPath("$.resumo.servicos").value(100.0));
    }

    @Test
    void filtrandoPorBarbeiroNaoEntramDespesasNemPlanos() throws Exception {
        getJson("/api/painel/financeiro/dashboard?periodo=ANO&data=2025-06-01&barbeiroId=" + ze, dono)
                .andExpect(jsonPath("$.resumo.despesas").value(0))
                .andExpect(jsonPath("$.resumo.planos").value(0))
                .andExpect(jsonPath("$.resumo.servicos").value(100.0));
    }

    @Test
    void estoqueAcompanhaComprasEVendas() throws Exception {
        // 10 iniciais - 2 vendidos + 5 comprados = 13
        getJson("/api/painel/produtos", dono).andExpect(jsonPath("$[0].estoque").value(13));

        postJson("/api/painel/financeiro/vendas", Map.of("produtoId", produto, "quantidade", 50, "data", "2025-03-12"), dono)
                .andExpect(status().isBadRequest());

        long venda = json(getJson("/api/painel/financeiro/vendas?de=2025-03-01&ate=2025-03-31", dono)).get(0).get("id").asLong();
        mvc.perform(org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete("/api/painel/financeiro/vendas/" + venda)
                .header("Authorization", "Bearer " + dono)).andExpect(status().isNoContent());
        getJson("/api/painel/produtos", dono).andExpect(jsonPath("$[0].estoque").value(15));
    }

    @Test
    void barbeiroVeSoODesempenhoDele() throws Exception {
        String tokenZe = login(slug, "ze@f.test", SENHA);
        getJson("/api/equipe/desempenho?periodo=ANO&data=2025-06-01", tokenZe)
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.atendimentos").value(3))
                .andExpect(jsonPath("$.cancelados").value(1))
                .andExpect(jsonPath("$.faturamento").value(100.0))
                .andExpect(jsonPath("$.comissao").value(60.0))
                .andExpect(jsonPath("$.serie[2].atendimentos").value(3));

        // O financeiro da barbearia é só do dono
        getJson("/api/painel/financeiro/dashboard?periodo=ANO&data=2025-06-01", tokenZe).andExpect(status().isForbidden());
    }

    @Test
    void outraBarbeariaNaoVeEssesNumeros() throws Exception {
        String outra = novoSlug();
        criarBarbearia(outra, "dono@f2.test");
        String outroDono = login(outra, "dono@f2.test", SENHA);
        getJson("/api/painel/financeiro/dashboard?periodo=ANO&data=2025-06-01", outroDono)
                .andExpect(jsonPath("$.resumo.bruto").value(0))
                .andExpect(jsonPath("$.barbeiros.length()").value(0));
    }

    private void salvar(LocalDateTime inicio, String preco, String original, StatusAgendamento status, boolean pago,
                        FormaPagamento forma) {
        Agendamento a = new Agendamento();
        a.setBarbeariaId(barbeariaId);
        a.setClienteId(clienteId);
        a.setBarbeiroId(ze);
        a.setServicoId(servico);
        a.setServicoNome("Corte");
        a.setPreco(new BigDecimal(preco));
        a.setPrecoOriginal(original == null ? null : new BigDecimal(original));
        a.setInicio(inicio);
        a.setFim(inicio.plusMinutes(30));
        a.setStatus(status);
        a.setPago(pago);
        a.setFormaPagamento(forma);
        agendamentoRepository.save(a);
    }
}
