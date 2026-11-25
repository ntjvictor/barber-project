package com.barber.backend.dto.painel;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

import java.time.Instant;

/** Situação da conta Asaas da barbearia, como aparece no painel. A chave em si NUNCA volta. */
public record ContaAsaasDto(
        boolean conectada,
        String titular,
        String email,
        /** O aviso automático de pagamento ficou configurado na conta dela? */
        boolean avisoConfigurado,
        Instant conectadaEm,
        /** "TESTE" (sandbox) ou "PRODUCAO" */
        String ambiente
) {
    public record Conectar(
            @NotBlank(message = "Cole a chave de API do Asaas.")
            @Size(max = 300, message = "Chave muito longa.")
            String apiKey,
            @NotBlank(message = "Digite sua senha para confirmar.")
            String senha
    ) {
    }

    public record Desconectar(
            @NotBlank(message = "Digite sua senha para confirmar.")
            String senha
    ) {
    }
}
