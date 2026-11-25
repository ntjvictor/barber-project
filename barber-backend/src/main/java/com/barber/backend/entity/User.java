package com.barber.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.ColumnDefault;
import org.hibernate.annotations.CreationTimestamp;
import org.hibernate.annotations.TenantId;

import java.math.BigDecimal;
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
public class User implements PertenceABarbearia {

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

    /** Só para BARBEIRO: % do valor do serviço que fica com ele (ex.: 40.00). */
    @Column(precision = 5, scale = 2)
    private BigDecimal comissaoPercentual;

    /** Conta desativada não consegue entrar (usado para barbeiros que saíram). */
    @ColumnDefault("true")
    @Column(nullable = false)
    private boolean ativo = true;

    /** Barbeiro removido pelo dono: some das listas, mas o histórico (agenda, financeiro) continua. */
    @ColumnDefault("false")
    @Column(nullable = false)
    private boolean removido = false;

    /** Foto de quem atende (barbeiro, ou dono que atende), enviada pelo dono no painel. */
    @Column(length = 300)
    private String fotoUrl;

    /** Só para DONO: se ele também corta cabelo e aparece para o cliente escolher. */
    @ColumnDefault("false")
    @Column(nullable = false)
    private boolean atendeClientes = false;

    /** Barbeiro ativo sempre atende; o dono só se marcou "atendeClientes". */
    public boolean isProfissional() {
        return ativo && (papel == Papel.BARBEIRO || (papel == Papel.DONO && atendeClientes));
    }

    /** Id deste cliente no Asaas (criado na primeira vez que ele paga online). */
    @Column(length = 40)
    private String asaasCustomerId;

    /** Quando a pessoa aceitou os Termos de Uso e a Política de Privacidade (no cadastro). */
    private Instant termosAceitosEm;

    /** Senhas erradas seguidas. Volta a 0 quando a pessoa entra certo ou troca a senha. */
    @ColumnDefault("0")
    @Column(nullable = false)
    private int tentativasFalhas = 0;

    /** Preenchido quando a conta foi bloqueada por excesso de senhas erradas (suspeita de invasão). */
    private Instant bloqueadoEm;

    public boolean isBloqueado() {
        return bloqueadoEm != null;
    }

    /**
     * Logins (tokens) criados ANTES deste momento deixam de valer.
     * Muda quando a conta é bloqueada ou a senha é trocada: quem estava logado (inclusive um invasor) cai na hora.
     */
    private Instant sessoesValidasDesde;

    /** Bloqueia por suspeita de invasão e derruba todos os logins abertos. */
    public void bloquear() {
        this.bloqueadoEm = Instant.now();
        this.sessoesValidasDesde = this.bloqueadoEm;
    }

    /** Senha nova = conta liberada de novo, e os logins antigos (com a senha velha) caem. */
    public void trocarSenha(String hash) {
        this.password = hash;
        this.tentativasFalhas = 0;
        this.bloqueadoEm = null;
        this.sessoesValidasDesde = Instant.now();
    }

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant criadoEm;
}
