package com.barber.backend.controller;

import com.barber.backend.dto.UsuarioResponse;
import com.barber.backend.security.AuthUser;
import com.barber.backend.service.AuthService;
import com.barber.backend.service.MeusDadosService;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpHeaders;
import org.springframework.http.ResponseEntity;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.Map;

/**
 * "Quem sou eu?" — usado pelo front para confirmar que o login ainda vale.
 * Também os direitos da LGPD: baixar os próprios dados e excluir a conta.
 */
@RestController
@RequestMapping("/api/me")
public class MeController {

    private final AuthService authService;
    private final MeusDadosService meusDadosService;

    public MeController(AuthService authService, MeusDadosService meusDadosService) {
        this.authService = authService;
        this.meusDadosService = meusDadosService;
    }

    @GetMapping
    public UsuarioResponse me(@AuthenticationPrincipal AuthUser usuario) {
        return authService.me(usuario);
    }

    /** Baixar meus dados (arquivo .json com cadastro, agendamentos, planos e créditos). */
    @GetMapping("/dados")
    public ResponseEntity<Map<String, Object>> meusDados(@AuthenticationPrincipal AuthUser usuario) {
        return ResponseEntity.ok()
                .header(HttpHeaders.CONTENT_DISPOSITION, "attachment; filename=\"meus-dados.json\"")
                .body(meusDadosService.exportar(usuario));
    }

    public record ExcluirRequest(@NotBlank(message = "Digite sua senha para confirmar.") String senha) {
    }

    /** Excluir minha conta (cliente). Pede a senha de novo. */
    @PostMapping("/excluir")
    public Map<String, String> excluir(@AuthenticationPrincipal AuthUser usuario, @Valid @RequestBody ExcluirRequest req) {
        authService.confirmarSenha(usuario.userId(), req.senha());
        meusDadosService.excluir(usuario);
        return Map.of("message", "Sua conta foi excluída. Seus dados pessoais foram apagados.");
    }
}
