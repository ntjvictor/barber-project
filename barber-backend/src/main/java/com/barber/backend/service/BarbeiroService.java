package com.barber.backend.service;

import com.barber.backend.dto.painel.BarbeiroRequest;
import com.barber.backend.dto.painel.BarbeiroResponse;
import com.barber.backend.entity.Papel;
import com.barber.backend.entity.User;
import com.barber.backend.exception.ApiException;
import com.barber.backend.repository.UserRepository;
import com.barber.backend.tenant.TenantContext;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/**
 * Barbeiros são usuários com papel BARBEIRO.
 * Quem cria o login e define a senha é o dono; o barbeiro não troca a própria senha.
 */
@Service
public class BarbeiroService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final com.barber.backend.repository.AgendamentoRepository agendamentoRepository;

    public BarbeiroService(UserRepository userRepository, PasswordEncoder passwordEncoder,
                           com.barber.backend.repository.AgendamentoRepository agendamentoRepository) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.agendamentoRepository = agendamentoRepository;
    }

    @Transactional(readOnly = true)
    public List<BarbeiroResponse> listar() {
        return userRepository.findByPapelAndRemovidoFalseOrderByNameAsc(Papel.BARBEIRO).stream().map(BarbeiroResponse::de).toList();
    }

    @Transactional
    public BarbeiroResponse criar(BarbeiroRequest req) {
        if (req.password() == null || req.password().isBlank()) {
            throw ApiException.invalido("Defina uma senha para o barbeiro entrar no sistema.");
        }
        String email = Normalizar.email(req.email());
        String cpf = Normalizar.cpf(req.cpf());
        if (userRepository.existsByEmail(email)) {
            throw ApiException.conflito("Já existe uma conta com este e-mail nesta barbearia.");
        }
        if (cpf != null && userRepository.existsByCpf(cpf)) {
            throw ApiException.conflito("Já existe uma conta com este CPF nesta barbearia.");
        }

        User u = new User();
        u.setBarbeariaId(TenantContext.get());
        u.setPapel(Papel.BARBEIRO);
        u.setPassword(passwordEncoder.encode(req.password()));
        preencher(u, req, email, cpf);
        return BarbeiroResponse.de(userRepository.save(u));
    }

    @Transactional
    public BarbeiroResponse atualizar(Long id, BarbeiroRequest req) {
        User u = buscarBarbeiro(id);
        String email = Normalizar.email(req.email());
        String cpf = Normalizar.cpf(req.cpf());

        userRepository.findByEmail(email).filter(outro -> !outro.getId().equals(id)).ifPresent(outro -> {
            throw ApiException.conflito("Já existe uma conta com este e-mail nesta barbearia.");
        });
        if (cpf != null) {
            userRepository.findByCpf(cpf).filter(outro -> !outro.getId().equals(id)).ifPresent(outro -> {
                throw ApiException.conflito("Já existe uma conta com este CPF nesta barbearia.");
            });
        }

        preencher(u, req, email, cpf);
        if (req.password() != null && !req.password().isBlank()) {
            u.trocarSenha(passwordEncoder.encode(req.password()));
        }
        return BarbeiroResponse.de(u);
    }

    /**
     * Remove o barbeiro da equipe. Ele some das listas e não consegue mais entrar,
     * mas os atendimentos antigos continuam no histórico e no financeiro.
     * Não deixa remover quem ainda tem horários marcados (é preciso cancelar ou passar para outro antes).
     */
    @Transactional
    public void remover(Long id) {
        User u = buscarBarbeiro(id);
        if (agendamentoRepository.existsByBarbeiroIdAndStatusAndInicioAfter(
                id, com.barber.backend.entity.StatusAgendamento.AGENDADO, java.time.LocalDateTime.now())) {
            throw ApiException.conflito("Este barbeiro ainda tem horários marcados. Cancele ou remarque esses horários antes de remover.");
        }
        u.setRemovido(true);
        u.setAtivo(false);
        // Libera o e-mail e o CPF para poderem ser usados de novo num cadastro futuro.
        String email = "removido." + u.getId() + "." + u.getEmail();
        u.setEmail(email.length() > 160 ? email.substring(0, 160) : email);
        u.setCpf(null);
    }

    @Transactional
    public void definirSenha(Long id, String senha) {
        buscarBarbeiro(id).trocarSenha(passwordEncoder.encode(senha));
    }

    /** Também usado pelas folgas/bloqueios para conferir que o barbeiro é desta barbearia. */
    @Transactional(readOnly = true)
    public User buscarBarbeiro(Long id) {
        User u = Registros.buscar(userRepository, id, "Barbeiro");
        if (u.getPapel() != Papel.BARBEIRO || u.isRemovido()) {
            throw ApiException.naoEncontrado("Barbeiro não encontrado.");
        }
        return u;
    }

    /** O dono também atende clientes? (aparece na lista de barbeiros do site) */
    @Transactional(readOnly = true)
    public boolean donoAtende(Long donoId) {
        return Registros.buscar(userRepository, donoId, "Usuário").isAtendeClientes();
    }

    @Transactional
    public boolean definirDonoAtende(Long donoId, boolean atende) {
        User dono = Registros.buscar(userRepository, donoId, "Usuário");
        dono.setAtendeClientes(atende);
        return dono.isAtendeClientes();
    }

    @Transactional(readOnly = true)
    public String fotoDoDono(Long donoId) {
        return Registros.buscar(userRepository, donoId, "Usuário").getFotoUrl();
    }

    /** Foto do dono (aparece para o cliente quando ele também atende). */
    @Transactional
    public String definirFotoDoDono(Long donoId, String fotoUrl) {
        User dono = Registros.buscar(userRepository, donoId, "Usuário");
        dono.setFotoUrl(Imagens.validar(fotoUrl, TenantContext.get()));
        return dono.getFotoUrl();
    }

    private static void preencher(User u, BarbeiroRequest req, String email, String cpf) {
        u.setName(req.name().trim());
        u.setEmail(email);
        u.setCpf(cpf);
        u.setPhone(Normalizar.texto(req.phone()));
        u.setComissaoPercentual(req.comissaoPercentual());
        if (req.ativo() != null) u.setAtivo(req.ativo());
        u.setFotoUrl(Imagens.validar(req.fotoUrl(), TenantContext.get()));
    }
}
