package com.barber.backend.controller.painel;

import com.barber.backend.dto.financeiro.Financeiro.*;
import com.barber.backend.service.FinanceiroService;
import jakarta.validation.Valid;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

/** Financeiro do dono: dashboard, despesas e vendas de produtos. */
@RestController
@RequestMapping("/api/painel/financeiro")
@PreAuthorize("hasRole('DONO')")
public class FinanceiroController {

    private final FinanceiroService financeiroService;

    public FinanceiroController(FinanceiroService financeiroService) {
        this.financeiroService = financeiroService;
    }

    /** Ex.: /api/painel/financeiro/dashboard?periodo=MES&data=2026-11-22&barbeiroId=6 */
    @GetMapping("/dashboard")
    public Dashboard dashboard(@RequestParam(defaultValue = "MES") String periodo,
                               @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data,
                               @RequestParam(required = false) Long barbeiroId) {
        return financeiroService.dashboard(periodo, data, barbeiroId);
    }

    @GetMapping("/despesas")
    public List<DespesaResponse> despesas(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                                          @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return financeiroService.despesas(de, ate);
    }

    @PostMapping("/despesas")
    @ResponseStatus(HttpStatus.CREATED)
    public void criarDespesa(@Valid @RequestBody DespesaRequest req) {
        financeiroService.criarDespesa(req);
    }

    @DeleteMapping("/despesas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removerDespesa(@PathVariable Long id) {
        financeiroService.removerDespesa(id);
    }

    @GetMapping("/vendas")
    public List<VendaResponse> vendas(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
                                      @RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate) {
        return financeiroService.vendas(de, ate);
    }

    @PostMapping("/vendas")
    @ResponseStatus(HttpStatus.CREATED)
    public void registrarVenda(@Valid @RequestBody VendaRequest req) {
        financeiroService.registrarVenda(req);
    }

    @DeleteMapping("/vendas/{id}")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    public void removerVenda(@PathVariable Long id) {
        financeiroService.removerVenda(id);
    }
}
