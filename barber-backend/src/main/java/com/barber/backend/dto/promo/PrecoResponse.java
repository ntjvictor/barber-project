package com.barber.backend.dto.promo;

import java.math.BigDecimal;

/** Preço de um serviço num dia (já com a melhor promoção, se houver). */
public record PrecoResponse(BigDecimal precoOriginal, BigDecimal preco, Integer percentual, String promocaoNome) {
}
