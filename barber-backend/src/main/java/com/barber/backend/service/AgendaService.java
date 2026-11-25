package com.barber.backend.service;

import com.barber.backend.dto.agenda.AgendamentoResponse;
import com.barber.backend.dto.agenda.NovoAgendamentoRequest;
import com.barber.backend.dto.agenda.ProfissionalResponse;
import com.barber.backend.dto.agenda.ReagendarRequest;
import com.barber.backend.dto.painel.HorarioDto;
import com.barber.backend.entity.*;
import com.barber.backend.exception.ApiException;
import com.barber.backend.repository.*;
import com.barber.backend.security.AuthUser;
import com.barber.backend.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.*;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Coração do agendamento: calcula horários livres, cria, cancela e reagenda.
 *
 * Um horário está livre quando:
 *  - a barbearia está aberta nesse dia e o serviço cabe antes de fechar;
 *  - não cai na pausa (almoço), num feriado/bloqueio da barbearia ou numa folga/bloqueio do barbeiro;
 *  - o barbeiro não tem outro agendamento que encoste nesse período;
 *  - ainda não passou.
 */
@Service
public class AgendaService {

    /** Até quantos dias à frente o cliente pode agendar. */
    public static final int DIAS_A_FRENTE = 60;

    private static final java.time.format.DateTimeFormatter DIA = java.time.format.DateTimeFormatter.ofPattern("dd/MM HH:mm");

    private final AgendamentoRepository agendamentoRepository;
    private final UserRepository userRepository;
    private final ServicoRepository servicoRepository;
    private final BloqueioRepository bloqueioRepository;
    private final BarbeariaRepository barbeariaRepository;
    private final HorarioService horarioService;
    private final PromocaoService promocaoService;
    private final CreditoService creditoService;
    private final com.barber.backend.pagamento.PagamentoService pagamentoService;
    private final PlanoService planoService;
    private final Clock clock;

    public AgendaService(AgendamentoRepository agendamentoRepository,
                         UserRepository userRepository,
                         ServicoRepository servicoRepository,
                         BloqueioRepository bloqueioRepository,
                         BarbeariaRepository barbeariaRepository,
                         HorarioService horarioService,
                         PromocaoService promocaoService,
                         CreditoService creditoService,
                         com.barber.backend.pagamento.PagamentoService pagamentoService,
                         PlanoService planoService,
                         Clock clock) {
        this.agendamentoRepository = agendamentoRepository;
        this.userRepository = userRepository;
        this.servicoRepository = servicoRepository;
        this.bloqueioRepository = bloqueioRepository;
        this.barbeariaRepository = barbeariaRepository;
        this.horarioService = horarioService;
        this.promocaoService = promocaoService;
        this.creditoService = creditoService;
        this.pagamentoService = pagamentoService;
        this.planoService = planoService;
        this.clock = clock;
    }

    // ================= Consultas =================

    /** Quem o cliente pode escolher: barbeiros ativos (e o dono, se ele atende). */
    @Transactional(readOnly = true)
    public List<ProfissionalResponse> profissionais() {
        return userRepository.findAll().stream()
                .filter(User::isProfissional)
                .sorted(Comparator.comparing(User::getName, String.CASE_INSENSITIVE_ORDER))
                .map(ProfissionalResponse::de)
                .toList();
    }

    @Transactional(readOnly = true)
    public List<LocalTime> horariosLivres(Long servicoId, Long barbeiroId, LocalDate data) {
        Servico servico = servicoAtivo(servicoId);
        User barbeiro = profissional(barbeiroId);
        return calcularLivres(servico.getDuracaoMinutos(), barbeiro.getId(), data, null);
    }

    // ================= Cliente =================

    @Transactional
    public AgendamentoResponse agendar(AuthUser usuario, NovoAgendamentoRequest req) {
        Servico servico = servicoAtivo(req.servicoId());
        User barbeiro = travarProfissional(req.barbeiroId());

        exigirHorarioLivre(servico.getDuracaoMinutos(), barbeiro.getId(), req.inicio(), null);

        // Preço do dia, já com a melhor promoção.
        var preco = promocaoService.preco(servico, req.inicio().toLocalDate());
        Barbearia barbearia = barbeariaAtual();
        int formas = (req.pagarOnline() ? 1 : 0) + (req.usarCredito() ? 1 : 0) + (req.usarPlano() ? 1 : 0);
        if (formas > 1) {
            throw ApiException.invalido("Escolha só uma forma de pagamento.");
        }
        if (req.pagarOnline() && !pagamentoService.disponivel(barbearia)) {
            throw ApiException.invalido("Esta barbearia não aceita pagamento online no momento.");
        }
        if (req.usarCredito() && creditoService.saldo(usuario.userId()).compareTo(preco.preco()) < 0) {
            throw ApiException.invalido("Seu crédito não cobre o valor deste serviço.");
        }

        // Plano: confere se cobre este serviço/dia e se ainda tem usos no mês.
        String planoNome = req.usarPlano()
                ? planoService.exigirUso(usuario.userId(), servico.getId(), req.inicio().toLocalDate())
                : null;

        Agendamento a = new Agendamento();
        a.setBarbeariaId(TenantContext.get());
        a.setClienteId(usuario.userId());
        a.setBarbeiroId(barbeiro.getId());
        a.setServicoId(servico.getId());
        a.setServicoNome(servico.getNome());
        a.setPreco(preco.preco());
        a.setPrecoOriginal(preco.precoOriginal());
        a.setPromocaoNome(preco.promocaoNome());
        a.setInicio(req.inicio());
        a.setFim(req.inicio().plusMinutes(servico.getDuracaoMinutos()));
        a.setFormaPagamento(req.usarCredito() ? FormaPagamento.CREDITO
                : req.pagarOnline() ? FormaPagamento.PAGO_ONLINE
                : req.usarPlano() ? FormaPagamento.PLANO
                : FormaPagamento.PAGAR_NA_BARBEARIA);
        if (req.usarPlano()) {
            // Já pago pela mensalidade: não entra no valor a receber do dia.
            a.setPreco(java.math.BigDecimal.ZERO);
            a.setPrecoOriginal(servico.getPreco());
            a.setPromocaoNome("Plano " + planoNome);
            a.setPago(true);
            a.setPagoEm(Instant.now(clock));
        }
        if (req.usarCredito()) {
            a.setPago(true);
            a.setPagoEm(Instant.now(clock));
        }
        a = agendamentoRepository.save(a);

        if (req.pagarOnline()) {
            // Cria a cobrança no Asaas; se falhar, nada é salvo (a transação inteira volta atrás).
            pagamentoService.cobrar(a, barbearia, req.meioPagamento());
        }

        if (req.usarCredito()) {
            creditoService.lancar(usuario.userId(), a.getPreco().negate(),
                    "Usado em " + a.getServicoNome() + " (" + DIA.format(a.getInicio()) + ")", a.getId());
        }
        return respostas(List.of(a), usuario).get(0);
    }

    /** Agendamentos de quem está logado, do mais recente ao mais antigo. */
    @Transactional(readOnly = true)
    public List<AgendamentoResponse> meus(AuthUser usuario) {
        return respostas(agendamentoRepository.findByClienteIdOrderByInicioDesc(usuario.userId()), usuario);
    }

    @Transactional
    public AgendamentoResponse cancelar(AuthUser usuario, Long id, String destino) {
        Agendamento a = buscarVisivel(usuario, id);
        if (a.getStatus() != StatusAgendamento.AGENDADO) {
            throw ApiException.invalido("Este agendamento não pode mais ser cancelado.");
        }
        exigirDentroDoPrazo(usuario, a);
        a.setStatus(StatusAgendamento.CANCELADO);
        a.setCanceladoEm(Instant.now(clock));
        if (a.getFormaPagamento() == FormaPagamento.PAGO_ONLINE && !a.isPago()) {
            pagamentoService.cancelarCobrancaPendente(a); // desistiu antes de pagar
            a.setLinkPagamento(null);
        }
        estornar(a, destino);
        return respostas(List.of(a), usuario).get(0);
    }

    /**
     * Corte que já estava pago e foi cancelado: o valor vira crédito ou é reembolsado.
     * - Pago com crédito: o crédito sempre volta.
     * - Pago online: segue a regra da barbearia (ou a escolha do cliente, se a regra deixar).
     */
    private void estornar(Agendamento a, String destino) {
        if (!a.isPago()) return;
        if (a.getFormaPagamento() != FormaPagamento.CREDITO && a.getFormaPagamento() != FormaPagamento.PAGO_ONLINE) return;

        String escolha;
        if (a.getFormaPagamento() == FormaPagamento.CREDITO) {
            escolha = "CREDITO";
        } else {
            escolha = switch (barbeariaAtual().getPoliticaCancelamentoPago()) {
                case CREDITO -> "CREDITO";
                case REEMBOLSO -> "REEMBOLSO";
                case CLIENTE_ESCOLHE -> {
                    if (!"CREDITO".equals(destino) && !"REEMBOLSO".equals(destino)) {
                        throw ApiException.invalido("Escolha se quer o dinheiro de volta ou crédito.");
                    }
                    yield destino;
                }
            };
        }

        a.setDestinoEstorno(escolha);
        if ("CREDITO".equals(escolha)) {
            creditoService.lancar(a.getClienteId(), a.getPreco(),
                    "Cancelamento de " + a.getServicoNome() + " (" + DIA.format(a.getInicio()) + ")", a.getId());
        }
        if ("REEMBOLSO".equals(escolha)) {
            pagamentoService.reembolsar(a); // devolve pelo Asaas (Pix/cartão)
        }
    }

    @Transactional
    public AgendamentoResponse reagendar(AuthUser usuario, Long id, ReagendarRequest req) {
        Agendamento a = buscarVisivel(usuario, id);
        boolean ehCliente = a.getClienteId().equals(usuario.userId());
        if (!ehCliente && usuario.papel() != Papel.DONO) {
            throw ApiException.naoEncontrado("Agendamento não encontrado.");
        }
        if (a.getStatus() != StatusAgendamento.AGENDADO) {
            throw ApiException.invalido("Este agendamento não pode mais ser reagendado.");
        }
        exigirDentroDoPrazo(usuario, a);

        User barbeiro = travarProfissional(req.barbeiroId());
        int duracao = (int) Duration.between(a.getInicio(), a.getFim()).toMinutes();
        exigirHorarioLivre(duracao, barbeiro.getId(), req.inicio(), a.getId());

        a.setBarbeiroId(barbeiro.getId());
        a.setInicio(req.inicio());
        a.setFim(req.inicio().plusMinutes(duracao));
        return respostas(List.of(a), usuario).get(0);
    }

    // ================= Equipe (dono e barbeiro) =================

    /** Agenda do dia. Barbeiro vê só a dele; dono vê todas (ou filtra por barbeiro). */
    @Transactional(readOnly = true)
    public List<AgendamentoResponse> agendaDoDia(AuthUser usuario, LocalDate data, Long barbeiroId) {
        List<Agendamento> doDia = agendamentoRepository.findByInicioGreaterThanEqualAndInicioLessThanOrderByInicioAsc(
                data.atStartOfDay(), data.plusDays(1).atStartOfDay());
        Long filtro = usuario.papel() == Papel.DONO ? barbeiroId : usuario.userId();
        if (filtro != null) {
            doDia = doDia.stream().filter(a -> a.getBarbeiroId().equals(filtro)).toList();
        }
        return respostas(doDia, usuario);
    }

    @Transactional
    public AgendamentoResponse concluir(AuthUser usuario, Long id) {
        Agendamento a = buscarDaEquipe(usuario, id);
        if (a.getStatus() != StatusAgendamento.AGENDADO) {
            throw ApiException.invalido("Só dá para concluir um agendamento que está marcado.");
        }
        if (a.getInicio().isAfter(LocalDateTime.now(clock))) {
            throw ApiException.invalido("Este atendimento ainda não começou.");
        }
        a.setStatus(StatusAgendamento.CONCLUIDO);
        return respostas(List.of(a), usuario).get(0);
    }

    @Transactional
    public AgendamentoResponse marcarPago(AuthUser usuario, Long id, boolean pago) {
        Agendamento a = buscarDaEquipe(usuario, id);
        if (a.getStatus() == StatusAgendamento.CANCELADO) {
            throw ApiException.invalido("Agendamento cancelado não pode ser marcado como pago.");
        }
        a.setPago(pago);
        a.setPagoEm(pago ? Instant.now(clock) : null);
        return respostas(List.of(a), usuario).get(0);
    }

    // ================= Cálculo dos horários =================

    private List<LocalTime> calcularLivres(int duracao, Long barbeiroId, LocalDate data, Long ignorarAgendamentoId) {
        LocalDateTime agora = LocalDateTime.now(clock);
        if (data.isBefore(agora.toLocalDate()) || data.isAfter(agora.toLocalDate().plusDays(DIAS_A_FRENTE))) {
            return List.of();
        }

        HorarioDto dia = horarioService.listar().stream()
                .filter(h -> h.diaSemana() == data.getDayOfWeek())
                .findFirst()
                .orElse(null);
        if (dia == null || !dia.aberto()) {
            return List.of();
        }

        LocalDateTime abre = data.atTime(dia.abre());
        LocalDateTime fecha = data.atTime(dia.fecha());

        // Períodos ocupados nesse dia, para esse barbeiro.
        List<Periodo> ocupados = new ArrayList<>();
        if (dia.pausaInicio() != null) {
            ocupados.add(new Periodo(data.atTime(dia.pausaInicio()), data.atTime(dia.pausaFim())));
        }
        bloqueioRepository.findByInicioLessThanAndFimGreaterThan(fecha, abre).stream()
                .filter(b -> b.getBarbeiroId() == null || b.getBarbeiroId().equals(barbeiroId))
                .forEach(b -> ocupados.add(new Periodo(b.getInicio(), b.getFim())));
        agendamentoRepository.findByBarbeiroIdAndStatusNotAndInicioLessThanAndFimGreaterThan(
                        barbeiroId, StatusAgendamento.CANCELADO, fecha, abre).stream()
                .filter(a -> !a.getId().equals(ignorarAgendamentoId))
                .forEach(a -> ocupados.add(new Periodo(a.getInicio(), a.getFim())));

        int passo = barbeariaAtual().getIntervaloAgendaMinutos();
        List<LocalTime> livres = new ArrayList<>();
        for (LocalDateTime inicio = abre; !inicio.plusMinutes(duracao).isAfter(fecha); inicio = inicio.plusMinutes(passo)) {
            Periodo candidato = new Periodo(inicio, inicio.plusMinutes(duracao));
            if (inicio.isAfter(agora) && ocupados.stream().noneMatch(candidato::encosta)) {
                livres.add(inicio.toLocalTime());
            }
        }
        return livres;
    }

    private void exigirHorarioLivre(int duracao, Long barbeiroId, LocalDateTime inicio, Long ignorar) {
        List<LocalTime> livres = calcularLivres(duracao, barbeiroId, inicio.toLocalDate(), ignorar);
        if (!livres.contains(inicio.toLocalTime())) {
            throw ApiException.conflito("Este horário não está mais disponível. Escolha outro.");
        }
    }

    /** [inicio, fim) — dois períodos "encostam" se um começa antes do outro terminar. */
    private record Periodo(LocalDateTime inicio, LocalDateTime fim) {
        boolean encosta(Periodo outro) {
            return inicio.isBefore(outro.fim) && outro.inicio.isBefore(fim);
        }
    }

    // ================= Regras de acesso =================

    /** Cliente vê os seus; barbeiro vê os seus como cliente e os que ele atende; dono vê todos. */
    private Agendamento buscarVisivel(AuthUser usuario, Long id) {
        Agendamento a = Registros.buscar(agendamentoRepository, id, "Agendamento");
        boolean visivel = usuario.papel() == Papel.DONO
                || a.getClienteId().equals(usuario.userId())
                || (usuario.papel() == Papel.BARBEIRO && a.getBarbeiroId().equals(usuario.userId()));
        if (!visivel) {
            throw ApiException.naoEncontrado("Agendamento não encontrado.");
        }
        return a;
    }

    private Agendamento buscarDaEquipe(AuthUser usuario, Long id) {
        Agendamento a = Registros.buscar(agendamentoRepository, id, "Agendamento");
        boolean pode = usuario.papel() == Papel.DONO
                || (usuario.papel() == Papel.BARBEIRO && a.getBarbeiroId().equals(usuario.userId()));
        if (!pode) {
            throw ApiException.naoEncontrado("Agendamento não encontrado.");
        }
        return a;
    }

    /** O prazo de cancelamento vale para o cliente; o dono e o barbeiro do atendimento podem sempre. */
    private void exigirDentroDoPrazo(AuthUser usuario, Agendamento a) {
        if (!podeAlterar(usuario, a, barbeariaAtual().getPrazoCancelamentoMinutos())) {
            throw ApiException.invalido("O prazo para cancelar ou reagendar este horário já passou. Fale com a barbearia.");
        }
    }

    private boolean podeAlterar(AuthUser usuario, Agendamento a, int prazoMinutos) {
        if (a.getStatus() != StatusAgendamento.AGENDADO) return false;
        if (usuario.papel() == Papel.DONO) return true;
        if (usuario.papel() == Papel.BARBEIRO && a.getBarbeiroId().equals(usuario.userId())) return true;
        return LocalDateTime.now(clock).isBefore(a.getInicio().minusMinutes(prazoMinutos));
    }

    // ================= Ajudantes =================

    private Servico servicoAtivo(Long id) {
        Servico s = Registros.buscar(servicoRepository, id, "Serviço");
        if (!s.isAtivo()) {
            throw ApiException.naoEncontrado("Serviço não encontrado.");
        }
        return s;
    }

    private User profissional(Long id) {
        User u = Registros.buscar(userRepository, id, "Barbeiro");
        if (!u.isProfissional()) {
            throw ApiException.naoEncontrado("Barbeiro não encontrado.");
        }
        return u;
    }

    /** Igual a profissional(), mas trava a linha do barbeiro até o fim da transação (evita agendamento duplo). */
    private User travarProfissional(Long id) {
        return userRepository.travarPorId(id)
                .filter(u -> u.getBarbeariaId().equals(TenantContext.get()))
                .filter(User::isProfissional)
                .orElseThrow(() -> ApiException.naoEncontrado("Barbeiro não encontrado."));
    }

    private Barbearia barbeariaAtual() {
        return barbeariaRepository.findById(TenantContext.get())
                .orElseThrow(() -> ApiException.naoEncontrado("Barbearia não encontrada."));
    }

    /** O link de pagamento só aparece para o próprio cliente, enquanto falta pagar. */
    private static String linkPara(AuthUser usuario, Agendamento a) {
        boolean pendente = a.getFormaPagamento() == FormaPagamento.PAGO_ONLINE && !a.isPago()
                && a.getStatus() == StatusAgendamento.AGENDADO;
        return pendente && a.getClienteId().equals(usuario.userId()) ? a.getLinkPagamento() : null;
    }

    private LocalDateTime pagarAte(Agendamento a) {
        if (a.getFormaPagamento() != FormaPagamento.PAGO_ONLINE || a.isPago() || a.getCriadoEm() == null) return null;
        return LocalDateTime.ofInstant(a.getCriadoEm().plus(pagamentoService.prazoParaPagar()), clock.getZone());
    }

    private List<AgendamentoResponse> respostas(List<Agendamento> lista, AuthUser usuario) {
        if (lista.isEmpty()) return List.of();
        int prazo = barbeariaAtual().getPrazoCancelamentoMinutos();

        Set<Long> ids = new HashSet<>();
        lista.forEach(a -> {
            ids.add(a.getBarbeiroId());
            ids.add(a.getClienteId());
        });
        Map<Long, User> pessoas = userRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));

        return lista.stream().map(a -> {
            User barbeiro = pessoas.get(a.getBarbeiroId());
            User cliente = pessoas.get(a.getClienteId());
            // Dados do cliente só para a equipe que atende.
            boolean equipe = usuario.papel() == Papel.DONO
                    || (usuario.papel() == Papel.BARBEIRO && a.getBarbeiroId().equals(usuario.userId()));
            AgendamentoResponse.Cliente dadosCliente = equipe && cliente != null
                    ? new AgendamentoResponse.Cliente(cliente.getId(), cliente.getName(), cliente.getPhone(), cliente.getEmail())
                    : null;
            return new AgendamentoResponse(a.getId(), a.getInicio(), a.getFim(), a.getStatus(), a.getFormaPagamento(),
                    a.isPago(), a.getServicoId(), a.getServicoNome(), a.getPreco(),
                    a.getPrecoOriginal() != null ? a.getPrecoOriginal() : a.getPreco(), a.getPromocaoNome(), a.getBarbeiroId(),
                    barbeiro != null ? barbeiro.getName() : "—", dadosCliente,
                    podeAlterar(usuario, a, prazo), a.getInicio().minusMinutes(prazo), a.getDestinoEstorno(),
                    linkPara(usuario, a), pagarAte(a));
        }).toList();
    }
}
