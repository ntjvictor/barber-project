import { useEffect, useRef, useState } from "react";
import { Link, useNavigate } from "react-router-dom";
import { useBarbearia } from "../../components/BarbeariaLayout";
import SiteHeader from "../../components/site/SiteHeader";
import ConfirmButton from "../../components/admin/ConfirmButton";
import PagamentoEmAndamento from "../../components/site/PagamentoEmAndamento";
import { Badge, Button, Field } from "../../components/ui";
import api, { mensagemDeErro } from "../../services/api";
import { getUsuario, sair } from "../../services/auth";
import useLista from "../../services/useLista";
import { hora, preco } from "../../services/formatar";
import site from "../../components/site/Site.module.css";
import styles from "./MinhaConta.module.css";
import { rota } from "../../services/site";

const STATUS = { AGENDADO: "Marcado", CONCLUIDO: "Concluído", CANCELADO: "Cancelado", FALTOU: "Faltou" };

export default function MinhaConta() {
  const b = useBarbearia();
  const usuario = getUsuario();
  const { dados: agendamentos, carregando, erro, recarregar } = useLista("/agendamentos/meus");
  const { dados: credito, recarregar: recarregarCredito } = useLista("/creditos/meus", null);
  const { dados: assinatura, recarregar: recarregarAssinatura } = useLista("/assinatura", null);
  const [erroPlano, setErroPlano] = useState("");
  const [escolhendo, setEscolhendo] = useState(null); // agendamento pago aguardando "reembolso ou crédito?"

  const agora = new Date();
  const proximos = agendamentos
    .filter((a) => a.status === "AGENDADO" && new Date(a.fim) > agora)
    .sort((x, y) => x.inicio.localeCompare(y.inicio));
  const historico = agendamentos.filter((a) => !proximos.includes(a));

  const [erroHistorico, setErroHistorico] = useState("");

  async function limparHistorico() {
    setErroHistorico("");
    try {
      await api.post("/agendamentos/meus/limpar-historico");
      recarregar();
    } catch (err) {
      setErroHistorico(mensagemDeErro(err, "Não foi possível limpar o histórico."));
    }
  }

  // Tela "Aguardando pagamento" aberta: { tipo: "corte" | "plano", id?, titulo, link }
  const [pagando, setPagando] = useState(null);

  const pagarCorte = (a) =>
    setPagando({ tipo: "corte", id: a.id, titulo: `${a.servicoNome} · ${preco(a.preco)}`, link: a.linkPagamento });
  const pagarPlano = (ass) =>
    setPagando({ tipo: "plano", titulo: `Plano ${ass.planoNome} · ${preco(ass.preco)}`, link: ass.linkPagamento });

  async function conferirPagamento(p) {
    if (p.tipo === "corte") {
      const r = await api.post(`/agendamentos/${p.id}/verificar-pagamento`);
      return r.data.pago;
    }
    const r = await api.post("/assinatura/verificar-pagamento");
    return r.status === 200 && r.data?.status === "ATIVA";
  }

  function fecharPagamento() {
    setPagando(null);
    recarregar();
    recarregarAssinatura();
  }

  // Ao abrir a Minha conta: confere sozinho no Asaas o que ainda aparece como "aguardando pagamento"
  // (ex.: a pessoa pagou e fechou o navegador antes da confirmação). Uma vez por visita.
  const jaConferiu = useRef(false);
  useEffect(() => {
    if (jaConferiu.current || carregando) return;
    const pendentes = (agendamentos || []).filter((a) => a.linkPagamento && !a.pago);
    const planoPendente = assinatura?.linkPagamento || assinatura?.status === "PENDENTE";
    if (!pendentes.length && !planoPendente) return;
    jaConferiu.current = true;
    Promise.allSettled([
      ...pendentes.map((a) => api.post(`/agendamentos/${a.id}/verificar-pagamento`)),
      planoPendente ? api.post("/assinatura/verificar-pagamento") : Promise.resolve(),
    ]).then(() => {
      recarregar();
      recarregarAssinatura();
    });
  }, [agendamentos, assinatura, carregando, recarregar, recarregarAssinatura]);

  async function assinar(planoId, meioPagamento) {
    setErroPlano("");
    try {
      const res = await api.post(`/planos/${planoId}/assinar`, { meioPagamento });
      if (res.data.linkPagamento) pagarPlano(res.data);
      else recarregarAssinatura();
    } catch (err) {
      setErroPlano(err?.response?.data?.error || "Não foi possível assinar.");
    }
  }

  async function cancelarPlano() {
    setErroPlano("");
    try {
      await api.post("/assinatura/cancelar");
      recarregarAssinatura();
    } catch (err) {
      setErroPlano(err?.response?.data?.error || "Não foi possível cancelar.");
    }
  }

  async function cancelar(a, destino) {
    // Corte pago online + barbearia deixa o cliente escolher: pergunta antes.
    if (!destino && a.pago && a.formaPagamento === "PAGO_ONLINE" && b.politicaCancelamentoPago === "CLIENTE_ESCOLHE") {
      setEscolhendo(a);
      return;
    }
    await api.post(`/agendamentos/${a.id}/cancelar`, destino ? { destino } : {});
    setEscolhendo(null);
    recarregar();
    recarregarCredito();
  }

  if (pagando) {
    return (
      <PagamentoEmAndamento
        titulo={pagando.titulo}
        link={pagando.link}
        verificar={() => conferirPagamento(pagando)}
        textoContinuar="Voltar para Minha conta"
        onConfirmado={fecharPagamento}
        onFechar={fecharPagamento}
      />
    );
  }

  return (
    <div className={site.page}>
      <SiteHeader tema="escuro" />
      <div className={site.pageInner}>
        <span className="eyebrow">Minha conta</span>
        <h1 className={site.pageTitle}>Olá, {usuario?.name?.split(" ")[0]}.</h1>

        {erro && <p className={styles.error}>{erro}</p>}

        {credito && (Number(credito.saldo) > 0 || credito.movimentos.length > 0) && (
          <section className={styles.credit}>
            <div>
              <span className="eyebrow">Seu crédito</span>
              <p className={styles.creditValue}>{preco(credito.saldo)}</p>
              <span className={styles.small}>Pode ser usado na hora de agendar.</span>
            </div>
            <ul className={styles.creditList}>
              {credito.movimentos.slice(0, 5).map((m, i) => (
                <li key={i}>
                  <span>{m.descricao}</span>
                  <span className={styles.num}>{Number(m.valor) > 0 ? "+" : "−"} {preco(Math.abs(Number(m.valor)))}</span>
                </li>
              ))}
            </ul>
          </section>
        )}

        <PlanoSecao
          b={b}
          assinatura={assinatura || null}
          erro={erroPlano}
          onAssinar={assinar}
          onCancelar={cancelarPlano}
          onPagar={pagarPlano}
        />

        {escolhendo && (
          <div className={styles.choice} role="dialog" aria-label="Cancelar agendamento pago">
            <p className={styles.choiceTitle}>Este horário já foi pago. Como prefere receber o valor de {preco(escolhendo.preco)}?</p>
            <div className={styles.choiceActions}>
              <Button onClick={() => cancelar(escolhendo, "CREDITO")}>Crédito para o próximo corte</Button>
              <Button variant="outline" onClick={() => cancelar(escolhendo, "REEMBOLSO")}>Dinheiro de volta</Button>
              <Button variant="ghost" onClick={() => setEscolhendo(null)}>Voltar</Button>
            </div>
          </div>
        )}

        <section className={styles.section}>
          <header className={styles.head}>
            <h2 className={styles.title}>Próximos horários</h2>
            <Button as={Link} to={rota(b.slug, "agendar")}>Novo agendamento</Button>
          </header>

          {carregando ? (
            <p className={styles.muted}>Carregando…</p>
          ) : proximos.length === 0 ? (
            <p className={styles.emptyLine}>Você não tem horários marcados.</p>
          ) : (
            <ul className={styles.list}>
              {proximos.map((a) => {
                const d = new Date(a.inicio);
                return (
                  <li key={a.id} className={styles.item}>
                    <div className={styles.date}>
                      <span className={styles.dateDay}>{d.getDate()}</span>
                      <span className={styles.dateMonth}>
                        {d.toLocaleDateString("pt-BR", { month: "short" }).replace(".", "")}
                      </span>
                    </div>
                    <div className={styles.info}>
                      <span className={styles.infoTitle}>
                        {d.toLocaleDateString("pt-BR", { weekday: "long" })}, {hora(a.inicio.slice(11))}
                      </span>
                      <span className={styles.muted}>
                        {a.servicoNome} com {a.barbeiroNome} · {preco(a.preco)}
                        {a.promocaoNome && ` (${a.promocaoNome})`}
                        {a.pago && " · pago"}
                      </span>
                      {a.linkPagamento && (
                        <span className={styles.pending}>
                          Aguardando pagamento{a.pagarAte && ` até ${hora(a.pagarAte.slice(11))}`} ·{" "}
                          <button type="button" className={styles.linkBotao} onClick={() => pagarCorte(a)}>Pagar agora</button>
                        </span>
                      )}
                      {!a.podeAlterar && (
                        <span className={styles.small}>Prazo para alterar encerrado. Fale com a barbearia.</span>
                      )}
                    </div>
                    {a.podeAlterar && (
                      <div className={styles.actions}>
                        <Link className={styles.action} to={rota(b.slug, `agendar?reagendar=${a.id}`)}>Reagendar</Link>
                        <ConfirmButton label="Cancelar" confirmLabel="Confirmar cancelamento?" onConfirm={() => cancelar(a)} />
                      </div>
                    )}
                  </li>
                );
              })}
            </ul>
          )}
        </section>

        {historico.length > 0 && (
          <section className={styles.section}>
            <header className={styles.head}>
              <h2 className={styles.title}>Histórico</h2>
              {/* Some só para o cliente: a barbearia continua com o registro dos atendimentos */}
              <ConfirmButton label="Limpar histórico" confirmLabel="Confirmar limpeza do histórico?" onConfirm={limparHistorico} />
            </header>
            <p className={styles.notaHistorico}>Mostra os últimos 2 meses. Limpar só apaga daqui da sua conta.</p>
            {erroHistorico && <p className={styles.error} role="alert">{erroHistorico}</p>}
            <ul className={styles.history}>
              {historico.map((a) => (
                <li key={a.id}>
                  <span>{new Date(a.inicio).toLocaleDateString("pt-BR")} · {hora(a.inicio.slice(11))}</span>
                  <span>{a.servicoNome} com {a.barbeiroNome}</span>
                  <span className={styles.num}>{preco(a.preco)}</span>
                  <Badge variant={a.status === "CANCELADO" ? "muted" : "outline"}>{STATUS[a.status]}</Badge>
                </li>
              ))}
            </ul>
          </section>
        )}

        <SeusDados b={b} saldo={credito ? Number(credito.saldo) : 0} />
      </div>
    </div>
  );
}

/** LGPD: baixar os próprios dados e excluir a conta (pede a senha). */
function SeusDados({ b, saldo }) {
  const navigate = useNavigate();
  const [excluindo, setExcluindo] = useState(false);
  const [senha, setSenha] = useState("");
  const [erro, setErro] = useState("");
  const [enviando, setEnviando] = useState(false);

  async function baixar() {
    setErro("");
    try {
      const res = await api.get("/me/dados");
      const arquivo = new Blob([JSON.stringify(res.data, null, 2)], { type: "application/json" });
      const url = URL.createObjectURL(arquivo);
      const a = document.createElement("a");
      a.href = url;
      a.download = `meus-dados-${b.slug}.json`;
      a.click();
      URL.revokeObjectURL(url);
    } catch (err) {
      setErro(mensagemDeErro(err, "Não foi possível baixar seus dados."));
    }
  }

  async function excluir(e) {
    e.preventDefault();
    setErro("");
    setEnviando(true);
    try {
      await api.post("/me/excluir", { senha });
      sair();
      navigate(rota(b.slug), { replace: true });
    } catch (err) {
      setErro(mensagemDeErro(err, "Não foi possível excluir a conta."));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <section className={styles.section}>
      <header className={styles.head}>
        <h2 className={styles.title}>Seus dados</h2>
      </header>
      <div className={styles.dados}>
        <p className={styles.small}>
          Veja como seus dados são usados na <Link to={rota(b.slug, "privacidade")}>Política de Privacidade</Link>.
        </p>
        <div className={styles.dadosAcoes}>
          <Button variant="outline" onClick={baixar}>Baixar meus dados</Button>
          {!excluindo && (
            <button type="button" className={styles.excluirLink} onClick={() => setExcluindo(true)}>
              Excluir minha conta
            </button>
          )}
        </div>

        {excluindo && (
          <form className={styles.excluirForm} onSubmit={excluir}>
            <p className={styles.error}>
              Isto apaga seu nome, e-mail, CPF e telefone e <strong>não pode ser desfeito</strong>.
              {saldo > 0 && <> Seu crédito de {preco(saldo)} será perdido.</>}
              {" "}Antes, cancele seus horários marcados e o plano, se tiver.
            </p>
            <Field
              label="Sua senha (para confirmar)"
              name="senhaExcluir"
              type="password"
              autoComplete="current-password"
              required
              value={senha}
              onChange={(e) => setSenha(e.target.value)}
            />
            <div className={styles.dadosAcoes}>
              <Button type="submit" disabled={enviando}>{enviando ? "Excluindo…" : "Excluir minha conta"}</Button>
              <button type="button" className={styles.excluirLink} onClick={() => { setExcluindo(false); setSenha(""); setErro(""); }}>
                Cancelar
              </button>
            </div>
          </form>
        )}
        {erro && <p className={styles.error}>{erro}</p>}
      </div>
    </section>
  );
}

const STATUS_PLANO = {
  PENDENTE: "Aguardando o primeiro pagamento",
  ATIVA: "Ativo",
  SUSPENSA: "Suspenso: a mensalidade não foi paga",
  CANCELADA: "Cancelado",
};

/** Plano atual do cliente, ou a lista de planos para assinar. */
function PlanoSecao({ b, assinatura, erro, onAssinar, onCancelar, onPagar }) {
  const ate = (d) => new Date(`${d}T12:00:00`).toLocaleDateString("pt-BR");
  const [escolhendo, setEscolhendo] = useState(null); // plano em que tocou "Assinar" (mostra Pix ou cartão)

  if (assinatura) {
    return (
      <section id="planos" className={styles.credit}>
        <div>
          <span className="eyebrow">Seu plano</span>
          <p className={styles.creditValue}>{assinatura.planoNome}</p>
          <span className={styles.small}>{preco(assinatura.preco)} por mês</span>
        </div>
        <div className={styles.info}>
          <span className={styles.infoTitle}>{STATUS_PLANO[assinatura.status]}</span>
          {assinatura.validaAte && (
            <span className={styles.muted}>
              {assinatura.status === "CANCELADA" ? "Pode usar até " : "Pago até "}{ate(assinatura.validaAte)}
            </span>
          )}
          {assinatura.usosPorMes && (
            <span className={styles.muted}>{assinatura.usosNoMes} de {assinatura.usosPorMes} atendimentos usados este mês</span>
          )}
          {assinatura.linkPagamento && (
            <span className={styles.pending}>
              <button type="button" className={styles.linkBotao} onClick={() => onPagar(assinatura)}>Pagar a mensalidade</button>
            </span>
          )}
          {assinatura.status !== "CANCELADA" && (
            <span style={{ marginTop: 8 }}>
              <ConfirmButton label="Cancelar plano" confirmLabel="Confirmar cancelamento do plano?" onConfirm={onCancelar} />
            </span>
          )}
          {erro && <span className={styles.error}>{erro}</span>}
        </div>
      </section>
    );
  }

  if (!b.pagamentoOnline || !b.planos?.length) return null;

  return (
    <section id="planos" className={styles.section}>
      <header className={styles.head}>
        <h2 className={styles.title}>Planos</h2>
      </header>
      <ul className={styles.list}>
        {b.planos.map((p) => (
          <li key={p.id} className={styles.planRow}>
            <div className={styles.info}>
              <span className={styles.infoTitle}>{p.nome} · {preco(p.preco)}/mês</span>
              <span className={styles.muted}>
                {p.usosPorMes ? `${p.usosPorMes} por mês` : "Ilimitado"} · {p.servicoNomes.join(", ")}
              </span>
              {p.descricao && <span className={styles.small}>{p.descricao}</span>}
            </div>
            <div className={styles.planPay}>
              {escolhendo === p.id ? (
                <>
                  <span className={styles.small}>Pagar com:</span>
                  <Button onClick={() => onAssinar(p.id, "PIX")}>Pix</Button>
                  <Button variant="outline" onClick={() => onAssinar(p.id, "CARTAO")}>Cartão</Button>
                </>
              ) : (
                <Button onClick={() => setEscolhendo(p.id)}>Assinar</Button>
              )}
            </div>
          </li>
        ))}
      </ul>
      {erro && <p className={styles.error}>{erro}</p>}
      <p className={styles.small}>No cartão, a mensalidade é cobrada sozinha todo mês. No Pix, o Pix de cada mês aparece aqui em Minha conta para você pagar. Cancele quando quiser: o plano vale até o fim do mês pago.</p>
    </section>
  );
}
