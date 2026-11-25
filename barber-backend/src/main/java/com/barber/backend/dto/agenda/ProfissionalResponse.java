package com.barber.backend.dto.agenda;

import com.barber.backend.entity.User;

/** Quem atende (barbeiro, ou o dono se ele também atende). Só nome e foto: dados públicos. */
public record ProfissionalResponse(Long id, String nome, String fotoUrl) {

    public static ProfissionalResponse de(User u) {
        return new ProfissionalResponse(u.getId(), u.getName(), u.getFotoUrl());
    }
}
