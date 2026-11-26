package com.barber.backend.service;

import com.barber.backend.dto.controle.Controle.*;
import com.barber.backend.entity.Agendamento;
import com.barber.backend.entity.FormaPagamento;
import com.barber.backend.entity.StatusAgendamento;
import com.barber.backend.entity.User;
import com.barber.backend.entity.VendaProduto;
import com.barber.backend.repository.AgendamentoRepository;
import com.barber.backend.repository.UserRepository;
import com.barber.backend.repository.VendaProdutoRepository;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Tela Controle do dono: o que ajuda a pegar "caixa 2".
 *  - Pendências: horário que já passou e ninguém deu baixa (concluído, pago ou faltou).
 *  - Caixa do dia: quanto cada barbeiro deveria ter recebido em mãos na barbearia.
 */
@Service
public class ControleService {

    public static final int DIAS_PENDENCIAS = 30;

    private final AgendamentoRepository agendamentoRepository;
    private final UserRepository userRepository;
    private final VendaProdutoRepository vendaRepository;
    private final Clock clock;

    public ControleService(AgendamentoRepository agendamentoRepository, UserRepository userRepository,
                           VendaProdutoRepository vendaRepository, Clock clock) {
        this.agendamentoRepository = agendamentoRepository;
        this.userRepository = userRepository;
        this.vendaRepository = vendaRepository;
        this.clock = clock;
    }

    /** Sem baixa = ainda "marcado" e o horário já acabou. */
    private static boolean semBaixa(Agendamento a, LocalDateTime agora) {
        return a.getStatus() == StatusAgendamento.AGENDADO && !a.getFim().isAfter(agora);
    }

    @Transactional(readOnly = true)
    public Pendencias pendencias() {
        LocalDateTime agora = LocalDateTime.now(clock);
        List<Agendamento> sem = agendamentoRepository.findByInicioGreaterThanEqualAndInicioLessThanOrderByInicioAsc(
                        agora.toLocalDate().minusDays(DIAS_PENDENCIAS).atStartOfDay(), agora).stream()
                .filter(a -> semBaixa(a, agora)).toList();

        Map<Long, String> nomes = nomes(sem.stream().flatMap(a -> java.util.stream.Stream.of(a.getBarbeiroId(), a.getClienteId())).toList());
        List<PendenciasDoBarbeiro> porBarbeiro = sem.stream()
                .collect(Collectors.groupingBy(Agendamento::getBarbeiroId, LinkedHashMap::new, Collectors.toList()))
                .entrySet().stream()
                .map(e -> new PendenciasDoBarbeiro(e.getKey(), nomes.getOrDefault(e.getKey(), "—"), e.getValue().size(),
                        soma(e.getValue()),
                        e.getValue().stream().sorted(Comparator.comparing(Agendamento::getInicio).reversed())
                                .map(a -> new Pendente(a.getId(), a.getInicio(), nomes.getOrDefault(a.getClienteId(), "cliente"),
                                        a.getServicoNome(), a.getPreco(), a.getFormaPagamento(), a.isPago()))
                                .toList()))
                .sorted(Comparator.comparingInt(PendenciasDoBarbeiro::quantidade).reversed())
                .toList();
        return new Pendencias(sem.size(), soma(sem), porBarbeiro);
    }

    @Transactional(readOnly = true)
    public CaixaDoDia caixa(LocalDate data) {
        LocalDateTime agora = LocalDateTime.now(clock);
        List<Agendamento> doDia = agendamentoRepository.findByInicioGreaterThanEqualAndInicioLessThanOrderByInicioAsc(
                data.atStartOfDay(), data.plusDays(1).atStartOfDay());
        List<VendaProduto> vendas = vendaRepository.findByDataGreaterThanEqualAndDataLessThanOrderByDataDesc(data, data.plusDays(1));

        Set<Long> barbeiros = new LinkedHashSet<>();
        doDia.forEach(a -> barbeiros.add(a.getBarbeiroId()));
        vendas.stream().map(VendaProduto::getBarbeiroId).filter(Objects::nonNull).forEach(barbeiros::add);
        Map<Long, String> nomes = nomes(new ArrayList<>(barbeiros));

        List<CaixaDoBarbeiro> porBarbeiro = new ArrayList<>();
        for (Long id : barbeiros) {
            List<Agendamento> dele = doDia.stream().filter(a -> a.getBarbeiroId().equals(id)).toList();
            // Pagar na barbearia: entrou em mãos se foi concluído ou marcado como pago.
            List<Agendamento> naBarbearia = dele.stream()
                    .filter(a -> a.getFormaPagamento() == FormaPagamento.PAGAR_NA_BARBEARIA)
                    .filter(a -> a.getStatus() == StatusAgendamento.CONCLUIDO
                            || (a.isPago() && a.getStatus() != StatusAgendamento.CANCELADO))
                    .toList();
            List<Agendamento> online = dele.stream()
                    .filter(a -> a.getFormaPagamento() == FormaPagamento.PAGO_ONLINE && a.isPago()
                            && a.getStatus() != StatusAgendamento.CANCELADO && a.getDestinoEstorno() == null).toList();
            int plano = (int) dele.stream().filter(a -> a.getFormaPagamento() == FormaPagamento.PLANO
                    && a.getStatus() == StatusAgendamento.CONCLUIDO).count();
            int credito = (int) dele.stream().filter(a -> a.getFormaPagamento() == FormaPagamento.CREDITO
                    && a.getStatus() == StatusAgendamento.CONCLUIDO).count();
            int faltas = (int) dele.stream().filter(a -> a.getStatus() == StatusAgendamento.FALTOU).count();
            int pendentes = (int) dele.stream().filter(a -> semBaixa(a, agora)).count();
            BigDecimal produtos = vendas.stream().filter(v -> id.equals(v.getBarbeiroId()))
                    .map(VendaProduto::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);

            porBarbeiro.add(new CaixaDoBarbeiro(id, nomes.getOrDefault(id, "—"),
                    naBarbearia.size(), soma(naBarbearia), online.size(), soma(online),
                    plano, credito, faltas, pendentes, produtos));
        }
        porBarbeiro.sort(Comparator.comparing(CaixaDoBarbeiro::barbeiro, String.CASE_INSENSITIVE_ORDER));

        BigDecimal produtosTotal = vendas.stream().map(VendaProduto::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add);
        return new CaixaDoDia(data,
                porBarbeiro.stream().map(CaixaDoBarbeiro::naBarbearia).reduce(BigDecimal.ZERO, BigDecimal::add),
                porBarbeiro.stream().map(CaixaDoBarbeiro::online).reduce(BigDecimal.ZERO, BigDecimal::add),
                produtosTotal,
                porBarbeiro.stream().mapToInt(CaixaDoBarbeiro::pendentes).sum(),
                porBarbeiro);
    }

    private Map<Long, String> nomes(List<Long> ids) {
        return userRepository.findAllById(new HashSet<>(ids)).stream()
                .collect(Collectors.toMap(User::getId, User::getName, (x, y) -> x));
    }

    private static BigDecimal soma(List<Agendamento> ags) {
        return ags.stream().map(Agendamento::getPreco).reduce(BigDecimal.ZERO, BigDecimal::add);
    }
}
