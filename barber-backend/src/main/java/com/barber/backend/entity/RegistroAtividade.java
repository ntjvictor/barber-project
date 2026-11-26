package com.barber.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.TenantId;

import java.math.BigDecimal;
import java.time.Instant;

/**
 * Uma linha do histórico de ações da barbearia (quem fez o quê, e quando).
 * Ninguém edita nem apaga pelo sistema (nem o dono): vale como registro. Some sozinho depois de 12 meses.
 */
@Entity
@Table(name = "registros_atividade", indexes = @Index(name = "ix_atividade_quando", columnList = "barbearia_id, quando"))
@Getter
@Setter
@NoArgsConstructor
public class RegistroAtividade implements PertenceABarbearia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "barbearia_id", nullable = false, updatable = false)
    private Long barbeariaId;

    @Column(nullable = false)
    private Instant quando;

    /** Quem fez (usuário da barbearia). */
    @Column(nullable = false)
    private Long autorId;

    @Column(nullable = false, length = 120)
    private String autorNome;

    /** DONO, BARBEIRO ou CLIENTE (no momento da ação). */
    @Column(nullable = false, length = 20)
    private String autorPapel;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 30)
    private TipoAtividade tipo;

    @Column(nullable = false, length = 400)
    private String descricao;

    private Long agendamentoId;

    @Column(precision = 10, scale = 2)
    private BigDecimal valor;

    /** Ação que mexe com dinheiro de um jeito que merece atenção (ex.: desfazer "pago"). Aparece em destaque. */
    @Column(nullable = false)
    private boolean risco;
}
