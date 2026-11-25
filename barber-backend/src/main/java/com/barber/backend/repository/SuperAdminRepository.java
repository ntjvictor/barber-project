package com.barber.backend.repository;

import com.barber.backend.entity.SuperAdmin;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface SuperAdminRepository extends JpaRepository<SuperAdmin, Long> {

    Optional<SuperAdmin> findByEmail(String email);

    /** Situação para conferir cada requisição do super admin (leve). */
    @org.springframework.data.jpa.repository.Query(
            "select new com.barber.backend.repository.SuperAdminRepository$Sessao(a.bloqueadoAte, a.sessoesValidasDesde) from SuperAdmin a where a.id = :id")
    Optional<Sessao> sessao(@org.springframework.data.repository.query.Param("id") Long id);

    record Sessao(java.time.Instant bloqueadoAte, java.time.Instant sessoesValidasDesde) {
    }

    boolean existsByEmail(String email);
}
