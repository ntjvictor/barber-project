package com.barber.backend.dto;

import jakarta.validation.constraints.NotBlank;

/** @param login e-mail OU CPF (com ou sem pontuação) */
public record LoginRequest(
        @NotBlank(message = "Informe o e-mail ou CPF.") String login,
        @NotBlank(message = "Informe a senha.") String password
) {
}
