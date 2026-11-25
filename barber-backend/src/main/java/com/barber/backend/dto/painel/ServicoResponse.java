package com.barber.backend.dto.painel;

import com.barber.backend.entity.Servico;

import java.math.BigDecimal;

public record ServicoResponse(Long id, String nome, String descricao, BigDecimal preco, int duracaoMinutos, boolean ativo) {

    public static ServicoResponse de(Servico s) {
        return new ServicoResponse(s.getId(), s.getNome(), s.getDescricao(), s.getPreco(), s.getDuracaoMinutos(), s.isAtivo());
    }
}
