package com.barber.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;

public record ForgotPasswordRequest(
        @NotBlank(message = "Informe seu e-mail.")
        @Email(message = "E-mail inválido.")
        String email
) {
}
