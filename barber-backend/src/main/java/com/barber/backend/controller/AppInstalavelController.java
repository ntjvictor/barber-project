package com.barber.backend.controller;

import com.barber.backend.service.AppInstalavelService;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.CacheControl;
import org.springframework.http.MediaType;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.servlet.support.ServletUriComponentsBuilder;

import java.time.Duration;
import java.util.Map;

/**
 * App instalável (PWA) de cada barbearia. Rotas abertas, mas só respondem para quem está
 * no plano Mensal + App (as outras recebem 404).
 */
@RestController
@RequestMapping("/api/public/barbearias/{slug}/app")
public class AppInstalavelController {

    private final AppInstalavelService service;

    public AppInstalavelController(AppInstalavelService service) {
        this.service = service;
    }

    /** Cartão do app. ?base= é o endereço onde o site está aberto (o app abre nele). */
    @GetMapping(value = "/manifest", produces = "application/manifest+json")
    public ResponseEntity<Map<String, Object>> manifest(@PathVariable String slug, @RequestParam String base,
                                                        HttpServletRequest req) {
        String icone = ServletUriComponentsBuilder.fromContextPath(req)
                .path("/api/public/barbearias/{slug}/app/icone-{tamanho}.png")
                .buildAndExpand(slug, "TAMANHO").toUriString()
                .replace("TAMANHO", "{tamanho}");
        // Sem guardar: o cartão do app sempre vem atualizado (paleta, nome, logo, plano).
        return ResponseEntity.ok()
                .cacheControl(CacheControl.noCache())
                .body(service.manifest(slug, base, icone));
    }

    @GetMapping(value = "/icone-{tamanho}.png", produces = MediaType.IMAGE_PNG_VALUE)
    public ResponseEntity<byte[]> icone(@PathVariable String slug, @PathVariable int tamanho) {
        return ResponseEntity.ok()
                .cacheControl(CacheControl.maxAge(Duration.ofHours(6)))
                .body(service.icone(slug, tamanho));
    }
}
