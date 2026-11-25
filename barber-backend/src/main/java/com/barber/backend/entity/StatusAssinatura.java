package com.barber.backend.entity;

public enum StatusAssinatura {
    /** Assinou, mas o primeiro pagamento ainda não caiu. */
    PENDENTE,
    /** Pagamento em dia. */
    ATIVA,
    /** O pagamento do mês falhou/venceu: não pode usar até pagar. */
    SUSPENSA,
    /** Cliente cancelou: continua valendo até "validaAte" (o período já pago). */
    CANCELADA
}
