package com.barber.backend.service;

import com.barber.backend.dto.NovaBarbeariaRequest;
import com.barber.backend.entity.Barbearia;
import com.barber.backend.entity.Papel;
import com.barber.backend.entity.User;
import com.barber.backend.exception.ApiException;
import com.barber.backend.repository.BarbeariaRepository;
import com.barber.backend.repository.UserRepository;
import com.barber.backend.tenant.TenantContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.util.List;
import java.util.Locale;
import java.util.Set;

@Service
public class BarbeariaService {

    /** Endereços que não podem virar barbearia, porque o site já usa. */
    private static final Set<String> SLUGS_RESERVADOS = Set.of(
            "admin", "api", "login", "app", "www", "design-system", "suporte", "ajuda");

    private final BarbeariaRepository barbeariaRepository;
    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;

    public BarbeariaService(BarbeariaRepository barbeariaRepository,
                            UserRepository userRepository,
                            PasswordEncoder passwordEncoder) {
        this.barbeariaRepository = barbeariaRepository;
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
    }

    /** Acha a barbearia pelo endereço. Se não existir (ou estiver desativada): 404. */
    public Barbearia buscarAtiva(String slug) {
        String s = slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
        return barbeariaRepository.findBySlug(s)
                .filter(Barbearia::isAtiva)
                .orElseThrow(() -> ApiException.naoEncontrado("Barbearia não encontrada."));
    }

    public List<Barbearia> listarTodas() {
        return barbeariaRepository.findAll();
    }

    /** Cria a barbearia e o usuário DONO dela. Usado pelo super admin. */
    public Barbearia criar(NovaBarbeariaRequest req) {
        String slug = req.slug().trim().toLowerCase(Locale.ROOT);
        if (SLUGS_RESERVADOS.contains(slug)) {
            throw ApiException.invalido("Este endereço é reservado pelo sistema. Escolha outro.");
        }
        if (barbeariaRepository.existsBySlug(slug)) {
            throw ApiException.conflito("Já existe uma barbearia com este endereço.");
        }

        Barbearia barbearia = barbeariaRepository.save(new Barbearia(req.nome().trim(), slug));

        try {
            // O dono é salvo "dentro" da barbearia nova.
            TenantContext.executarComo(barbearia.getId(), () -> {
                User dono = new User();
                dono.setBarbeariaId(barbearia.getId());
                dono.setName(req.dono().name().trim());
                dono.setEmail(Normalizar.email(req.dono().email()));
                dono.setCpf(Normalizar.cpf(req.dono().cpf()));
                dono.setPhone(Normalizar.texto(req.dono().phone()));
                dono.setPassword(passwordEncoder.encode(req.dono().password()));
                dono.setPapel(Papel.DONO);
                userRepository.save(dono);
            });
        } catch (RuntimeException e) {
            // Se o dono não pôde ser criado, não deixamos uma barbearia "órfã".
            barbeariaRepository.delete(barbearia);
            throw e;
        }
        return barbearia;
    }
}
