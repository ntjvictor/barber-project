package com.barber.backend.service;

import com.barber.backend.entity.Barbearia;
import com.barber.backend.entity.PasswordResetToken;
import com.barber.backend.exception.ApiException;
import com.barber.backend.repository.PasswordResetTokenRepository;
import com.barber.backend.repository.UserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.security.SecureRandom;
import java.time.Duration;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;
import java.util.Optional;

/**
 * "Esqueci minha senha".
 *
 * ⚠️ TEMPORÁRIO (Fase 1): ainda não enviamos e-mail. O link aparece no LOG do backend.
 * Na Fase 3 isto será trocado pelo envio de e-mail de verdade.
 */
@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final String frontendUrl;
    private final Duration validade;

    public PasswordResetService(UserRepository userRepository,
                                PasswordResetTokenRepository tokenRepository,
                                PasswordEncoder passwordEncoder,
                                @Value("${app.frontend-url}") String frontendUrl,
                                @Value("${app.password-reset.expiration-minutes}") long minutos) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.frontendUrl = frontendUrl.replaceAll("/+$", "");
        this.validade = Duration.ofMinutes(minutos);
    }

    /**
     * Cria um link de redefinição, se o e-mail existir nesta barbearia.
     * Devolve o código só para os testes automáticos; o controller NUNCA manda ele na resposta.
     */
    @Transactional
    public Optional<String> solicitar(Barbearia barbearia, String email) {
        AuthService.exigirBarbeariaAtual(barbearia);

        return userRepository.findByEmail(Normalizar.email(email)).map(user -> {
            String codigo = gerarCodigo();

            PasswordResetToken t = new PasswordResetToken();
            t.setBarbeariaId(barbearia.getId());
            t.setUserId(user.getId());
            t.setTokenHash(sha256(codigo));
            t.setExpiraEm(Instant.now().plus(validade));
            tokenRepository.save(t);

            String link = frontendUrl + "/" + barbearia.getSlug() + "/redefinir-senha?token=" + codigo;
            log.warn("[E-MAIL AINDA NÃO CONFIGURADO] Link de nova senha para {}: {}", user.getEmail(), link);
            return codigo;
        });
    }

    @Transactional
    public void redefinir(Barbearia barbearia, String codigo, String novaSenha) {
        AuthService.exigirBarbeariaAtual(barbearia);

        ApiException invalido = ApiException.invalido("Link inválido ou expirado. Peça um novo.");

        PasswordResetToken t = tokenRepository.findByTokenHash(sha256(codigo)).orElseThrow(() -> invalido);
        if (t.getUsadoEm() != null || t.getExpiraEm().isBefore(Instant.now())) {
            throw invalido;
        }

        var user = userRepository.findById(t.getUserId()).orElseThrow(() -> invalido);
        user.setPassword(passwordEncoder.encode(novaSenha));
        t.setUsadoEm(Instant.now());
    }

    private static String gerarCodigo() {
        byte[] bytes = new byte[32];
        RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private static String sha256(String texto) {
        try {
            byte[] hash = MessageDigest.getInstance("SHA-256").digest(texto.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(hash);
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }
}
