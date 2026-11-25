package com.barber.backend.dto.promo;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;
import java.util.Set;

public record PlanoRequest(
        @NotBlank(message = "Dê um nome ao plano.")
        @Size(max = 80, message = "Nome muito longo.")
        String nome,

        @Size(max = 300, message = "Descrição muito longa.")
        String descricao,

        @NotNull(message = "Informe o preço mensal.")
        @DecimalMin(value = "5.00", message = "O preço mínimo é R$ 5,00.")
        @Digits(integer = 6, fraction = 2, message = "Preço inválido.")
        BigDecimal preco,

        /** Vazio = ilimitado. */
        @Min(value = 1, message = "Use pelo menos 1 por mês (ou deixe vazio para ilimitado).")
        @Max(value = 60, message = "Máximo de 60 por mês.")
        Integer usosPorMes,

        @NotEmpty(message = "Escolha pelo menos um serviço do plano.")
        Set<Long> servicoIds,

        Boolean ativo
) {
}
