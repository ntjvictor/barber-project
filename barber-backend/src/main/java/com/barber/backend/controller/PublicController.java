package com.barber.backend.controller;

import com.barber.backend.dto.BarbeariaResumo;
import com.barber.backend.service.BarbeariaService;
import org.springframework.web.bind.annotation.*;

/** Informações abertas (sem login), usadas pelo site de cada barbearia. */
@RestController
@RequestMapping("/api/public")
public class PublicController {

    private final BarbeariaService barbeariaService;

    public PublicController(BarbeariaService barbeariaService) {
        this.barbeariaService = barbeariaService;
    }

    @GetMapping("/barbearias/{slug}")
    public BarbeariaResumo barbearia(@PathVariable String slug) {
        return BarbeariaResumo.de(barbeariaService.buscarAtiva(slug));
    }
}
