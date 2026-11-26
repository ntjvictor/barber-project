package com.barber.backend.controller;

import com.barber.backend.dto.BarbeariaResumo;
import com.barber.backend.dto.LoginRequest;
import com.barber.backend.dto.LoginResponse;
import com.barber.backend.dto.NovaBarbeariaRequest;
import com.barber.backend.dto.plataforma.BarbeariaAdmin;
import com.barber.backend.dto.plataforma.PlanoSaasRequest;
import com.barber.backend.dto.plataforma.ResumoPlataforma;
import com.barber.backend.dto.plataforma.SituacaoRequest;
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
    private final com.barber.backend.service.ExclusaoBarbeariaService exclusaoService;

    public AdminController(AuthService authService, BarbeariaService barbeariaService,
                           com.barber.backend.service.ExclusaoBarbeariaService exclusaoService) {
        this.exclusaoService = exclusaoService;
        this.authService = authService;
        this.barbeariaService = barbeariaService;
    }

    @PostMapping("/auth/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest req) {
        return authService.loginSuperAdmin(req);
    }

    /** Números gerais + todas as barbearias (com contato do dono e uso). */
    @GetMapping("/plataforma")
    public ResumoPlataforma resumo() {
        return barbeariaService.resumo();
    }

    @GetMapping("/barbearias")
    public List<BarbeariaResumo> listar() {
        return barbeariaService.listarTodas().stream().map(BarbeariaResumo::de).toList();
    }

    /** Aprovar (PENDENTE -> ATIVA), suspender ou reativar. */
    @PutMapping("/barbearias/{id}/situacao")
    public BarbeariaAdmin mudarSituacao(@PathVariable Long id, @Valid @RequestBody SituacaoRequest req) {
        return barbeariaService.mudarSituacao(id, req.situacao());
    }

    @PutMapping("/barbearias/{id}/plano")
    public BarbeariaAdmin mudarPlano(@PathVariable Long id, @RequestBody PlanoSaasRequest req) {
        return barbeariaService.mudarPlano(id, req.plano());
    }

    /** Domínio próprio da barbearia (você compra e coloca aqui). Vazio = tirar. */
    @PutMapping("/barbearias/{id}/dominio")
    public BarbeariaAdmin definirDominio(@PathVariable Long id,
                                         @Valid @RequestBody com.barber.backend.dto.plataforma.DominioRequest req) {
        return barbeariaService.definirDominio(id, req.dominio());
    }

    /**
     * Excluir PARA SEMPRE uma barbearia (e tudo dela). Só se estiver SUSPENSA,
     * e o corpo precisa trazer o endereço (slug) digitado: { "confirmacao": "barbearia-do-ze-jose" }.
     */
    @PostMapping("/barbearias/{id}/excluir")
    public com.barber.backend.dto.plataforma.ExclusaoResposta excluir(@PathVariable Long id,
                        @RequestBody com.barber.backend.dto.plataforma.ExcluirRequest req,
                        @org.springframework.security.core.annotation.AuthenticationPrincipal
                        com.barber.backend.security.AuthUser usuario) {
        return exclusaoService.excluir(id, req.confirmacao(), usuario == null ? null : usuario.userId());
    }

    /** Desiste de uma exclusão agendada (barbearia com domínio próprio, dentro dos 7 dias). */
    @PostMapping("/barbearias/{id}/cancelar-exclusao")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void cancelarExclusao(@PathVariable Long id) {
        exclusaoService.cancelar(id);
    }

    /** Recusar um cadastro pendente (apaga e libera o endereço). */
    @DeleteMapping("/barbearias/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void recusar(@PathVariable Long id) {
        barbeariaService.recusar(id);
    }

    @PostMapping("/barbearias")
    @ResponseStatus(HttpStatus.CREATED)
    public BarbeariaResumo criar(@Valid @RequestBody NovaBarbeariaRequest req) {
        return BarbeariaResumo.de(barbeariaService.criar(req));
    }
}
