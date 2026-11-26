package com.barber.backend.controller.agenda;

import com.barber.backend.dto.agenda.AgendamentoResponse;
import com.barber.backend.dto.agenda.PagoRequest;
import com.barber.backend.security.AuthUser;
import com.barber.backend.service.AgendaService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** Agenda da equipe: o barbeiro vê a dele; o dono vê a de todos. */
@RestController
@RequestMapping("/api/equipe")
@PreAuthorize("hasAnyRole('DONO', 'BARBEIRO')")
public class EquipeController {

    private final AgendaService agendaService;
    private final com.barber.backend.service.FinanceiroService financeiroService;

    public EquipeController(AgendaService agendaService, com.barber.backend.service.FinanceiroService financeiroService) {
        this.agendaService = agendaService;
        this.financeiroService = financeiroService;
    }

    /** Dashboard do próprio barbeiro: atendimentos, faturamento gerado e comissão. */
    @GetMapping("/desempenho")
    public com.barber.backend.dto.financeiro.Financeiro.Desempenho desempenho(
            @AuthenticationPrincipal AuthUser usuario,
            @RequestParam(defaultValue = "MES") String periodo,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return financeiroService.desempenho(usuario, periodo, data);
    }

    @GetMapping("/agenda")
    public List<AgendamentoResponse> agenda(@AuthenticationPrincipal AuthUser usuario,
                                            @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                                            @RequestParam(required = false) Long barbeiroId) {
        return agendaService.agendaDoDia(usuario, data, barbeiroId);
    }

    @PostMapping("/agendamentos/{id}/concluir")
    public AgendamentoResponse concluir(@AuthenticationPrincipal AuthUser usuario, @PathVariable Long id) {
        return agendaService.concluir(usuario, id);
    }

    /** O cliente não apareceu. */
    @PostMapping("/agendamentos/{id}/faltou")
    public AgendamentoResponse faltou(@AuthenticationPrincipal AuthUser usuario, @PathVariable Long id,
                                      @RequestBody(required = false) com.barber.backend.dto.agenda.CancelarRequest req) {
        // Mesmo formato do cancelar: { "destino": "REEMBOLSO" | "CREDITO" } (só para corte pago online; só o dono).
        return agendaService.marcarFalta(usuario, id, req == null ? null : req.destino());
    }

    @PutMapping("/agendamentos/{id}/pago")
    public AgendamentoResponse pago(@AuthenticationPrincipal AuthUser usuario,
                                    @PathVariable Long id,
                                    @RequestBody PagoRequest req) {
        return agendaService.marcarPago(usuario, id, req.pago());
    }
}
