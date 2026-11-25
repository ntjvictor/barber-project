package com.barber.backend.dto.painel;

import com.barber.backend.entity.HorarioFuncionamento;
import jakarta.validation.constraints.NotNull;

import java.time.DayOfWeek;
import java.time.LocalTime;

/** Horário de um dia. Horas no formato "09:00". */
public record HorarioDto(
        @NotNull(message = "Dia da semana inválido.") DayOfWeek diaSemana,
        boolean aberto,
        LocalTime abre,
        LocalTime fecha,
        LocalTime pausaInicio,
        LocalTime pausaFim
) {
    public static HorarioDto de(HorarioFuncionamento h) {
        return new HorarioDto(h.getDiaSemana(), h.isAberto(), h.getAbre(), h.getFecha(), h.getPausaInicio(), h.getPausaFim());
    }
}
