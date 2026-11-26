package com.barber.backend.dto.plataforma;

import jakarta.validation.Valid;
import jakarta.validation.constraints.AssertTrue;
import jakarta.validation.constraints.Email;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;
import jakarta.validation.constraints.Size;
import org.hibernate.validator.constraints.br.CPF;

/** A própria barbearia se cadastrando pelo link da plataforma (fica PENDENTE até o super admin aprovar). */
public record CadastroBarbeariaRequest(
        @NotBlank(message = "Informe o nome da barbearia.")
        @Size(max = 120, message = "Nome muito longo.")
        String nome,

        /** Opcional: vazio = o sistema cria sozinho a partir do nome ("Bar do Zé" -> "bar-do-ze"). */
        @Size(min = 3, max = 40, message = "O endereço precisa ter de 3 a 40 caracteres.")
        @Pattern(regexp = "^[a-z0-9]+(-[a-z0-9]+)*$",
                message = "Use só letras minúsculas, números e hífen. Ex.: barber-clube")
        String slug,

        @NotBlank(message = "Informe o WhatsApp da barbearia.")
        @Pattern(regexp = "^[0-9()+ -]{10,20}$", message = "WhatsApp inválido. Use DDD + número.")
        String whatsapp,

        @Size(max = 200, message = "Endereço muito longo.")
        String endereco,

        /** Domínio que gostaria de usar (opcional, só sugestão). Ex.: bardoze.com.br */
        @Size(max = 253, message = "Domínio muito longo.")
        String dominioDesejado,

        @NotNull(message = "Informe os seus dados.")
        @Valid
        Dono dono,

        @AssertTrue(message = "Para se cadastrar, aceite os Termos de Uso e a Política de Privacidade.")
        boolean aceitaTermos
) {
    public record Dono(
            @NotBlank(message = "Informe o seu nome.")
            @Size(max = 120, message = "Nome muito longo.")
            String name,

            @NotBlank(message = "Informe o seu e-mail.")
            @Email(message = "E-mail inválido.")
            @Size(max = 160, message = "E-mail muito longo.")
            String email,

            @NotBlank(message = "Informe o seu CPF.")
            @CPF(message = "CPF inválido.")
            String cpf,

            @NotBlank(message = "Informe o seu celular.")
            @Size(max = 20, message = "Celular muito longo.")
            String phone,

            @NotBlank(message = "Crie uma senha.")
            @Size(min = 8, max = 72, message = "A senha precisa ter de 8 a 72 caracteres.")
            String password
    ) {
    }
}
