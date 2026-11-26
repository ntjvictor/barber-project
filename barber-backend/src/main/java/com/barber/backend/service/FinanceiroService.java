package com.barber.backend.service;

import com.barber.backend.dto.financeiro.Financeiro.*;
import com.barber.backend.entity.*;
import com.barber.backend.exception.ApiException;
import com.barber.backend.repository.*;
import com.barber.backend.security.AuthUser;
import com.barber.backend.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.*;
import java.time.format.TextStyle;
import java.time.temporal.ChronoUnit;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Despesas, vendas de produtos e as dashboards (dono e barbeiro).
 *
 * Regras das contas (as mesmas que aparecem explicadas na tela):
 *  - Serviços: atendimentos não cancelados que foram pagos ou concluídos, pelo dia do atendimento.
 *    Atendimentos do plano entram como R$ 0 aqui (o dinheiro entra pela mensalidade).
 *  - Planos: mensalidades recebidas no período.
 *  - Produtos: vendas registradas no período.
 *  - Comissão: % do barbeiro sobre os serviços que ele já realizou (concluídos, ou pagos e já passados).
 *    No plano, a comissão é sobre o preço cheio do serviço.
 *  - Líquido = bruto − despesas − comissões.
 */
@Service
public class FinanceiroService {

    private static final Locale PT = Locale.forLanguageTag("pt-BR");

    private final AgendamentoRepository agendamentoRepository;
    private final DespesaRepository despesaRepository;
    private final VendaProdutoRepository vendaRepository;
    private final RecebimentoPlanoRepository recebimentoRepository;
    private final AssinaturaRepository assinaturaRepository;
    private final PlanoRepository planoRepository;
    private final ProdutoRepository produtoRepository;
    private final UserRepository userRepository;
    private final Clock clock;

    public FinanceiroService(AgendamentoRepository agendamentoRepository, DespesaRepository despesaRepository,
                             VendaProdutoRepository vendaRepository, RecebimentoPlanoRepository recebimentoRepository,
                             AssinaturaRepository assinaturaRepository, PlanoRepository planoRepository,
                             ProdutoRepository produtoRepository, UserRepository userRepository, Clock clock) {
        this.agendamentoRepository = agendamentoRepository;
        this.despesaRepository = despesaRepository;
        this.vendaRepository = vendaRepository;
        this.recebimentoRepository = recebimentoRepository;
        this.assinaturaRepository = assinaturaRepository;
        this.planoRepository = planoRepository;
        this.produtoRepository = produtoRepository;
        this.userRepository = userRepository;
        this.clock = clock;
    }

    // ================= Despesas =================

    @Transactional(readOnly = true)
    public List<DespesaResponse> despesas(LocalDate de, LocalDate ate) {
        List<Despesa> lista = despesaRepository.findByDataGreaterThanEqualAndDataLessThanOrderByDataDesc(de, ate.plusDays(1));
        Map<Long, String> nomes = nomesProdutos(lista.stream().map(Despesa::getProdutoId).filter(Objects::nonNull).toList());
        return lista.stream().map(d -> new DespesaResponse(d.getId(), d.getDescricao(), d.getCategoria(), d.getValor(),
                d.getData(), d.getProdutoId(), d.getProdutoId() == null ? null : nomes.get(d.getProdutoId()),
                d.getQuantidade())).toList();
    }

    @Transactional
    public void criarDespesa(DespesaRequest req) {
        Despesa d = new Despesa();
        d.setBarbeariaId(TenantContext.get());
        d.setDescricao(req.descricao().trim());
        d.setCategoria(req.categoria());
        d.setValor(req.valor());
        d.setData(req.data());
        if (req.produtoId() != null) {
            if (req.quantidade() == null) throw ApiException.invalido("Informe quantas unidades foram compradas.");
            Produto p = Registros.buscar(produtoRepository, req.produtoId(), "Produto");
            p.setEstoque((p.getEstoque() == null ? 0 : p.getEstoque()) + req.quantidade()); // compra entra no estoque
            d.setProdutoId(p.getId());
            d.setQuantidade(req.quantidade());
        }
        despesaRepository.save(d);
    }

    @Transactional
    public void removerDespesa(Long id) {
        Despesa d = Registros.buscar(despesaRepository, id, "Despesa");
        if (d.getProdutoId() != null && d.getQuantidade() != null) {
            produtoRepository.findById(d.getProdutoId()).ifPresent(p -> {
                if (p.getEstoque() != null) p.setEstoque(Math.max(0, p.getEstoque() - d.getQuantidade()));
            });
        }
        despesaRepository.delete(d);
    }

    // ================= Vendas de produtos =================

    @Transactional(readOnly = true)
    public List<VendaResponse> vendas(LocalDate de, LocalDate ate) {
        List<VendaProduto> lista = vendaRepository.findByDataGreaterThanEqualAndDataLessThanOrderByDataDesc(de, ate.plusDays(1));
        Map<Long, String> pessoas = nomesPessoas(lista.stream().map(VendaProduto::getBarbeiroId).filter(Objects::nonNull).toList());
        return lista.stream().map(v -> new VendaResponse(v.getId(), v.getProdutoId(), v.getProdutoNome(), v.getQuantidade(),
                v.getValorUnitario(), v.getTotal(), v.getData(), v.getBarbeiroId(),
                v.getBarbeiroId() == null ? null : pessoas.get(v.getBarbeiroId()))).toList();
    }

    @Transactional
    public void registrarVenda(VendaRequest req) {
        Produto p = Registros.buscar(produtoRepository, req.produtoId(), "Produto");
        if (p.getEstoque() != null && p.getEstoque() < req.quantidade()) {
            throw ApiException.invalido("Estoque insuficiente: há " + p.getEstoque() + " unidade(s) de " + p.getNome() + ".");
        }
        if (req.barbeiroId() != null) {
            Registros.buscar(userRepository, req.barbeiroId(), "Barbeiro");
        }
        BigDecimal unitario = req.valorUnitario() != null ? req.valorUnitario() : p.getPreco();

        VendaProduto v = new VendaProduto();
        v.setBarbeariaId(TenantContext.get());
        v.setProdutoId(p.getId());
        v.setProdutoNome(p.getNome());
        v.setQuantidade(req.quantidade());
        v.setValorUnitario(unitario);
        v.setTotal(unitario.multiply(BigDecimal.valueOf(req.quantidade())));
        v.setData(req.data());
        v.setBarbeiroId(req.barbeiroId());
        vendaRepository.save(v);

        if (p.getEstoque() != null) p.setEstoque(p.getEstoque() - req.quantidade());
    }

    @Transactional
    public void removerVenda(Long id) {
        VendaProduto v = Registros.buscar(vendaRepository, id, "Venda");
        produtoRepository.findById(v.getProdutoId()).ifPresent(p -> {
            if (p.getEstoque() != null) p.setEstoque(p.getEstoque() + v.getQuantidade()); // devolve ao estoque
        });
        vendaRepository.delete(v);
    }

    // ================= Dashboard do dono =================

    @Transactional(readOnly = true)
    public Dashboard dashboard(String periodo, LocalDate referencia, Long barbeiroFiltro) {
        Janela j = janela(periodo, referencia);
        Numeros atual = calcular(j, barbeiroFiltro);
        Numeros anterior = calcular(j.anterior(), barbeiroFiltro);

        int concluidos = (int) atual.ags.stream().filter(a -> a.getStatus() == StatusAgendamento.CONCLUIDO).count();
        int cancelados = (int) atual.agsTodos.stream().filter(a -> a.getStatus() == StatusAgendamento.CANCELADO).count();
        long pagantes = atual.ags.stream().filter(this::contaComoReceita).filter(a -> a.getPreco().signum() > 0).count();
        int clientes = (int) atual.ags.stream().filter(this::realizado).map(Agendamento::getClienteId).distinct().count();

        Resumo resumo = new Resumo(atual.bruto(), soma(atual.servicos), soma(atual.produtos), soma(atual.planos),
                soma(atual.despesas), soma(atual.comissoes), atual.liquido(), atual.ags.size(), concluidos, cancelados,
                dividir(soma(atual.servicos), pagantes), clientes,
                variacao(atual.bruto(), anterior.bruto()), variacao(atual.liquido(), anterior.liquido()));

        List<Ponto> serie = new ArrayList<>();
        for (int i = 0; i < j.pontos(); i++) {
            BigDecimal liquido = atual.servicos[i].add(atual.produtos[i]).add(atual.planos[i])
                    .subtract(atual.despesas[i]).subtract(atual.comissoes[i]);
            serie.add(new Ponto(j.rotulo(i), j.inicioDoPonto(i), atual.servicos[i], atual.produtos[i], atual.planos[i],
                    atual.despesas[i], atual.comissoes[i], liquido, atual.atendimentos[i]));
        }

        // Receita por origem e despesas por categoria (para as barras horizontais)
        List<Fatia> origem = List.of(
                new Fatia("Serviços", soma(atual.servicos), pagantes),
                new Fatia("Planos", soma(atual.planos), atual.recebimentos.size()),
                new Fatia("Produtos", soma(atual.produtos), atual.vendas.stream().mapToInt(VendaProduto::getQuantidade).sum()));
        List<Fatia> porCategoria = atual.despesasLista.stream()
                .collect(Collectors.groupingBy(Despesa::getCategoria))
                .entrySet().stream()
                .map(e -> new Fatia(nomeCategoria(e.getKey()),
                        e.getValue().stream().map(Despesa::getValor).reduce(BigDecimal.ZERO, BigDecimal::add), e.getValue().size()))
                .sorted(Comparator.comparing(Fatia::valor).reversed()).toList();
        List<Fatia> topServicos = atual.ags.stream().filter(this::realizado)
                .collect(Collectors.groupingBy(Agendamento::getServicoNome)).entrySet().stream()
                .map(e -> new Fatia(e.getKey(), e.getValue().stream().filter(this::contaComoReceita).map(Agendamento::getPreco)
                        .reduce(BigDecimal.ZERO, BigDecimal::add), e.getValue().size()))
                .sorted(Comparator.comparingLong(Fatia::quantidade).reversed()).limit(8).toList();
        List<Fatia> topProdutos = atual.vendas.stream().collect(Collectors.groupingBy(VendaProduto::getProdutoNome))
                .entrySet().stream()
                .map(e -> new Fatia(e.getKey(), e.getValue().stream().map(VendaProduto::getTotal).reduce(BigDecimal.ZERO, BigDecimal::add),
                        e.getValue().stream().mapToInt(VendaProduto::getQuantidade).sum()))
                .sorted(Comparator.comparing(Fatia::valor).reversed()).limit(8).toList();

        return new Dashboard(j.nome, j.inicio, j.fim.minusDays(1), resumo, serie, barbeiros(j, atual), origem, porCategoria,
                topServicos, topProdutos, planos(j, atual));
    }

    private List<BarbeiroLinha> barbeiros(Janela j, Numeros n) {
        // Quem atende hoje + quem aparece nos números do período (ex.: barbeiro que saiu)
        Set<Long> ids = new HashSet<>();
        userRepository.findAll().stream().filter(User::isProfissional).forEach(u -> ids.add(u.getId()));
        n.ags.forEach(a -> ids.add(a.getBarbeiroId()));
        n.vendas.stream().map(VendaProduto::getBarbeiroId).filter(Objects::nonNull).forEach(ids::add);
        Map<Long, User> pessoas = userRepository.findAllById(ids).stream().collect(Collectors.toMap(User::getId, Function.identity()));

        List<BarbeiroLinha> linhas = new ArrayList<>();
        for (Long id : ids.stream().sorted().toList()) { // ordem fixa (por id): a cor de cada barbeiro não muda
            User u = pessoas.get(id);
            if (u == null) continue;
            List<Agendamento> dele = n.ags.stream().filter(a -> a.getBarbeiroId().equals(id)).toList();
            List<VendaProduto> vendasDele = n.vendas.stream().filter(v -> id.equals(v.getBarbeiroId())).toList();
            BigDecimal[] serie = zeros(j.pontos());
            BigDecimal servicos = BigDecimal.ZERO, comissao = BigDecimal.ZERO;
            long pagantes = 0;
            for (Agendamento a : dele) {
                int i = j.indice(a.getInicio().toLocalDate());
                if (contaComoReceita(a)) {
                    servicos = servicos.add(a.getPreco());
                    serie[i] = serie[i].add(a.getPreco());
                    if (a.getPreco().signum() > 0) pagantes++;
                }
                comissao = comissao.add(comissaoDe(a, u));
            }
            BigDecimal produtos = BigDecimal.ZERO;
            for (VendaProduto v : vendasDele) {
                produtos = produtos.add(v.getTotal());
                int i = j.indice(v.getData());
                serie[i] = serie[i].add(v.getTotal());
            }
            int concluidos = (int) dele.stream().filter(a -> a.getStatus() == StatusAgendamento.CONCLUIDO).count();
            linhas.add(new BarbeiroLinha(id, u.getName(), u.getComissaoPercentual(), dele.size(), concluidos,
                    servicos, produtos, comissao, dividir(servicos, pagantes), Arrays.asList(serie)));
        }
        return linhas;
    }

    private PlanosResumo planos(Janela j, Numeros n) {
        List<Assinatura> todas = assinaturaRepository.findAll();
        Instant ini = j.inicio.atStartOfDay(clock.getZone()).toInstant();
        Instant fim = j.fim.atStartOfDay(clock.getZone()).toInstant();
        long ativas = todas.stream().filter(a -> a.getStatus() == StatusAssinatura.ATIVA).count();
        long pendentes = todas.stream().filter(a -> a.getStatus() == StatusAssinatura.PENDENTE).count();
        long suspensas = todas.stream().filter(a -> a.getStatus() == StatusAssinatura.SUSPENSA).count();
        long canceladas = todas.stream().filter(a -> a.getCanceladaEm() != null
                && !a.getCanceladaEm().isBefore(ini) && a.getCanceladaEm().isBefore(fim)).count();
        long novas = todas.stream().filter(a -> a.getStatus() != StatusAssinatura.PENDENTE
                && !a.getCriadaEm().isBefore(ini) && a.getCriadaEm().isBefore(fim)).count();
        BigDecimal mrr = todas.stream().filter(a -> a.getStatus() == StatusAssinatura.ATIVA)
                .map(Assinatura::getPreco).reduce(BigDecimal.ZERO, BigDecimal::add);
        long usos = n.ags.stream().filter(a -> a.getFormaPagamento() == FormaPagamento.PLANO).count();

        List<PlanoLinha> porPlano = planoRepository.findAllByOrderByPrecoAsc().stream().map(p -> {
            List<Assinatura> doPlano = todas.stream()
                    .filter(a -> a.getPlanoId().equals(p.getId()) && a.getStatus() == StatusAssinatura.ATIVA).toList();
            return new PlanoLinha(p.getNome(), p.getPreco(), doPlano.size(),
                    doPlano.stream().map(Assinatura::getPreco).reduce(BigDecimal.ZERO, BigDecimal::add));
        }).toList();
        return new PlanosResumo(ativas, pendentes, suspensas, canceladas, novas, mrr, soma(n.planos), usos, porPlano);
    }

    // ================= Dashboard do barbeiro =================

    @Transactional(readOnly = true)
    public Desempenho desempenho(AuthUser usuario, String periodo, LocalDate referencia) {
        User eu = userRepository.findById(usuario.userId())
                .orElseThrow(() -> ApiException.naoEncontrado("Usuário não encontrado."));
        Janela j = janela(periodo, referencia);
        LocalDateTime agora = LocalDateTime.now(clock);

        List<Agendamento> todos = agendamentoRepository.findByInicioGreaterThanEqualAndInicioLessThanOrderByInicioAsc(
                j.inicio.atStartOfDay(), j.fim.atStartOfDay()).stream().filter(a -> a.getBarbeiroId().equals(eu.getId())).toList();
        List<Agendamento> validos = todos.stream().filter(this::contaComoAtendimento).toList();

        int[] qtd = new int[j.pontos()];
        BigDecimal[] fat = zeros(j.pontos());
        BigDecimal[] com = zeros(j.pontos());
        BigDecimal faturamento = BigDecimal.ZERO, comissao = BigDecimal.ZERO;
        long pagantes = 0;
        for (Agendamento a : validos) {
            int i = j.indice(a.getInicio().toLocalDate());
            qtd[i]++;
            if (contaComoReceita(a)) {
                fat[i] = fat[i].add(a.getPreco());
                faturamento = faturamento.add(a.getPreco());
                if (a.getPreco().signum() > 0) pagantes++;
            }
            BigDecimal c = comissaoDe(a, eu);
            com[i] = com[i].add(c);
            comissao = comissao.add(c);
        }
        List<PontoBarbeiro> serie = new ArrayList<>();
        for (int i = 0; i < j.pontos(); i++) {
            serie.add(new PontoBarbeiro(j.rotulo(i), j.inicioDoPonto(i), qtd[i], fat[i], com[i]));
        }

        // Comparação de comissão com o período anterior
        Janela ant = j.anterior();
        BigDecimal comissaoAnterior = agendamentoRepository.findByInicioGreaterThanEqualAndInicioLessThanOrderByInicioAsc(
                        ant.inicio.atStartOfDay(), ant.fim.atStartOfDay()).stream()
                .filter(a -> a.getBarbeiroId().equals(eu.getId()))
                .map(a -> comissaoDe(a, eu)).reduce(BigDecimal.ZERO, BigDecimal::add);

        List<Fatia> topServicos = validos.stream().collect(Collectors.groupingBy(Agendamento::getServicoNome))
                .entrySet().stream()
                .map(e -> new Fatia(e.getKey(), e.getValue().stream().map(a -> comissaoDe(a, eu)).reduce(BigDecimal.ZERO, BigDecimal::add),
                        e.getValue().size()))
                .sorted(Comparator.comparingLong(Fatia::quantidade).reversed()).limit(6).toList();

        return new Desempenho(j.nome, j.inicio, j.fim.minusDays(1), eu.getComissaoPercentual(), validos.size(),
                (int) validos.stream().filter(a -> a.getStatus() == StatusAgendamento.CONCLUIDO).count(),
                todos.size() - validos.size(),
                (int) validos.stream().filter(a -> a.getStatus() == StatusAgendamento.AGENDADO && a.getInicio().isAfter(agora)).count(),
                faturamento, comissao, dividir(faturamento, pagantes),
                (int) validos.stream().filter(this::realizado).map(Agendamento::getClienteId).distinct().count(),
                variacao(comissao, comissaoAnterior), serie, topServicos);
    }

    // ================= Cálculo base =================

    /** Números de um período, já distribuídos nos pontos do gráfico. */
    private Numeros calcular(Janela j, Long barbeiroFiltro) {
        Numeros n = new Numeros(j.pontos());
        n.agsTodos = agendamentoRepository.findByInicioGreaterThanEqualAndInicioLessThanOrderByInicioAsc(
                j.inicio.atStartOfDay(), j.fim.atStartOfDay()).stream()
                .filter(a -> barbeiroFiltro == null || a.getBarbeiroId().equals(barbeiroFiltro)).toList();
        n.ags = n.agsTodos.stream().filter(this::contaComoAtendimento).toList();
        Map<Long, User> barbeiros = userRepository.findAllById(n.ags.stream().map(Agendamento::getBarbeiroId).distinct().toList())
                .stream().collect(Collectors.toMap(User::getId, Function.identity()));

        for (Agendamento a : n.ags) {
            int i = j.indice(a.getInicio().toLocalDate());
            n.atendimentos[i]++;
            if (contaComoReceita(a)) n.servicos[i] = n.servicos[i].add(a.getPreco());
            n.comissoes[i] = n.comissoes[i].add(comissaoDe(a, barbeiros.get(a.getBarbeiroId())));
        }

        n.vendas = vendaRepository.findByDataGreaterThanEqualAndDataLessThanOrderByDataDesc(j.inicio, j.fim).stream()
                .filter(v -> barbeiroFiltro == null || barbeiroFiltro.equals(v.getBarbeiroId())).toList();
        n.vendas.forEach(v -> {
            int i = j.indice(v.getData());
            n.produtos[i] = n.produtos[i].add(v.getTotal());
        });

        // Despesas e planos são da barbearia toda: só entram quando não há filtro de barbeiro.
        if (barbeiroFiltro == null) {
            n.despesasLista = despesaRepository.findByDataGreaterThanEqualAndDataLessThanOrderByDataDesc(j.inicio, j.fim);
            n.despesasLista.forEach(d -> {
                int i = j.indice(d.getData());
                n.despesas[i] = n.despesas[i].add(d.getValor());
            });
            n.recebimentos = recebimentoRepository.findByDataGreaterThanEqualAndDataLessThan(j.inicio, j.fim);
            n.recebimentos.forEach(r -> {
                int i = j.indice(r.getData());
                n.planos[i] = n.planos[i].add(r.getValor());
            });
        }
        return n;
    }

    /** Entra na contagem de atendimentos: não cancelado e, se o cliente faltou, só se já tinha pago. */
    private boolean contaComoAtendimento(Agendamento a) {
        return a.getStatus() != StatusAgendamento.CANCELADO
                && !(a.getStatus() == StatusAgendamento.FALTOU && (!a.isPago() || a.getDestinoEstorno() != null));
    }

    private boolean contaComoReceita(Agendamento a) {
        // Dinheiro devolvido ou virado crédito (ex.: falta de quem pagou online) não é receita.
        return a.getStatus() != StatusAgendamento.CANCELADO && a.getDestinoEstorno() == null
                && (a.isPago() || a.getStatus() == StatusAgendamento.CONCLUIDO);
    }

    /** Já aconteceu: concluído, ou pago e com horário já passado. */
    private boolean realizado(Agendamento a) {
        return a.getStatus() == StatusAgendamento.CONCLUIDO
                || (a.getStatus() == StatusAgendamento.AGENDADO && a.isPago() && !a.getInicio().isAfter(LocalDateTime.now(clock)));
    }

    private BigDecimal comissaoDe(Agendamento a, User barbeiro) {
        if (barbeiro == null || barbeiro.getComissaoPercentual() == null || !realizado(a)) return BigDecimal.ZERO;
        BigDecimal base = a.getFormaPagamento() == FormaPagamento.PLANO && a.getPrecoOriginal() != null
                ? a.getPrecoOriginal() : a.getPreco();
        return base.multiply(barbeiro.getComissaoPercentual()).divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
    }

    // ================= Ajudantes =================

    private static final class Numeros {
        final BigDecimal[] servicos, produtos, planos, despesas, comissoes;
        final int[] atendimentos;
        List<Agendamento> agsTodos = List.of(), ags = List.of();
        List<VendaProduto> vendas = List.of();
        List<Despesa> despesasLista = List.of();
        List<RecebimentoPlano> recebimentos = List.of();

        Numeros(int n) {
            servicos = zeros(n);
            produtos = zeros(n);
            planos = zeros(n);
            despesas = zeros(n);
            comissoes = zeros(n);
            atendimentos = new int[n];
        }

        BigDecimal bruto() {
            return soma(servicos).add(soma(produtos)).add(soma(planos));
        }

        BigDecimal liquido() {
            return bruto().subtract(soma(despesas)).subtract(soma(comissoes));
        }
    }

    /** Período do filtro: SEMANA (seg-dom, por dia), MES (por dia) ou ANO (por mês). */
    private record Janela(String nome, LocalDate inicio, LocalDate fim, boolean porMes) {
        int pontos() {
            return porMes ? 12 : (int) ChronoUnit.DAYS.between(inicio, fim);
        }

        int indice(LocalDate d) {
            int i = porMes ? d.getMonthValue() - 1 : (int) ChronoUnit.DAYS.between(inicio, d);
            return Math.max(0, Math.min(pontos() - 1, i));
        }

        LocalDate inicioDoPonto(int i) {
            return porMes ? inicio.plusMonths(i) : inicio.plusDays(i);
        }

        String rotulo(int i) {
            LocalDate d = inicioDoPonto(i);
            if (porMes) return d.getMonth().getDisplayName(TextStyle.SHORT, PT).replace(".", "");
            if (nome.equals("SEMANA")) return d.getDayOfWeek().getDisplayName(TextStyle.SHORT, PT).replace(".", "") + " " + d.getDayOfMonth();
            return String.valueOf(d.getDayOfMonth());
        }

        Janela anterior() {
            return switch (nome) {
                case "SEMANA" -> new Janela(nome, inicio.minusWeeks(1), inicio, false);
                case "ANO" -> new Janela(nome, inicio.minusYears(1), inicio, true);
                default -> new Janela(nome, inicio.minusMonths(1), inicio, false);
            };
        }
    }

    private Janela janela(String periodo, LocalDate ref) {
        LocalDate r = ref != null ? ref : LocalDate.now(clock);
        String p = periodo == null ? "MES" : periodo.toUpperCase(Locale.ROOT);
        return switch (p) {
            case "SEMANA" -> {
                LocalDate seg = r.with(DayOfWeek.MONDAY);
                yield new Janela("SEMANA", seg, seg.plusWeeks(1), false);
            }
            case "ANO" -> new Janela("ANO", r.withDayOfYear(1), r.withDayOfYear(1).plusYears(1), true);
            case "MES" -> new Janela("MES", r.withDayOfMonth(1), r.withDayOfMonth(1).plusMonths(1), false);
            default -> throw ApiException.invalido("Período inválido. Use SEMANA, MES ou ANO.");
        };
    }

    private static BigDecimal[] zeros(int n) {
        BigDecimal[] a = new BigDecimal[n];
        Arrays.fill(a, BigDecimal.ZERO);
        return a;
    }

    private static BigDecimal soma(BigDecimal[] a) {
        return Arrays.stream(a).reduce(BigDecimal.ZERO, BigDecimal::add);
    }

    private static BigDecimal dividir(BigDecimal valor, long por) {
        return por == 0 ? BigDecimal.ZERO : valor.divide(BigDecimal.valueOf(por), 2, RoundingMode.HALF_UP);
    }

    private static Double variacao(BigDecimal atual, BigDecimal anterior) {
        if (anterior.signum() == 0) return null;
        return atual.subtract(anterior).multiply(BigDecimal.valueOf(100))
                .divide(anterior.abs(), 1, RoundingMode.HALF_UP).doubleValue();
    }

    private Map<Long, String> nomesProdutos(List<Long> ids) {
        return produtoRepository.findAllById(ids).stream().collect(Collectors.toMap(Produto::getId, Produto::getNome));
    }

    private Map<Long, String> nomesPessoas(List<Long> ids) {
        return userRepository.findAllById(ids).stream().collect(Collectors.toMap(User::getId, User::getName));
    }

    private static String nomeCategoria(CategoriaDespesa c) {
        return switch (c) {
            case PRODUTOS -> "Produtos";
            case ALUGUEL -> "Aluguel";
            case CONTAS -> "Contas (luz, água, internet)";
            case SALARIOS -> "Salários";
            case MARKETING -> "Marketing";
            case EQUIPAMENTOS -> "Equipamentos";
            case IMPOSTOS -> "Impostos";
            case OUTROS -> "Outros";
        };
    }
}
