package com.barber.backend.controller;

import com.barber.backend.dto.*;
import com.barber.backend.entity.Barbearia;
import com.barber.backend.service.AuthService;
import com.barber.backend.service.BarbeariaService;
import com.barber.backend.service.PasswordResetService;
import com.barber.backend.tenant.TenantContext;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

/**
 * Login, cadastro e senha dos usuários de UMA barbearia.
 * A barbearia vem do endereço: /api/auth/{slug}/login  (ex.: /api/auth/barberclube/login)
 */
@RestController
@RequestMapping("/api/auth/{slug}")
public class AuthController {

    private final BarbeariaService barbeariaService;
    private final AuthService authService;
    private final PasswordResetService passwordResetService;

    public AuthController(BarbeariaService barbeariaService,
                          AuthService authService,
                          PasswordResetService passwordResetService) {
        this.barbeariaService = barbeariaService;
        this.authService = authService;
        this.passwordResetService = passwordResetService;
    }

    @PostMapping("/register")
    @ResponseStatus(HttpStatus.CREATED)
    public MensagemResponse register(@PathVariable String slug, @Valid @RequestBody RegisterRequest req) {
        Barbearia b = barbeariaService.buscarAtiva(slug);
        TenantContext.executarComo(b.getId(), () -> authService.registrarCliente(b, req));
        return new MensagemResponse("Cadastro feito! Agora é só entrar.");
    }

    @PostMapping("/login")
    public LoginResponse login(@PathVariable String slug, @Valid @RequestBody LoginRequest req) {
        Barbearia b = barbeariaService.buscarParaLogin(slug); // explica se está em análise ou suspensa
        return TenantContext.executarComo(b.getId(), () -> authService.login(b, req));
    }

    @PostMapping("/forgot-password")
    public MensagemResponse forgotPassword(@PathVariable String slug, @Valid @RequestBody ForgotPasswordRequest req) {
        Barbearia b = barbeariaService.buscarAtiva(slug);
        TenantContext.executarComo(b.getId(), () -> passwordResetService.solicitar(b, req.email()));
        // Mesma resposta exista ou não o e-mail: não revela quem tem conta.
        return new MensagemResponse(
                "Se este e-mail estiver cadastrado, você vai receber um link para criar uma nova senha.");
    }

    @PostMapping("/reset-password")
    public MensagemResponse resetPassword(@PathVariable String slug, @Valid @RequestBody ResetPasswordRequest req) {
        Barbearia b = barbeariaService.buscarAtiva(slug);
        TenantContext.executarComo(b.getId(), () -> passwordResetService.redefinir(b, req.token(), req.password()));
        return new MensagemResponse("Senha alterada! Você já pode entrar.");
    }
}
