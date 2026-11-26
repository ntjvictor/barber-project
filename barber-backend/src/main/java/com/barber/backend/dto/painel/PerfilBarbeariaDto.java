package com.barber.backend.dto.painel;

import com.barber.backend.entity.Barbearia;
import jakarta.validation.constraints.*;

import java.util.List;

/** Dados da barbearia que aparecem na Home. Usado para ler e para salvar. */
public record PerfilBarbeariaDto(
        String slug,

        @NotBlank(message = "Informe o nome da barbearia.")
        @Size(max = 120, message = "Nome muito longo.")
        String nome,

        @Size(max = 2000, message = "O texto \"sobre\" pode ter até 2000 caracteres.")
        String sobre,

        @Size(max = 200, message = "Endereço muito longo.")
        String endereco,

        @Size(max = 20, message = "WhatsApp inválido.")
        String whatsapp,

        @Size(max = 20, message = "Telefone inválido.")
        String telefone,

        @Size(max = 60, message = "Instagram inválido.")
        String instagram,

        @Email(message = "E-mail inválido.")
        @Size(max = 160, message = "E-mail muito longo.")
        String email,

        String logoUrl,

        @Size(max = 4, message = "Use no máximo 4 fotos.")
        List<String> fotos,

        @NotNull(message = "Informe o prazo de cancelamento.")
        @Min(value = 0, message = "Prazo inválido.")
        @Max(value = 10080, message = "O prazo máximo é de 7 dias.")
        Integer prazoCancelamentoMinutos,

        /** Vazio = mantém o atual. */
        @Min(value = 5, message = "Intervalo inválido.")
        @Max(value = 120, message = "Intervalo inválido.")
        Integer intervaloAgendaMinutos,

        /** Vazio = mantém a atual. */
        com.barber.backend.entity.PoliticaCancelamentoPago politicaCancelamentoPago,

        /** Vazio = mantém o atual. */
        Boolean aceitaPagamentoOnline,

        @Size(max = 240, message = "A apresentação pode ter até 240 caracteres.")
        String apresentacao,

        /** Paleta de cores do site. Vazio = mantém a atual. */
        com.barber.backend.entity.PaletaCores paleta,

        /** Fundo do topo da Home. Vazio = cor sólida da paleta. */
        String imagemTopoUrl,

        /** Fundo da tela de login. Vazio = cor sólida da paleta. */
        String imagemLoginUrl
) {
    public static PerfilBarbeariaDto de(Barbearia b) {
        return new PerfilBarbeariaDto(b.getSlug(), b.getNome(), b.getSobre(), b.getEndereco(), b.getWhatsapp(),
                b.getTelefone(), b.getInstagram(), b.getEmail(), b.getLogoUrl(), List.copyOf(b.getFotos()),
                b.getPrazoCancelamentoMinutos(), b.getIntervaloAgendaMinutos(), b.getPoliticaCancelamentoPago(), b.isAceitaPagamentoOnline(), b.getApresentacao(),
                b.getPaleta(), b.getImagemTopoUrl(), b.getImagemLoginUrl());
    }
}
