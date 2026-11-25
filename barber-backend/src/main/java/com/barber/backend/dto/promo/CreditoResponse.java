package com.barber.backend.dto.promo;

import java.math.BigDecimal;
import java.time.Instant;
import java.util.List;

public record CreditoResponse(BigDecimal saldo, List<Movimento> movimentos) {

    public record Movimento(BigDecimal valor, String descricao, Instant data) {
    }
}
