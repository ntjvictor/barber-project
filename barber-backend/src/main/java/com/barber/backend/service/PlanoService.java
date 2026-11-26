package com.barber.backend.service;

import com.barber.backend.dto.promo.AssinaturaResponse;
import com.barber.backend.dto.promo.PlanoRequest;
import com.barber.backend.dto.promo.PlanoResponse;
import com.barber.backend.entity.*;
import com.barber.backend.exception.ApiException;
import com.barber.backend.pagamento.AsaasClient;
import com.barber.backend.repository.*;
import com.barber.backend.security.AuthUser;
import com.barber.backend.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.YearMonth;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Planos mensais e assinaturas.
 *
 * - O dono cria os planos (preço, serviços cobertos, usos por mês).
 * - O cliente assina: criamos a assinatura no Asaas, que cobra todo mês sozinho.
 * - Cada pagamento confirmado (webhook) estende "validaAte" por mais um mês.
 * - Pagamento vencido -> SUSPENSA (não usa até pagar).
 * - Cliente cancela -> CANCELADA, mas continua valendo até o fim do período pago.
 * - "Usos por mês" contam pelo mês do calendário do atendimento.
 */
@Service
public class PlanoService {

    private static final Logger log = LoggerFactory.getLogger(PlanoService.class);

    private final PlanoRepository planoRepository;
    private final AssinaturaRepository assinaturaRepository;
    private final ServicoRepository servicoRepository;
    private final UserRepository userRepository;
    private final AgendamentoRepository agendamentoRepository;
    private final BarbeariaRepository barbeariaRepository;
    private final AsaasClient asaas;
    private final RecebimentoPlanoRepository recebimentoRepository;
    private final Clock clock;

    public PlanoService(PlanoRepository planoRepository, AssinaturaRepository assinaturaRepository,
                        ServicoRepository servicoRepository, UserRepository userRepository,
                        AgendamentoRepository agendamentoRepository, BarbeariaRepository barbeariaRepository,
                        AsaasClient asaas, RecebimentoPlanoRepository recebimentoRepository, Clock clock) {
        this.recebimentoRepository = recebimentoRepository;
        this.planoRepository = planoRepository;
        this.assinaturaRepository = assinaturaRepository;
        this.servicoRepository = servicoRepository;
        this.userRepository = userRepository;
        this.agendamentoRepository = agendamentoRepository;
        this.barbeariaRepository = barbeariaRepository;
        this.asaas = asaas;
        this.clock = clock;
    }

    // ================= Planos (dono) =================

    @Transactional(readOnly = true)
    public List<PlanoResponse> listar() {
        return responder(planoRepository.findAllByOrderByPrecoAsc());
    }

    @Transactional(readOnly = true)
    public List<PlanoResponse> ativos() {
        return responder(planoRepository.findByAtivoTrueOrderByPrecoAsc());
    }

    @Transactional
    public PlanoResponse criar(PlanoRequest req) {
        Plano p = new Plano();
        p.setBarbeariaId(TenantContext.get());
        preencher(p, req);
        return responder(List.of(planoRepository.save(p))).get(0);
    }

    @Transactional
    public PlanoResponse atualizar(Long id, PlanoRequest req) {
        Plano p = Registros.buscar(planoRepository, id, "Plano");
        preencher(p, req);
        return responder(List.of(p)).get(0);
    }

    private void preencher(Plano p, PlanoRequest req) {
        for (Long servicoId : req.servicoIds()) {
            Registros.buscar(servicoRepository, servicoId, "Serviço"); // confere que é desta barbearia
        }
        p.setNome(req.nome().trim());
        p.setDescricao(Normalizar.texto(req.descricao()));
        p.setPreco(req.preco());
        p.setUsosPorMes(req.usosPorMes());
        p.getServicoIds().clear();
        p.getServicoIds().addAll(req.servicoIds());
        if (req.ativo() != null) p.setAtivo(req.ativo());
    }

    @Transactional(readOnly = true)
    public List<AssinaturaResponse> assinantes() {
        List<Assinatura> lista = assinaturaRepository.findAllByOrderByCriadaEmDesc();
        Map<Long, String> nomes = userRepository.findAllById(lista.stream().map(Assinatura::getClienteId).toList())
                .stream().collect(Collectors.toMap(User::getId, User::getName));
        return lista.stream().map(a -> responder(a, nomes.get(a.getClienteId()))).toList();
    }

    // ================= Assinatura (cliente) =================

    /** A assinatura "atual" do cliente: a mais recente que ainda importa (não cancelada, ou cancelada mas valendo). */
    @Transactional(readOnly = true)
    public Optional<AssinaturaResponse> minha(AuthUser usuario) {
        return atual(usuario.userId()).map(a -> responder(a, null));
    }

    @Transactional
    public AssinaturaResponse assinar(AuthUser usuario, Long planoId, com.barber.backend.pagamento.MeioPagamento meio) {
        Plano plano = Registros.buscar(planoRepository, planoId, "Plano");
        if (!plano.isAtivo()) {
            throw ApiException.invalido("Este plano não está mais disponível.");
        }
        Optional<Assinatura> existente = atual(usuario.userId());
        if (existente.isPresent() && existente.get().getStatus() != StatusAssinatura.CANCELADA) {
            throw ApiException.conflito("Você já tem um plano. Cancele o atual para trocar.");
        }

        User cliente = userRepository.findById(usuario.userId())
                .orElseThrow(() -> ApiException.naoEncontrado("Cliente não encontrado."));
        if (cliente.getCpf() == null) {
            throw ApiException.invalido("Para assinar um plano é preciso ter CPF no cadastro.");
        }
        Barbearia barbearia = barbeariaRepository.findById(TenantContext.get()).orElseThrow();
        if (!barbearia.isAceitaPagamentoOnline() || !asaas.configurado()) {
            throw ApiException.invalido("Esta barbearia ainda não aceita pagamentos online.");
        }
        if (cliente.getAsaasCustomerId() == null) {
            cliente.setAsaasCustomerId(asaas.criarCliente(cliente.getName(), cliente.getCpf(), cliente.getEmail(),
                    cliente.getPhone(), "cliente:" + barbearia.getId() + ":" + cliente.getId()));
        }

        Assinatura a = new Assinatura();
        a.setBarbeariaId(TenantContext.get());
        a.setClienteId(cliente.getId());
        a.setPlanoId(plano.getId());
        a.setPlanoNome(plano.getNome());
        a.setPreco(plano.getPreco());
        a = assinaturaRepository.save(a);

        var criada = asaas.criarAssinatura(cliente.getAsaasCustomerId(), plano.getPreco(),
                barbearia.getNome() + " · Plano " + plano.getNome(), LocalDate.now(clock),
                "as:" + a.getBarbeariaId() + ":" + a.getId(), meio);
        a.setAsaasAssinaturaId(criada.id());
        a.setLinkPagamento(criada.linkPagamento());
        return responder(a, null);
    }

    /**
     * O DONO cancela a assinatura de um cliente (ex.: algo deu errado).
     * - Sem reembolso: para de cobrar e o plano vale até o fim do mês já pago.
     * - Com reembolso: devolve a última mensalidade pelo Asaas e o plano acaba hoje.
     */
    @Transactional
    public AssinaturaResponse cancelarPeloDono(Long assinaturaId, boolean reembolsar) {
        Assinatura a = Registros.buscar(assinaturaRepository, assinaturaId, "Assinatura");
        if (a.getStatus() == StatusAssinatura.CANCELADA && !reembolsar) {
            throw ApiException.invalido("Esta assinatura já está cancelada.");
        }
        if (a.getStatus() != StatusAssinatura.CANCELADA && a.getAsaasAssinaturaId() != null) {
            asaas.cancelarAssinatura(a.getAsaasAssinaturaId());
        }
        if (reembolsar) {
            RecebimentoPlano ultimo = recebimentoRepository
                    .findFirstByAssinaturaIdAndValorGreaterThanOrderByIdDesc(a.getId(), java.math.BigDecimal.ZERO)
                    .orElseThrow(() -> ApiException.invalido("Não há mensalidade paga para reembolsar."));
            if (recebimentoRepository.existsByCobrancaId("estorno:" + ultimo.getCobrancaId())) {
                throw ApiException.invalido("A última mensalidade já foi reembolsada.");
            }
            asaas.estornar(ultimo.getCobrancaId());
            // Registra a saída no financeiro (valor negativo)
            RecebimentoPlano estorno = new RecebimentoPlano();
            estorno.setBarbeariaId(TenantContext.get());
            estorno.setAssinaturaId(a.getId());
            estorno.setPlanoNome(a.getPlanoNome());
            estorno.setCobrancaId("estorno:" + ultimo.getCobrancaId());
            estorno.setValor(ultimo.getValor().negate());
            estorno.setData(LocalDate.now(clock));
            recebimentoRepository.save(estorno);
            a.setValidaAte(LocalDate.now(clock).minusDays(1)); // reembolsado: deixa de valer já
        }
        a.setStatus(StatusAssinatura.CANCELADA);
        if (a.getCanceladaEm() == null) a.setCanceladaEm(Instant.now(clock));
        a.setLinkPagamento(null);
        String nome = userRepository.findById(a.getClienteId()).map(User::getName).orElse(null);
        return responder(a, nome);
    }

    @Transactional
    public AssinaturaResponse cancelar(AuthUser usuario) {
        Assinatura a = atual(usuario.userId())
                .filter(x -> x.getStatus() != StatusAssinatura.CANCELADA)
                .orElseThrow(() -> ApiException.naoEncontrado("Você não tem um plano ativo."));
        if (a.getAsaasAssinaturaId() != null) {
            asaas.cancelarAssinatura(a.getAsaasAssinaturaId()); // para de cobrar
        }
        a.setStatus(StatusAssinatura.CANCELADA);
        a.setCanceladaEm(Instant.now(clock));
        a.setLinkPagamento(null);
        return responder(a, null);
    }

    // ================= Usar no agendamento =================

    /**
     * Confere se o cliente pode usar o plano neste serviço/dia e devolve o nome do plano.
     * Chamado dentro da transação do agendamento.
     */
    public String exigirUso(Long clienteId, Long servicoId, LocalDate dia) {
        Assinatura a = atual(clienteId)
                .orElseThrow(() -> ApiException.invalido("Você não tem um plano ativo."));
        if (!a.cobre(dia)) {
            throw ApiException.invalido(a.getStatus() == StatusAssinatura.SUSPENSA
                    ? "Seu plano está suspenso por falta de pagamento."
                    : "Seu plano não cobre esta data.");
        }
        Plano plano = planoRepository.findById(a.getPlanoId())
                .orElseThrow(() -> ApiException.invalido("Plano não encontrado."));
        if (!plano.getServicoIds().contains(servicoId)) {
            throw ApiException.invalido("Este serviço não faz parte do seu plano.");
        }
        if (plano.getUsosPorMes() != null && usosNoMes(clienteId, YearMonth.from(dia)) >= plano.getUsosPorMes()) {
            throw ApiException.invalido("Você já usou todos os " + plano.getUsosPorMes() + " atendimentos do plano neste mês.");
        }
        return a.getPlanoNome();
    }

    private long usosNoMes(Long clienteId, YearMonth mes) {
        return agendamentoRepository.countByClienteIdAndFormaPagamentoAndStatusNotAndInicioGreaterThanEqualAndInicioLessThan(
                clienteId, FormaPagamento.PLANO, StatusAgendamento.CANCELADO,
                mes.atDay(1).atStartOfDay(), mes.plusMonths(1).atDay(1).atStartOfDay());
    }

    // ================= Webhook =================

    /** Aviso do Asaas sobre uma cobrança da assinatura. Chamar com o TenantContext da barbearia. */
    @Transactional
    public void aplicarEvento(String evento, Long assinaturaId, LocalDate vencimento, String cobrancaId,
                              java.math.BigDecimal valor, String linkPagamento) {
        Assinatura a = assinaturaRepository.findById(assinaturaId)
                .filter(x -> x.getBarbeariaId().equals(TenantContext.get()))
                .orElse(null);
        if (a == null) {
            log.warn("Webhook Asaas: assinatura {} não encontrada", assinaturaId);
            return;
        }
        switch (evento) {
            case "PAYMENT_CONFIRMED", "PAYMENT_RECEIVED" -> {
                // Cada mensalidade cobre um mês a partir do vencimento dela.
                LocalDate base = vencimento != null ? vencimento : LocalDate.now(clock);
                LocalDate novoFim = base.plusMonths(1).minusDays(1);
                if (a.getValidaAte() == null || novoFim.isAfter(a.getValidaAte())) {
                    a.setValidaAte(novoFim);
                }
                if (a.getStatus() != StatusAssinatura.CANCELADA) {
                    a.setStatus(StatusAssinatura.ATIVA);
                }
                a.setLinkPagamento(null);
                // Guarda a mensalidade recebida (uma vez só por cobrança) para o financeiro.
                if (cobrancaId != null && !recebimentoRepository.existsByCobrancaId(cobrancaId)) {
                    RecebimentoPlano r = new RecebimentoPlano();
                    r.setBarbeariaId(TenantContext.get());
                    r.setAssinaturaId(a.getId());
                    r.setPlanoNome(a.getPlanoNome());
                    r.setCobrancaId(cobrancaId);
                    r.setValor(valor != null ? valor : a.getPreco());
                    r.setData(LocalDate.now(clock));
                    recebimentoRepository.save(r);
                }
            }
            case "PAYMENT_CREATED" -> {
                // O Asaas gerou a mensalidade do mês (Pix): aparece "Pagar a mensalidade" em Minha conta.
                if (a.getStatus() != StatusAssinatura.CANCELADA && linkPagamento != null && !linkPagamento.isBlank()
                        && (cobrancaId == null || !recebimentoRepository.existsByCobrancaId(cobrancaId))) {
                    a.setLinkPagamento(linkPagamento);
                }
            }
            case "PAYMENT_OVERDUE" -> {
                if (a.getStatus() == StatusAssinatura.ATIVA || a.getStatus() == StatusAssinatura.PENDENTE) {
                    a.setStatus(StatusAssinatura.SUSPENSA);
                }
            }
            default -> log.info("Webhook Asaas: evento {} da assinatura {} sem ação", evento, assinaturaId);
        }
    }

    /**
     * O cliente voltou do pagamento: pergunta ao Asaas quais mensalidades do plano dele já foram pagas
     * e aplica aqui (o mesmo que o aviso/webhook faria). Funciona mesmo se o aviso não chegar.
     */
    @Transactional
    public Optional<AssinaturaResponse> conferirMinha(AuthUser usuario) {
        Optional<Assinatura> atual = atual(usuario.userId());
        atual.filter(a -> a.getAsaasAssinaturaId() != null).ifPresent(a -> {
            for (var c : asaas.cobrancasDaAssinatura(a.getAsaasAssinaturaId())) {
                if (com.barber.backend.pagamento.AsaasClient.paga(c.status())) {
                    LocalDate venc = c.dueDate() == null ? null : LocalDate.parse(c.dueDate());
                    aplicarEvento("PAYMENT_CONFIRMED", a.getId(), venc, c.id(), c.value(), null);
                }
            }
        });
        return atual.map(a -> responder(a, null));
    }

    // ================= Ajudantes =================

    private Optional<Assinatura> atual(Long clienteId) {
        LocalDate hoje = LocalDate.now(clock);
        return assinaturaRepository.findByClienteIdOrderByCriadaEmDesc(clienteId).stream()
                .filter(a -> a.getStatus() != StatusAssinatura.CANCELADA
                        || (a.getValidaAte() != null && !a.getValidaAte().isBefore(hoje)))
                .findFirst();
    }

    private AssinaturaResponse responder(Assinatura a, String cliente) {
        Plano plano = planoRepository.findById(a.getPlanoId()).orElse(null);
        return new AssinaturaResponse(a.getId(), a.getPlanoId(), a.getPlanoNome(), a.getPreco(), a.getStatus(),
                a.getValidaAte(), a.getLinkPagamento(), usosNoMes(a.getClienteId(), YearMonth.now(clock)),
                plano != null ? plano.getUsosPorMes() : null,
                plano != null ? plano.getServicoIds().stream().sorted().toList() : List.of(), cliente);
    }

    private List<PlanoResponse> responder(List<Plano> planos) {
        Set<Long> ids = planos.stream().flatMap(p -> p.getServicoIds().stream()).collect(Collectors.toSet());
        Map<Long, Servico> servicos = servicoRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Servico::getId, Function.identity()));
        return planos.stream().map(p -> {
            List<Long> sids = p.getServicoIds().stream().sorted().toList();
            List<String> nomes = sids.stream().map(servicos::get).filter(Objects::nonNull).map(Servico::getNome).toList();
            return new PlanoResponse(p.getId(), p.getNome(), p.getDescricao(), p.getPreco(), p.getUsosPorMes(),
                    sids, nomes, p.isAtivo());
        }).toList();
    }
}
