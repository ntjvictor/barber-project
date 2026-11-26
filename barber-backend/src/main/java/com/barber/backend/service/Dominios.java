package com.barber.backend.service;

import com.barber.backend.exception.ApiException;

import java.net.IDN;
import java.util.Locale;
import java.util.regex.Pattern;

/** Ajuda com domínios próprios ("bardoze.com"). */
public final class Dominios {

    // Partes de 1 a 63 letras/números/hífen (sem hífen nas pontas) + final só com letras (com, br, localhost...).
    private static final Pattern VALIDO =
            Pattern.compile("^(?=.{4,253}$)([a-z0-9]([a-z0-9-]{0,61}[a-z0-9])?\\.)+[a-z]{2,63}$");

    private Dominios() {
    }

    /**
     * Deixa o domínio no formato guardado no banco: minúsculo, sem "https://", sem "www.", sem porta e sem caminho.
     * "HTTPS://www.BarDoZe.com/agendar" -> "bardoze.com". Vazio -> null.
     */
    public static String limpar(String bruto) {
        if (bruto == null) return null;
        String d = bruto.trim().toLowerCase(Locale.ROOT);
        d = d.replaceFirst("^[a-z]+://", "");
        int corte = indiceDoFim(d);
        if (corte >= 0) d = d.substring(0, corte);
        if (d.startsWith("www.")) d = d.substring(4);
        if (d.endsWith(".")) d = d.substring(0, d.length() - 1);
        if (d.isEmpty()) return null;
        try {
            d = IDN.toASCII(d); // "barbeariadojoão.com.br" -> "xn--..."
        } catch (IllegalArgumentException e) {
            return d; // o validar() recusa
        }
        return d;
    }

    /** limpar() + confere o formato. Vazio continua null (= sem domínio). */
    public static String validar(String bruto) {
        String d = limpar(bruto);
        if (d == null) return null;
        if (!VALIDO.matcher(d).matches()) {
            throw ApiException.invalido("Domínio inválido. Use só o endereço, ex.: bardoze.com.br");
        }
        return d;
    }

    private static int indiceDoFim(String d) {
        int fim = -1;
        for (char c : new char[]{'/', ':', '?', '#'}) {
            int i = d.indexOf(c);
            if (i >= 0 && (fim < 0 || i < fim)) fim = i;
        }
        return fim;
    }
}
