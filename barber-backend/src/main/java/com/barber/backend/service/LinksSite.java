package com.barber.backend.service;

import com.barber.backend.entity.Barbearia;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Component;

/**
 * Monta o endereço do site de uma barbearia (para os links dos e-mails).
 * Com domínio próprio: https://bardoze.com
 * Sem domínio:         https://seusite.com/bardoze (endereço da plataforma)
 */
@Component
public class LinksSite {

    private final String frontendUrl;
    private final String protocolo;
    private final String porta;

    public LinksSite(@Value("${app.frontend-url}") String frontendUrl,
                     @Value("${app.dominios.protocolo:https}") String protocolo,
                     @Value("${app.dominios.porta:}") String porta) {
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
        this.protocolo = protocolo;
        this.porta = porta == null || porta.isBlank() ? "" : ":" + porta.trim();
    }

    /** Endereço da Home da barbearia, sem barra no fim. Use base(b) + "/login", base(b) + "/agendar"... */
    public String base(Barbearia b) {
        if (b.getDominio() != null && !b.getDominio().isBlank()) {
            return protocolo + "://" + b.getDominio() + porta;
        }
        return frontendUrl + "/" + b.getSlug();
    }
}
