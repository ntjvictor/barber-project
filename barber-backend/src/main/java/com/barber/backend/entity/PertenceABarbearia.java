package com.barber.backend.entity;

/** Toda entidade com @TenantId implementa isto, para conferirmos a barbearia antes de editar. */
public interface PertenceABarbearia {
    Long getBarbeariaId();
}
