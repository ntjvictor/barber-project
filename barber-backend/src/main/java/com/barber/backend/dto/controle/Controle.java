package com.barber.backend.dto.controle;

import com.barber.backend.entity.FormaPagamento;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

/** Respostas da tela Controle (dono): pendências e caixa do dia. */
public final class Controle {

    private Controle() {
    }

    /** Um horário que já passou e ninguém deu baixa (concluído, pago ou faltou). */
    public record Pendente(Long id, LocalDateTime inicio, String cliente, String servico, BigDecimal preco,
                           FormaPagamento formaPagamento, boolean pago) {
    }

    public record PendenciasDoBarbeiro(Long barbeiroId, String barbeiro, int quantidade, BigDecimal valor,
                                       List<Pendente> horarios) {
    }

    /** Horários sem baixa nos últimos 30 dias, agrupados por barbeiro (quem tem mais, primeiro). */
    public record Pendencias(int total, BigDecimal valor, List<PendenciasDoBarbeiro> porBarbeiro) {
    }

    /**
     * O dia de um barbeiro.
     * naBarbearia = o que ele deveria ter recebido em mãos (dinheiro/maquininha): é o que se confere no caixa.
     * online = já caiu na conta Asaas da barbearia (o barbeiro nem toca).
     */
    public record CaixaDoBarbeiro(Long barbeiroId, String barbeiro,
                                  int atendimentosNaBarbearia, BigDecimal naBarbearia,
                                  int atendimentosOnline, BigDecimal online,
                                  int atendimentosPlano, int atendimentosCredito,
                                  int faltas, int pendentes, BigDecimal produtos) {
    }

    public record CaixaDoDia(LocalDate data, BigDecimal naBarbearia, BigDecimal online, BigDecimal produtos,
                             int pendentes, List<CaixaDoBarbeiro> porBarbeiro) {
    }
}
