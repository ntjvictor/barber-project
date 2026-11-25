package com.barber.backend.pagamento;

import com.barber.backend.entity.Barbearia;
import com.barber.backend.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Component;

/** A cada minuto, libera os horários com pagamento online vencido (em cada barbearia). */
@Component
public class PagamentoAgendador {

    private static final Logger log = LoggerFactory.getLogger(PagamentoAgendador.class);

    private final PagamentoService pagamentoService;

    public PagamentoAgendador(PagamentoService pagamentoService) {
        this.pagamentoService = pagamentoService;
    }

    @Scheduled(fixedDelay = 60_000, initialDelay = 30_000)
    public void liberarHorariosNaoPagos() {
        for (Barbearia b : pagamentoService.barbeariasAtivas()) {
            try {
                int n = TenantContext.executarComo(b.getId(), pagamentoService::expirarNaoPagos);
                if (n > 0) log.info("{}: {} horário(s) liberado(s) por falta de pagamento", b.getSlug(), n);
            } catch (RuntimeException e) {
                log.error("Erro ao liberar horários não pagos de {}", b.getSlug(), e);
            }
        }
    }
}
