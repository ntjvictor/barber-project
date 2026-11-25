package com.barber.backend.controller.painel;

import com.barber.backend.dto.painel.*;
import com.barber.backend.security.AuthUser;
import com.barber.backend.service.*;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import jakarta.validation.Valid;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;
import org.springframework.web.multipart.MultipartFile;

import java.util.List;
import java.util.Map;

/**
 * Painel do DONO da barbearia.
 * Nenhum endpoint recebe barbeariaId: a barbearia vem sempre do token de login.
 */
@RestController
@RequestMapping("/api/painel")
@PreAuthorize("hasRole('DONO')")
public class PainelController {

    private final PerfilService perfilService;
    private final CatalogoService catalogoService;
    private final BarbeiroService barbeiroService;
    private final HorarioService horarioService;
    private final UploadService uploadService;
    private final PromocaoService promocaoService;
    private final PlanoService planoService;

    public PainelController(PerfilService perfilService,
                            CatalogoService catalogoService,
                            BarbeiroService barbeiroService,
                            HorarioService horarioService,
                            UploadService uploadService,
                            PromocaoService promocaoService,
                            PlanoService planoService) {
        this.perfilService = perfilService;
        this.catalogoService = catalogoService;
        this.barbeiroService = barbeiroService;
        this.horarioService = horarioService;
        this.uploadService = uploadService;
        this.promocaoService = promocaoService;
        this.planoService = planoService;
    }

    // ---------- Resumo e dados da barbearia ----------

    @GetMapping("/resumo")
    public ResumoPainel resumo() {
        return perfilService.resumo();
    }

    @GetMapping("/barbearia")
    public PerfilBarbeariaDto perfil() {
        return perfilService.ler();
    }

    @PutMapping("/barbearia")
    public PerfilBarbeariaDto salvarPerfil(@Valid @RequestBody PerfilBarbeariaDto req) {
        return perfilService.salvar(req);
    }

    @PostMapping("/uploads")
    @ResponseStatus(HttpStatus.CREATED)
    public Map<String, String> upload(@RequestParam("arquivo") MultipartFile arquivo) {
        return Map.of("url", uploadService.salvarImagem(arquivo));
    }

    // ---------- Serviços ----------

    @GetMapping("/servicos")
    public List<ServicoResponse> servicos() {
        return catalogoService.listarServicos();
    }

    @PostMapping("/servicos")
    @ResponseStatus(HttpStatus.CREATED)
    public ServicoResponse criarServico(@Valid @RequestBody ServicoRequest req) {
        return catalogoService.criarServico(req);
    }

    @PutMapping("/servicos/{id}")
    public ServicoResponse atualizarServico(@PathVariable Long id, @Valid @RequestBody ServicoRequest req) {
        return catalogoService.atualizarServico(id, req);
    }

    @DeleteMapping("/servicos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removerServico(@PathVariable Long id) {
        catalogoService.removerServico(id);
    }

    // ---------- Produtos ----------

    @GetMapping("/produtos")
    public List<ProdutoResponse> produtos() {
        return catalogoService.listarProdutos();
    }

    @PostMapping("/produtos")
    @ResponseStatus(HttpStatus.CREATED)
    public ProdutoResponse criarProduto(@Valid @RequestBody ProdutoRequest req) {
        return catalogoService.criarProduto(req);
    }

    @PutMapping("/produtos/{id}")
    public ProdutoResponse atualizarProduto(@PathVariable Long id, @Valid @RequestBody ProdutoRequest req) {
        return catalogoService.atualizarProduto(id, req);
    }

    @DeleteMapping("/produtos/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removerProduto(@PathVariable Long id) {
        catalogoService.removerProduto(id);
    }

    // ---------- Barbeiros ----------

    @GetMapping("/barbeiros")
    public List<BarbeiroResponse> barbeiros() {
        return barbeiroService.listar();
    }

    @PostMapping("/barbeiros")
    @ResponseStatus(HttpStatus.CREATED)
    public BarbeiroResponse criarBarbeiro(@Valid @RequestBody BarbeiroRequest req) {
        return barbeiroService.criar(req);
    }

    @PutMapping("/barbeiros/{id}")
    public BarbeiroResponse atualizarBarbeiro(@PathVariable Long id, @Valid @RequestBody BarbeiroRequest req) {
        return barbeiroService.atualizar(id, req);
    }

    @DeleteMapping("/barbeiros/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removerBarbeiro(@PathVariable Long id) {
        barbeiroService.remover(id);
    }

    @PutMapping("/barbeiros/{id}/senha")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void senhaBarbeiro(@PathVariable Long id, @Valid @RequestBody SenhaRequest req) {
        barbeiroService.definirSenha(id, req.password());
    }

    /** "Eu também atendo clientes" (o dono aparece na lista de barbeiros do site). */
    @GetMapping("/dono/atende")
    public Map<String, Object> donoAtende(@AuthenticationPrincipal AuthUser usuario) {
        Map<String, Object> r = new java.util.HashMap<>();
        r.put("atende", barbeiroService.donoAtende(usuario.userId()));
        r.put("fotoUrl", barbeiroService.fotoDoDono(usuario.userId()));
        return r;
    }

    /** Foto do dono para aparecer na escolha de barbeiro (quando ele também atende). */
    @PutMapping("/dono/foto")
    public Map<String, Object> definirFotoDoDono(@AuthenticationPrincipal AuthUser usuario,
                                                 @RequestBody Map<String, String> req) {
        Map<String, Object> r = new java.util.HashMap<>();
        r.put("fotoUrl", barbeiroService.definirFotoDoDono(usuario.userId(), req.get("fotoUrl")));
        return r;
    }

    @PutMapping("/dono/atende")
    public Map<String, Boolean> definirDonoAtende(@AuthenticationPrincipal AuthUser usuario,
                                                  @RequestBody Map<String, Boolean> req) {
        return Map.of("atende", barbeiroService.definirDonoAtende(usuario.userId(), Boolean.TRUE.equals(req.get("atende"))));
    }

    // ---------- Promoções ----------

    @GetMapping("/promocoes")
    public List<com.barber.backend.dto.promo.PromocaoResponse> promocoes() {
        return promocaoService.listar();
    }

    @PostMapping("/promocoes")
    @ResponseStatus(HttpStatus.CREATED)
    public com.barber.backend.dto.promo.PromocaoResponse criarPromocao(@Valid @RequestBody com.barber.backend.dto.promo.PromocaoRequest req) {
        return promocaoService.criar(req);
    }

    @PutMapping("/promocoes/{id}")
    public com.barber.backend.dto.promo.PromocaoResponse atualizarPromocao(@PathVariable Long id,
                                                                          @Valid @RequestBody com.barber.backend.dto.promo.PromocaoRequest req) {
        return promocaoService.atualizar(id, req);
    }

    @DeleteMapping("/promocoes/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removerPromocao(@PathVariable Long id) {
        promocaoService.remover(id);
    }

    // ---------- Planos ----------

    @GetMapping("/planos")
    public List<com.barber.backend.dto.promo.PlanoResponse> planos() {
        return planoService.listar();
    }

    @PostMapping("/planos")
    @ResponseStatus(HttpStatus.CREATED)
    public com.barber.backend.dto.promo.PlanoResponse criarPlano(@Valid @RequestBody com.barber.backend.dto.promo.PlanoRequest req) {
        return planoService.criar(req);
    }

    @PutMapping("/planos/{id}")
    public com.barber.backend.dto.promo.PlanoResponse atualizarPlano(@PathVariable Long id,
                                                                    @Valid @RequestBody com.barber.backend.dto.promo.PlanoRequest req) {
        return planoService.atualizar(id, req);
    }

    /** Dono cancela a assinatura de um cliente, com ou sem reembolso da última mensalidade. */
    @PostMapping("/assinaturas/{id}/cancelar")
    public com.barber.backend.dto.promo.AssinaturaResponse cancelarAssinatura(@PathVariable Long id,
                                                                             @RequestBody(required = false) Map<String, Boolean> req) {
        return planoService.cancelarPeloDono(id, req != null && Boolean.TRUE.equals(req.get("reembolsar")));
    }

    @GetMapping("/assinaturas")
    public List<com.barber.backend.dto.promo.AssinaturaResponse> assinaturas() {
        return planoService.assinantes();
    }

    // ---------- Horários, folgas, feriados e bloqueios ----------

    @GetMapping("/horarios")
    public List<HorarioDto> horarios() {
        return horarioService.listar();
    }

    @PutMapping("/horarios")
    public List<HorarioDto> salvarHorarios(@Valid @RequestBody HorariosRequest req) {
        return horarioService.salvar(req.dias());
    }

    @GetMapping("/bloqueios")
    public List<BloqueioResponse> bloqueios() {
        return horarioService.listarBloqueios();
    }

    @PostMapping("/bloqueios")
    @ResponseStatus(HttpStatus.CREATED)
    public BloqueioResponse criarBloqueio(@Valid @RequestBody BloqueioRequest req) {
        return horarioService.criarBloqueio(req);
    }

    @DeleteMapping("/bloqueios/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removerBloqueio(@PathVariable Long id) {
        horarioService.removerBloqueio(id);
    }
}
