package com.barber.backend.service;

import com.barber.backend.dto.painel.ProdutoRequest;
import com.barber.backend.dto.painel.ProdutoResponse;
import com.barber.backend.dto.painel.ServicoRequest;
import com.barber.backend.dto.painel.ServicoResponse;
import com.barber.backend.entity.Produto;
import com.barber.backend.entity.Servico;
import com.barber.backend.repository.ProdutoRepository;
import com.barber.backend.repository.ServicoRepository;
import com.barber.backend.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

/** Serviços e produtos da barbearia de quem está logado. */
@Service
public class CatalogoService {

    private final ServicoRepository servicoRepository;
    private final ProdutoRepository produtoRepository;

    public CatalogoService(ServicoRepository servicoRepository, ProdutoRepository produtoRepository) {
        this.servicoRepository = servicoRepository;
        this.produtoRepository = produtoRepository;
    }

    // ---------- Serviços ----------

    @Transactional(readOnly = true)
    public List<ServicoResponse> listarServicos() {
        return servicoRepository.findAllByOrderByNomeAsc().stream().map(ServicoResponse::de).toList();
    }

    @Transactional
    public ServicoResponse criarServico(ServicoRequest req) {
        Servico s = new Servico();
        s.setBarbeariaId(TenantContext.get());
        preencher(s, req);
        return ServicoResponse.de(servicoRepository.save(s));
    }

    @Transactional
    public ServicoResponse atualizarServico(Long id, ServicoRequest req) {
        Servico s = Registros.buscar(servicoRepository, id, "Serviço");
        preencher(s, req);
        return ServicoResponse.de(s);
    }

    @Transactional
    public void removerServico(Long id) {
        servicoRepository.delete(Registros.buscar(servicoRepository, id, "Serviço"));
    }

    private static void preencher(Servico s, ServicoRequest req) {
        s.setNome(req.nome().trim());
        s.setDescricao(Normalizar.texto(req.descricao()));
        s.setPreco(req.preco());
        s.setDuracaoMinutos(req.duracaoMinutos());
        if (req.ativo() != null) s.setAtivo(req.ativo());
    }

    // ---------- Produtos ----------

    @Transactional(readOnly = true)
    public List<ProdutoResponse> listarProdutos() {
        return produtoRepository.findAllByOrderByNomeAsc().stream().map(ProdutoResponse::de).toList();
    }

    @Transactional
    public ProdutoResponse criarProduto(ProdutoRequest req) {
        Produto p = new Produto();
        p.setBarbeariaId(TenantContext.get());
        preencher(p, req);
        return ProdutoResponse.de(produtoRepository.save(p));
    }

    @Transactional
    public ProdutoResponse atualizarProduto(Long id, ProdutoRequest req) {
        Produto p = Registros.buscar(produtoRepository, id, "Produto");
        preencher(p, req);
        return ProdutoResponse.de(p);
    }

    @Transactional
    public void removerProduto(Long id) {
        produtoRepository.delete(Registros.buscar(produtoRepository, id, "Produto"));
    }

    private static void preencher(Produto p, ProdutoRequest req) {
        p.setNome(req.nome().trim());
        p.setDescricao(Normalizar.texto(req.descricao()));
        p.setPreco(req.preco());
        p.setEstoque(req.estoque());
        if (req.ativo() != null) p.setAtivo(req.ativo());
    }
}
