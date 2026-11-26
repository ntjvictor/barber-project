package com.barber.backend.service;

import com.barber.backend.dto.BarbeariaPublica;
import com.barber.backend.dto.agenda.ProfissionalResponse;
import com.barber.backend.dto.painel.PerfilBarbeariaDto;
import com.barber.backend.dto.painel.ResumoPainel;
import com.barber.backend.dto.painel.ServicoResponse;
import com.barber.backend.entity.Barbearia;
import com.barber.backend.entity.Papel;
import com.barber.backend.exception.ApiException;
import com.barber.backend.repository.BarbeariaRepository;
import com.barber.backend.repository.ProdutoRepository;
import com.barber.backend.repository.ServicoRepository;
import com.barber.backend.repository.UserRepository;
import com.barber.backend.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.List;
import java.util.regex.Pattern;

/** Dados da barbearia (Home), resumo do painel e a versão pública para o site. */
@Service
public class PerfilService {

    /** Só aceitamos imagens enviadas pelo nosso upload, da própria barbearia. */
    private static final Pattern ARQUIVO = Pattern.compile("^/uploads/(\\d+)/[a-f0-9\\-]{36}\\.(jpg|png|webp)$");

    private final BarbeariaRepository barbeariaRepository;
    private final ServicoRepository servicoRepository;
    private final ProdutoRepository produtoRepository;
    private final UserRepository userRepository;
    private final HorarioService horarioService;
    private final PromocaoService promocaoService;
    private final com.barber.backend.pagamento.AsaasClient asaasClient;
    private final PlanoService planoService;

    public PerfilService(BarbeariaRepository barbeariaRepository,
                         ServicoRepository servicoRepository,
                         ProdutoRepository produtoRepository,
                         UserRepository userRepository,
                         HorarioService horarioService,
                         PromocaoService promocaoService,
                         com.barber.backend.pagamento.AsaasClient asaasClient,
                         PlanoService planoService) {
        this.barbeariaRepository = barbeariaRepository;
        this.servicoRepository = servicoRepository;
        this.produtoRepository = produtoRepository;
        this.userRepository = userRepository;
        this.horarioService = horarioService;
        this.promocaoService = promocaoService;
        this.asaasClient = asaasClient;
        this.planoService = planoService;
    }

    @Transactional(readOnly = true)
    public PerfilBarbeariaDto ler() {
        return PerfilBarbeariaDto.de(barbeariaAtual());
    }

    @Transactional
    public PerfilBarbeariaDto salvar(PerfilBarbeariaDto req) {
        Barbearia b = barbeariaAtual();

        String logo = Normalizar.texto(req.logoUrl());
        if (logo != null) validarArquivo(logo, b.getId());
        // Imagens de fundo: só arquivos enviados por ESTA barbearia (nada de link de fora).
        String imagemTopo = Normalizar.texto(req.imagemTopoUrl());
        if (imagemTopo != null) validarArquivo(imagemTopo, b.getId());
        String imagemLogin = Normalizar.texto(req.imagemLoginUrl());
        if (imagemLogin != null) validarArquivo(imagemLogin, b.getId());
        List<String> fotos = new ArrayList<>();
        if (req.fotos() != null) {
            for (String f : req.fotos()) {
                validarArquivo(f, b.getId());
                fotos.add(f);
            }
        }

        b.setNome(req.nome().trim());
        b.setSobre(Normalizar.texto(req.sobre()));
        b.setApresentacao(Normalizar.texto(req.apresentacao()));
        b.setEndereco(Normalizar.texto(req.endereco()));
        b.setWhatsapp(Normalizar.cpf(req.whatsapp())); // mesma regra do CPF: deixa só os números
        b.setTelefone(Normalizar.texto(req.telefone()));
        b.setInstagram(limparInstagram(req.instagram()));
        b.setEmail(Normalizar.email(Normalizar.texto(req.email())));
        b.setLogoUrl(logo);
        b.setImagemTopoUrl(imagemTopo);
        b.setImagemLoginUrl(imagemLogin);
        b.getFotos().clear();
        b.getFotos().addAll(fotos);
        b.setPrazoCancelamentoMinutos(req.prazoCancelamentoMinutos());
        if (req.aceitaPagamentoOnline() != null) {
            boolean querLigar = req.aceitaPagamentoOnline();
            if (querLigar && !b.isAsaasConectado()) {
                // Tentando LIGAR sem conta: recusa com explicação. (Se já estava ligado de antes, só desliga.)
                if (!b.isAceitaPagamentoOnline()) {
                    throw com.barber.backend.exception.ApiException.invalido(
                            "Para aceitar pagamento online, conecte primeiro a conta Asaas da barbearia (logo abaixo, em Pagamentos).");
                }
                querLigar = false;
            }
            b.setAceitaPagamentoOnline(querLigar);
        }
        if (req.politicaCancelamentoPago() != null) {
            b.setPoliticaCancelamentoPago(req.politicaCancelamentoPago());
        }
        if (req.intervaloAgendaMinutos() != null) {
            b.setIntervaloAgendaMinutos(req.intervaloAgendaMinutos());
        }
        if (req.paleta() != null) {
            b.setPaleta(req.paleta());
        }
        return PerfilBarbeariaDto.de(b);
    }

    @Transactional(readOnly = true)
    public ResumoPainel resumo() {
        return new ResumoPainel(
                servicoRepository.countByAtivoTrue(),
                userRepository.countByPapelAndAtivoTrue(Papel.BARBEIRO),
                userRepository.countByPapel(Papel.CLIENTE),
                produtoRepository.countByAtivoTrue());
    }

    /** Chamar com o TenantContext apontando para a barbearia (o PublicController faz isso). */
    @Transactional(readOnly = true)
    public BarbeariaPublica publico() {
        Barbearia b = barbeariaAtual();
        return new BarbeariaPublica(b.getSlug(), b.getNome(), b.getSobre(), b.getEndereco(), b.getWhatsapp(),
                b.getTelefone(), b.getInstagram(), b.getEmail(), b.getLogoUrl(), List.copyOf(b.getFotos()),
                horarioService.listar(),
                servicoRepository.findByAtivoTrueOrderByNomeAsc().stream().map(ServicoResponse::de).toList(),
                userRepository.findAll().stream()
                        .filter(com.barber.backend.entity.User::isProfissional)
                        .sorted(java.util.Comparator.comparing(com.barber.backend.entity.User::getName, String.CASE_INSENSITIVE_ORDER))
                        .map(ProfissionalResponse::de)
                        .toList(),
                b.getPrazoCancelamentoMinutos(),
                b.getPoliticaCancelamentoPago(),
                promocaoService.vigentes(),
                b.isAceitaPagamentoOnline() && asaasClient.configurado(),
                planoService.ativos(),
                b.getApresentacao(),
                b.getDominio(),
                b.getPaleta(),
                b.getImagemTopoUrl(),
                b.getImagemLoginUrl(),
                b.isAppLiberado());
    }

    private Barbearia barbeariaAtual() {
        return barbeariaRepository.findById(TenantContext.get())
                .orElseThrow(() -> ApiException.naoEncontrado("Barbearia não encontrada."));
    }

    /** "@barber", "instagram.com/barber/" ou "barber" -> "barber" */
    private static String limparInstagram(String valor) {
        String v = Normalizar.texto(valor);
        if (v == null) return null;
        return v.replaceFirst("^https?://(www\\.)?instagram\\.com/", "")
                .replaceFirst("^@", "")
                .replaceAll("/+$", "");
    }

    private static void validarArquivo(String url, Long barbeariaId) {
        var m = ARQUIVO.matcher(url == null ? "" : url);
        if (!m.matches() || !m.group(1).equals(String.valueOf(barbeariaId))) {
            throw ApiException.invalido("Imagem inválida. Envie a imagem pelo botão de upload.");
        }
    }
}
