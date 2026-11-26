package com.barber.backend.entity;

/** O que foi feito (para o histórico de ações que o dono vê em Painel → Controle). */
public enum TipoAtividade {
    CANCELOU,
    REAGENDOU,
    CONCLUIU,
    FALTA,
    MARCOU_PAGO,
    DESFEZ_PAGO
}
