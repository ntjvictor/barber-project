package com.barber.backend.controller.agenda;

import com.barber.backend.dto.agenda.AgendamentoResponse;
import com.barber.backend.dto.agenda.CancelarRequest;
import com.barber.backend.dto.promo.CreditoResponse;
import com.barber.backend.dto.promo.PrecoResponse;
import com.barber.backend.service.CreditoService;
import com.barber.backend.service.PromocaoService;
import com.barber.backend.dto.agenda.NovoAgendamentoRequest;
import com.barber.backend.dto.agenda.ReagendarRequest;
import com.barber.backend.security.AuthUser;
import com.barber.backend.service.AgendaService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Agendamento pelo site (qualquer pessoa logada na barbearia agenda para si mesma). */
@RestController
@RequestMapping("/api")
public class AgendaController {

    private final AgendaService agendaService;
    private final PromocaoService promocaoService;
    private final CreditoService creditoService;
    private final com.barber.backend.service.PlanoService planoService;

    public AgendaController(AgendaService agendaService, PromocaoService promocaoService, CreditoService creditoService,
                            com.barber.backend.service.PlanoService planoService) {
        this.planoService = planoService;
        this.agendaService = agendaService;
        this.promocaoService = promocaoService;
        this.creditoService = creditoService;
    }

    /** Ex.: /api/agenda/horarios?servicoId=1&barbeiroId=2&data=2030-01-10 -> ["09:00", "09:30", ...] */
    @GetMapping("/agenda/horarios")
    public List<LocalTime> horarios(@RequestParam Long servicoId,
                                    @RequestParam Long barbeiroId,
                                    @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return agendaService.horariosLivres(servicoId, barbeiroId, data);
    }

    @PostMapping("/agendamentos")
    @ResponseStatus(HttpStatus.CREATED)
    public AgendamentoResponse agendar(@AuthenticationPrincipal AuthUser usuario,
                                       @Valid @RequestBody NovoAgendamentoRequest req) {
        return agendaService.agendar(usuario, req);
    }

    @GetMapping("/agendamentos/meus")
    public List<AgendamentoResponse> meus(@AuthenticationPrincipal AuthUser usuario) {
        return agendaService.meus(usuario);
    }

    /** Tela "Aguardando pagamento": confere no Asaas se o corte já foi pago. */
    @PostMapping("/agendamentos/{id}/verificar-pagamento")
    public AgendamentoResponse verificarPagamento(@AuthenticationPrincipal AuthUser usuario, @PathVariable Long id) {
        return agendaService.verificarPagamento(usuario, id);
    }

    /** Tela "Aguardando pagamento" do plano: confere no Asaas se a mensalidade já foi paga. */
    @PostMapping("/assinatura/verificar-pagamento")
    public org.springframework.http.ResponseEntity<com.barber.backend.dto.promo.AssinaturaResponse> verificarAssinatura(
            @AuthenticationPrincipal AuthUser usuario) {
        return planoService.conferirMinha(usuario)
                .map(org.springframework.http.ResponseEntity::ok)
                .orElse(org.springframework.http.ResponseEntity.noContent().build());
    }

    /** O cliente limpa o histórico da "Minha conta" (só some para ele; o dono e o barbeiro continuam vendo). */
    @PostMapping("/agendamentos/meus/limpar-historico")
    public java.util.Map<String, Integer> limparHistorico(@AuthenticationPrincipal AuthUser usuario) {
        return java.util.Map.of("removidos", agendaService.limparHistorico(usuario));
    }

    @PostMapping("/agendamentos/{id}/cancelar")
    public AgendamentoResponse cancelar(@AuthenticationPrincipal AuthUser usuario, @PathVariable Long id,
                                        @RequestBody(required = false) CancelarRequest req) {
        return agendaService.cancelar(usuario, id, req == null ? null : req.destino());
    }

    /** Preço do serviço no dia (já com promoção). */
    @GetMapping("/agenda/preco")
    public PrecoResponse preco(@RequestParam Long servicoId,
                               @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return promocaoService.preco(servicoId, data);
    }

    // ---------- Planos (cliente) ----------

    /** Plano atual de quem está logado (204 = não tem). */
    @GetMapping("/assinatura")
    public org.springframework.http.ResponseEntity<com.barber.backend.dto.promo.AssinaturaResponse> minhaAssinatura(
            @AuthenticationPrincipal AuthUser usuario) {
        return planoService.minha(usuario).map(org.springframework.http.ResponseEntity::ok)
                .orElse(org.springframework.http.ResponseEntity.noContent().build());
    }

    @PostMapping("/planos/{id}/assinar")
    @ResponseStatus(HttpStatus.CREATED)
    public com.barber.backend.dto.promo.AssinaturaResponse assinar(@AuthenticationPrincipal AuthUser usuario, @PathVariable Long id,
            @RequestBody(required = false) java.util.Map<String, String> corpo) {
        // corpo opcional: {"meioPagamento": "PIX" | "CARTAO"} (sem nada, Pix)
        String meio = corpo == null ? null : corpo.get("meioPagamento");
        com.barber.backend.pagamento.MeioPagamento m;
        try {
            m = meio == null ? null : com.barber.backend.pagamento.MeioPagamento.valueOf(meio);
        } catch (IllegalArgumentException e) {
            throw com.barber.backend.exception.ApiException.invalido("Forma de pagamento inválida.");
        }
        return planoService.assinar(usuario, id, m);
    }

    @PostMapping("/assinatura/cancelar")
    public com.barber.backend.dto.promo.AssinaturaResponse cancelarAssinatura(@AuthenticationPrincipal AuthUser usuario) {
        return planoService.cancelar(usuario);
    }

    /** Saldo e extrato de crédito de quem está logado. */
    @GetMapping("/creditos/meus")
    public CreditoResponse creditos(@AuthenticationPrincipal AuthUser usuario) {
        return creditoService.extrato(usuario.userId());
    }

    @PutMapping("/agendamentos/{id}/reagendar")
    public AgendamentoResponse reagendar(@AuthenticationPrincipal AuthUser usuario,
                                         @PathVariable Long id,
                                         @Valid @RequestBody ReagendarRequest req) {
        return agendaService.reagendar(usuario, id, req);
    }
}
