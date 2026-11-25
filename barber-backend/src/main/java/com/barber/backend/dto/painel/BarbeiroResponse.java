package com.barber.backend.dto.painel;

import com.barber.backend.entity.User;

import java.math.BigDecimal;

public record BarbeiroResponse(Long id, String name, String email, String phone,
                               BigDecimal comissaoPercentual, boolean ativo, String fotoUrl) {

    public static BarbeiroResponse de(User u) {
        return new BarbeiroResponse(u.getId(), u.getName(), u.getEmail(), u.getPhone(),
                u.getComissaoPercentual(), u.isAtivo(), u.getFotoUrl());
    }
}
