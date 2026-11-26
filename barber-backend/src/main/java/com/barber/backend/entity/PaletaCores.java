package com.barber.backend.entity;

/**
 * Paleta de cores do site da barbearia (o dono escolhe em Painel → Barbearia).
 * As cores completas ficam no front: barber-project/src/services/paletas.js.
 * Aqui só as duas que o backend precisa para o app instalável (ícone e cor da barra do celular).
 * Se mudar uma cor escura/clara lá, mude aqui também.
 */
public enum PaletaCores {
    CLASSICO("#0a0a0a", "#f2f1ee"),
    NAVALHA("#0e0d0b", "#f3ead8"),
    VINTAGE("#3a271c", "#f4ead6"),
    URBANO("#1e2023", "#f2f2f2"),
    VERDE_GARRAFA("#1b3a2e", "#f1ead9"),
    AZUL_PETROLEO("#10303b", "#eef3f4");

    /** Cor escura (fundo do topo): vira a cor do ícone e da barra do celular. */
    private final String corEscura;
    /** Cor clara do texto sobre o escuro: vira a letra do ícone quando não há logo. */
    private final String corClara;

    PaletaCores(String corEscura, String corClara) {
        this.corEscura = corEscura;
        this.corClara = corClara;
    }

    public String getCorEscura() {
        return corEscura;
    }

    public String getCorClara() {
        return corClara;
    }
}
