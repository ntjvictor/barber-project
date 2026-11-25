package com.barber.backend.entity;

public enum FormaPagamento {
    /** Pago pelo site (Fase 4). */
    PAGO_ONLINE,
    /** Cliente paga no balcão; barbeiro ou dono marca "pago". */
    PAGAR_NA_BARBEARIA,
    /** Pago com o crédito que o cliente tinha na barbearia. */
    CREDITO,
    /** Coberto pelo plano mensal do cliente (Fase 4). */
    PLANO
}
