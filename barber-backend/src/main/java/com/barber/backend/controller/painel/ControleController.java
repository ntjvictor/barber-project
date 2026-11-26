package com.barber.backend.controller.painel;

import com.barber.backend.dto.controle.AtividadeResponse;
import com.barber.backend.dto.controle.Controle.CaixaDoDia;
import com.barber.backend.dto.controle.Controle.Pendencias;
import com.barber.backend.service.AtividadeService;
import com.barber.backend.service.ControleService;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

/** Painel → Controle: só o DONO (histórico de ações, pendências e caixa do dia). */
@RestController
@RequestMapping("/api/painel/controle")
@PreAuthorize("hasRole('DONO')")
public class ControleController {

    private final AtividadeService atividadeService;
    private final ControleService controleService;
    private final Clock clock;

    public ControleController(AtividadeService atividadeService, ControleService controleService, Clock clock) {
        this.atividadeService = atividadeService;
        this.controleService = controleService;
        this.clock = clock;
    }

    /** Histórico de ações. Sem datas: últimos 7 dias. */
    @GetMapping("/atividades")
    public List<AtividadeResponse> atividades(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate de,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate ate,
            @RequestParam(required = false) Long autorId,
            @RequestParam(defaultValue = "false") boolean soRisco) {
        LocalDate hoje = LocalDate.now(clock);
        return atividadeService.listar(de != null ? de : hoje.minusDays(6), ate != null ? ate : hoje, autorId, soRisco);
    }

    @GetMapping("/pendencias")
    public Pendencias pendencias() {
        return controleService.pendencias();
    }

    @GetMapping("/caixa")
    public CaixaDoDia caixa(@RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate data) {
        return controleService.caixa(data != null ? data : LocalDate.now(clock));
    }
}
