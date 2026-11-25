package com.barber.backend.repository;

import com.barber.backend.entity.Agendamento;
import com.barber.backend.entity.StatusAgendamento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface AgendamentoRepository extends JpaRepository<Agendamento, Long> {

    /** Agendamentos (não cancelados) de um barbeiro que encostam no período [inicio, fim). */
    List<Agendamento> findByBarbeiroIdAndStatusNotAndInicioLessThanAndFimGreaterThan(
            Long barbeiroId, StatusAgendamento status, LocalDateTime fim, LocalDateTime inicio);

    /** Agenda de um período (para o painel). */
    List<Agendamento> findByInicioGreaterThanEqualAndInicioLessThanOrderByInicioAsc(LocalDateTime de, LocalDateTime ate);

    List<Agendamento> findByClienteIdOrderByInicioDesc(Long clienteId);

    boolean existsByBarbeiroIdAndStatusAndInicioAfter(Long barbeiroId, StatusAgendamento status, LocalDateTime depoisDe);

    /** Quantas vezes o cliente usou o plano num período (sem contar cancelados). */
    long countByClienteIdAndFormaPagamentoAndStatusNotAndInicioGreaterThanEqualAndInicioLessThan(
            Long clienteId, com.barber.backend.entity.FormaPagamento forma, StatusAgendamento status,
            LocalDateTime de, LocalDateTime ate);

    /** Pagamentos online que não foram pagos a tempo. */
    List<Agendamento> findByStatusAndFormaPagamentoAndPagoFalseAndCriadoEmBefore(
            StatusAgendamento status, com.barber.backend.entity.FormaPagamento forma, java.time.Instant limite);
}
