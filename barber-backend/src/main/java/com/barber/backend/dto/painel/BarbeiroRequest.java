package com.barber.backend.dto.painel;

import jakarta.validation.constraints.*;
import org.hibernate.validator.constraints.br.CPF;

import java.math.BigDecimal;

/** Cadastro/edição de barbeiro pelo dono. A senha é obrigatória só ao criar. */
public record BarbeiroRequest(
        @NotBlank(message = "Informe o nome.")
        @Size(max = 120, message = "Nome muito longo.")
        String name,

        @NotBlank(message = "Informe o e-mail.")
        @Email(message = "E-mail inválido.")
        @Size(max = 160, message = "E-mail muito longo.")
        String email,

        @CPF(message = "CPF inválido.")
        String cpf,

        @Size(max = 20, message = "Telefone muito longo.")
        String phone,

        @NotNull(message = "Informe a comissão.")
        @DecimalMin(value = "0.00", message = "A comissão vai de 0% a 100%.")
        @DecimalMax(value = "100.00", message = "A comissão vai de 0% a 100%.")
        @Digits(integer = 3, fraction = 2, message = "Comissão inválida.")
        BigDecimal comissaoPercentual,

        @Size(min = 8, max = 72, message = "A senha precisa ter de 8 a 72 caracteres.")
        String password,

        Boolean ativo,

        /** Foto enviada pelo upload do painel (vazio = sem foto). */
        String fotoUrl
) {
}
