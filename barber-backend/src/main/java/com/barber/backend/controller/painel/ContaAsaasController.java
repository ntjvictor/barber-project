package com.barber.backend.controller.painel;

import com.barber.backend.dto.painel.ContaAsaasDto;
import com.barber.backend.pagamento.ContaAsaasService;
import com.barber.backend.security.AuthUser;
import com.barber.backend.service.AuthService;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import jakarta.validation.Valid;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

/**
 * Painel > Barbearia > Pagamentos: conectar a conta Asaas da barbearia.
 * Segurança: só o DONO; toda troca pede a senha de novo e manda e-mail de alerta para os donos.
 */
@RestController
@RequestMapping("/api/painel/asaas")
@PreAuthorize("hasRole('DONO')")
public class ContaAsaasController {

    private final ContaAsaasService service;
    private final AuthService authService;

    public ContaAsaasController(ContaAsaasService service, AuthService authService) {
        this.service = service;
        this.authService = authService;
    }

    @GetMapping
    public ContaAsaasDto situacao() {
        return service.situacao();
    }

    /** Conectar ou TROCAR a conta. Exige a senha do dono. */
    @PutMapping
    public ContaAsaasDto conectar(@AuthenticationPrincipal AuthUser usuario,
                                  @Valid @RequestBody ContaAsaasDto.Conectar req) {
        authService.confirmarSenha(usuario.userId(), req.senha());
        return service.conectar(req.apiKey(), usuario.userId());
    }

    /** Desconectar. Também exige a senha (sem conta, a barbearia para de receber online). */
    @PostMapping("/desconectar")
    public ContaAsaasDto desconectar(@AuthenticationPrincipal AuthUser usuario,
                                     @Valid @RequestBody ContaAsaasDto.Desconectar req) {
        authService.confirmarSenha(usuario.userId(), req.senha());
        return service.desconectar(usuario.userId());
    }
}
