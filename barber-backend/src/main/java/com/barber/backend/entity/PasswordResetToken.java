package com.barber.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.TenantId;

import java.time.Instant;

/**
 * Pedido de "esqueci minha senha".
 * Guardamos só o HASH do código: se alguém ler o banco, não consegue usar o link.
 */
@Entity
@Table(name = "password_reset_tokens")
@Getter
@Setter
@NoArgsConstructor
public class PasswordResetToken implements PertenceABarbearia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @TenantId
    @Column(name = "barbearia_id", nullable = false, updatable = false)
    private Long barbeariaId;

    @Column(nullable = false)
    private Long userId;

    /** SHA-256 do código enviado no link, em hexadecimal. */
    @Column(nullable = false, unique = true, length = 64)
    private String tokenHash;

    @Column(nullable = false)
    private Instant expiraEm;

    /** Preenchido quando o link é usado (cada link vale uma vez só). */
    private Instant usadoEm;
}
