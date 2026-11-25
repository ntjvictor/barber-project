package com.barber.backend.service;

import com.barber.backend.dto.promo.PrecoResponse;
import com.barber.backend.dto.promo.PromocaoRequest;
import com.barber.backend.dto.promo.PromocaoResponse;
import com.barber.backend.entity.Promocao;
import com.barber.backend.entity.Servico;
import com.barber.backend.exception.ApiException;
import com.barber.backend.repository.PromocaoRepository;
import com.barber.backend.repository.ServicoRepository;
import com.barber.backend.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.Clock;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

/** Promoções (desconto em %) e cálculo do preço final de um serviço num dia. */
@Service
public class PromocaoService {

    private final PromocaoRepository promocaoRepository;
    private final ServicoRepository servicoRepository;
    private final Clock clock;

    public PromocaoService(PromocaoRepository promocaoRepository, ServicoRepository servicoRepository, Clock clock) {
        this.promocaoRepository = promocaoRepository;
        this.servicoRepository = servicoRepository;
        this.clock = clock;
    }

    @Transactional(readOnly = true)
    public List<PromocaoResponse> listar() {
        return responder(promocaoRepository.findAllByOrderByInicioDesc());
    }

    /** Promoções ativas que ainda não acabaram (para o site). */
    @Transactional(readOnly = true)
    public List<PromocaoResponse> vigentes() {
        return responder(promocaoRepository.findByAtivaTrueAndFimGreaterThanEqualOrderByInicioAsc(LocalDate.now(clock)));
    }

    @Transactional
    public PromocaoResponse criar(PromocaoRequest req) {
        Promocao p = new Promocao();
        p.setBarbeariaId(TenantContext.get());
        preencher(p, req);
        return responder(List.of(promocaoRepository.save(p))).get(0);
    }

    @Transactional
    public PromocaoResponse atualizar(Long id, PromocaoRequest req) {
        Promocao p = Registros.buscar(promocaoRepository, id, "Promoção");
        preencher(p, req);
        return responder(List.of(p)).get(0);
    }

    @Transactional
    public void remover(Long id) {
        promocaoRepository.delete(Registros.buscar(promocaoRepository, id, "Promoção"));
    }

    /** Preço do serviço no dia, com a MAIOR promoção que valer (promoções não se somam). */
    @Transactional(readOnly = true)
    public PrecoResponse preco(Servico servico, LocalDate dia) {
        Optional<Promocao> melhor = promocaoRepository.findByAtivaTrueAndFimGreaterThanEqualOrderByInicioAsc(dia).stream()
                .filter(p -> p.valePara(servico.getId(), dia))
                .max(Comparator.comparingInt(Promocao::getPercentual));

        BigDecimal original = servico.getPreco();
        if (melhor.isEmpty()) {
            return new PrecoResponse(original, original, null, null);
        }
        Promocao p = melhor.get();
        BigDecimal desconto = original.multiply(BigDecimal.valueOf(p.getPercentual()))
                .divide(BigDecimal.valueOf(100), 2, RoundingMode.HALF_UP);
        return new PrecoResponse(original, original.subtract(desconto), p.getPercentual(), p.getNome());
    }

    @Transactional(readOnly = true)
    public PrecoResponse preco(Long servicoId, LocalDate dia) {
        Servico s = Registros.buscar(servicoRepository, servicoId, "Serviço");
        return preco(s, dia);
    }

    private void preencher(Promocao p, PromocaoRequest req) {
        if (req.fim().isBefore(req.inicio())) {
            throw ApiException.invalido("A data de fim precisa ser igual ou depois da de início.");
        }
        if (req.servicoId() != null) {
            Registros.buscar(servicoRepository, req.servicoId(), "Serviço"); // confere que é desta barbearia
        }
        p.setNome(req.nome().trim());
        p.setPercentual(req.percentual());
        p.setServicoId(req.servicoId());
        p.setInicio(req.inicio());
        p.setFim(req.fim());
        p.getDiasSemana().clear();
        if (req.diasSemana() != null) p.getDiasSemana().addAll(req.diasSemana());
        if (req.ativa() != null) p.setAtiva(req.ativa());
    }

    private List<PromocaoResponse> responder(List<Promocao> lista) {
        Set<Long> ids = lista.stream().map(Promocao::getServicoId).filter(Objects::nonNull).collect(Collectors.toSet());
        Map<Long, String> nomes = servicoRepository.findAllById(ids).stream()
                .collect(Collectors.toMap(Servico::getId, Servico::getNome));
        return lista.stream().map(p -> PromocaoResponse.de(p, p.getServicoId() == null ? null : nomes.get(p.getServicoId()))).toList();
    }

    static String nomeDia(DayOfWeek d) {
        return d.name();
    }
}
