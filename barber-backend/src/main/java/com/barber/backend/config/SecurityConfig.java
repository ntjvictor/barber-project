package com.barber.backend.config;

import com.barber.backend.security.JwtAuthFilter;
import com.barber.backend.security.JwtService;
import com.fasterxml.jackson.databind.ObjectMapper;
import jakarta.servlet.http.HttpServletResponse;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.config.Customizer;
import org.springframework.security.config.annotation.method.configuration.EnableMethodSecurity;
import org.springframework.security.config.annotation.web.builders.HttpSecurity;
import org.springframework.security.config.http.SessionCreationPolicy;
import org.springframework.security.web.SecurityFilterChain;
import org.springframework.security.web.authentication.UsernamePasswordAuthenticationFilter;
import org.springframework.web.cors.CorsConfiguration;
import org.springframework.web.cors.CorsConfigurationSource;
import org.springframework.web.cors.UrlBasedCorsConfigurationSource;

import java.io.IOException;
import java.util.List;
import java.util.Map;

@Configuration
@EnableMethodSecurity // permite usar @PreAuthorize("hasRole('DONO')") nos controllers
public class SecurityConfig {

    // Endereços do front autorizados a chamar a API (separados por vírgula)
    @Value("${app.cors.allowed-origins}")
    private List<String> allowedOrigins;

    @Bean
    public SecurityFilterChain filterChain(HttpSecurity http,
                                           JwtService jwtService,
                                           com.barber.backend.repository.UserRepository userRepository,
                                           com.barber.backend.repository.SuperAdminRepository superAdminRepository,
                                           com.barber.backend.repository.BarbeariaRepository barbeariaRepository,
                                           ObjectMapper objectMapper) throws Exception {
        http
                .csrf(csrf -> csrf.disable())
                .cors(Customizer.withDefaults())
                // Sem sessão no servidor: cada requisição traz o próprio token.
                .sessionManagement(s -> s.sessionCreationPolicy(SessionCreationPolicy.STATELESS))
                .authorizeHttpRequests(auth -> auth
                        .requestMatchers(HttpMethod.OPTIONS, "/**").permitAll()

                        // 🔓 Rotas abertas: login, cadastro, senha e dados públicos da barbearia
                        .requestMatchers("/api/auth/**", "/api/public/**", "/api/admin/auth/**", "/uploads/**", "/api/webhooks/**", "/error").permitAll()

                        // 🔒 Painel do dono do SaaS
                        .requestMatchers("/api/admin/**").hasRole("SUPER_ADMIN")

                        // 🔒 Todo o resto exige login
                        .anyRequest().authenticated()
                )
                .exceptionHandling(e -> e
                        .authenticationEntryPoint((req, res, ex) ->
                                responderErro(res, objectMapper, HttpServletResponse.SC_UNAUTHORIZED,
                                        "Faça login para continuar."))
                        .accessDeniedHandler((req, res, ex) ->
                                responderErro(res, objectMapper, HttpServletResponse.SC_FORBIDDEN,
                                        "Você não tem permissão para fazer isso."))
                )
                .addFilterBefore(new JwtAuthFilter(jwtService, userRepository, superAdminRepository, barbeariaRepository), UsernamePasswordAuthenticationFilter.class)
                .httpBasic(httpBasic -> httpBasic.disable())
                .formLogin(form -> form.disable());

        return http.build();
    }

    private static void responderErro(HttpServletResponse res, ObjectMapper om, int status, String mensagem)
            throws IOException {
        res.setStatus(status);
        res.setContentType(MediaType.APPLICATION_JSON_VALUE);
        res.setCharacterEncoding("UTF-8");
        om.writeValue(res.getWriter(), Map.of("error", mensagem));
    }

    @Bean
    public CorsConfigurationSource corsConfigurationSource(com.barber.backend.repository.BarbeariaRepository barbeariaRepository) {
        CorsConfiguration config = new CorsDominiosProprios(barbeariaRepository);
        config.setAllowedOrigins(allowedOrigins);
        config.setAllowedMethods(List.of("GET", "POST", "PUT", "PATCH", "DELETE", "OPTIONS"));
        config.setAllowedHeaders(List.of("*"));
        // O login vai pelo cabeçalho Authorization (Bearer), não por cookie: não precisamos de credenciais no CORS,
        // e deixar desligado reduz o risco se algum dia uma origem errada for autorizada por engano.
        config.setAllowCredentials(false);

        UrlBasedCorsConfigurationSource source = new UrlBasedCorsConfigurationSource();
        source.registerCorsConfiguration("/**", config);
        return source;
    }
}
