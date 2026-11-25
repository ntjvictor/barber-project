package com.barber.backend.repository;

import com.barber.backend.entity.Plano;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface PlanoRepository extends JpaRepository<Plano, Long> {

    List<Plano> findAllByOrderByPrecoAsc();

    List<Plano> findByAtivoTrueOrderByPrecoAsc();
}
