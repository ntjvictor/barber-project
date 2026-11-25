package com.barber.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.TenantId;

import java.math.BigDecimal;
import java.time.LocalDate;

/**
 * Saída de dinheiro da barbearia (aluguel, contas, compra de produtos...).
 * Compra de produto (produtoId + quantidade) também soma no estoque.
 */
@Entity
@Table(name = "despesas", indexes = @Index(name = "ix_despesa_data", columnList = "barbearia_id, data"))
@Getter
@Setter
@NoArgsConstructor
public class Despesa implements PertenceABarbearia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "barbearia_id", nullable = false, updatable = false)
    private Long barbeariaId;

    @Column(nullable = false, length = 120)
    private String descricao;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private CategoriaDespesa categoria;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal valor;

    @Column(nullable = false)
    private LocalDate data;

    private Long produtoId;

    private Integer quantidade;
}
