package com.barber.backend.dto.plataforma;

import com.barber.backend.entity.PlanoSaas;

/** plano vazio (null) = tirar o plano. */
public record PlanoSaasRequest(PlanoSaas plano) {
}
