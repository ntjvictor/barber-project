package com.barber.backend.dto;

import jakarta.validation.Valid;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.br.CPF;

/** Super admin cadastrando uma barbearia nova junto com o dono dela. */
public record NovaBarbeariaRequest(
        @NotBlank(message = "Informe o nome da barbearia.")
        @Size(max = 120, message = "Nome muito longo.")
        String nome,

        @NotBlank(message = "Informe o endereço (slug).")
        @Size(min = 3, max = 40, message = "O endereço precisa ter de 3 a 40 caracteres.")
        @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$",
                message = "Use só letras minúsculas, números e hífen. Ex.: barber-clube")
        String slug,

        @NotNull(message = "Informe os dados do dono.")
        @Valid
        Dono dono
) {
    public record Dono(
            @NotBlank(message = "Informe o nome do dono.")
            @Size(max = 120, message = "Nome muito longo.")
            String name,

            @NotBlank(message = "Informe o e-mail do dono.")
            @Email(message = "E-mail do dono inválido.")
            String email,

            @CPF(message = "CPF do dono inválido.")
            String cpf,

            @Size(max = 20, message = "Telefone muito longo.")
            String phone,

            @NotBlank(message = "Informe a senha do dono.")
            @Size(min = 8, max = 72, message = "A senha precisa ter de 8 a 72 caracteres.")
            String password
    ) {
    }
}
