package com.barber.backend.security;

import com.barber.backend.entity.Papel;

/**
 * Quem está logado nesta requisição (montado a partir do token pelo JwtAuthFilter).
 * Nos controllers: @AuthenticationPrincipal AuthUser usuario
 *
 * @param barbeariaId null só para SUPER_ADMIN
 */
public record AuthUser(Long userId, Papel papel, Long barbeariaId) {
}
