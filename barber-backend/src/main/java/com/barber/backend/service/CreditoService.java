package com.barber.backend.service;

import com.barber.backend.dto.promo.CreditoResponse;
import com.barber.backend.entity.MovimentoCredito;
import com.barber.backend.repository.MovimentoCreditoRepository;
import com.barber.backend.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;

/** Crédito do cliente na barbearia (vem de cortes pagos e cancelados). */
@Service
public class CreditoService {

    private final MovimentoCreditoRepository repository;

    public CreditoService(MovimentoCreditoRepository repository) {
        this.repository = repository;
    }

    @Transactional(readOnly = true)
    public BigDecimal saldo(Long clienteId) {
        return repository.saldo(clienteId);
    }

    @Transactional(readOnly = true)
    public CreditoResponse extrato(Long clienteId) {
        return new CreditoResponse(saldo(clienteId), repository.findByClienteIdOrderByCriadoEmDesc(clienteId).stream()
                .map(m -> new CreditoResponse.Movimento(m.getValor(), m.getDescricao(), m.getCriadoEm()))
                .toList());
    }

    /** valor positivo = entra crédito; negativo = usa crédito. */
    @Transactional
    public void lancar(Long clienteId, BigDecimal valor, String descricao, Long agendamentoId) {
        MovimentoCredito m = new MovimentoCredito();
        m.setBarbeariaId(TenantContext.get());
        m.setClienteId(clienteId);
        m.setValor(valor);
        m.setDescricao(descricao);
        m.setAgendamentoId(agendamentoId);
        repository.save(m);
    }
}
