package com.barber.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.TenantId;

import java.time.Instant;

/**
 * Pessoa que usa o sistema dentro de UMA barbearia (dono, barbeiro ou cliente).
 * E-mail e CPF são únicos por barbearia: a mesma pessoa pode ter conta em duas barbearias.
 */
@Entity
@Table(name = "users", uniqueConstraints = {
        @UniqueConstraint(name = "uk_users_barbearia_email", columnNames = {"barbearia_id", "email"}),
        @UniqueConstraint(name = "uk_users_barbearia_cpf", columnNames = {"barbearia_id", "cpf"})
})
@Getter
@Setter
@NoArgsConstructor
public class User {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    /** Preenchido e filtrado automaticamente pelo Hibernate (ver TenantContext). */
    @TenantId
    @Column(name = "barbearia_id", nullable = false, updatable = false)
    private Long barbeariaId;

    @Column(nullable = false, length = 120)
    private String name;

    /** Sempre salvo em minúsculas. */
    @Column(nullable = false, length = 160)
    private String email;

    /** Só os 11 números. */
    @Column(length = 11)
    private String cpf;

    @Column(length = 20)
    private String phone;

    /** Hash BCrypt. Nunca sai da API. */
    @Column(nullable = false)
    private String password;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false, length = 20)
    private Papel papel;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant criadoEm;
}
