package com.barber.backend.entity;

public enum StatusAgendamento {
    AGENDADO,
    CONCLUIDO,
    CANCELADO,
    /** O cliente não apareceu (a equipe marca depois do horário). Sem comissão; só conta como receita se já estava pago. */
    FALTOU
}
