package com.barber.backend.service;

import com.barber.backend.dto.painel.BloqueioRequest;
import com.barber.backend.dto.painel.BloqueioResponse;
import com.barber.backend.dto.painel.HorarioDto;
import com.barber.backend.entity.Bloqueio;
import com.barber.backend.entity.HorarioFuncionamento;
import com.barber.backend.entity.TipoBloqueio;
import com.barber.backend.entity.User;
import com.barber.backend.exception.ApiException;
import com.barber.backend.repository.BloqueioRepository;
import com.barber.backend.repository.HorarioFuncionamentoRepository;
import com.barber.backend.repository.UserRepository;
import com.barber.backend.tenant.TenantContext;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.*;
import java.util.function.Function;
import java.util.stream.Collectors;

/** Horário de funcionamento e períodos sem atendimento (folgas, feriados, bloqueios). */
@Service
public class HorarioService {

    private final HorarioFuncionamentoRepository horarioRepository;
    private final BloqueioRepository bloqueioRepository;
    private final UserRepository userRepository;
    private final BarbeiroService barbeiroService;

    public HorarioService(HorarioFuncionamentoRepository horarioRepository,
                          BloqueioRepository bloqueioRepository,
                          UserRepository userRepository,
                          BarbeiroService barbeiroService) {
        this.horarioRepository = horarioRepository;
        this.bloqueioRepository = bloqueioRepository;
        this.userRepository = userRepository;
        this.barbeiroService = barbeiroService;
    }

    // ---------- Horário de funcionamento ----------

    /** Os 7 dias, de segunda a domingo. Se ainda não foi configurado, devolve um padrão. */
    @Transactional(readOnly = true)
    public List<HorarioDto> listar() {
        Map<DayOfWeek, HorarioFuncionamento> salvos = porDia();
        List<HorarioDto> dias = new ArrayList<>();
        for (DayOfWeek dia : DayOfWeek.values()) {
            HorarioFuncionamento h = salvos.get(dia);
            dias.add(h != null ? HorarioDto.de(h) : padrao(dia));
        }
        return dias;
    }

    @Transactional
    public List<HorarioDto> salvar(List<HorarioDto> dias) {
        Set<DayOfWeek> vistos = EnumSet.noneOf(DayOfWeek.class);
        for (HorarioDto d : dias) {
            if (!vistos.add(d.diaSemana())) {
                throw ApiException.invalido("Cada dia da semana deve aparecer uma vez só.");
            }
            validar(d);
        }

        Map<DayOfWeek, HorarioFuncionamento> salvos = porDia();
        for (HorarioDto d : dias) {
            HorarioFuncionamento h = salvos.get(d.diaSemana());
            if (h == null) {
                h = new HorarioFuncionamento();
                h.setBarbeariaId(TenantContext.get());
                h.setDiaSemana(d.diaSemana());
            }
            h.setAberto(d.aberto());
            h.setAbre(d.aberto() ? d.abre() : null);
            h.setFecha(d.aberto() ? d.fecha() : null);
            h.setPausaInicio(d.aberto() ? d.pausaInicio() : null);
            h.setPausaFim(d.aberto() ? d.pausaFim() : null);
            horarioRepository.save(h);
        }
        return listar();
    }

    private Map<DayOfWeek, HorarioFuncionamento> porDia() {
        return horarioRepository.findAll().stream()
                .collect(Collectors.toMap(HorarioFuncionamento::getDiaSemana, Function.identity()));
    }

    private static void validar(HorarioDto d) {
        if (!d.aberto()) return;
        String nome = nomeDoDia(d.diaSemana());
        if (d.abre() == null || d.fecha() == null || !d.abre().isBefore(d.fecha())) {
            throw ApiException.invalido(nome + ": o horário de abrir precisa ser antes do de fechar.");
        }
        boolean temInicio = d.pausaInicio() != null;
        boolean temFim = d.pausaFim() != null;
        if (temInicio != temFim) {
            throw ApiException.invalido(nome + ": informe o início e o fim da pausa (ou deixe os dois vazios).");
        }
        if (temInicio && (!d.pausaInicio().isBefore(d.pausaFim())
                || d.pausaInicio().isBefore(d.abre()) || d.pausaFim().isAfter(d.fecha()))) {
            throw ApiException.invalido(nome + ": a pausa precisa estar dentro do horário de funcionamento.");
        }
    }

    private static HorarioDto padrao(DayOfWeek dia) {
        boolean aberto = dia != DayOfWeek.SUNDAY;
        return new HorarioDto(dia, aberto,
                aberto ? LocalTime.of(9, 0) : null,
                aberto ? LocalTime.of(19, 0) : null,
                null, null);
    }

    private static String nomeDoDia(DayOfWeek d) {
        return switch (d) {
            case MONDAY -> "Segunda";
            case TUESDAY -> "Terça";
            case WEDNESDAY -> "Quarta";
            case THURSDAY -> "Quinta";
            case FRIDAY -> "Sexta";
            case SATURDAY -> "Sábado";
            case SUNDAY -> "Domingo";
        };
    }

    // ---------- Folgas, feriados e bloqueios ----------

    /** Só os que ainda não terminaram. */
    @Transactional(readOnly = true)
    public List<BloqueioResponse> listarBloqueios() {
        Map<Long, String> nomes = new HashMap<>();
        return bloqueioRepository.findByFimAfterOrderByInicioAsc(LocalDateTime.now()).stream()
                .map(b -> resposta(b, b.getBarbeiroId() == null ? null : nomes.computeIfAbsent(b.getBarbeiroId(),
                        id -> userRepository.findById(id).map(User::getName).orElse("—"))))
                .toList();
    }

    @Transactional
    public BloqueioResponse criarBloqueio(BloqueioRequest req) {
        if (!req.inicio().isBefore(req.fim())) {
            throw ApiException.invalido("O fim precisa ser depois do início.");
        }
        if (req.tipo() == TipoBloqueio.FOLGA && req.barbeiroId() == null) {
            throw ApiException.invalido("Escolha o barbeiro da folga.");
        }
        if (req.tipo() == TipoBloqueio.FERIADO && req.barbeiroId() != null) {
            throw ApiException.invalido("Feriado vale para a barbearia toda.");
        }
        String nomeBarbeiro = req.barbeiroId() == null
                ? null
                : barbeiroService.buscarBarbeiro(req.barbeiroId()).getName();

        Bloqueio b = new Bloqueio();
        b.setBarbeariaId(TenantContext.get());
        b.setTipo(req.tipo());
        b.setBarbeiroId(req.barbeiroId());
        b.setInicio(req.inicio());
        b.setFim(req.fim());
        b.setMotivo(Normalizar.texto(req.motivo()));
        return resposta(bloqueioRepository.save(b), nomeBarbeiro);
    }

    @Transactional
    public void removerBloqueio(Long id) {
        bloqueioRepository.delete(Registros.buscar(bloqueioRepository, id, "Bloqueio"));
    }

    private static BloqueioResponse resposta(Bloqueio b, String nomeBarbeiro) {
        return new BloqueioResponse(b.getId(), b.getTipo(), b.getBarbeiroId(), nomeBarbeiro,
                b.getInicio(), b.getFim(), b.getMotivo());
    }
}
