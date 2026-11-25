package com.barber.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.TenantId;

import java.time.DayOfWeek;
import java.time.LocalTime;

/** Horário de um dia da semana. Cada barbearia tem 7 (segunda a domingo). */
@Entity
@Table(name = "horarios_funcionamento", uniqueConstraints =
        @UniqueConstraint(name = "uk_horario_barbearia_dia", columnNames = {"barbearia_id", "dia_semana"}))
@Getter
@Setter
@NoArgsConstructor
public class HorarioFuncionamento implements PertenceABarbearia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "barbearia_id", nullable = false, updatable = false)
    private Long barbeariaId;

    @Enumerated(EnumType.STRING)
    @Column(name = "dia_semana", nullable = false, length = 10)
    private DayOfWeek diaSemana;

    @Column(nullable = false)
    private boolean aberto;

    private LocalTime abre;
    private LocalTime fecha;

    /** Pausa opcional (ex.: almoço das 12:00 às 13:00). */
    private LocalTime pausaInicio;
    private LocalTime pausaFim;
}
