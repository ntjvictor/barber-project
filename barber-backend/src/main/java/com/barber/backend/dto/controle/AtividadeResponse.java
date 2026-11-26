package com.barber.backend.dto.controle;

import com.barber.backend.entity.RegistroAtividade;
import com.barber.backend.entity.TipoAtividade;

import java.math.BigDecimal;
import java.time.Instant;

public record AtividadeResponse(Long id, Instant quando, Long autorId, String autorNome, String autorPapel,
                                TipoAtividade tipo, String descricao, Long agendamentoId, BigDecimal valor,
                                boolean risco) {

    public static AtividadeResponse de(RegistroAtividade r) {
        return new AtividadeResponse(r.getId(), r.getQuando(), r.getAutorId(), r.getAutorNome(), r.getAutorPapel(),
                r.getTipo(), r.getDescricao(), r.getAgendamentoId(), r.getValor(), r.isRisco());
    }
}
