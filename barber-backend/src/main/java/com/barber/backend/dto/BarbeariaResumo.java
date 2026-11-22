package com.barber.backend.dto;

import com.barber.backend.entity.Barbearia;

/** Dados públicos da barbearia (o que o front precisa para montar as páginas). */
public record BarbeariaResumo(String slug, String nome) {

    public static BarbeariaResumo de(Barbearia b) {
        return new BarbeariaResumo(b.getSlug(), b.getNome());
    }
}
