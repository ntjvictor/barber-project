package com.barber.backend.security;

import com.barber.backend.exception.ApiException;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

import javax.crypto.Cipher;
import javax.crypto.spec.GCMParameterSpec;
import javax.crypto.spec.SecretKeySpec;
import java.nio.ByteBuffer;
import java.nio.charset.StandardCharsets;
import java.security.GeneralSecurityException;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.util.Base64;
import java.util.HexFormat;

/**
 * Cofre para segredos guardados no banco (ex.: a chave Asaas de cada barbearia).
 *
 * Usa AES-256-GCM: mesmo quem tiver uma cópia do banco não consegue ler a chave
 * sem a "chave mestra" (app.crypto.chave), que fica só no servidor (local.properties / variável de ambiente).
 */
@Component
public class Cripto {

    private static final SecureRandom RANDOM = new SecureRandom();
    private static final String PREFIXO = "v1:";

    private final SecretKeySpec chave;

    public Cripto(@Value("${app.crypto.chave:}") String chaveBase64) {
        SecretKeySpec k = null;
        if (chaveBase64 != null && !chaveBase64.isBlank()) {
            byte[] bytes = Base64.getDecoder().decode(chaveBase64.trim());
            if (bytes.length != 32) {
                throw new IllegalStateException("app.crypto.chave precisa ter 32 bytes em Base64 (gere com: openssl rand -base64 32)");
            }
            k = new SecretKeySpec(bytes, "AES");
        }
        this.chave = k;
    }

    public boolean configurado() {
        return chave != null;
    }

    public String cifrar(String texto) {
        exigirChave();
        try {
            byte[] iv = new byte[12];
            RANDOM.nextBytes(iv);
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.ENCRYPT_MODE, chave, new GCMParameterSpec(128, iv));
            byte[] cifrado = c.doFinal(texto.getBytes(StandardCharsets.UTF_8));
            return PREFIXO + Base64.getEncoder().encodeToString(
                    ByteBuffer.allocate(iv.length + cifrado.length).put(iv).put(cifrado).array());
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Falha ao cifrar", e);
        }
    }

    public String decifrar(String guardado) {
        exigirChave();
        if (guardado == null || !guardado.startsWith(PREFIXO)) {
            throw new IllegalStateException("Valor cifrado em formato desconhecido");
        }
        try {
            byte[] tudo = Base64.getDecoder().decode(guardado.substring(PREFIXO.length()));
            Cipher c = Cipher.getInstance("AES/GCM/NoPadding");
            c.init(Cipher.DECRYPT_MODE, chave, new GCMParameterSpec(128, tudo, 0, 12));
            return new String(c.doFinal(tudo, 12, tudo.length - 12), StandardCharsets.UTF_8);
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException("Não foi possível decifrar (a chave mestra mudou?)", e);
        }
    }

    /** Token aleatório (para webhooks etc.), 48 caracteres seguros para URL/cabeçalho. */
    public static String tokenAleatorio() {
        byte[] b = new byte[36];
        RANDOM.nextBytes(b);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(b);
    }

    public static String sha256(String texto) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8)));
        } catch (GeneralSecurityException e) {
            throw new IllegalStateException(e);
        }
    }

    private void exigirChave() {
        if (chave == null) {
            throw new ApiException(HttpStatus.SERVICE_UNAVAILABLE,
                    "O servidor ainda não tem a chave de criptografia configurada (app.crypto.chave).");
        }
    }
}
