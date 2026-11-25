package com.barber.backend.controller;

import com.barber.backend.dto.BarbeariaPublica;
import com.barber.backend.entity.Barbearia;
import com.barber.backend.service.BarbeariaService;
import com.barber.backend.service.PerfilService;
import com.barber.backend.tenant.TenantContext;
import org.springframework.web.bind.annotation.*;

/** Informações abertas (sem login), usadas pelo site de cada barbearia. */
@RestController
@RequestMapping("/api/public")
public class PublicController {

    private final BarbeariaService barbeariaService;
    private final PerfilService perfilService;

    public PublicController(BarbeariaService barbeariaService, PerfilService perfilService) {
        this.barbeariaService = barbeariaService;
        this.perfilService = perfilService;
    }

    /** Nome, "sobre", contatos, fotos, horários e serviços ativos. */
    @GetMapping("/barbearias/{slug}")
    public BarbeariaPublica barbearia(@PathVariable String slug) {
        Barbearia b = barbeariaService.buscarAtiva(slug);
        return TenantContext.executarComo(b.getId(), () -> perfilService.publico());
    }
}
