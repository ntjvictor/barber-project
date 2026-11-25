package com.barber.backend.dto.painel;

import jakarta.validation.constraints.*;

import java.math.BigDecimal;

public record ServicoRequest(
        @NotBlank(message = "Informe o nome do serviço.")
        @Size(max = 80, message = "Nome muito longo.")
        String nome,

        @Size(max = 300, message = "Descrição muito longa.")
        String descricao,

        @NotNull(message = "Informe o preço.")
        @DecimalMin(value = "0.00", message = "O preço não pode ser negativo.")
        @Digits(integer = 6, fraction = 2, message = "Preço inválido.")
        BigDecimal preco,

        @NotNull(message = "Informe a duração.")
        @Min(value = 5, message = "A duração mínima é 5 minutos.")
        @Max(value = 480, message = "A duração máxima é 8 horas.")
        Integer duracaoMinutos,

        Boolean ativo
) {
}
