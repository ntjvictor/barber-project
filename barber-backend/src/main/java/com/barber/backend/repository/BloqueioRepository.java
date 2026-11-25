package com.barber.backend.repository;

import com.barber.backend.entity.Bloqueio;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDateTime;
import java.util.List;

public interface BloqueioRepository extends JpaRepository<Bloqueio, Long> {

    /** Bloqueios que ainda não terminaram, do mais próximo ao mais distante. */
    List<Bloqueio> findByFimAfterOrderByInicioAsc(LocalDateTime agora);

    void deleteByBarbeiroId(Long barbeiroId);

    /** Bloqueios que encostam no período [inicio, fim). */
    List<Bloqueio> findByInicioLessThanAndFimGreaterThan(LocalDateTime fim, LocalDateTime inicio);
}
