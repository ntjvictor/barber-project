package com.barber.backend.dto.plataforma;

import jakarta.validation.constraints.Size;

/** Domínio próprio da barbearia. Vazio/null = tirar o domínio (volta a usar só o endereço da plataforma). */
public record DominioRequest(@Size(max = 300, message = "Domínio muito longo.") String dominio) {
}
