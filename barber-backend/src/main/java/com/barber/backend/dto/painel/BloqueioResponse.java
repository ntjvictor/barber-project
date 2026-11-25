package com.barber.backend.dto.painel;

import com.barber.backend.entity.TipoBloqueio;

import java.time.LocalDateTime;

public record BloqueioResponse(Long id, TipoBloqueio tipo, Long barbeiroId, String barbeiroNome,
                               LocalDateTime inicio, LocalDateTime fim, String motivo) {
}
