package com.barber.backend.security;

import com.barber.backend.entity.Papel;
import io.jsonwebtoken.Claims;
import io.jsonwebtoken.JwtException;
import io.jsonwebtoken.Jwts;
import io.jsonwebtoken.security.Keys;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;

import java.nio.charset.StandardCharsets;
import java.security.Key;
import java.util.Date;
import java.util.Optional;

/**
 * Cria e lê os tokens de login (JWT).
 * O token carrega: id do usuário, papel e barbearia. É assinado com a chave secreta,
 * então o front não consegue alterar nada sem invalidar o token.
 */
@Service
public class JwtService {

    private static final String CLAIM_PAPEL = "papel";
    private static final String CLAIM_BARBEARIA = "bid";

    private final Key key;
    private final long expirationMs;

    // A chave vem da configuração (variável de ambiente JWT_SECRET em produção).
    // Assim os tokens continuam válidos quando o backend reinicia.
    /** Segredos proibidos: o placeholder de desenvolvimento que já esteve no código (público). */
    private static final String SEGREDO_PROIBIDO = "dev-only-troque-esta-chave-em-producao-0123456789";

    public JwtService(@Value("${app.jwt.secret:}") String secret,
                      @Value("${app.jwt.expiration-ms}") long expirationMs) {
        // O segredo assina TODOS os logins. Se for vazio, fraco ou um valor público conhecido,
        // qualquer um forja um token de super admin. Por isso o backend se recusa a ligar nesses casos.
        if (secret == null || secret.isBlank()) {
            throw new IllegalStateException(
                    "app.jwt.secret não definido. Gere um segredo aleatório e defina a variável de ambiente JWT_SECRET "
                            + "(ex.: no Linux/Mac: openssl rand -base64 48). No seu PC, coloque em local.properties como jwt.secret.");
        }
        if (secret.getBytes(StandardCharsets.UTF_8).length < 32) {
            throw new IllegalStateException("app.jwt.secret precisa ter pelo menos 32 caracteres.");
        }
        if (secret.strip().equals(SEGREDO_PROIBIDO) || secret.toLowerCase().contains("troque")) {
            throw new IllegalStateException(
                    "app.jwt.secret ainda é o valor de exemplo (inseguro e público). Defina um segredo próprio e aleatório.");
        }
        this.key = Keys.hmacShaKeyFor(secret.getBytes(StandardCharsets.UTF_8));
        this.expirationMs = expirationMs;
    }

    public String gerarToken(AuthUser usuario) {
        var builder = Jwts.builder()
                .setSubject(String.valueOf(usuario.userId()))
                .claim(CLAIM_PAPEL, usuario.papel().name())
                .setIssuedAt(new Date())
                .setExpiration(new Date(System.currentTimeMillis() + expirationMs));
        if (usuario.barbeariaId() != null) {
            builder.claim(CLAIM_BARBEARIA, usuario.barbeariaId());
        }
        return builder.signWith(key).compact();
    }

    /** Usuário do token + quando o token foi criado (para derrubar logins antigos). */
    public record TokenLido(AuthUser usuario, java.time.Instant emitidoEm) {
    }

    public Optional<TokenLido> lerTokenComData(String token) {
        try {
            Claims claims = Jwts.parserBuilder().setSigningKey(key).build().parseClaimsJws(token).getBody();
            java.time.Instant emitido = claims.getIssuedAt() == null ? java.time.Instant.EPOCH : claims.getIssuedAt().toInstant();
            return lerToken(token).map(u -> new TokenLido(u, emitido));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }

    /** Devolve o usuário do token, ou vazio se o token for inválido, adulterado ou expirado. */
    public Optional<AuthUser> lerToken(String token) {
        try {
            Claims claims = Jwts.parserBuilder()
                    .setSigningKey(key)
                    .build()
                    .parseClaimsJws(token)
                    .getBody();

            Long userId = Long.valueOf(claims.getSubject());
            Papel papel = Papel.valueOf(claims.get(CLAIM_PAPEL, String.class));
            Number bid = claims.get(CLAIM_BARBEARIA, Number.class);
            Long barbeariaId = bid != null ? bid.longValue() : null;

            // Todo papel que não é SUPER_ADMIN precisa ter barbearia.
            if (papel != Papel.SUPER_ADMIN && barbeariaId == null) {
                return Optional.empty();
            }
            return Optional.of(new AuthUser(userId, papel, barbeariaId));
        } catch (JwtException | IllegalArgumentException e) {
            return Optional.empty();
        }
    }
}
