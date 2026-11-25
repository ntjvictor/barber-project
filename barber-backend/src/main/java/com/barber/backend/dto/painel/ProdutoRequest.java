package com.barber.backend.dto.painel;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record ProdutoRequest(
        @NotBlank(message = "Informe o nome do produto.")
        @Size(max = 80, message = "Nome muito longo.")
        String nome,

        @Size(max = 300, message = "Descrição muito longa.")
        String descricao,

        @NotNull(message = "Informe o preço.")
        @DecimalMin(value = "0.00", message = "O preço não pode ser negativo.")
        @Digits(integer = 6, fraction = 2, message = "Preço inválido.")
        BigDecimal preco,

        @Min(value = 0, message = "O estoque não pode ser negativo.")
        Integer estoque,

        Boolean ativo
) {
}
