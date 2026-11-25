package com.barber.backend.service;

import com.barber.backend.entity.PertenceABarbearia;
import com.barber.backend.exception.ApiException;
import com.barber.backend.tenant.TenantContext;
import org.springframework.data.jpa.repository.JpaRepository;

/** Ajudante para buscar um registro por id SÓ se ele for da barbearia atual. */
public final class Registros {

    private Registros() {
    }

    /**
     * O @TenantId já filtra as consultas; esta conferência extra é uma segunda trava:
     * mesmo que alguém mande o id de um registro de outra barbearia, a resposta é "não encontrado".
     */
    public static <T extends PertenceABarbearia> T buscar(JpaRepository<T, Long> repo, Long id, String oQue) {
        return repo.findById(id)
                .filter(e -> e.getBarbeariaId().equals(TenantContext.get()))
                .orElseThrow(() -> ApiException.naoEncontrado(oQue + " não encontrado."));
    }
}
