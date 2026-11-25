package com.barber.backend.dto.promo;

import com.barber.backend.entity.Promocao;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.List;

public record PromocaoResponse(Long id, String nome, int percentual, Long servicoId, String servicoNome,
                               LocalDate inicio, LocalDate fim, List<DayOfWeek> diasSemana, boolean ativa) {

    public static PromocaoResponse de(Promocao p, String servicoNome) {
        return new PromocaoResponse(p.getId(), p.getNome(), p.getPercentual(), p.getServicoId(), servicoNome,
                p.getInicio(), p.getFim(), p.getDiasSemana().stream().sorted().toList(), p.isAtiva());
    }
}
