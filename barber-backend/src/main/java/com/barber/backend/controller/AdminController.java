package com.barber.backend.controller;

import com.barber.backend.dto.BarbeariaResumo;
import com.barber.backend.dto.LoginRequest;
import com.barber.backend.dto.LoginResponse;
import com.barber.backend.dto.NovaBarbeariaRequest;
import com.barber.backend.service.AuthService;
import com.barber.backend.service.BarbeariaService;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.List;

/**
 * Área do SUPER_ADMIN (dono do SaaS).
 * O SecurityConfig já bloqueia /api/admin/** para quem não é SUPER_ADMIN
 * (menos /api/admin/auth/login, que é onde ele entra).
 */
@RestController
@RequestMapping("/api/admin")
public class AdminController {

    private final AuthService authService;
    private final BarbeariaService barbeariaService;

    public AdminController(AuthService authService, BarbeariaService barbeariaService) {
        this.authService = authService;
        this.barbeariaService = barbeariaService;
    }

    @PostMapping("/auth/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        return authService.loginSuperAdmin(req);
    }

    @GetMapping("/barbearias")
    public List<BarbeariaResumo> listar() {
        return barbeariaService.listarTodas().stream().map(BarbeariaResumo::de).toList();
    }

    @PostMapping("/barbearias")
    @ResponseStatus(HttpStatus.CREATED)
    public BarbeariaResumo criar(@Valid @RequestBody NovaBarbeariaRequest req) {
        return BarbeariaResumo.de(barbeariaService.criar(req));
    }
}
