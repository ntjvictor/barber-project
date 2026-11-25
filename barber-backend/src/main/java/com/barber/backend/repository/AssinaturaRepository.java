package com.barber.backend.repository;

import com.barber.backend.entity.Assinatura;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface AssinaturaRepository extends JpaRepository<Assinatura, Long> {

    List<Assinatura> findByClienteIdOrderByCriadaEmDesc(Long clienteId);

    List<Assinatura> findAllByOrderByCriadaEmDesc();
}
