package com.barber.backend.service;

import java.util.Locale;

/** Deixa os dados num formato único antes de salvar ou buscar. */
public final class Normalizar {

    private Normalizar() {
    }

    /** " Ana@Email.com " -> "ana@email.com" */
    public static String email(String email) {
        return email == null ? null : email.trim().toLowerCase(Locale.ROOT);
    }

    /** "123.456.789-09" -> "12345678909" (ou null se vier vazio) */
    public static String cpf(String cpf) {
        if (cpf == null) {
            return null;
        }
        String numeros = cpf.replaceAll("\\D", "");
        return numeros.isEmpty() ? null : numeros;
    }

    public static String texto(String s) {
        if (s == null) {
            return null;
        }
        String t = s.trim();
        return t.isEmpty() ? null : t;
    }
}
