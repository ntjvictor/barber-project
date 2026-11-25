package com.barber.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.TenantId;

import java.time.LocalDateTime;

/**
 * Período sem atendimento: folga, feriado ou bloqueio.
 * barbeiroId vazio = vale para a barbearia toda.
 */
@Entity
@Table(name = "bloqueios")
@Getter
@Setter
@NoArgsConstructor
public class Bloqueio implements PertenceABarbearia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "barbearia_id", nullable = false, updatable = false)
    private Long barbeariaId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private TipoBloqueio tipo;

    private Long barbeiroId;

    @Column(nullable = false)
    private LocalDateTime inicio;

    /** Fim exclusivo: um dia inteiro vai de 00:00 até 00:00 do dia seguinte. */
    @Column(nullable = false)
    private LocalDateTime fim;

    @Column(length = 120)
    private String motivo;
}
