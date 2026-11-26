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
    private final com.barber.backend.repository.UserRepository userRepository;
    private final com.barber.backend.repository.SuperAdminRepository superAdminRepository;
    private final com.barber.backend.repository.BarbeariaRepository barbeariaRepository;

    public JwtAuthFilter(JwtService jwtService, com.barber.backend.repository.UserRepository userRepository,
                         com.barber.backend.repository.SuperAdminRepository superAdminRepository,
                         com.barber.backend.repository.BarbeariaRepository barbeariaRepository) {
        this.jwtService = jwtService;
        this.userRepository = userRepository;
        this.superAdminRepository = superAdminRepository;
        this.barbeariaRepository = barbeariaRepository;
    }

    @Override
    protected void doFilterInternal(HttpServletRequest request,
                                    HttpServletResponse response,
                                    FilterChain chain) throws ServletException, IOException {
        String header = request.getHeader(HttpHeaders.AUTHORIZATION);

        try {
            if (header != null && header.startsWith(PREFIXO)) {
                jwtService.lerTokenComData(header.substring(PREFIXO.length())).ifPresent(lido -> {
                    AuthUser usuario = lido.usuario();
                    if (usuario.papel() == Papel.SUPER_ADMIN && !sessaoSuperAdminValida(usuario.userId(), lido.emitidoEm())) {
                        return; // super admin bloqueado ou login anterior ao bloqueio: não vale mais
                    }
                    if (usuario.papel() != Papel.SUPER_ADMIN) {
                        TenantContext.set(usuario.barbeariaId());
                        // Conta bloqueada, desativada, ou login anterior a um bloqueio/troca de senha: não vale mais.
                        // Barbearia suspensa (ou ainda pendente) também derruba quem já estava logado.
                        if (!barbeariaRepository.existsByIdAndAtivaTrue(usuario.barbeariaId())
                                || !sessaoAindaValida(usuario.userId(), lido.emitidoEm())) {
                            TenantContext.clear();
                            return; // segue como "não logado": as rotas protegidas respondem 401
                        }
                    }
                    var auth = new UsernamePasswordAuthenticationToken(
                            usuario,
                            null,
                            List.of(new SimpleGrantedAuthority("ROLE_" + usuario.papel().name()))
                    );
                    SecurityContextHolder.getContext().setAuthentication(auth);
                });
            }
            chain.doFilter(request, response);
        } finally {
            // A thread volta para o "pool" e atende outra pessoa depois: precisa limpar.
            TenantContext.clear();
            SecurityContextHolder.clearContext();
        }
    }

    private boolean sessaoAindaValida(Long userId, java.time.Instant emitidoEm) {
        return userRepository.situacaoSessao(userId)
                .filter(com.barber.backend.repository.UserRepository.SituacaoSessao::ativo)
                .filter(sit -> sit.bloqueadoEm() == null)
                // o token guarda a data só até os segundos; comparamos na mesma precisão
                .filter(sit -> sit.sessoesValidasDesde() == null
                        || !emitidoEm.isBefore(sit.sessoesValidasDesde().truncatedTo(java.time.temporal.ChronoUnit.SECONDS)))
                .isPresent();
    }

    private boolean sessaoSuperAdminValida(Long id, java.time.Instant emitidoEm) {
        java.time.Instant agora = java.time.Instant.now();
        return superAdminRepository.sessao(id)
                .filter(x -> x.bloqueadoAte() == null || !agora.isBefore(x.bloqueadoAte()))
                .filter(x -> x.sessoesValidasDesde() == null
                        || !emitidoEm.isBefore(x.sessoesValidasDesde().truncatedTo(java.time.temporal.ChronoUnit.SECONDS)))
                .isPresent();
    }
}
