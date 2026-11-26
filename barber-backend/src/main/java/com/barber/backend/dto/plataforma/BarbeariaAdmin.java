package com.barber.backend.dto.plataforma;

import com.barber.backend.entity.PlanoSaas;
import com.barber.backend.entity.SituacaoBarbearia;

import java.math.BigDecimal;
import java.time.Instant;

/** Uma barbearia vista pelo super admin, com o contato do dono e alguns números de uso. */
public record BarbeariaAdmin(
        Long id,
        String nome,
        String slug,
        SituacaoBarbearia situacao,
        PlanoSaas plano,
        String planoNome,
        BigDecimal precoMensal,
        Instant criadaEm,
        Instant situacaoAlteradaEm,
        String whatsapp,
        String endereco,
        /** Domínio próprio (null = ainda não tem). */
        String dominio,
        /** Domínio que a barbearia pediu no cadastro. */
        String dominioDesejado,
        /** Endereço do site agora (domínio próprio, ou o da plataforma como reserva). */
        String siteUrl,
        Dono dono,
        long barbeiros,
        long clientes,
        long agendamentos,
        boolean pagamentoOnline,
        /** Exclusão agendada para esta data (null = nada agendado). */
        Instant exclusaoAgendadaPara
) {
    public record Dono(String nome, String email, String telefone, String cpf) {
    }
}
