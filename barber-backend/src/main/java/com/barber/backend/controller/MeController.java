package com.barber.backend.controller;

import com.barber.backend.dto.UsuarioResponse;
import com.barber.backend.security.AuthUser;
import com.barber.backend.service.AuthService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** "Quem sou eu?" — usado pelo front para confirmar que o login ainda vale. */
@RestController
@RequestMapping("/api/me")
public class MeController {

    private final AuthService authService;

    public MeController(AuthService authService) {
        this.authService = authService;
    }

    @GetMapping
    public UsuarioResponse me(@AuthenticationPrincipal AuthUser usuario) {
        return authService.me(usuario);
    }
}
