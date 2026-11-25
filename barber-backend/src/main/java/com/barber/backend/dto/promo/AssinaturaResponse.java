package com.barber.backend.dto.promo;

import com.barber.backend.entity.StatusAssinatura;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

/**
 * Assinatura de um cliente.
 * usosNoMes = agendamentos feitos com o plano no mês atual. "cliente" só vem para o dono.
 */
public record AssinaturaResponse(Long id, Long planoId, String planoNome, BigDecimal preco, StatusAssinatura status,
                                 LocalDate validaAte, String linkPagamento, long usosNoMes, Integer usosPorMes,
                                 List<Long> servicoIds, String cliente) {
}
