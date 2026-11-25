package com.barber.backend.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import java.time.Clock;
import java.time.ZoneId;

/**
 * "Que horas são agora" no fuso das barbearias.
 * Usar o Clock (em vez de LocalDateTime.now() solto) deixa os horários certos mesmo se o
 * servidor estiver em outro fuso, e permite testar com datas fixas.
 */
@Configuration
public class ClockConfig {

    @Bean
    public Clock clock(@Value("${app.timezone:America/Sao_Paulo}") String fuso) {
        return Clock.system(ZoneId.of(fuso));
    }
}
