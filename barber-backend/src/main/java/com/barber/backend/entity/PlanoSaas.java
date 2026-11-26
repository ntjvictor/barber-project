package com.barber.backend.entity;

import java.math.BigDecimal;

/**
 * Plano que a barbearia paga para usar o SaaS (definido pelo super admin no painel da plataforma).
 * Os preços já incluem o domínio próprio, que é comprado pela plataforma.
 *
 * O código "UNICO" ficou do tempo em que só havia um plano (é o valor salvo no banco): é o Mensal.
 */
public enum PlanoSaas {
    UNICO("Mensal", new BigDecimal("129.90"), false),
    /** Tudo do Mensal + o site vira app instalável no celular (PWA). */
    MENSAL_APP("Mensal + App", new BigDecimal("159.90"), true);

    private final String nome;
    private final BigDecimal precoMensal;
    private final boolean incluiApp;

    PlanoSaas(String nome, BigDecimal precoMensal, boolean incluiApp) {
        this.nome = nome;
        this.precoMensal = precoMensal;
        this.incluiApp = incluiApp;
    }

    public String getNome() {
        return nome;
    }

    public BigDecimal getPrecoMensal() {
        return precoMensal;
    }

    public boolean isIncluiApp() {
        return incluiApp;
    }
}
