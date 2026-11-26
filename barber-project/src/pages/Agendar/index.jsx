import { useEffect, useMemo, useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import { useBarbearia } from "../../components/BarbeariaLayout";
import SiteHeader from "../../components/site/SiteHeader";
import { Button } from "../../components/ui";
import api, { mensagemDeErro } from "../../services/api";
import { arquivoUrl, duracao, hora, preco } from "../../services/formatar";
import Avatar from "../../components/site/Avatar";
import PagamentoEmAndamento from "../../components/site/PagamentoEmAndamento";
import site from "../../components/site/Site.module.css";
import styles from "./Agendar.module.css";
import { rota } from "../../services/site";

const ORDEM_JS = ["SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"];
const DIAS_VISIVEIS = 21;

/** "2030-01-10" no fuso do navegador (sem o problema do toISOString, que usa UTC). */
function isoLocal(d) {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}

function dataLonga(iso) {
  return new Date(`${iso}T12:00:00`).toLocaleDateString("pt-BR", { weekday: "long", day: "numeric", month: "long" });
}

/**
 * Agendar em 4 passos: serviço → dia → barbeiro → horário, e confirmar.
 * Com ?reagendar=ID, muda o horário de um agendamento existente (o serviço fica fixo).
 * Com ?servico=ID, já vem com o serviço escolhido (link da Home).
 */
export default function Agendar() {
  const b = useBarbearia();
  const [params] = useSearchParams();
  const reagendarId = params.get("reagendar");

  const [original, setOriginal] = useState(null); // agendamento sendo reagendado
  const [servicoId, setServicoId] = useState(params.get("servico") ? Number(params.get("servico")) : null);
  const [dia, setDia] = useState(null);
  const [barbeiroId, setBarbeiroId] = useState(null);
  const [horario, setHorario] = useState(null);

  const [horarios, setHorarios] = useState({ carregando: false, lista: [] });
  const [erro, setErro] = useState("");
  const [enviando, setEnviando] = useState(false);
  const [feito, setFeito] = useState(null);
  const [pagando, setPagando] = useState(null); // agendamento esperando o pagamento online
  const [recarga, setRecarga] = useState(0); // força buscar os horários de novo
  const [precoDia, setPrecoDia] = useState(null); // preço do serviço no dia escolhido (com promoção)
  const [saldo, setSaldo] = useState(0);
  const [forma, setForma] = useState("BARBEARIA"); // BARBEARIA | ONLINE | CREDITO

  // Reagendamento: carrega o agendamento original e fixa o serviço.
  useEffect(() => {
    if (!reagendarId) return;
    api.get("/agendamentos/meus").then((res) => {
      const a = res.data.find((x) => String(x.id) === reagendarId);
      if (a) {
        setOriginal(a);
        setServicoId(a.servicoId);
      } else {
        setErro("Agendamento não encontrado.");
      }
    });
  }, [reagendarId]);

  const servico = b.servicos.find((s) => s.id === servicoId);
  const barbeiro = b.profissionais.find((p) => p.id === barbeiroId);

  const dias = useMemo(() => {
    const lista = [];
    const hoje = new Date();
    for (let i = 0; i < DIAS_VISIVEIS; i++) {
      const d = new Date(hoje.getFullYear(), hoje.getMonth(), hoje.getDate() + i);
      const h = b.horarios.find((x) => x.diaSemana === ORDEM_JS[d.getDay()]);
      lista.push({
        iso: isoLocal(d),
        semana: d.toLocaleDateString("pt-BR", { weekday: "short" }).replace(".", ""),
        numero: d.getDate(),
        mes: d.toLocaleDateString("pt-BR", { month: "short" }).replace(".", ""),
        aberto: !!h?.aberto,
      });
    }
    return lista;
  }, [b.horarios]);

  // Plano do cliente (se tiver).
  const [assinatura, setAssinatura] = useState(null);
  useEffect(() => {
    api.get("/assinatura").then((res) => setAssinatura(res.data || null)).catch(() => {});
  }, []);

  // Saldo de crédito do cliente.
  useEffect(() => {
    api.get("/creditos/meus").then((res) => setSaldo(Number(res.data.saldo))).catch(() => {});
  }, []);

  // Preço do serviço no dia escolhido (pode ter promoção).
  useEffect(() => {
    setPrecoDia(null);
    if (!servicoId || !dia) return;
    api.get("/agenda/preco", { params: { servicoId, data: dia } }).then((res) => setPrecoDia(res.data)).catch(() => {});
  }, [servicoId, dia]);

  const valor = precoDia ? Number(precoDia.preco) : servico ? Number(servico.preco) : null;
  const creditoCobre = !original && valor !== null && saldo >= valor && saldo > 0;
  const planoCobre =
    !original && !!assinatura && !!servicoId &&
    (assinatura.status === "ATIVA" || (assinatura.status === "CANCELADA" && (!dia || dia <= assinatura.validaAte))) &&
    assinatura.servicoIds.includes(servicoId) &&
    (assinatura.usosPorMes == null || assinatura.usosNoMes < assinatura.usosPorMes);

  // Busca os horários livres sempre que serviço, dia ou barbeiro mudam.
  useEffect(() => {
    setHorario(null);
    if (!servicoId || !dia || !barbeiroId) return;
    let ativo = true;
    setHorarios({ carregando: true, lista: [] });
    api
      .get("/agenda/horarios", { params: { servicoId, barbeiroId, data: dia } })
      .then((res) => ativo && setHorarios({ carregando: false, lista: res.data.map(hora) }))
      .catch((err) => {
        if (!ativo) return;
        setHorarios({ carregando: false, lista: [] });
        setErro(mensagemDeErro(err));
      });
    return () => {
      ativo = false;
    };
  }, [servicoId, dia, barbeiroId, recarga]);

  async function confirmar() {
    setErro("");
    setEnviando(true);
    const inicio = `${dia}T${horario}:00`;
    const online = forma === "PIX" || forma === "CARTAO";
    try {
      const res = original
        ? await api.put(`/agendamentos/${original.id}/reagendar`, { barbeiroId, inicio })
        : await api.post("/agendamentos", {
            servicoId,
            barbeiroId,
            inicio,
            usarCredito: forma === "CREDITO" && creditoCobre,
            pagarOnline: online,
            meioPagamento: online ? forma : null, // "PIX" ou "CARTAO"
            usarPlano: forma === "PLANO" && planoCobre,
          });
      // Pix ou cartão: abre a tela "Aguardando pagamento" (o pagamento abre numa aba nova).
      if (res.data.linkPagamento) {
        setPagando(res.data);
        return;
      }
      setFeito(res.data);
    } catch (err) {
      setErro(mensagemDeErro(err));
      // Se o horário foi ocupado por outra pessoa, atualiza a lista.
      if (err?.response?.status === 409) setRecarga((n) => n + 1);
    } finally {
      setEnviando(false);
    }
  }

  if (pagando) {
    return (
      <PagamentoEmAndamento
        titulo={`${pagando.servicoNome} · ${preco(pagando.preco)}`}
        link={pagando.linkPagamento}
        verificar={async () => {
          const r = await api.post(`/agendamentos/${pagando.id}/verificar-pagamento`);
          if (r.data.pago) setPagando((p) => ({ ...p, ...r.data }));
          return r.data.pago;
        }}
        textoContinuar="Ver meu horário"
        onConfirmado={() => { setFeito(pagando); setPagando(null); }}
        onFechar={() => { setFeito(pagando); setPagando(null); }}
      />
    );
  }

  if (feito) {
    return (
      <div className={`${site.page} ${styles.pagina}`}>
        <SiteHeader tema="escuro" />
        <div className={`${site.pageInner} ${styles.done}`}>
          <span className="eyebrow">{original ? "Horário alterado" : "Horário confirmado"}</span>
          <h1 className={site.pageTitle}>Até {dataLonga(feito.inicio.slice(0, 10)).split(",")[0]}.</h1>
          <dl className={styles.summaryList}>
            <div><dt>Serviço</dt><dd>{feito.servicoNome}</dd></div>
            <div><dt>Quando</dt><dd>{dataLonga(feito.inicio.slice(0, 10))}, {hora(feito.inicio.slice(11))}</dd></div>
            <div><dt>Com</dt><dd>{feito.barbeiroNome}</dd></div>
            <div>
              <dt>Valor</dt>
              <dd>
                {preco(feito.preco)} ·{" "}
                {feito.formaPagamento === "PLANO" ? `incluído no ${feito.promocaoNome}`
                  : feito.formaPagamento === "CREDITO" ? "pago com crédito"
                  : feito.formaPagamento === "PAGO_ONLINE" ? (feito.pago ? "pago online" : "aguardando pagamento")
                  : "pagamento na barbearia"}
              </dd>
            </div>
          </dl>
          <div className={styles.doneActions}>
            <Button as={Link} to={rota(b.slug, "minha-conta")}>Meus agendamentos</Button>
            <Button as={Link} to={rota(b.slug)} variant="ghost">Voltar ao início</Button>
          </div>
        </div>
      </div>
    );
  }

  return (
    <div className={`${site.page} ${styles.pagina}`}>
      <SiteHeader tema="escuro" />
      <div className={site.pageInner}>
        <span className="eyebrow">{original ? "Reagendar" : "Agendamento"}</span>
        <h1 className={site.pageTitle}>{original ? "Escolha o novo horário" : "Reserve seu horário"}</h1>

        <div className={styles.layout}>
          <div className={styles.steps}>
            {/* 1. Serviço */}
            <Step numero="01" titulo="Serviço">
              {b.servicos.length === 0 ? (
                <p className={styles.empty}>A barbearia ainda não cadastrou serviços.</p>
              ) : (
                <div className={styles.options}>
                  {b.servicos.map((s) => (
                    <button
                      key={s.id}
                      type="button"
                      disabled={!!original && s.id !== servicoId}
                      className={`${styles.option} ${s.id === servicoId ? styles.selected : ""}`}
                      onClick={() => setServicoId(s.id)}
                    >
                      <span className={styles.optionTitle}>{s.nome}</span>
                      <span className={styles.optionMeta}>{duracao(s.duracaoMinutos)} · {preco(s.preco)}</span>
                    </button>
                  ))}
                </div>
              )}
            </Step>

            {/* 2. Dia */}
            {servico && (
              <Step numero="02" titulo="Dia">
                <div className={styles.days}>
                  {dias.map((d) => (
                    <button
                      key={d.iso}
                      type="button"
                      disabled={!d.aberto}
                      className={`${styles.day} ${d.iso === dia ? styles.selected : ""}`}
                      onClick={() => setDia(d.iso)}
                      title={d.aberto ? dataLonga(d.iso) : "Fechado"}
                    >
                      <span className={styles.daySemana}>{d.semana}</span>
                      <span className={styles.dayNumero}>{d.numero}</span>
                      <span className={styles.daySemana}>{d.mes}</span>
                    </button>
                  ))}
                </div>
              </Step>
            )}

            {/* 3. Barbeiro */}
            {servico && dia && (
              <Step numero="03" titulo="Barbeiro">
                {b.profissionais.length === 0 ? (
                  <p className={styles.empty}>Nenhum barbeiro disponível no momento.</p>
                ) : (
                  <div className={styles.barbers}>
                    {b.profissionais.map((p) => (
                      <button
                        key={p.id}
                        type="button"
                        className={`${styles.barber} ${p.id === barbeiroId ? styles.selected : ""}`}
                        onClick={() => setBarbeiroId(p.id)}
                      >
                        <Avatar nome={p.nome} fotoUrl={p.fotoUrl ? arquivoUrl(p.fotoUrl) : null} tamanho={96} />
                        <span className={styles.optionTitle}>{p.nome}</span>
                      </button>
                    ))}
                  </div>
                )}
              </Step>
            )}

            {/* 4. Horário */}
            {servico && dia && barbeiro && (
              <Step numero="04" titulo="Horário">
                {horarios.carregando ? (
                  <p className={styles.empty}>Procurando horários…</p>
                ) : horarios.lista.length === 0 ? (
                  <p className={styles.empty}>
                    Sem horários livres com {barbeiro.nome} neste dia. Tente outro dia ou outro barbeiro.
                  </p>
                ) : (
                  <div className={styles.times}>
                    {horarios.lista.map((h) => (
                      <button
                        key={h}
                        type="button"
                        className={`${styles.time} ${h === horario ? styles.selected : ""}`}
                        onClick={() => setHorario(h)}
                      >
                        {h}
                      </button>
                    ))}
                  </div>
                )}
              </Step>
            )}
          </div>

          {/* Resumo fixo ao lado */}
          <aside className={styles.summary}>
            <span className="eyebrow">Resumo</span>
            <dl className={styles.summaryList}>
              <div><dt>Serviço</dt><dd>{servico?.nome || "—"}</dd></div>
              <div><dt>Dia</dt><dd>{dia ? dataLonga(dia) : "—"}</dd></div>
              <div><dt>Barbeiro</dt><dd>{barbeiro?.nome || "—"}</dd></div>
              <div><dt>Horário</dt><dd>{horario || "—"}</dd></div>
            </dl>
            <div className={styles.total}>
              <span>Total</span>
              <span className={styles.totalValues}>
                {precoDia?.promocaoNome && <s>{preco(precoDia.precoOriginal)}</s>}
                <strong>{forma === "PLANO" && planoCobre ? preco(0) : valor !== null ? preco(valor) : "—"}</strong>
              </span>
            </div>
            {precoDia?.promocaoNome && (
              <p className={styles.promo}>{precoDia.promocaoNome} · {precoDia.percentual}% off</p>
            )}
            {!original && (
              <fieldset className={styles.payment}>
                <legend className="eyebrow">Pagamento</legend>
                <label className={styles.payOption}>
                  <input type="radio" name="forma" checked={forma === "BARBEARIA"} onChange={() => setForma("BARBEARIA")} />
                  <span>Pagar na barbearia</span>
                </label>
                {b.pagamentoOnline && (
                  <>
                    {/* Uma opção só; marcada, mostra a escolha Pix ou cartão (sem boleto) */}
                    <label className={styles.payOption}>
                      <input type="radio" name="forma" checked={forma === "PIX" || forma === "CARTAO"}
                             onChange={() => setForma("PIX")} />
                      <span>Pagar agora <small>Pix ou cartão</small></span>
                    </label>
                    {(forma === "PIX" || forma === "CARTAO") && (
                      <div className={styles.meios} role="radiogroup" aria-label="Como quer pagar">
                        <button type="button" role="radio" aria-checked={forma === "PIX"}
                                className={forma === "PIX" ? styles.meioAtivo : styles.meio} onClick={() => setForma("PIX")}>
                          Pix <small>aprovação na hora</small>
                        </button>
                        <button type="button" role="radio" aria-checked={forma === "CARTAO"}
                                className={forma === "CARTAO" ? styles.meioAtivo : styles.meio} onClick={() => setForma("CARTAO")}>
                          Cartão <small>crédito</small>
                        </button>
                      </div>
                    )}
                  </>
                )}
                {planoCobre && (
                  <label className={styles.payOption}>
                    <input type="radio" name="forma" checked={forma === "PLANO"} onChange={() => setForma("PLANO")} />
                    <span>
                      Usar meu plano
                      <small>
                        {assinatura.planoNome}
                        {assinatura.usosPorMes ? ` · ${assinatura.usosNoMes} de ${assinatura.usosPorMes} usados este mês` : ""}
                      </small>
                    </span>
                  </label>
                )}
                {creditoCobre && (
                  <label className={styles.payOption}>
                    <input type="radio" name="forma" checked={forma === "CREDITO"} onChange={() => setForma("CREDITO")} />
                    <span>Usar meu crédito <small>{preco(saldo)} disponível</small></span>
                  </label>
                )}
                {!creditoCobre && saldo > 0 && (
                  <p className={styles.note}>Você tem {preco(saldo)} de crédito (não cobre este valor).</p>
                )}
                {(forma === "PIX" || forma === "CARTAO") && (
                  <p className={styles.note}>Você será levado à página de pagamento. O horário fica reservado por 30 minutos.</p>
                )}
              </fieldset>
            )}
            {erro && <p className={styles.error}>{erro}</p>}
            <Button size="lg" full disabled={!horario || enviando} onClick={confirmar}>
              {enviando ? "Confirmando…" : original ? "Confirmar novo horário" : forma === "PIX" || forma === "CARTAO" ? "Confirmar e pagar" : "Confirmar agendamento"}
            </Button>
          </aside>
        </div>
      </div>
    </div>
  );
}

function Step({ numero, titulo, children }) {
  return (
    <section className={styles.step}>
      <header className={styles.stepHead}>
        <span className={styles.stepNum}>{numero}</span>
        <h2 className={styles.stepTitle}>{titulo}</h2>
      </header>
      {children}
    </section>
  );
}
