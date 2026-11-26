package com.barber.backend.service;

import com.barber.backend.dto.controle.AtividadeResponse;
import com.barber.backend.entity.RegistroAtividade;
import com.barber.backend.entity.TipoAtividade;
import com.barber.backend.repository.RegistroAtividadeRepository;
import com.barber.backend.repository.UserRepository;
import com.barber.backend.security.AuthUser;
import com.barber.backend.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.data.domain.PageRequest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.scheduling.annotation.Scheduled;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.Clock;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.List;

/**
 * Histórico de ações (Painel → Controle): quem fez o quê e quando.
 * Grava junto com a ação (mesma transação): se a ação falhar, o registro também não fica.
 */
@Service
public class AtividadeService {

    private static final Logger log = LoggerFactory.getLogger(AtividadeService.class);
    public static final int MESES_GUARDADOS = 12;
    private static final int LIMITE_LISTA = 500;

    private final RegistroAtividadeRepository repository;
    private final UserRepository userRepository;
    private final JdbcTemplate jdbc;
    private final Clock clock;

    public AtividadeService(RegistroAtividadeRepository repository, UserRepository userRepository,
                            JdbcTemplate jdbc, Clock clock) {
        this.repository = repository;
        this.userRepository = userRepository;
        this.jdbc = jdbc;
        this.clock = clock;
    }

    /** Anota uma ação. Chamar com o TenantContext da barbearia (dentro da ação). */
    @Transactional
    public void registrar(AuthUser usuario, TipoAtividade tipo, String descricao, Long agendamentoId,
                          BigDecimal valor, boolean risco) {
        if (usuario == null) return;
        RegistroAtividade r = new RegistroAtividade();
        r.setBarbeariaId(TenantContext.get());
        r.setQuando(Instant.now(clock));
        r.setAutorId(usuario.userId());
        r.setAutorNome(userRepository.findById(usuario.userId()).map(u -> u.getName()).orElse("(sem nome)"));
        r.setAutorPapel(usuario.papel().name());
        r.setTipo(tipo);
        r.setDescricao(descricao.length() > 400 ? descricao.substring(0, 400) : descricao);
        r.setAgendamentoId(agendamentoId);
        r.setValor(valor);
        r.setRisco(risco);
        repository.save(r);
    }

    /** Para o dono: ações do período (dias, no fuso da barbearia), mais recentes primeiro. */
    @Transactional(readOnly = true)
    public List<AtividadeResponse> listar(LocalDate de, LocalDate ate, Long autorId, boolean soRisco) {
        ZoneId zona = clock.getZone();
        Instant inicio = de.atStartOfDay(zona).toInstant();
        Instant fim = ate.plusDays(1).atStartOfDay(zona).toInstant();
        return repository.findByQuandoGreaterThanEqualAndQuandoLessThanOrderByQuandoDesc(inicio, fim, PageRequest.of(0, LIMITE_LISTA))
                .stream()
                .filter(r -> autorId == null || autorId.equals(r.getAutorId()))
                .filter(r -> !soRisco || r.isRisco())
                .map(AtividadeResponse::de)
                .toList();
    }

    /** Uma vez por dia: apaga o que tem mais de 12 meses (de todas as barbearias). */
    @Scheduled(cron = "0 30 3 * * *")
    public void apagarAntigos() {
        Instant limite = Instant.now(clock).minus(MESES_GUARDADOS * 31L, ChronoUnit.DAYS);
        int n = jdbc.update("delete from registros_atividade where quando < ?", java.sql.Timestamp.from(limite));
        if (n > 0) log.info("Histórico de ações: {} registro(s) com mais de 12 meses apagados", n);
    }
}
