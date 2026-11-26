package com.barber.backend.pagamento;

import com.barber.backend.entity.*;
import com.barber.backend.exception.ApiException;
import com.barber.backend.repository.AgendamentoRepository;
import com.barber.backend.repository.BarbeariaRepository;
import com.barber.backend.repository.UserRepository;
import com.barber.backend.service.CreditoService;
import com.barber.backend.tenant.TenantContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.util.List;

/**
 * Pagamento online de agendamentos.
 *
 * Fluxo:
 *  1. Cliente escolhe "pagar agora" -> criamos a cobrança no Asaas e mandamos ele para a página de pagamento.
 *  2. Ele paga (Pix ou cartão) -> o Asaas chama o nosso webhook -> marcamos o agendamento como pago.
 *  3. Se não pagar em X minutos -> o horário é liberado automaticamente (ver PagamentoAgendador).
 *
 * Todos os métodos esperam o TenantContext já apontando para a barbearia.
 */
@Service
public class PagamentoService {

    private static final Logger log = LoggerFactory.getLogger(PagamentoService.class);
    private static final DateTimeFormatter DIA = DateTimeFormatter.ofPattern("dd/MM 'às' HH:mm");

    private final AsaasClient asaas;
    private final UserRepository userRepository;
    private final AgendamentoRepository agendamentoRepository;
    private final BarbeariaRepository barbeariaRepository;
    private final CreditoService creditoService;
    private final Clock clock;
    private final Duration prazoParaPagar;

    public PagamentoService(AsaasClient asaas,
                            UserRepository userRepository,
                            AgendamentoRepository agendamentoRepository,
                            BarbeariaRepository barbeariaRepository,
                            CreditoService creditoService,
                            Clock clock,
                            @Value("${app.pagamento.prazo-minutos}") long prazoMinutos) {
        this.asaas = asaas;
        this.userRepository = userRepository;
        this.agendamentoRepository = agendamentoRepository;
        this.barbeariaRepository = barbeariaRepository;
        this.creditoService = creditoService;
        this.clock = clock;
        this.prazoParaPagar = Duration.ofMinutes(prazoMinutos);
    }

    public Duration prazoParaPagar() {
        return prazoParaPagar;
    }

    /** A barbearia aceita pagamento online e o Asaas está configurado? */
    public boolean disponivel(Barbearia b) {
        return b.isAceitaPagamentoOnline() && asaas.configurado();
    }

    /** Cria a cobrança no Asaas para um agendamento recém-criado (dentro da mesma transação). */
    public void cobrar(Agendamento a, Barbearia barbearia, MeioPagamento meio) {
        User cliente = userRepository.findById(a.getClienteId())
                .orElseThrow(() -> ApiException.naoEncontrado("Cliente não encontrado."));
        if (cliente.getCpf() == null) {
            throw ApiException.invalido("Para pagar online é preciso ter CPF no cadastro. Escolha pagar na barbearia.");
        }
        if (cliente.getAsaasCustomerId() == null) {
            cliente.setAsaasCustomerId(asaas.criarCliente(cliente.getName(), cliente.getCpf(), cliente.getEmail(),
                    cliente.getPhone(), "cliente:" + barbearia.getId() + ":" + cliente.getId()));
        }

        var cobranca = asaas.criarCobranca(cliente.getAsaasCustomerId(), a.getPreco(),
                barbearia.getNome() + " · " + a.getServicoNome() + " em " + DIA.format(a.getInicio()),
                LocalDate.now(clock), referencia(a), meio);
        a.setCobrancaId(cobranca.id());
        a.setLinkPagamento(cobranca.linkPagamento());
    }

    /** Devolve o dinheiro de um agendamento pago online. */
    public void reembolsar(Agendamento a) {
        if (a.getCobrancaId() == null) {
            throw ApiException.invalido("Este pagamento não pode ser reembolsado automaticamente. Fale com a barbearia.");
        }
        asaas.estornar(a.getCobrancaId());
    }

    /** Cliente desistiu antes de pagar: apaga a cobrança no Asaas. */
    public void cancelarCobrancaPendente(Agendamento a) {
        if (a.getCobrancaId() != null) {
            asaas.cancelarCobranca(a.getCobrancaId());
        }
    }

    // ---------- Webhook ----------

    /**
     * Aplica um aviso do Asaas. Chamar com o TenantContext da barbearia indicada na referência.
     * Pode ser chamado mais de uma vez para o mesmo pagamento (o Asaas reenvia): o resultado é o mesmo.
     */
    @Transactional
    public void aplicarEvento(String evento, String cobrancaId, Long agendamentoId) {
        Agendamento a = agendamentoRepository.findById(agendamentoId)
                .filter(x -> x.getBarbeariaId().equals(TenantContext.get()))
                .filter(x -> cobrancaId.equals(x.getCobrancaId()))
                .orElse(null);
        if (a == null) {
            log.warn("Webhook Asaas ignorado: agendamento {} / cobrança {} não encontrado", agendamentoId, cobrancaId);
            return;
        }

        switch (evento) {
            case "PAYMENT_CONFIRMED", "PAYMENT_RECEIVED" -> {
                if (a.isPago()) return; // já processado
                a.setPago(true);
                a.setPagoEm(Instant.now(clock));
                a.setLinkPagamento(null);
                // Pagou depois que o horário já tinha sido liberado: o valor vira crédito.
                if (a.getStatus() == StatusAgendamento.CANCELADO && a.getDestinoEstorno() == null) {
                    a.setDestinoEstorno("CREDITO");
                    creditoService.lancar(a.getClienteId(), a.getPreco(),
                            "Pagamento recebido após o prazo (" + a.getServicoNome() + ")", a.getId());
                }
            }
            default -> log.info("Webhook Asaas: evento {} da cobrança {} sem ação", evento, cobrancaId);
        }
    }

    /**
     * Pergunta ao Asaas se a cobrança deste agendamento já foi paga e, se foi, confirma aqui.
     * Garante a confirmação mesmo quando o aviso (webhook) do Asaas não chega.
     * Chamar com o TenantContext da barbearia. Devolve se está pago.
     */
    @Transactional
    public boolean conferirNoAsaas(Agendamento a) {
        if (a.isPago() || a.getCobrancaId() == null) return a.isPago();
        if (AsaasClient.paga(asaas.statusCobranca(a.getCobrancaId()))) {
            aplicarEvento("PAYMENT_CONFIRMED", a.getCobrancaId(), a.getId());
            return true;
        }
        return false;
    }

    /** "ag:{barbeariaId}:{agendamentoId}" — vai na cobrança e volta no webhook. */
    static String referencia(Agendamento a) {
        return "ag:" + a.getBarbeariaId() + ":" + a.getId();
    }

    // ---------- Prazo para pagar ----------

    /** Libera os horários de quem escolheu pagar online e não pagou a tempo. Chamar com o TenantContext. */
    @Transactional
    public int expirarNaoPagos() {
        Instant limite = Instant.now(clock).minus(prazoParaPagar);
        List<Agendamento> vencidos = agendamentoRepository.findByStatusAndFormaPagamentoAndPagoFalseAndCriadoEmBefore(
                StatusAgendamento.AGENDADO, FormaPagamento.PAGO_ONLINE, limite);
        int liberados = 0;
        for (Agendamento a : vencidos) {
            // Antes de cancelar por falta de pagamento, confere no Asaas: pode ter pago e o aviso não chegou.
            try {
                if (conferirNoAsaas(a)) continue;
            } catch (RuntimeException e) {
                log.warn("Não deu para conferir a cobrança {} no Asaas; o horário fica reservado e tentamos de novo: {}",
                        a.getCobrancaId(), e.getMessage());
                continue;
            }
            liberados++;
            a.setStatus(StatusAgendamento.CANCELADO);
            a.setCanceladoEm(Instant.now(clock));
            a.setLinkPagamento(null);
            cancelarCobrancaPendente(a);
        }
        return liberados;
    }

    public List<Barbearia> barbeariasAtivas() {
        return barbeariaRepository.findByAtivaTrue();
    }
}
