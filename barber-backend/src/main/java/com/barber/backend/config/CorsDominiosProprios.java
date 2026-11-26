package com.barber.backend.config;

import com.barber.backend.repository.BarbeariaRepository;
import com.barber.backend.service.Dominios;
import org.springframework.web.cors.CorsConfiguration;

import java.net.URI;
import java.time.Duration;
import java.time.Instant;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * CORS = quais sites podem chamar a API pelo navegador.
 * Além dos endereços fixos (app.cors.allowed-origins), aceita o domínio próprio de qualquer
 * barbearia ATIVA (ex.: https://bardoze.com e https://www.bardoze.com).
 *
 * A resposta fica guardada 1 minuto por domínio, para não consultar o banco a cada requisição.
 * O login vai pelo cabeçalho Authorization (não por cookie), então aceitar um domínio aqui
 * não dá a ele acesso a sessão de ninguém.
 */
class CorsDominiosProprios extends CorsConfiguration {

    private static final Duration GUARDAR = Duration.ofMinutes(1);

    private final BarbeariaRepository barbeariaRepository;
    private final Map<String, Lembrado> cache = new ConcurrentHashMap<>();

    private record Lembrado(boolean permitido, Instant ate) {
    }

    CorsDominiosProprios(BarbeariaRepository barbeariaRepository) {
        this.barbeariaRepository = barbeariaRepository;
    }

    @Override
    public String checkOrigin(String origin) {
        String fixo = super.checkOrigin(origin);
        if (fixo != null || origin == null) {
            return fixo;
        }
        String host;
        try {
            URI uri = URI.create(origin);
            if (!"https".equals(uri.getScheme()) && !"http".equals(uri.getScheme())) return null;
            host = Dominios.limpar(uri.getHost());
        } catch (IllegalArgumentException e) {
            return null;
        }
        if (host == null) return null;

        Instant agora = Instant.now();
        Lembrado l = cache.get(host);
        if (l == null || agora.isAfter(l.ate())) {
            l = new Lembrado(barbeariaRepository.existsByDominioAndAtivaTrue(host), agora.plus(GUARDAR));
            if (cache.size() > 10_000) cache.clear(); // nunca cresce sem limite
            cache.put(host, l);
        }
        return l.permitido() ? origin : null;
    }
}
