package com.barber.backend.dto.promo;

import jakarta.validation.constraints.*;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.Set;

public record PromocaoRequest(
        @NotBlank(message = "Dê um nome à promoção.")
        @Size(max = 80, message = "Nome muito longo.")
        String nome,

        @NotNull(message = "Informe o desconto.")
        @Min(value = 1, message = "O desconto vai de 1% a 90%.")
        @Max(value = 90, message = "O desconto vai de 1% a 90%.")
        Integer percentual,

        /** Vazio = todos os serviços. */
        Long servicoId,

        @NotNull(message = "Informe a data de início.") LocalDate inicio,
        @NotNull(message = "Informe a data de fim.") LocalDate fim,

        /** Vazio = todos os dias. */
        Set<DayOfWeek> diasSemana,

        Boolean ativa
) {
}
