package com.barber.backend.security;

import com.barber.backend.entity.Papel;
import com.barber.backend.tenant.TenantContext;
import jakarta.servlet.FilterChain;
import jakarta.servlet.ServletException;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.http.HttpHeaders;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.web.filter.OncePerRequestFilter;

import java.io.IOException;
import java.util.List;

/**
 * Roda em TODA requisição, antes dos controllers:
 *  1. lê o cabeçalho "Authorization: Bearer <token>";
 *  2. se o token for válido, diz ao Spring quem está logado e qual o papel;
 *  3. define a barbearia atual a partir do token (nunca do que o front manda).
 *
 * Não é um @Component de propósito: é criado no SecurityConfig, para não rodar duas vezes.
 */
public class JwtAuthFilter extends OncePerRequestFilter {

    private static final String PREFIXO = "Bearer ";

    private final JwtService jwtService;

    public JwtAuthFilter(JwtService jwtService) {
        this.jwtService = jwtService;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

        try {
            if (header != null && header.startsWith(PREFIXO)) {
                jwtService.lerToken(header.substring(PREFIXO.length())).ifPresent(usuario -> {
                    var auth = new UsernamePasswordAuthenticationToken(
                            usuario,
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + usuario.papel().name()))
                    );
                    SecurityContextHolder.getContext().setAuthentication(auth);

                    if (usuario.papel() != Papel.SUPER_ADMIN) {
                        TenantContext.set(usuario.barbeariaId());
                    }
                });
            }
            chain.doFilter(request, response);
        } finally {
            // A thread volta para o "pool" e atende outra pessoa depois: precisa limpar.
            TenantContext.clear();
            SecurityContextHolder.clearContext();
        }
    }
}
