package com.barber.backend.repository;

import com.barber.backend.entity.Promocao;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface PromocaoRepository extends JpaRepository<Promocao, Long> {

    List<Promocao> findAllByOrderByInicioDesc();

    /** Ativas que ainda não terminaram. */
    List<Promocao> findByAtivaTrueAndFimGreaterThanEqualOrderByInicioAsc(LocalDate hoje);
}
