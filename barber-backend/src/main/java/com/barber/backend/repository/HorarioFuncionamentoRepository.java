package com.barber.backend.repository;

import com.barber.backend.entity.HorarioFuncionamento;
import org.springframework.data.jpa.repository.JpaRepository;

import java.util.List;

public interface HorarioFuncionamentoRepository extends JpaRepository<HorarioFuncionamento, Long> {

    List<HorarioFuncionamento> findAllByOrderByDiaSemanaAsc();
}
