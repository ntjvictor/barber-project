package com.barber.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.TenantId;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDate;

/** Um cliente assinando um plano. A cobrança mensal é feita pelo Asaas. */
@Entity
@Table(name = "assinaturas", indexes = @Index(name = "ix_assinatura_cliente", columnList = "barbearia_id, cliente_id"))
@Getter
@Setter
@NoArgsConstructor
public class Assinatura implements PertenceABarbearia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "barbearia_id", nullable = false, updatable = false)
    private Long barbeariaId;

    @Column(name = "cliente_id", nullable = false)
    private Long clienteId;

    @Column(nullable = false)
    private Long planoId;

    @Column(nullable = false, length = 80)
    private String planoNome;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal preco;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 10)
    private StatusAssinatura status = StatusAssinatura.PENDENTE;

    /** Último dia coberto pelos pagamentos já feitos. */
    private LocalDate validaAte;

    @Column(length = 40)
    private String asaasAssinaturaId;

    /** Página do Asaas para pagar a primeira mensalidade (enquanto PENDENTE). */
    @Column(length = 300)
    private String linkPagamento;

    private Instant canceladaEm;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant criadaEm;

    /** Pode usar o plano num atendimento deste dia? */
    public boolean cobre(LocalDate dia) {
        boolean statusOk = status == StatusAssinatura.ATIVA || status == StatusAssinatura.CANCELADA;
        return statusOk && validaAte != null && !dia.isAfter(validaAte);
    }
}
