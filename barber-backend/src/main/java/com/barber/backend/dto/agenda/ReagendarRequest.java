package com.barber.backend.dto.agenda;

import jakarta.validation.constraints.NotNull;

import java.time.LocalDateTime;

public record ReagendarRequest(
        @NotNull(message = "Escolha o barbeiro.") Long barbeiroId,
        @NotNull(message = "Escolha o novo horário.") LocalDateTime inicio
) {
}
