package com.barber.backend.entity;

/** O que cada pessoa pode fazer no sistema. */
public enum Papel {
    /** Dono do SaaS. Fica na tabela super_admins, fora de qualquer barbearia. */
    SUPER_ADMIN,
    /** Dono de uma barbearia: acessa o painel completo dela. */
    DONO,
    /** Barbeiro: vê a própria agenda. */
    BARBEIRO,
    /** Cliente final: agenda horários pelo site. */
    CLIENTE
}
