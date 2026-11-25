package com.barber.backend.dto.agenda;

/**
 * Só importa quando o corte já estava pago e a barbearia deixa o cliente escolher:
 * "REEMBOLSO" (dinheiro de volta) ou "CREDITO" (fica para o próximo).
 */
public record CancelarRequest(String destino) {
}
