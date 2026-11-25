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

    /** Na 5ª senha errada seguida a conta é bloqueada até a pessoa trocar a senha. */
    public static final int MAX_TENTATIVAS = 5;

    public static final String CONTA_BLOQUEADA =
            "Sua conta foi bloqueada por suspeita de invasão. Enviamos um e-mail para você trocar a senha.";
    public static final String CONTA_BLOQUEADA_BARBEIRO =
            "Sua conta foi bloqueada por suspeita de invasão. Peça ao dono da barbearia uma senha nova.";

    private final UserRepository userRepository;
    private final SuperAdminRepository superAdminRepository;
    private final BarbeariaRepository barbeariaRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final PasswordResetService passwordResetService;
    private final EmailService emailService;

    /** Usado para gastar o mesmo tempo quando o usuário não existe (evita descobrir e-mails pelo tempo de resposta). */
    private final String hashFalso;

    public AuthService(UserRepository userRepository,
                       SuperAdminRepository superAdminRepository,
                       BarbeariaRepository barbeariaRepository,
                       PasswordEncoder passwordEncoder,
                       JwtService jwtService,
                       PasswordResetService passwordResetService,
                       EmailService emailService) {
        this.passwordResetService = passwordResetService;
        this.emailService = emailService;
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
        user.setTermosAceitosEm(java.time.Instant.now());
        userRepository.save(user);
    }

    /** noRollbackFor: a senha errada dá erro, mas a contagem de tentativas precisa ficar salva. */
    @Transactional(noRollbackFor = ApiException.class)
    public LoginResponse login(Barbearia barbearia, LoginRequest req) {
        exigirBarbeariaAtual(barbearia);

        String login = req.login().trim();
        Optional<User> encontrado = login.contains("@")
                ? userRepository.findByEmail(Normalizar.email(login))
                : Optional.ofNullable(Normalizar.cpf(login)).flatMap(userRepository::findByCpf);

        if (encontrado.isPresent() && encontrado.get().isBloqueado()) {
            passwordEncoder.matches(req.password(), hashFalso); // mesmo tempo de resposta
            throw contaBloqueada(encontrado.get());
        }
        if (encontrado.isPresent() && !passwordEncoder.matches(req.password(), encontrado.get().getPassword())) {
            registrarSenhaErrada(barbearia, encontrado.get());
        }
        User user = verificarSenha(encontrado, req.password(), User::getPassword);
        user.setTentativasFalhas(0); // entrou certo: zera a contagem
        if (!user.isAtivo()) {
            throw new ApiException(HttpStatus.FORBIDDEN, "Esta conta está desativada. Fale com a barbearia.");
        }

        String token = jwtService.gerarToken(new AuthUser(user.getId(), user.getPapel(), barbearia.getId()));
        return new LoginResponse(token, UsuarioResponse.de(user, barbearia));
    }

    /** Super admin: 3 senhas erradas seguidas bloqueiam o acesso por este tempo (ele não tem "esqueci a senha"). */
    public static final int MAX_TENTATIVAS_SUPER_ADMIN = 3;
    public static final java.time.Duration BLOQUEIO_SUPER_ADMIN = java.time.Duration.ofMinutes(30);

    @Transactional(noRollbackFor = ApiException.class)
    public LoginResponse loginSuperAdmin(LoginRequest req) {
        Optional<SuperAdmin> encontrado = superAdminRepository.findByEmail(Normalizar.email(req.login()));
        if (encontrado.isPresent()) {
            SuperAdmin a = encontrado.get();
            java.time.Instant agora = java.time.Instant.now();
            if (a.getBloqueadoAte() != null && agora.isBefore(a.getBloqueadoAte())) {
                passwordEncoder.matches(req.password(), hashFalso);
                throw superAdminBloqueado(a.getBloqueadoAte());
            }
            if (!passwordEncoder.matches(req.password(), a.getPassword())) {
                a.setTentativasFalhas(a.getTentativasFalhas() + 1);
                if (a.getTentativasFalhas() >= MAX_TENTATIVAS_SUPER_ADMIN) {
                    a.setTentativasFalhas(0);
                    a.setBloqueadoAte(agora.plus(BLOQUEIO_SUPER_ADMIN));
                    a.setSessoesValidasDesde(agora); // derruba quem estava logado
                    emailService.enviarAlertaSuperAdmin(a.getEmail(), BLOQUEIO_SUPER_ADMIN.toMinutes());
                    throw superAdminBloqueado(a.getBloqueadoAte());
                }
            }
        }
        SuperAdmin admin = verificarSenha(encontrado, req.password(), SuperAdmin::getPassword);
        admin.setTentativasFalhas(0);
        admin.setBloqueadoAte(null);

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
        User user = userRepository.findById(usuario.userId())
                .filter(User::isAtivo)
                .orElseThrow(AuthService::sessaoInvalida);
        Barbearia barbearia = barbeariaRepository.findById(usuario.barbeariaId())
                .filter(Barbearia::isAtiva)
                .orElseThrow(AuthService::sessaoInvalida);
        return UsuarioResponse.de(user, barbearia);
    }

    /**
     * Pede a senha de novo antes de uma ação sensível (ex.: trocar a conta que recebe os pagamentos).
     * Roda na própria transação: a contagem de erros fica salva mesmo que a ação seja recusada.
     * Erro conta para o bloqueio de 5 tentativas, igual ao login.
     */
    @Transactional(propagation = org.springframework.transaction.annotation.Propagation.REQUIRES_NEW,
            noRollbackFor = ApiException.class)
    public void confirmarSenha(Long userId, String senha) {
        User user = userRepository.findById(userId).orElseThrow(AuthService::sessaoInvalida);
        if (user.isBloqueado()) {
            throw contaBloqueada(user);
        }
        if (senha == null || !passwordEncoder.matches(senha, user.getPassword())) {
            Barbearia barbearia = barbeariaRepository.findById(user.getBarbeariaId()).orElseThrow(AuthService::sessaoInvalida);
            registrarSenhaErrada(barbearia, user); // na 5ª, bloqueia e manda o e-mail
            throw new ApiException(HttpStatus.FORBIDDEN, "Senha incorreta.");
        }
        user.setTentativasFalhas(0);
    }

    /** Conta a senha errada; na 5ª seguida bloqueia a conta e avisa a pessoa por e-mail. */
    private void registrarSenhaErrada(Barbearia barbearia, User user) {
        user.setTentativasFalhas(user.getTentativasFalhas() + 1);
        if (user.getTentativasFalhas() < MAX_TENTATIVAS) {
            return; // segue para o "Login ou senha inválidos."
        }
        user.bloquear(); // também derruba quem já estava logado
        // Barbeiro não troca a própria senha (quem define é o dono), então o e-mail dele não leva link.
        String link = null;
        if (user.getPapel() != Papel.BARBEIRO) {
            link = passwordResetService.link(barbearia, passwordResetService.criarCodigo(barbearia, user));
        }
        emailService.enviarAlertaBloqueio(user.getEmail(), user.getName(), barbearia.getNome(), link,
                passwordResetService.validadeMinutos());
        throw contaBloqueada(user);
    }

    private static ApiException superAdminBloqueado(java.time.Instant ate) {
        long min = Math.max(1, java.time.Duration.between(java.time.Instant.now(), ate).toMinutes() + 1);
        return new ApiException(HttpStatus.LOCKED,
                "Acesso bloqueado por segurança depois de " + MAX_TENTATIVAS_SUPER_ADMIN + " senhas erradas. Tente de novo em " + min + " minuto(s).");
    }

    private static ApiException contaBloqueada(User user) {
        return new ApiException(HttpStatus.LOCKED,
                user.getPapel() == Papel.BARBEIRO ? CONTA_BLOQUEADA_BARBEIRO : CONTA_BLOQUEADA);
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
