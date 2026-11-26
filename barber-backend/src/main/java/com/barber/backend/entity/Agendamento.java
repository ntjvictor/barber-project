package com.barber.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.TenantId;

import java.math.BigDecimal;
import java.time.Instant;
import java.time.LocalDateTime;

/**
 * Um horário marcado: cliente + barbeiro + serviço + início/fim.
 * Nome e preço do serviço são copiados no momento do agendamento, para o histórico
 * não mudar se o dono editar o serviço depois.
 */
@Entity
@Table(name = "agendamentos", indexes = {
        @Index(name = "ix_agendamento_barbeiro_inicio", columnList = "barbearia_id, barbeiro_id, inicio"),
        @Index(name = "ix_agendamento_cliente", columnList = "barbearia_id, cliente_id")
})
@Getter
@Setter
@NoArgsConstructor
public class Agendamento implements PertenceABarbearia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "barbearia_id", nullable = false, updatable = false)
    private Long barbeariaId;

    @Column(name = "cliente_id", nullable = false)
    private Long clienteId;

    @Column(name = "barbeiro_id", nullable = false)
    private Long barbeiroId;

    @Column(nullable = false)
    private Long servicoId;

    @Column(nullable = false, length = 80)
    private String servicoNome;

    @Column(nullable = false, precision = 10, scale = 2)
    private BigDecimal preco;

    /** Preço sem desconto (igual a "preco" quando não houve promoção). */
    @Column(precision = 10, scale = 2)
    private BigDecimal precoOriginal;

    /** Nome da promoção aplicada, se houve. */
    @Column(length = 80)
    private String promocaoNome;

    @Column(nullable = false)
    private LocalDateTime inicio;

    /** Fim exclusivo (início + duração do serviço). */
    @Column(nullable = false)
    private LocalDateTime fim;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 12)
    private StatusAgendamento status = StatusAgendamento.AGENDADO;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private FormaPagamento formaPagamento = FormaPagamento.PAGAR_NA_BARBEARIA;

    @Column(nullable = false)
    private boolean pago = false;

    private Instant pagoEm;

    private Instant canceladoEm;

    /**
     * O cliente limpou o histórico: some da "Minha conta" DELE.
     * Não apaga nada: o dono e o barbeiro continuam vendo (agenda, financeiro, comissões).
     */
    @Column(nullable = false)
    private boolean ocultoParaCliente = false;

    /** Cobrança no Asaas (só para pagamento online). */
    @Column(length = 40)
    private String cobrancaId;

    /** Página do Asaas onde o cliente paga (Pix ou cartão). */
    @Column(length = 300)
    private String linkPagamento;

    /** Para onde foi o valor pago quando cancelou: "CREDITO" ou "REEMBOLSO". */
    @Column(length = 10)
    private String destinoEstorno;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant criadoEm;
}
