package com.barber.backend.service;

import com.barber.backend.entity.SuperAdmin;
import com.barber.backend.repository.SuperAdminRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

/**
 * Ao ligar o backend, cria o super admin (você, dono do SaaS) se ele ainda não existir,
 * ou atualiza a senha dele se você trocou no arquivo de configuração.
 * Os dados vêm de app.superadmin.email e app.superadmin.password
 * (no seu PC: arquivo barber-backend/local.properties; em produção: variáveis de ambiente).
 */
@Component
public class SuperAdminBootstrap implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminBootstrap.class);

    private final SuperAdminRepository repository;
    private final PasswordEncoder passwordEncoder;
    private final String email;
    private final String senha;

    public SuperAdminBootstrap(SuperAdminRepository repository,
                               PasswordEncoder passwordEncoder,
                               @Value("${app.superadmin.email:}") String email,
                               @Value("${app.superadmin.password:}") String senha) {
        this.repository = repository;
        this.passwordEncoder = passwordEncoder;
        this.email = Normalizar.email(email);
        this.senha = senha;
    }

    @Override
    public void run(ApplicationArguments args) {
        if (email == null || email.isBlank() || senha == null || senha.isBlank()) {
            log.info("Super admin não configurado (app.superadmin.email / app.superadmin.password).");
            return;
        }
        if (senha.length() < 12) {
            log.warn("Super admin NÃO criado: a senha precisa ter pelo menos 12 caracteres.");
            return;
        }
        var existente = repository.findByEmail(email);
        if (existente.isPresent()) {
            // Trocou a senha no arquivo de configuração? Atualiza ao ligar o backend.
            // Também serve de saída de emergência: libera o bloqueio e derruba as sessões abertas.
            SuperAdmin admin = existente.get();
            if (!passwordEncoder.matches(senha, admin.getPassword())) {
                admin.setPassword(passwordEncoder.encode(senha));
                admin.setTentativasFalhas(0);
                admin.setBloqueadoAte(null);
                admin.setSessoesValidasDesde(java.time.Instant.now());
                repository.save(admin);
                log.warn("Senha do super admin {} TROCADA pela configuração: bloqueio liberado e sessões antigas encerradas.", email);
            }
            return;
        }
        SuperAdmin admin = new SuperAdmin();
        admin.setName("Super Admin");
        admin.setEmail(email);
        admin.setPassword(passwordEncoder.encode(senha));
        repository.save(admin);
        log.info("Super admin criado: {}", email);
    }
}
