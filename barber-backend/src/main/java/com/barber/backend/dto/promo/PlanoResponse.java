package com.barber.backend.dto.promo;

import java.math.BigDecimal;
import java.util.List;

public record PlanoResponse(Long id, String nome, String descricao, BigDecimal preco, Integer usosPorMes,
                            List<Long> servicoIds, List<String> servicoNomes, boolean ativo) {
}
