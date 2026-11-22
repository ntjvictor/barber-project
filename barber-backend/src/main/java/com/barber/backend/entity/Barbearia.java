package com.barber.backend.entity;

import jakarta.persistence.*;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.CreationTimestamp;

import java.time.Instant;

/**
 * Uma barbearia cliente do SaaS.
 * Esta é a única tabela SEM barbearia_id: ela é a própria "dona" dos dados.
 */
@Entity
@Table(name = "barbearias")
@Getter
@Setter
@NoArgsConstructor
public class Barbearia {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, length = 120)
    private String nome;

    /** Endereço da barbearia no site, ex.: "barberclube" -> seusite.com/barberclube */
    @Column(nullable = false, unique = true, length = 40)
    private String slug;

    @Column(nullable = false)
    private boolean ativa = true;

    @CreationTimestamp
    @Column(nullable = false, updatable = false)
    private Instant criadaEm;

    public Barbearia(String nome, String slug) {
        this.nome = nome;
        this.slug = slug;
    }
}
