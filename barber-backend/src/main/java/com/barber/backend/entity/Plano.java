package com.barber.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.TenantId;

import java.math.BigDecimal;
import java.util.HashSet;
import java.util.Set;

/** Plano mensal criado pelo dono (ex.: "4 cortes por mês por R$ 120"). */
@Entity
@Table(name = "planos")
@Getter
@Setter
@NoArgsConstructor
public class Plano implements PertenceABarbearia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "barbearia_id", nullable = false, updatable = false)
    private Long barbeariaId;

    @Column(nullable = false, length = 80)
    private String nome;

    @Column(length = 300)
    private String descricao;

    /** Valor cobrado todo mês. */
    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal preco;

    /** Quantos agendamentos por mês o plano cobre. Vazio = ilimitado. */
    private Integer usosPorMes;

    /** Serviços que o plano cobre. */
    @ElementCollection(fetch = FetchType.EAGER)
    @CollectionTable(name = "plano_servicos", joinColumns = @JoinColumn(name = "plano_id"))
    @Column(name = "servico_id", nullable = false)
    private Set<Long> servicoIds = new HashSet<>();

    /** Plano inativo não aceita novas assinaturas (quem já assina continua). */
    @Column(nullable = false)
    private boolean ativo = true;
}
