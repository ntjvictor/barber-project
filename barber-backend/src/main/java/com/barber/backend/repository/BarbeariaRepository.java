package com.barber.backend.repository;

import com.barber.backend.entity.Barbearia;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.Optional;

public interface BarbeariaRepository extends JpaRepository<Barbearia, Long> {

    Optional<Barbearia> findBySlug(String slug);

    boolean existsBySlug(String slug);

    java.util.List<Barbearia> findByAtivaTrue();

    /** Conferida a cada requisição logada: barbearia suspensa/pendente derruba o acesso ao painel. */
    boolean existsByIdAndAtivaTrue(Long id);

    Optional<Barbearia> findByDominio(String dominio);

    boolean existsByDominioAndAtivaTrue(String dominio);
}
