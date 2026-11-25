package com.barber.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.TenantId;

import java.math.BigDecimal;
import java.time.LocalDate;

/** Venda de produto no balcão. Desconta do estoque e entra no faturamento. */
@Entity
@Table(name = "vendas_produtos", indexes = @Index(name = "ix_venda_data", columnList = "barbearia_id, data"))
@Getter
@Setter
@NoArgsConstructor
public class VendaProduto implements PertenceABarbearia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "barbearia_id", nullable = false, updatable = false)
    private Long barbeariaId;

    @Column(nullable = false)
    private Long produtoId;

    @Column(nullable = false, length = 80)
    private String produtoNome;

    @Column(nullable = false)
    private int quantidade;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal valorUnitario;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal total;

    @Column(nullable = false)
    private LocalDate data;

    /** Quem vendeu (opcional), para aparecer no desempenho do barbeiro. */
    private Long barbeiroId;
}
