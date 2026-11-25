package com.barber.backend.dto.agenda;

import com.barber.backend.entity.FormaPagamento;
import com.barber.backend.entity.StatusAgendamento;

import java.math.BigDecimal;
import java.time.LocalDateTime;

/**
 * Um agendamento como aparece na tela.
 * "cliente" só vem preenchido para a equipe (dono/barbeiro); o cliente não precisa ver os próprios dados.
 * "podeAlterar" diz se ESTA pessoa ainda pode cancelar/reagendar (respeita o prazo da barbearia).
 */
public record AgendamentoResponse(
        Long id,
        LocalDateTime inicio,
        LocalDateTime fim,
        StatusAgendamento status,
        FormaPagamento formaPagamento,
        boolean pago,
        Long servicoId,
        String servicoNome,
        BigDecimal preco,
        BigDecimal precoOriginal,
        String promocaoNome,
        Long barbeiroId,
        String barbeiroNome,
        Cliente cliente,
        boolean podeAlterar,
        LocalDateTime alterarAte,
        String destinoEstorno,
        /** Só para o próprio cliente, enquanto o pagamento online estiver pendente. */
        String linkPagamento,
        LocalDateTime pagarAte
) {
    public record Cliente(Long id, String nome, String telefone, String email) {
    }
}
