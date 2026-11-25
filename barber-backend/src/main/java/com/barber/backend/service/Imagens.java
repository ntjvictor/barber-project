package com.barber.backend.service;

import com.barber.backend.exception.ApiException;

import java.util.regex.Pattern;

/** Confere que uma imagem veio do nosso upload e é da barbearia certa (ninguém usa link de fora). */
public final class Imagens {

    private static final Pattern ARQUIVO = Pattern.compile("^/uploads/(\\d+)/[a-f0-9\\-]{36}\\.(jpg|png|webp)$");

    private Imagens() {
    }

    /** Devolve a url limpa (ou null se veio vazia). Lança 400 se não for uma imagem válida desta barbearia. */
    public static String validar(String url, Long barbeariaId) {
        String u = Normalizar.texto(url);
        if (u == null) return null;
        var m = ARQUIVO.matcher(u);
        if (!m.matches() || !m.group(1).equals(String.valueOf(barbeariaId))) {
            throw ApiException.invalido("Imagem inválida. Envie a imagem pelo botão de upload.");
        }
        return u;
    }
}
