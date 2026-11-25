package com.barber.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/**
 * Dono do SaaS. Fica numa tabela separada porque não pertence a nenhuma barbearia.
 * É criado na inicialização a partir de app.superadmin.email / app.superadmin.password.
 */
@Entity
@Table(name = "super_admins")
@Getter
@Setter
@NoArgsConstructor
public class SuperAdmin {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String name;

    @Column(nullable = false, unique = true, length = 160)
    private String email;

    @Column(nullable = false)
    private String password;

    /** Senhas erradas seguidas (volta a 0 ao entrar certo ou ao terminar um bloqueio). */
    @org.hibernate.annotations.ColumnDefault("0")
    @Column(nullable = false)
    private int tentativasFalhas = 0;

    /** Bloqueado por segurança até este momento (5 senhas erradas seguidas). */
    private Instant bloqueadoAte;

    /** Logins criados antes disto não valem mais (derruba sessões abertas num bloqueio). */
    private Instant sessoesValidasDesde;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant criadoEm;
}
