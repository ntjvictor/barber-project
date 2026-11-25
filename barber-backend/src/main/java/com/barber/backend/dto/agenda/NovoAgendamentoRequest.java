package com.barber.backend.dto.agenda;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record NovoAgendamentoRequest(
        @NotNull(message = "Escolha o serviço.") Long servicoId,
        @NotNull(message = "Escolha o barbeiro.") Long barbeiroId,
        @NotNull(message = "Escolha o horário.") LocalDateTime inicio,
        /** Pagar com o crédito que o cliente tem na barbearia (precisa cobrir o valor todo). */
        boolean usarCredito,
        /** Pagar agora pelo site (Pix ou cartão, na página do Asaas). */
        boolean pagarOnline,
        /** Com pagarOnline: PIX ou CARTAO (sem escolha, Pix). */
        com.barber.backend.pagamento.MeioPagamento meioPagamento,
        /** Usar o plano mensal do cliente (o corte já está pago). */
        boolean usarPlano
) {
}
