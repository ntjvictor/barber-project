package com.barber.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.TenantId;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.EnumSet;
import java.util.Set;

/**
 * Desconto em % criado pelo dono.
 * Vale para o DIA DO ATENDIMENTO: entre "inicio" e "fim" e, se diasSemana não estiver vazio,
 * só nesses dias da semana (ex.: "terça com 15% off").
 */
@Entity
@Table(name = "promocoes")
@Getter
@Setter
@NoArgsConstructor
public class Promocao implements PertenceABarbearia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "barbearia_id", nullable = false, updatable = false)
    private Long barbeariaId;

    @Column(nullable = false, length = 80)
    private String nome;

    /** De 1 a 90. */
    @Column(nullable = false)
    private int percentual;

    /** Vazio = todos os serviços. */
    private Long servicoId;

    @Column(nullable = false)
    private LocalDate inicio;

    @Column(nullable = false)
    private LocalDate fim;

    /** Vazio = todos os dias. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "promocao_dias", joinColumns = @JoinColumn(name = "promocao_id"))
    @Enumerated(EnumType.STRING)
    @Column(name = "dia_semana", length = 10, nullable = false)
    private Set<DayOfWeek> diasSemana = EnumSet.noneOf(DayOfWeek.class);

    @Column(nullable = false)
    private boolean ativa = true;

    /** Vale para este serviço neste dia? */
    public boolean valePara(Long servico, LocalDate dia) {
        return ativa
                && (servicoId == null || servicoId.equals(servico))
                && !dia.isBefore(inicio) && !dia.isAfter(fim)
                && (diasSemana.isEmpty() || diasSemana.contains(dia.getDayOfWeek()));
    }
}
