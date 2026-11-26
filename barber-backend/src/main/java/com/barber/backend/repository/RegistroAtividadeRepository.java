package com.barber.backend.repository;

import com.barber.backend.entity.RegistroAtividade;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.Instant;
import java.util.List;

/** Histórico de ações. Filtrado pela barbearia atual (@TenantId). */
public interface RegistroAtividadeRepository extends JpaRepository<RegistroAtividade, Long> {

    List<RegistroAtividade> findByQuandoGreaterThanEqualAndQuandoLessThanOrderByQuandoDesc(Instant de, Instant ate, Pageable limite);
}
