package com.barber.backend.dto;

import com.barber.backend.entity.Barbearia;
import com.barber.backend.entity.Papel;
import com.barber.backend.entity.SuperAdmin;
import com.barber.backend.entity.User;

/**
 * O que o front recebe sobre o usuário logado.
 * Repare: SEM senha, SEM CPF. Só o necessário para a tela.
 */
public record UsuarioResponse(Long id, String name, String email, Papel papel, BarbeariaResumo barbearia) {

    public static UsuarioResponse de(User u, Barbearia b) {
        return new UsuarioResponse(u.getId(), u.getName(), u.getEmail(), u.getPapel(), BarbeariaResumo.de(b));
    }

    public static UsuarioResponse de(SuperAdmin s) {
        return new UsuarioResponse(s.getId(), s.getName(), s.getEmail(), Papel.SUPER_ADMIN, null);
    }
}
