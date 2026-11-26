import { useCallback, useEffect, useState } from "react";
import { useBarbearia } from "../../components/BarbeariaLayout";
import PageHeader from "../../components/admin/PageHeader";
import ConfirmButton from "../../components/admin/ConfirmButton";
import { Badge, Button, Field } from "../../components/ui";
import api, { mensagemDeErro } from "../../services/api";
import { getUsuario } from "../../services/auth";
import { hora, preco } from "../../services/formatar";
import ui from "../../components/admin/admin.module.css";
import styles from "./Agenda.module.css";

function isoLocal(d) {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}

/** Número do cliente no formato do WhatsApp: só dígitos, com 55 (Brasil) na frente. */
function numeroWhatsApp(telefone) {
  const d = String(telefone || "").replace(/\D/g, "");
  if (d.length === 10 || d.length === 11) return `55${d}`;
  return d;
}

/**
 * Link que abre o WhatsApp com a mensagem já escrita (grátis: quem envia é a pessoa, do próprio número).
 * Muda o texto conforme a situação: confirmação, lembrete (é hoje) ou cancelamento.
 */
function linkWhatsApp(a, nomeBarbearia) {
  const nome = (a.cliente?.nome || "").split(" ")[0];
  const inicio = new Date(a.inicio);
  const dia = inicio.toLocaleDateString("pt-BR", { weekday: "long", day: "2-digit", month: "2-digit" });
  const horario = hora(a.inicio.slice(11));
  const ehHoje = inicio.toDateString() === new Date().toDateString();

  let texto;
  if (a.status === "CANCELADO") {
    texto = `Olá, ${nome}! Seu horário na ${nomeBarbearia} de ${dia}, às ${horario}, foi cancelado. Se quiser, é só agendar de novo pelo nosso site.`;
  } else if (ehHoje) {
    texto = `Olá, ${nome}! Passando para lembrar do seu horário hoje às ${horario} na ${nomeBarbearia} (${a.servicoNome} com ${a.barbeiroNome}). Até já!`;
  } else {
    texto = `Olá, ${nome}! Seu horário na ${nomeBarbearia} está confirmado: ${dia}, às ${horario} — ${a.servicoNome} com ${a.barbeiroNome}. Até lá!`;
  }
  return `https://wa.me/${numeroWhatsApp(a.cliente.telefone)}?text=${encodeURIComponent(texto)}`;
}

function rotuloWhatsApp(a) {
  if (a.status === "CANCELADO") return "Avisar cancelamento";
  return new Date(a.inicio).toDateString() === new Date().toDateString() ? "Lembrar no WhatsApp" : "Confirmar no WhatsApp";
}

function somarDias(iso, n) {
  const [a, m, d] = iso.split("-").map(Number);
  return isoLocal(new Date(a, m - 1, d + n));
}

/** Agenda do dia. Barbeiro vê a dele; dono vê a de todos e pode filtrar. */
export default function Agenda() {
  const barbearia = useBarbearia();
  const usuario = getUsuario();
  const ehDono = usuario?.papel === "DONO";
  const hoje = isoLocal(new Date());

  const [dia, setDia] = useState(hoje);
  const [barbeiroId, setBarbeiroId] = useState("");
  const [itens, setItens] = useState([]);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState("");

  const carregar = useCallback(async () => {
    try {
      const res = await api.get("/equipe/agenda", { params: { data: dia, barbeiroId: barbeiroId || undefined } });
      setItens(res.data);
      setErro("");
    } catch (err) {
      setErro(mensagemDeErro(err));
    } finally {
      setCarregando(false);
    }
  }, [dia, barbeiroId]);

  useEffect(() => {
    setCarregando(true);
    carregar();
  }, [carregar]);

  async function acao(fn) {
    try {
      await fn();
      carregar();
    } catch (err) {
      setErro(mensagemDeErro(err));
    }
  }

  const validos = itens.filter((a) => a.status !== "CANCELADO");
  const previsto = validos.reduce((t, a) => t + Number(a.preco), 0);
  const recebido = validos.filter((a) => a.pago).reduce((t, a) => t + Number(a.preco), 0);
  const titulo = new Date(`${dia}T12:00:00`).toLocaleDateString("pt-BR", { weekday: "long", day: "numeric", month: "long" });
  const agora = new Date();

  return (
    <>
      <PageHeader
        eyebrow={dia === hoje ? "Hoje" : "Agenda"}
        title={titulo.charAt(0).toUpperCase() + titulo.slice(1)}
        action={
          <div className={styles.nav}>
            <button className={ui.rowAction} onClick={() => setDia(somarDias(dia, -1))} aria-label="Dia anterior">← Anterior</button>
            {dia !== hoje && <button className={ui.rowAction} onClick={() => setDia(hoje)}>Hoje</button>}
            <button className={ui.rowAction} onClick={() => setDia(somarDias(dia, 1))} aria-label="Próximo dia">Próximo →</button>
          </div>
        }
      />

      <div className={styles.toolbar}>
        <div className={styles.totals}>
          <span><strong>{validos.length}</strong> {validos.length === 1 ? "atendimento" : "atendimentos"}</span>
          <span>Previsto <strong>{preco(previsto)}</strong></span>
          <span>Recebido <strong>{preco(recebido)}</strong></span>
        </div>
        <div className={styles.filters}>
          <Field name="dia" type="date" value={dia} onChange={(e) => e.target.value && setDia(e.target.value)} aria-label="Escolher dia" />
          {ehDono && (
            <Field name="barbeiro" as="select" value={barbeiroId} onChange={(e) => setBarbeiroId(e.target.value)} aria-label="Barbeiro">
              <option value="">Todos os barbeiros</option>
              {barbearia.profissionais.map((p) => <option key={p.id} value={p.id}>{p.nome}</option>)}
            </Field>
          )}
        </div>
      </div>

      {erro && <p className={ui.error}>{erro}</p>}

      {carregando ? (
        <p className={ui.loading}>Carregando…</p>
      ) : itens.length === 0 ? (
        <div className={ui.empty}>
          <p className={ui.emptyTitle}>Nenhum horário marcado neste dia.</p>
        </div>
      ) : (
        <ol className={styles.list}>
          {itens.map((a) => {
            const comecou = new Date(a.inicio) <= agora;
            const cancelado = a.status === "CANCELADO";
            return (
              <li key={a.id} className={`${styles.item} ${cancelado ? styles.cancelled : ""}`}>
                <div className={styles.time}>
                  <span className={styles.timeStart}>{hora(a.inicio.slice(11))}</span>
                  <span className={styles.timeEnd}>até {hora(a.fim.slice(11))}</span>
                </div>

                <div className={styles.who}>
                  <span className={styles.client}>{a.cliente?.nome}</span>
                  <span className={styles.detail}>
                    {a.servicoNome} · {preco(a.preco)}
                    {ehDono && ` · com ${a.barbeiroNome}`}
                  </span>
                  {a.cliente?.telefone && <span className={styles.phone}>{a.cliente.telefone}</span>}
                </div>

                <div className={styles.badges}>
                  {cancelado ? (
                    <Badge variant="muted">Cancelado</Badge>
                  ) : (
                    <>
                      <Badge variant={a.status === "CONCLUIDO" ? "solid" : a.status === "FALTOU" ? "muted" : "outline"}>
                        {a.status === "CONCLUIDO" ? "Concluído" : a.status === "FALTOU" ? "Faltou" : "Marcado"}
                      </Badge>
                      {/* Já acabou e ninguém deu baixa: aparece para o dono em Controle → Pendências */}
                      {a.status === "AGENDADO" && new Date(a.fim) <= agora && (
                        <span className={styles.semBaixa}>Sem baixa</span>
                      )}
                      <Badge variant={a.pago ? "solid" : "muted"}>
                        {a.pago
                          ? a.formaPagamento === "PAGO_ONLINE" ? "Pago online" : a.formaPagamento === "CREDITO" ? "Pago (crédito)" : "Pago"
                          : a.formaPagamento === "PAGO_ONLINE" ? "Aguardando pagamento" : "A pagar"}
                      </Badge>
                    </>
                  )}
                </div>

                {cancelado && a.cliente?.telefone && (
                  <div className={styles.actions}>
                    <a className={styles.whats} href={linkWhatsApp(a, barbearia.nome)} target="_blank" rel="noreferrer">
                      {rotuloWhatsApp(a)}
                    </a>
                  </div>
                )}
                {!cancelado && (
                  <div className={styles.actions}>
                    {a.status === "AGENDADO" && a.cliente?.telefone && (
                      <a className={styles.whats} href={linkWhatsApp(a, barbearia.nome)} target="_blank" rel="noreferrer">
                        {rotuloWhatsApp(a)}
                      </a>
                    )}
                    {a.status === "AGENDADO" && comecou && (
                      <Button size="md" variant="outline" onClick={() => acao(() => api.post(`/equipe/agendamentos/${a.id}/concluir`))}>
                        Concluir
                      </Button>
                    )}
                    {a.status === "AGENDADO" && comecou && (
                      a.pago && a.formaPagamento === "PAGO_ONLINE" && getUsuario()?.papel === "DONO" ? (
                        // Pagou online e faltou: o dono decide se fica com o valor, devolve ou dá crédito
                        <FaltaPago onMarcar={(destino) => acao(() => api.post(`/equipe/agendamentos/${a.id}/faltou`, { destino }))} />
                      ) : (
                        <ConfirmButton
                          label="Cliente faltou"
                          confirmLabel="Confirmar falta?"
                          onConfirm={() => acao(() => api.post(`/equipe/agendamentos/${a.id}/faltou`))}
                        />
                      )
                    )}
                    {/* Pagamento online é confirmado pelo Asaas: ninguém marca nem desfaz à mão */}
                    {a.formaPagamento !== "PAGO_ONLINE" && a.status !== "FALTOU" && (
                      <button className={ui.rowAction} onClick={() => acao(() => api.put(`/equipe/agendamentos/${a.id}/pago`, { pago: !a.pago }))}>
                        {a.pago ? "Desfazer pago" : "Marcar pago"}
                      </button>
                    )}
                    {a.status === "AGENDADO" && a.pago && a.formaPagamento === "PAGO_ONLINE" ? (
                      // Corte já pago online: ao cancelar, escolhe o que fazer com o dinheiro
                      <CancelarPago
                        dono={getUsuario()?.papel === "DONO"}
                        onCancelar={(destino) => acao(() => api.post(`/agendamentos/${a.id}/cancelar`, { destino }))}
                      />
                    ) : a.status === "AGENDADO" && (
                      <ConfirmButton
                        label="Cancelar"
                        confirmLabel="Confirmar?"
                        onConfirm={() => acao(() => api.post(`/agendamentos/${a.id}/cancelar`))}
                      />
                    )}
                  </div>
                )}
              </li>
            );
          })}
        </ol>
      )}
    </>
  );
}

/**
 * Cancelar um corte que o cliente já pagou online.
 * Dono: escolhe devolver o dinheiro (estorno pelo Asaas) ou dar crédito para o próximo corte.
 * Barbeiro: só pode dar crédito (devolver dinheiro mexe no caixa: só o dono).
 */
function CancelarPago({ dono, onCancelar }) {
  const [aberto, setAberto] = useState(false);

  if (!aberto) {
    return (
      <button type="button" className={`${ui.rowAction} ${ui.rowActionDanger}`} onClick={() => setAberto(true)}>
        Cancelar
      </button>
    );
  }
  return (
    <span className={styles.cancelarPago}>
      <span className={styles.cancelarPagoTexto}>Já está pago. O que fazer com o dinheiro?</span>
      {dono && (
        <button type="button" className={`${ui.rowAction} ${ui.rowActionDanger}`} onClick={() => onCancelar("REEMBOLSO")}>
          Devolver o dinheiro
        </button>
      )}
      <button type="button" className={`${ui.rowAction} ${ui.rowActionDanger}`} onClick={() => onCancelar("CREDITO")}>
        Dar crédito
      </button>
      <button type="button" className={ui.rowAction} onClick={() => setAberto(false)}>
        Voltar
      </button>
    </span>
  );
}

/**
 * Cliente pagou online e faltou (só o dono vê): decide o que fazer com o dinheiro.
 * "Ficar com o valor" = a falta custa o corte; ou devolve pelo Asaas; ou vira crédito.
 */
function FaltaPago({ onMarcar }) {
  const [aberto, setAberto] = useState(false);

  if (!aberto) {
    return (
      <button type="button" className={`${ui.rowAction} ${ui.rowActionDanger}`} onClick={() => setAberto(true)}>
        Cliente faltou
      </button>
    );
  }
  return (
    <span className={styles.cancelarPago}>
      <span className={styles.cancelarPagoTexto}>Faltou, mas já tinha pago. E o dinheiro?</span>
      <button type="button" className={`${ui.rowAction} ${ui.rowActionDanger}`} onClick={() => onMarcar(null)}>
        Ficar com o valor
      </button>
      <button type="button" className={`${ui.rowAction} ${ui.rowActionDanger}`} onClick={() => onMarcar("REEMBOLSO")}>
        Devolver o dinheiro
      </button>
      <button type="button" className={`${ui.rowAction} ${ui.rowActionDanger}`} onClick={() => onMarcar("CREDITO")}>
        Dar crédito
      </button>
      <button type="button" className={ui.rowAction} onClick={() => setAberto(false)}>
        Voltar
      </button>
    </span>
  );
}
