package com.barber.backend.service;

import com.barber.backend.entity.Barbearia;
import com.barber.backend.entity.Papel;
import com.barber.backend.entity.PasswordResetToken;
import com.barber.backend.entity.User;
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
 * O link vai por e-mail (EmailService). Sem SMTP configurado, aparece só no log do backend.
 */
@Service
public class PasswordResetService {

    private static final Logger log = LoggerFactory.getLogger(PasswordResetService.class);
    private static final SecureRandom RANDOM = new SecureRandom();

    private final UserRepository userRepository;
    private final PasswordResetTokenRepository tokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final LinksSite linksSite;
    private final Duration validade;
    private final EmailService emailService;

    public PasswordResetService(EmailService emailService,
                                UserRepository userRepository,
                                PasswordResetTokenRepository tokenRepository,
                                PasswordEncoder passwordEncoder,
                                LinksSite linksSite,
                                @Value("${app.password-reset.expiration-minutes}") long minutos) {
        this.userRepository = userRepository;
        this.tokenRepository = tokenRepository;
        this.passwordEncoder = passwordEncoder;
        this.linksSite = linksSite;
        this.validade = Duration.ofMinutes(minutos);
        this.emailService = emailService;
    }

    /**
     * Cria um link de redefinição, se o e-mail existir nesta barbearia.
     * Devolve o código só para os testes automáticos; o controller NUNCA manda ele na resposta.
     */
    @Transactional
    public Optional<String> solicitar(Barbearia barbearia, String email) {
        AuthService.exigirBarbeariaAtual(barbearia);

        // Barbeiro não troca a própria senha: quem define é o dono, pelo painel.
        return userRepository.findByEmail(Normalizar.email(email))
                .filter(user -> user.getPapel() != Papel.BARBEIRO && user.isAtivo())
                .map(user -> {
            String codigo = criarCodigo(barbearia, user);
            emailService.enviarRecuperacaoSenha(user.getEmail(), user.getName(), barbearia.getNome(),
                    link(barbearia, codigo), validade.toMinutes());
            return codigo;
        });
    }

    /** Cria um código de nova senha para esta pessoa (guardado só como hash). */
    @Transactional
    public String criarCodigo(Barbearia barbearia, User user) {
        String codigo = gerarCodigo();
        PasswordResetToken t = new PasswordResetToken();
        t.setBarbeariaId(barbearia.getId());
        t.setUserId(user.getId());
        t.setTokenHash(sha256(codigo));
        t.setExpiraEm(Instant.now().plus(validade));
        tokenRepository.save(t);
        return codigo;
    }

    public String link(Barbearia barbearia, String codigo) {
        // Com domínio próprio o link vai para bardoze.com/redefinir-senha; sem, para a plataforma.
        return linksSite.base(barbearia) + "/redefinir-senha?token=" + codigo;
    }

    public long validadeMinutos() {
        return validade.toMinutes();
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
        user.trocarSenha(passwordEncoder.encode(novaSenha));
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
