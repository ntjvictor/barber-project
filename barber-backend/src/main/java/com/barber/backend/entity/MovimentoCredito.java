package com.barber.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.TenantId;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Extrato de crédito do cliente na barbearia: entradas (+) e usos (−).
 * O saldo é a soma de todos os movimentos — nunca guardamos o saldo "solto",
 * assim dá para conferir de onde veio cada centavo.
 */
@Entity
@Table(name = "movimentos_credito", indexes = @Index(name = "ix_credito_cliente", columnList = "barbearia_id, cliente_id"))
@Getter
@Setter
@NoArgsConstructor
public class MovimentoCredito implements PertenceABarbearia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "barbearia_id", nullable = false, updatable = false)
    private Long barbeariaId;

    @Column(name = "cliente_id", nullable = false)
    private Long clienteId;

    /** Positivo = entrou crédito; negativo = usou crédito. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false, length = 160)
    private String descricao;

    private Long agendamentoId;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant criadoEm;
}
