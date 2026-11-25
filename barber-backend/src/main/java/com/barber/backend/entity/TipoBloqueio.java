package com.barber.backend.entity;

public enum TipoBloqueio {
    /** Dia de folga de um barbeiro. */
    FOLGA,
    /** Feriado: a barbearia toda fecha. */
    FERIADO,
    /** Qualquer outro período sem atendimento (da barbearia ou de um barbeiro). */
    BLOQUEIO
}
