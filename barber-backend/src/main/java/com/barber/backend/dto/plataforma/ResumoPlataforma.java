package com.barber.backend.dto.plataforma;

import java.math.BigDecimal;
import java.util.List;

/** Tela inicial do super admin: números gerais + a lista de barbearias. */
public record ResumoPlataforma(
        long total,
        long pendentes,
        long ativas,
        long suspensas,
        long ativasSemPlano,
        /** Soma do preço do plano das barbearias ATIVAS (quanto você deveria receber por mês). */
        BigDecimal receitaMensal,
        List<BarbeariaAdmin> barbearias
) {
}
