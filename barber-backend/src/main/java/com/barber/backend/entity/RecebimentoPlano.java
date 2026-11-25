package com.barber.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.TenantId;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Uma mensalidade de plano que caiu (registrada pelo webhook do Asaas). */
@Entity
@Table(name = "recebimentos_planos")
@Getter
@Setter
@NoArgsConstructor
public class RecebimentoPlano implements PertenceABarbearia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "barbearia_id", nullable = false, updatable = false)
    private Long barbeariaId;

    @Column(nullable = false)
    private Long assinaturaId;

    @Column(nullable = false, length = 80)
    private String planoNome;

    /** Id da cobrança no Asaas: impede contar a mesma mensalidade duas vezes. */
    @Column(nullable = false, unique = true, length = 40)
    private String cobrancaId;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false)
    private LocalDate data;
}
