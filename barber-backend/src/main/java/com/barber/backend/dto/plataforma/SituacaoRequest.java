package com.barber.backend.dto.plataforma;

import com.barber.backend.entity.SituacaoBarbearia;
import jakarta.validation.constraints.NotNull;

public record SituacaoRequest(@NotNull(message = "Informe a situação.") SituacaoBarbearia situacao) {
}
