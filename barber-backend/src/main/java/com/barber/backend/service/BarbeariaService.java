package com.barber.backend.service;

import com.barber.backend.dto.NovaBarbeariaRequest;
import com.barber.backend.dto.plataforma.BarbeariaAdmin;
import com.barber.backend.dto.plataforma.CadastroBarbeariaRequest;
import com.barber.backend.dto.plataforma.EnderecoDisponivel;
import com.barber.backend.dto.plataforma.ResumoPlataforma;
import com.barber.backend.entity.Barbearia;
import com.barber.backend.entity.Papel;
import com.barber.backend.entity.PlanoSaas;
import com.barber.backend.entity.SituacaoBarbearia;
import com.barber.backend.entity.User;
import com.barber.backend.exception.ApiException;
import com.barber.backend.repository.AgendamentoRepository;
import com.barber.backend.repository.BarbeariaRepository;
import com.barber.backend.repository.UserRepository;
import com.barber.backend.tenant.TenantContext;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.util.Comparator;
import java.util.List;
import java.util.Locale;
import java.util.Set;

/**
 * Barbearias do SaaS: cadastro (pelo super admin ou pelo link da plataforma),
 * aprovação/suspensão e plano.
 *
 * Os métodos aqui NÃO são @Transactional de propósito: vários usam TenantContext.executarComo,
 * que precisa rodar fora de transação (o Hibernate lê a barbearia ao abrir a sessão).
 */
@Service
public class BarbeariaService {

    /** Endereços que não podem virar barbearia, porque o site já usa. */
    private static final Set<String> SLUGS_RESERVADOS = Set.of(
            "admin", "api", "login", "app", "www", "design-system", "suporte", "ajuda",
            "cadastro", "plataforma", "uploads", "termos", "privacidade", "painel", "senha");

    private final BarbeariaRepository barbeariaRepository;
    private final UserRepository userRepository;
    private final AgendamentoRepository agendamentoRepository;
    private final PasswordEncoder passwordEncoder;
    private final EmailService emailService;
    private final com.barber.backend.repository.SuperAdminRepository superAdminRepository;
    private final LinksSite linksSite;

    public BarbeariaService(BarbeariaRepository barbeariaRepository,
                            UserRepository userRepository,
                            AgendamentoRepository agendamentoRepository,
                            PasswordEncoder passwordEncoder,
                            EmailService emailService,
                            com.barber.backend.repository.SuperAdminRepository superAdminRepository,
                            LinksSite linksSite) {
        this.barbeariaRepository = barbeariaRepository;
        this.userRepository = userRepository;
        this.agendamentoRepository = agendamentoRepository;
        this.passwordEncoder = passwordEncoder;
        this.emailService = emailService;
        this.superAdminRepository = superAdminRepository;
        this.linksSite = linksSite;
    }

    /** Acha a barbearia pelo endereço. Se não existir (ou não estiver ativa): 404. */
    public Barbearia buscarAtiva(String slug) {
        return barbeariaRepository.findBySlug(limpar(slug))
                .filter(Barbearia::isAtiva)
                .orElseThrow(() -> ApiException.naoEncontrado("Barbearia não encontrada."));
    }

    /** Igual ao buscarAtiva, mas no login explica por que não dá para entrar (em análise / suspensa). */
    public Barbearia buscarParaLogin(String slug) {
        Barbearia b = barbeariaRepository.findBySlug(limpar(slug))
                .orElseThrow(() -> ApiException.naoEncontrado("Barbearia não encontrada."));
        return switch (b.getSituacao()) {
            case ATIVA -> b;
            case PENDENTE -> throw new ApiException(HttpStatus.FORBIDDEN,
                    "Seu cadastro está em análise. Você recebe um e-mail assim que ele for aprovado.");
            case SUSPENSA -> throw new ApiException(HttpStatus.FORBIDDEN,
                    "Esta barbearia está suspensa no momento. Fale com o suporte da plataforma.");
        };
    }

    public List<Barbearia> listarTodas() {
        return barbeariaRepository.findAll();
    }

    /** Criada pelo super admin: já nasce ATIVA. */
    public Barbearia criar(NovaBarbeariaRequest req) {
        var d = req.dono();
        return criarComDono(req.nome(), req.slug(), SituacaoBarbearia.ATIVA, null, null,
                d.name(), d.email(), d.cpf(), d.phone(), d.password());
    }

    /** Cadastro pelo link da plataforma: nasce PENDENTE e avisa você e o dono por e-mail. */
    public Barbearia cadastrarPeloLink(CadastroBarbeariaRequest req) {
        var d = req.dono();
        String slug = req.slug() == null || req.slug().isBlank() ? slugLivre(req.nome(), d.name()) : req.slug();
        Barbearia b = criarComDono(req.nome(), slug, SituacaoBarbearia.PENDENTE,
                somenteNumeros(req.whatsapp()), Normalizar.texto(req.endereco()),
                d.name(), d.email(), d.cpf(), d.phone(), d.password());

        // Só uma sugestão: quem compra e define o domínio de verdade é o super admin.
        String desejado = Dominios.limpar(req.dominioDesejado());
        if (desejado != null) {
            b.setDominioDesejado(desejado.length() > 253 ? desejado.substring(0, 253) : desejado);
            b = barbeariaRepository.save(b);
        }
        final Barbearia criada = b;

        emailService.enviarCadastroRecebido(Normalizar.email(d.email()), d.name(), b.getNome());
        superAdminRepository.findAll().forEach(admin ->
                emailService.enviarNovoCadastroParaAdmin(admin.getEmail(), criada.getNome(), criada.getSlug(), d.name(),
                        Normalizar.email(d.email()), criada.getWhatsapp()));
        return criada;
    }

    // ---------------------------------------------------------------- domínio próprio

    /** "De quem é este domínio?" — usado pelo site quando abre em bardoze.com. Só barbearias ativas. */
    public Barbearia buscarPorDominio(String host) {
        String d = Dominios.limpar(host);
        return (d == null ? java.util.Optional.<Barbearia>empty() : barbeariaRepository.findByDominio(d))
                .filter(Barbearia::isAtiva)
                .orElseThrow(() -> ApiException.naoEncontrado("Nenhuma barbearia usa este domínio."));
    }

    /**
     * O servidor pode gerar o cadeado (https) para este domínio? Só se for de uma barbearia ativa.
     * Sem isso, qualquer pessoa apontaria um domínio para o servidor e faria ele pedir certificados à toa.
     */
    public boolean dominioPermitido(String host) {
        String d = Dominios.limpar(host);
        return d != null && barbeariaRepository.existsByDominioAndAtivaTrue(d);
    }

    /** Super admin define (ou apaga, com vazio) o domínio da barbearia. */
    public BarbeariaAdmin definirDominio(Long id, String bruto) {
        Barbearia b = buscarPorId(id);
        String d = Dominios.validar(bruto);
        if (d != null) {
            barbeariaRepository.findByDominio(d)
                    .filter(outra -> !outra.getId().equals(b.getId()))
                    .ifPresent(outra -> {
                        throw ApiException.conflito("Este domínio já está na barbearia \"" + outra.getNome() + "\".");
                    });
        }
        b.setDominio(d);
        barbeariaRepository.save(b);
        return paraAdmin(b);
    }

    public EnderecoDisponivel enderecoDisponivel(String slugBruto) {
        String slug = limpar(slugBruto);
        if (slug.length() < 3 || slug.length() > 40 || !slug.matches("^[a-z0-9]+(-[a-z0-9]+)*$")) {
            return new EnderecoDisponivel(false, "Use de 3 a 40 letras minúsculas, números e hífen.");
        }
        if (SLUGS_RESERVADOS.contains(slug)) {
            return new EnderecoDisponivel(false, "Este endereço é reservado pelo sistema.");
        }
        if (barbeariaRepository.existsBySlug(slug)) {
            return new EnderecoDisponivel(false, "Este endereço já está em uso.");
        }
        return new EnderecoDisponivel(true, "Endereço disponível!");
    }

    // ---------------------------------------------------------------- super admin

    public ResumoPlataforma resumo() {
        List<BarbeariaAdmin> lista = barbeariaRepository.findAll().stream()
                .sorted(Comparator.comparing(Barbearia::getCriadaEm, Comparator.nullsLast(Comparator.reverseOrder())))
                .map(this::paraAdmin)
                .toList();
        long pendentes = lista.stream().filter(b -> b.situacao() == SituacaoBarbearia.PENDENTE).count();
        long ativas = lista.stream().filter(b -> b.situacao() == SituacaoBarbearia.ATIVA).count();
        long suspensas = lista.stream().filter(b -> b.situacao() == SituacaoBarbearia.SUSPENSA).count();
        long ativasSemPlano = lista.stream()
                .filter(b -> b.situacao() == SituacaoBarbearia.ATIVA && b.plano() == null).count();
        BigDecimal receita = lista.stream()
                .filter(b -> b.situacao() == SituacaoBarbearia.ATIVA && b.precoMensal() != null)
                .map(BarbeariaAdmin::precoMensal)
                .reduce(BigDecimal.ZERO, BigDecimal::add);
        return new ResumoPlataforma(lista.size(), pendentes, ativas, suspensas, ativasSemPlano, receita, lista);
    }

    public BarbeariaAdmin mudarSituacao(Long id, SituacaoBarbearia nova) {
        Barbearia b = buscarPorId(id);
        SituacaoBarbearia antes = b.getSituacao();
        if (antes == nova) {
            return paraAdmin(b);
        }
        b.setSituacao(nova);
        barbeariaRepository.save(b);

        if (antes == SituacaoBarbearia.PENDENTE && nova == SituacaoBarbearia.ATIVA) {
            String site = linksSite.base(b);
            donoDe(b).ifPresent(dono -> emailService.enviarBarbeariaAprovada(dono.getEmail(), dono.getName(),
                    b.getNome(), site + "/login", site));
        }
        return paraAdmin(b);
    }

    public BarbeariaAdmin mudarPlano(Long id, PlanoSaas plano) {
        Barbearia b = buscarPorId(id);
        b.setPlanoSaas(plano);
        barbeariaRepository.save(b);
        return paraAdmin(b);
    }

    /** Recusar um cadastro: apaga a barbearia PENDENTE e o dono dela (libera o endereço e o e-mail). */
    public void recusar(Long id) {
        Barbearia b = buscarPorId(id);
        if (b.getSituacao() != SituacaoBarbearia.PENDENTE) {
            throw ApiException.invalido("Só dá para recusar um cadastro que ainda está pendente. Para tirar do ar, suspenda.");
        }
        var dono = donoDe(b);
        TenantContext.executarComo(b.getId(), () -> userRepository.deleteAll(userRepository.findAll()));
        barbeariaRepository.delete(b);
        dono.ifPresent(d -> emailService.enviarCadastroRecusado(d.getEmail(), d.getName(), b.getNome()));
    }

    // ---------------------------------------------------------------- ajudantes

    private Barbearia criarComDono(String nome, String slugBruto, SituacaoBarbearia situacao,
                                   String whatsapp, String endereco,
                                   String donoNome, String donoEmail, String donoCpf, String donoTelefone,
                                   String donoSenha) {
        String slug = limpar(slugBruto);
        if (SLUGS_RESERVADOS.contains(slug)) {
            throw ApiException.invalido("Este endereço é reservado pelo sistema. Escolha outro.");
        }
        if (barbeariaRepository.existsBySlug(slug)) {
            throw ApiException.conflito("Já existe uma barbearia com este endereço. Escolha outro.");
        }

        Barbearia nova = new Barbearia(nome.trim(), slug);
        nova.setSituacao(situacao);
        nova.setWhatsapp(whatsapp);
        nova.setEndereco(endereco);
        Barbearia barbearia = barbeariaRepository.save(nova);

        try {
            // O dono é salvo "dentro" da barbearia nova.
            TenantContext.executarComo(barbearia.getId(), () -> {
                User dono = new User();
                dono.setBarbeariaId(barbearia.getId());
                dono.setName(donoNome.trim());
                dono.setEmail(Normalizar.email(donoEmail));
                dono.setCpf(Normalizar.cpf(donoCpf));
                dono.setPhone(Normalizar.texto(donoTelefone));
                dono.setPassword(passwordEncoder.encode(donoSenha));
                dono.setPapel(Papel.DONO);
                dono.setTermosAceitosEm(situacao == SituacaoBarbearia.PENDENTE ? java.time.Instant.now() : null);
                userRepository.save(dono);
            });
        } catch (RuntimeException e) {
            // Se o dono não pôde ser criado, não deixamos uma barbearia "órfã".
            barbeariaRepository.delete(barbearia);
            throw e;
        }
        return barbearia;
    }

    private Barbearia buscarPorId(Long id) {
        return barbeariaRepository.findById(id)
                .orElseThrow(() -> ApiException.naoEncontrado("Barbearia não encontrada."));
    }

    private java.util.Optional<User> donoDe(Barbearia b) {
        return TenantContext.executarComo(b.getId(), () -> userRepository.findFirstByPapel(Papel.DONO));
    }

    private BarbeariaAdmin paraAdmin(Barbearia b) {
        return TenantContext.executarComo(b.getId(), () -> {
            var dono = userRepository.findFirstByPapel(Papel.DONO)
                    .map(u -> new BarbeariaAdmin.Dono(u.getName(), u.getEmail(), u.getPhone(), u.getCpf()))
                    .orElse(null);
            long barbeiros = userRepository.countByPapelAndAtivoTrue(Papel.BARBEIRO);
            long clientes = userRepository.countByPapel(Papel.CLIENTE);
            long agendamentos = agendamentoRepository.count();
            PlanoSaas p = b.getPlanoSaas();
            return new BarbeariaAdmin(b.getId(), b.getNome(), b.getSlug(), b.getSituacao(), p,
                    p == null ? null : p.getNome(), p == null ? null : p.getPrecoMensal(),
                    b.getCriadaEm(), b.getSituacaoAlteradaEm(), b.getWhatsapp(), b.getEndereco(),
                    b.getDominio(), b.getDominioDesejado(), linksSite.base(b), dono,
                    barbeiros, clientes, agendamentos, b.isAsaasConectado() && b.isAceitaPagamentoOnline(),
                    b.getExclusaoAgendadaPara());
        });
    }

    /**
     * Cria um endereço interno livre: nome da barbearia + primeiro nome do dono.
     * "Barbearia do Zé" de "José Henrique" -> "barbearia-do-ze-jose".
     * Se já existir (ou for reservado), tenta "barbearia-do-ze-jose-2", "-3"...
     */
    String slugLivre(String nome, String nomeDono) {
        String barbearia = paraSlug(nome);
        String primeiroNome = paraSlug(nomeDono == null ? "" : nomeDono.trim().split("\\s+")[0]);
        // Não repete o nome se ele já estiver no nome da barbearia ("Barbearia do José" de José -> "barbearia-do-jose").
        boolean jaTem = ("-" + barbearia + "-").contains("-" + primeiroNome + "-");
        String base = primeiroNome.isEmpty() || jaTem ? barbearia
                : (barbearia.isEmpty() ? primeiroNome : barbearia + "-" + primeiroNome);
        if (base.length() > 36) base = base.substring(0, 36).replaceAll("-+$", "");
        if (base.length() < 3) base = "barbearia" + (base.isEmpty() ? "" : "-" + base);

        String slug = base;
        for (int n = 2; SLUGS_RESERVADOS.contains(slug) || barbeariaRepository.existsBySlug(slug); n++) {
            slug = base + "-" + n;
        }
        return slug;
    }

    /** "Barbearia do Zé" -> "barbearia-do-ze" (sem acento, minúsculo, hífen no lugar de espaço). */
    private static String paraSlug(String texto) {
        return java.text.Normalizer.normalize(texto == null ? "" : texto, java.text.Normalizer.Form.NFD)
                .replaceAll("\\p{M}", "")
                .toLowerCase(Locale.ROOT)
                .replaceAll("[^a-z0-9]+", "-")
                .replaceAll("^-+|-+$", "");
    }

    private static String limpar(String slug) {
        return slug == null ? "" : slug.trim().toLowerCase(Locale.ROOT);
    }

    private static String somenteNumeros(String s) {
        return s == null ? null : s.replaceAll("\\D", "");
    }
}
