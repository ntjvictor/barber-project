package com.barber.backend.dto;

import com.barber.backend.dto.agenda.ProfissionalResponse;
import com.barber.backend.dto.painel.HorarioDto;
import com.barber.backend.dto.painel.ServicoResponse;

import java.util.List;

/** Tudo que o site público de uma barbearia precisa (Home, agendamento...). */
public record BarbeariaPublica(
        String slug,
        String nome,
        String sobre,
        String endereco,
        String whatsapp,
        String telefone,
        String instagram,
        String email,
        String logoUrl,
        List<String> fotos,
        List<HorarioDto> horarios,
        List<ServicoResponse> servicos,
        List<ProfissionalResponse> profissionais,
        int prazoCancelamentoMinutos,
        com.barber.backend.entity.PoliticaCancelamentoPago politicaCancelamentoPago,
        List<com.barber.backend.dto.promo.PromocaoResponse> promocoes,
        /** O cliente pode pagar pelo site? */
        boolean pagamentoOnline,
        List<com.barber.backend.dto.promo.PlanoResponse> planos,
        /** Frase curta do topo da Home. */
        String apresentacao,
        /** Domínio próprio (ex.: bardoze.com). O site no endereço da plataforma redireciona para ele. */
        String dominio,
        /** Paleta de cores escolhida pelo dono (o front aplica as cores). */
        com.barber.backend.entity.PaletaCores paleta,
        /** Fundo do topo da Home (null = cor sólida da paleta). */
        String imagemTopoUrl,
        /** Fundo da tela de login (null = cor sólida da paleta). */
        String imagemLoginUrl,
        /** O site oferece "Instalar app"? Só no plano Mensal + App (ligado pelo super admin). */
        boolean appInstalavel
) {
}
