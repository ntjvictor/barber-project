package com.barber.backend.dto.painel;

import jakarta.validation.Valid;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

import java.util.List;

public record HorariosRequest(
        @NotNull(message = "Informe os horários.")
        @Size(min = 7, max = 7, message = "Informe os 7 dias da semana.")
        List<@Valid HorarioDto> dias
) {
}
