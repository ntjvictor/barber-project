package com.barber.backend.repository;

import com.barber.backend.entity.VendaProduto;
import org.springframework.data.jpa.repository.JpaRepository;

import java.time.LocalDate;
import java.util.List;

public interface VendaProdutoRepository extends JpaRepository<VendaProduto, Long> {

    List<VendaProduto> findByDataGreaterThanEqualAndDataLessThanOrderByDataDesc(LocalDate de, LocalDate ate);
}
