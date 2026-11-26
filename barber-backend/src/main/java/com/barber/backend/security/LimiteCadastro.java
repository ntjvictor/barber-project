package com.barber.backend.security;

import com.barber.backend.exception.ApiException;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Freio contra robôs: no máximo N cadastros de barbearia por endereço de internet (IP) por hora
 * (app.plataforma.cadastros-por-hora, padrão 5).
 * Fica na memória (zera se o servidor reiniciar) — suficiente para o tamanho atual.
 */
@Component
public class LimiteCadastro {

    static final Duration JANELA = Duration.ofHours(1);

    private final Map<String, Deque<Instant>> porIp = new ConcurrentHashMap<>();
    private final Clock clock;
    private final int maximo;

    public LimiteCadastro(Clock clock,
                          @org.springframework.beans.factory.annotation.Value("${app.plataforma.cadastros-por-hora:5}") int maximo) {
        this.clock = clock;
        this.maximo = maximo;
    }

    public void conferir(String ip) {
        Instant agora = clock.instant();
        Deque<Instant> fila = porIp.computeIfAbsent(ip == null ? "?" : ip, k -> new ArrayDeque<>());
        synchronized (fila) {
            while (!fila.isEmpty() && fila.peekFirst().isBefore(agora.minus(JANELA))) {
                fila.pollFirst();
            }
            if (fila.size() >= maximo) {
                throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                        "Muitos cadastros feitos daqui em pouco tempo. Tente de novo mais tarde.");
            }
            fila.addLast(agora);
        }
    }
}
