package com.barber.backend.dto.plataforma;

/** Para excluir uma barbearia, o super admin digita o endereço (slug) dela. */
public record ExcluirRequest(String confirmacao) {
}
