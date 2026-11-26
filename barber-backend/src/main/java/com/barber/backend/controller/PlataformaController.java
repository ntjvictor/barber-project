package com.barber.backend.controller;

import com.barber.backend.dto.MensagemResponse;
import com.barber.backend.dto.plataforma.CadastroBarbeariaRequest;
import com.barber.backend.dto.plataforma.DominioResposta;
import com.barber.backend.dto.plataforma.EnderecoDisponivel;
import com.barber.backend.dto.plataforma.PlanoSaasInfo;
import com.barber.backend.entity.PlanoSaas;
import com.barber.backend.security.LimiteCadastro;
import com.barber.backend.service.BarbeariaService;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.web.bind.annotation.*;

import java.util.Arrays;
import java.util.List;

/**
 * Rotas abertas do app da PLATAFORMA (separado do site das barbearias):
 * a barbearia se cadastra aqui e fica esperando o super admin aprovar.
 */
@RestController
@RequestMapping("/api/public/plataforma")
public class PlataformaController {

    private final BarbeariaService barbeariaService;
    private final LimiteCadastro limiteCadastro;

    public PlataformaController(BarbeariaService barbeariaService, LimiteCadastro limiteCadastro) {
        this.barbeariaService = barbeariaService;
        this.limiteCadastro = limiteCadastro;
    }

    @GetMapping("/endereco-disponivel")
    public EnderecoDisponivel enderecoDisponivel(@RequestParam String slug) {
        return barbeariaService.enderecoDisponivel(slug);
    }

    @PostMapping("/cadastro")
    @ResponseStatus(HttpStatus.CREATED)
    public MensagemResponse cadastrar(@Valid @RequestBody CadastroBarbeariaRequest req, HttpServletRequest http) {
        limiteCadastro.conferir(http.getRemoteAddr());
        barbeariaService.cadastrarPeloLink(req);
        return new MensagemResponse(
                "Cadastro recebido! Vamos analisar e você recebe um e-mail assim que o site for liberado.");
    }

    /** "De quem é este domínio?" — o site, aberto em bardoze.com, descobre qual barbearia mostrar. */
    @GetMapping("/dominios/{host}")
    public DominioResposta barbeariaDoDominio(@PathVariable String host) {
        return new DominioResposta(barbeariaService.buscarPorDominio(host).getSlug());
    }

    /**
     * Para o servidor web (ex.: Caddy "on_demand_tls ask"): só gera cadeado https para domínio cadastrado.
     * 200 = pode; 404 = não pode.
     */
    @GetMapping("/dominios/permitido")
    public org.springframework.http.ResponseEntity<Void> dominioPermitido(@RequestParam String domain) {
        return barbeariaService.dominioPermitido(domain)
                ? org.springframework.http.ResponseEntity.ok().build()
                : org.springframework.http.ResponseEntity.notFound().build();
    }

    @GetMapping("/planos")
    public List<PlanoSaasInfo> planos() {
        return Arrays.stream(PlanoSaas.values())
                .map(p -> new PlanoSaasInfo(p.name(), p.getNome(), p.getPrecoMensal()))
                .toList();
    }
}
