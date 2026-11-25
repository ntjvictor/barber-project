package com.barber.backend.repository;

import com.barber.backend.entity.MovimentoCredito;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.util.List;

public interface MovimentoCreditoRepository extends JpaRepository<MovimentoCredito, Long> {

    List<MovimentoCredito> findByClienteIdOrderByCriadoEmDesc(Long clienteId);

    @Query("select coalesce(sum(m.valor), 0) from MovimentoCredito m where m.clienteId = :clienteId")
    BigDecimal saldo(@Param("clienteId") Long clienteId);
}
