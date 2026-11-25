package com.barber.backend.dto.painel;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record SenhaRequest(
        @NotBlank(message = "Informe a nova senha.")
        @Size(min = 8, max = 72, message = "A senha precisa ter de 8 a 72 caracteres.")
        String password
) {
}
