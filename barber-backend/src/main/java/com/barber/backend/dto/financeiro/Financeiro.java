package com.barber.backend.dto.financeiro;

import com.barber.backend.entity.CategoriaDespesa;
import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/** Todos os formatos de dados do financeiro, juntos num lugar só. */
public final class Financeiro {

    private Financeiro() {
    }

    // ---------- Lançamentos ----------

    public record DespesaRequest(
            @NotBlank(message = "Descreva a despesa.") @Size(max = 120, message = "Descrição muito longa.") String descricao,
            @NotNull(message = "Escolha a categoria.") CategoriaDespesa categoria,
            @NotNull(message = "Informe o valor.") @DecimalMin(value = "0.01", message = "O valor precisa ser maior que zero.")
            @Digits(integer = 8, fraction = 2, message = "Valor inválido.") BigDecimal valor,
            @NotNull(message = "Informe a data.") LocalDate data,
            /** Compra de produto: soma "quantidade" no estoque. */
            Long produtoId,
            @Min(value = 1, message = "Quantidade inválida.") Integer quantidade) {
    }

    public record DespesaResponse(Long id, String descricao, CategoriaDespesa categoria, BigDecimal valor, LocalDate data,
                                  Long produtoId, String produtoNome, Integer quantidade) {
    }

    public record VendaRequest(
            @NotNull(message = "Escolha o produto.") Long produtoId,
            @NotNull(message = "Informe a quantidade.") @Min(value = 1, message = "Quantidade inválida.") Integer quantidade,
            /** Vazio = preço do cadastro do produto. */
            @DecimalMin(value = "0.00", message = "Valor inválido.") BigDecimal valorUnitario,
            @NotNull(message = "Informe a data.") LocalDate data,
            Long barbeiroId) {
    }

    public record VendaResponse(Long id, Long produtoId, String produtoNome, int quantidade, BigDecimal valorUnitario,
                                BigDecimal total, LocalDate data, Long barbeiroId, String barbeiroNome) {
    }

    // ---------- Dashboard do dono ----------

    /** Um ponto do gráfico (um dia, ou um mês na visão anual). */
    public record Ponto(String rotulo, LocalDate inicio, BigDecimal servicos, BigDecimal produtos, BigDecimal planos,
                        BigDecimal despesas, BigDecimal comissoes, BigDecimal liquido, int atendimentos) {
    }

    public record Resumo(BigDecimal bruto, BigDecimal servicos, BigDecimal produtos, BigDecimal planos,
                         BigDecimal despesas, BigDecimal comissoes, BigDecimal liquido,
                         int atendimentos, int concluidos, int cancelados, BigDecimal ticketMedio, int clientesAtendidos,
                         /** Variação em % contra o período anterior (null = sem base de comparação). */
                         Double variacaoBruto, Double variacaoLiquido) {
    }

    public record BarbeiroLinha(Long id, String nome, BigDecimal comissaoPercentual, int atendimentos, int concluidos,
                                BigDecimal servicos, BigDecimal produtos, BigDecimal comissao, BigDecimal ticketMedio,
                                /** Faturamento (serviços + produtos vendidos por ele) em cada ponto do gráfico. */
                                List<BigDecimal> serie) {
    }

    public record Fatia(String nome, BigDecimal valor, long quantidade) {
    }

    public record PlanosResumo(long ativas, long pendentes, long suspensas, long canceladasNoPeriodo, long novasNoPeriodo,
                               BigDecimal receitaMensalRecorrente, BigDecimal recebidoNoPeriodo, long usosNoPeriodo,
                               List<PlanoLinha> porPlano) {
    }

    public record PlanoLinha(String nome, BigDecimal preco, long ativas, BigDecimal mensal) {
    }

    public record Dashboard(String periodo, LocalDate inicio, LocalDate fim, Resumo resumo, List<Ponto> serie,
                            List<BarbeiroLinha> barbeiros, List<Fatia> receitaPorOrigem, List<Fatia> despesasPorCategoria,
                            List<Fatia> topServicos, List<Fatia> topProdutos, PlanosResumo planos) {
    }

    // ---------- Dashboard do barbeiro ----------

    public record PontoBarbeiro(String rotulo, LocalDate inicio, int atendimentos, BigDecimal faturamento,
                                BigDecimal comissao) {
    }

    public record Desempenho(String periodo, LocalDate inicio, LocalDate fim, BigDecimal comissaoPercentual,
                             int atendimentos, int concluidos, int cancelados, int proximos,
                             BigDecimal faturamento, BigDecimal comissao, BigDecimal ticketMedio, int clientesAtendidos,
                             Double variacaoComissao, List<PontoBarbeiro> serie, List<Fatia> topServicos) {
    }
}
