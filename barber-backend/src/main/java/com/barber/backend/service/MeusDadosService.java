package com.barber.backend.service;

import com.barber.backend.entity.Papel;
import com.barber.backend.entity.StatusAgendamento;
import com.barber.backend.entity.StatusAssinatura;
import com.barber.backend.entity.User;
import com.barber.backend.exception.ApiException;
import com.barber.backend.repository.AgendamentoRepository;
import com.barber.backend.repository.AssinaturaRepository;
import com.barber.backend.repository.MovimentoCreditoRepository;
import com.barber.backend.repository.UserRepository;
import com.barber.backend.security.AuthUser;
import com.barber.backend.security.Cripto;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDateTime;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Direitos do titular (LGPD): ver/baixar os próprios dados e excluir a conta.
 *
 * Excluir = ANONIMIZAR: nome, e-mail, CPF e telefone somem do cadastro e ninguém mais entra na conta.
 * O histórico de atendimentos e pagamentos continua (a barbearia precisa dele para a contabilidade),
 * mas sem nada que identifique a pessoa.
 */
@Service
public class MeusDadosService {

    private static final Logger log = LoggerFactory.getLogger(MeusDadosService.class);

    private final UserRepository userRepository;
    private final AgendamentoRepository agendamentoRepository;
    private final AssinaturaRepository assinaturaRepository;
    private final MovimentoCreditoRepository movimentoRepository;
    private final CreditoService creditoService;
    private final PasswordEncoder passwordEncoder;
    private final Clock clock;

    public MeusDadosService(UserRepository userRepository, AgendamentoRepository agendamentoRepository,
                            AssinaturaRepository assinaturaRepository, MovimentoCreditoRepository movimentoRepository,
                            CreditoService creditoService, PasswordEncoder passwordEncoder, Clock clock) {
        this.userRepository = userRepository;
        this.agendamentoRepository = agendamentoRepository;
        this.assinaturaRepository = assinaturaRepository;
        this.movimentoRepository = movimentoRepository;
        this.creditoService = creditoService;
        this.passwordEncoder = passwordEncoder;
        this.clock = clock;
    }

    /** Tudo o que a barbearia guarda sobre a pessoa, num arquivo que ela pode baixar. */
    @Transactional(readOnly = true)
    public Map<String, Object> exportar(AuthUser usuario) {
        User u = buscar(usuario);
        Map<String, Object> dados = new LinkedHashMap<>();
        dados.put("geradoEm", Instant.now(clock).toString());

        Map<String, Object> cadastro = new LinkedHashMap<>();
        cadastro.put("nome", u.getName());
        cadastro.put("email", u.getEmail());
        cadastro.put("cpf", u.getCpf());
        cadastro.put("telefone", u.getPhone());
        cadastro.put("tipoDeConta", u.getPapel().name());
        cadastro.put("criadoEm", String.valueOf(u.getCriadoEm()));
        cadastro.put("termosAceitosEm", String.valueOf(u.getTermosAceitosEm()));
        dados.put("cadastro", cadastro);

        dados.put("agendamentos", agendamentoRepository.findByClienteIdOrderByInicioDesc(u.getId()).stream()
                .map(a -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("servico", a.getServicoNome());
                    m.put("inicio", String.valueOf(a.getInicio()));
                    m.put("preco", a.getPreco());
                    m.put("status", a.getStatus().name());
                    m.put("formaPagamento", a.getFormaPagamento().name());
                    m.put("pago", a.isPago());
                    m.put("criadoEm", String.valueOf(a.getCriadoEm()));
                    return m;
                }).toList());

        dados.put("planos", assinaturaRepository.findByClienteIdOrderByCriadaEmDesc(u.getId()).stream()
                .map(a -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("plano", a.getPlanoNome());
                    m.put("preco", a.getPreco());
                    m.put("status", a.getStatus().name());
                    m.put("validaAte", String.valueOf(a.getValidaAte()));
                    m.put("criadaEm", String.valueOf(a.getCriadaEm()));
                    return m;
                }).toList());

        dados.put("saldoDeCredito", creditoService.saldo(u.getId()));
        dados.put("movimentosDeCredito", movimentoRepository.findByClienteIdOrderByCriadoEmDesc(u.getId()).stream()
                .map(mv -> {
                    Map<String, Object> m = new LinkedHashMap<>();
                    m.put("valor", mv.getValor());
                    m.put("descricao", mv.getDescricao());
                    m.put("data", String.valueOf(mv.getCriadoEm()));
                    return m;
                }).toList());
        return dados;
    }

    /** Exclui (anonimiza) a conta do CLIENTE. A senha já foi conferida antes (AuthService.confirmarSenha). */
    @Transactional
    public void excluir(AuthUser usuario) {
        User u = buscar(usuario);
        if (u.getPapel() != Papel.CLIENTE) {
            throw new ApiException(HttpStatus.FORBIDDEN,
                    "Contas de dono e de barbeiro não são excluídas por aqui. Fale com o suporte.");
        }
        boolean temHorarioMarcado = agendamentoRepository.findByClienteIdOrderByInicioDesc(u.getId()).stream()
                .anyMatch(a -> a.getStatus() == StatusAgendamento.AGENDADO && a.getInicio().isAfter(LocalDateTime.now(clock)));
        if (temHorarioMarcado) {
            throw ApiException.conflito("Você tem horários marcados. Cancele-os antes de excluir a conta.");
        }
        boolean temPlano = assinaturaRepository.findByClienteIdOrderByCriadaEmDesc(u.getId()).stream()
                .anyMatch(a -> a.getStatus() != StatusAssinatura.CANCELADA);
        if (temPlano) {
            throw ApiException.conflito("Você tem um plano ativo. Cancele o plano antes de excluir a conta.");
        }

        u.setName("Cliente removido");
        u.setEmail("removido." + u.getId() + "@removido.invalid");
        u.setCpf(null);
        u.setPhone(null);
        u.setFotoUrl(null);
        u.setAsaasCustomerId(null);
        u.setAtivo(false);
        u.setRemovido(true);
        u.trocarSenha(passwordEncoder.encode(Cripto.tokenAleatorio())); // ninguém sabe essa senha; e derruba os logins
        log.info("Conta de cliente {} excluída (anonimizada) a pedido do titular", u.getId());
    }

    private User buscar(AuthUser usuario) {
        return userRepository.findById(usuario.userId())
                .orElseThrow(() -> new ApiException(HttpStatus.UNAUTHORIZED, "Faça login para continuar."));
    }
}
