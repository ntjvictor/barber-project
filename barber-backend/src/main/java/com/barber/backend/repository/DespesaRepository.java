package com.barber.backend.repository;

import com.barber.backend.entity.Despesa;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface DespesaRepository extends JpaRepository<Despesa, Long> {

    List<Despesa> findByDataGreaterThanEqualAndDataLessThanOrderByDataDesc(LocalDate de, LocalDate ate);
}
