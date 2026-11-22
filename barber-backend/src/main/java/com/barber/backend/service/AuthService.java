package com.barber.backend.service;

import com.barber.backend.dto.LoginRequest;
import com.barber.backend.dto.LoginResponse;
import com.barber.backend.dto.RegisterRequest;
import com.barber.backend.dto.UsuarioResponse;
import com.barber.backend.entity.Barbearia;
import com.barber.backend.entity.Papel;
import com.barber.backend.entity.SuperAdmin;
import com.barber.backend.entity.User;
import com.barber.backend.exception.ApiException;
import com.barber.backend.repository.BarbeariaRepository;
import com.barber.backend.repository.SuperAdminRepository;
import com.barber.backend.repository.UserRepository;
import com.barber.backend.security.AuthUser;
import com.barber.backend.security.JwtService;
import com.barber.backend.tenant.TenantContext;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Optional;

/**
 * Cadastro, login e "quem sou eu".
 *
 * Os métodos que recebem uma Barbearia precisam ser chamados com o TenantContext
 * já apontando para ela (o AuthController faz isso com TenantContext.executarComo).
 */
@Service
public class AuthService {

    /** Mesma mensagem para "usuário não existe" e "senha errada": não revela quem tem conta. */
    public static final String LOGIN_INVALIDO = "Login ou senha inválidos.";

    private final UserRepository userRepository;
    private final SuperAdminRepository superAdminRepository;
    private final BarbeariaRepository barbeariaRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;

    /** Usado para gastar o mesmo tempo quando o usuário não existe (evita descobrir e-mails pelo tempo de resposta). */
    private final String hashFalso;

    public AuthService(UserRepository userRepository,
                       SuperAdminRepository superAdminRepository,
                       BarbeariaRepository barbeariaRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService) {
        this.userRepository = userRepository;
        this.superAdminRepository = superAdminRepository;
        this.barbeariaRepository = barbeariaRepository;
        this.passwordEncoder = passwordEncoder;
        this.jwtService = jwtService;
        this.hashFalso = passwordEncoder.encode("senha-que-nunca-sera-usada");
    }

    @Transactional
    public void registrarCliente(Barbearia barbearia, RegisterRequest req) {
        exigirBarbeariaAtual(barbearia);

        String email = Normalizar.email(req.email());
        String cpf = Normalizar.cpf(req.cpf());

        if (userRepository.existsByEmail(email)) {
            throw ApiException.conflito("Este e-mail já está cadastrado. Tente entrar ou recuperar a senha.");
        }
        if (userRepository.existsByCpf(cpf)) {
            throw ApiException.conflito("Este CPF já está cadastrado. Tente entrar ou recuperar a senha.");
        }

        User user = new User();
        user.setBarbeariaId(barbearia.getId());
        user.setName(req.name().trim());
        user.setEmail(email);
        user.setCpf(cpf);
        user.setPhone(Normalizar.texto(req.phone()));
        user.setPassword(passwordEncoder.encode(req.password()));
        user.setPapel(Papel.CLIENTE); // pelo site, só se cadastra cliente
        userRepository.save(user);
    }

    @Transactional(readOnly = true)
    public LoginResponse login(Barbearia barbearia, LoginRequest req) {
        exigirBarbeariaAtual(barbearia);

        String login = req.login().trim();
        Optional<User> encontrado = login.contains("@")
                ? userRepository.findByEmail(Normalizar.email(login))
                : Optional.ofNullable(Normalizar.cpf(login)).flatMap(userRepository::findByCpf);

        User user = verificarSenha(encontrado, req.password(), User::getPassword);

        String token = jwtService.gerarToken(new AuthUser(user.getId(), user.getPapel(), barbearia.getId()));
        return new LoginResponse(token, UsuarioResponse.de(user, barbearia));
    }

    @Transactional(readOnly = true)
    public LoginResponse loginSuperAdmin(LoginRequest req) {
        Optional<SuperAdmin> encontrado = superAdminRepository.findByEmail(Normalizar.email(req.login()));
        SuperAdmin admin = verificarSenha(encontrado, req.password(), SuperAdmin::getPassword);

        String token = jwtService.gerarToken(new AuthUser(admin.getId(), Papel.SUPER_ADMIN, null));
        return new LoginResponse(token, UsuarioResponse.de(admin));
    }

    /** Dados de quem está logado (GET /api/me). */
    @Transactional(readOnly = true)
    public UsuarioResponse me(AuthUser usuario) {
        if (usuario.papel() == Papel.SUPER_ADMIN) {
            return superAdminRepository.findById(usuario.userId())
                    .map(UsuarioResponse::de)
                    .orElseThrow(AuthService::sessaoInvalida);
        }
        User user = userRepository.findById(usuario.userId()).orElseThrow(AuthService::sessaoInvalida);
        Barbearia barbearia = barbeariaRepository.findById(usuario.barbeariaId())
                .filter(Barbearia::isAtiva)
                .orElseThrow(AuthService::sessaoInvalida);
        return UsuarioResponse.de(user, barbearia);
    }

    private <T> T verificarSenha(Optional<T> encontrado, String senha, java.util.function.Function<T, String> hash) {
        if (encontrado.isEmpty()) {
            passwordEncoder.matches(senha, hashFalso);
            throw new ApiException(HttpStatus.UNAUTHORIZED, LOGIN_INVALIDO);
        }
        if (!passwordEncoder.matches(senha, hash.apply(encontrado.get()))) {
            throw new ApiException(HttpStatus.UNAUTHORIZED, LOGIN_INVALIDO);
        }
        return encontrado.get();
    }

    private static ApiException sessaoInvalida() {
        return new ApiException(HttpStatus.UNAUTHORIZED, "Faça login para continuar.");
    }

    /** Proteção extra: garante que ninguém chame estes métodos com a barbearia errada. */
    static void exigirBarbeariaAtual(Barbearia barbearia) {
        if (!barbearia.getId().equals(TenantContext.get())) {
            throw new IllegalStateException("TenantContext não aponta para a barbearia " + barbearia.getSlug());
        }
    }
}
