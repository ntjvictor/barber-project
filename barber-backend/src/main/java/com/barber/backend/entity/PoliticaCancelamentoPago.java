package com.barber.backend.entity;

/** O que acontece quando o cliente cancela (no prazo) um corte que já estava pago. */
public enum PoliticaCancelamentoPago {
    /** Devolve o dinheiro (pelo gateway). */
    REEMBOLSO,
    /** Vira crédito para usar em outro agendamento. */
    CREDITO,
    /** O cliente escolhe na hora de cancelar. */
    CLIENTE_ESCOLHE
}
