package com.barber.backend.dto.painel;

import com.barber.backend.entity.TipoBloqueio;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.time.LocalDateTime;

public record BloqueioRequest(
        @NotNull(message = "Informe o tipo.") TipoBloqueio tipo,
        Long barbeiroId,
        @NotNull(message = "Informe o início.") LocalDateTime inicio,
        @NotNull(message = "Informe o fim.") LocalDateTime fim,
        @Size(max = 120, message = "Motivo muito longo.") String motivo
) {
}
