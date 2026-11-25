package com.barber.backend.dto;

import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.br.CPF;

/** Cadastro de cliente pelo site da barbearia. */
public record RegisterRequest(
        @NotBlank(message = "Informe seu nome.")
        @Size(max = 120, message = "Nome muito longo.")
        String name,

        @NotBlank(message = "Informe seu e-mail.")
        @Email(message = "E-mail inválido.")
        @Size(max = 160, message = "E-mail muito longo.")
        String email,

        @NotBlank(message = "Informe seu CPF.")
        @CPF(message = "CPF inválido.")
        String cpf,

        @Size(max = 20, message = "Telefone muito longo.")
        String phone,

        @NotBlank(message = "Informe uma senha.")
        @Size(min = 8, max = 72, message = "A senha precisa ter de 8 a 72 caracteres.")
        String password,

        @jakarta.validation.constraints.AssertTrue(message = "Para criar a conta, aceite os Termos de Uso e a Política de Privacidade.")
        boolean aceitaTermos
) {
}
