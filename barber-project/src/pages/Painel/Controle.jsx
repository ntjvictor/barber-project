import { useEffect, useMemo, useState } from "react";
import { AlertTriangle, CheckCircle2 } from "lucide-react";
import PageHeader from "../../components/admin/PageHeader";
import api, { mensagemDeErro } from "../../services/api";
import useLista from "../../services/useLista";
import { hora, preco } from "../../services/formatar";
import ui from "../../components/admin/admin.module.css";
import styles from "./Controle.module.css";

const FORMA = {
  PAGAR_NA_BARBEARIA: "Pagar na barbearia",
  PAGO_ONLINE: "Online",
  PLANO: "Plano",
  CREDITO: "Crédito",
};

const PAPEL = { DONO: "dono", BARBEIRO: "barbeiro", CLIENTE: "cliente" };

const hojeISO = () => {
  const d = new Date();
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
};
const diasAtras = (n) => {
  const d = new Date();
  d.setDate(d.getDate() - n);
  return new Date(d.getTime() - d.getTimezoneOffset() * 60000).toISOString().slice(0, 10);
};
const dataCurta = (iso) => new Date(iso).toLocaleDateString("pt-BR", { day: "2-digit", month: "2-digit" });
const quando = (iso) =>
  new Date(iso).toLocaleString("pt-BR", { day: "2-digit", month: "2-digit", hour: "2-digit", minute: "2-digit" });

/**
 * Controle (só o dono): ajuda a pegar "caixa 2".
 *  - Pendências: horário que já passou e ninguém deu baixa.
 *  - Caixa do dia: quanto cada barbeiro deveria ter recebido em mãos.
 *  - Histórico de ações: quem fez o quê (desfazer "pago" aparece em destaque).
 */
export default function Controle() {
  return (
    <>
      <PageHeader
        eyebrow="Controle"
        title="Controle do caixa"
        description="Horários sem baixa, o que cada barbeiro recebeu na barbearia e tudo o que foi feito na agenda."
      />
      <Pendencias />
      <Caixa />
      <Atividades />
    </>
  );
}

function Pendencias() {
  const { dados, carregando, erro } = useLista("/painel/controle/pendencias", null);
  const [aberto, setAberto] = useState(null);

  return (
    <section className={ui.section}>
      <div>
        <h2 className={ui.sectionTitle}>Pendências</h2>
        <p className={ui.sectionHint}>
          Horários dos últimos 30 dias que já passaram e ninguém marcou como concluído, pago ou "faltou".
          Se um barbeiro vive com pendências, vale conferir.
        </p>
      </div>
      <div className={ui.sectionBody}>
        {erro && <p className={ui.error}>{erro}</p>}
        {carregando && <p className={ui.loading}>Carregando…</p>}
        {dados && dados.total === 0 && (
          <p className={styles.tudoCerto}><CheckCircle2 size={18} /> Tudo em dia: nenhum horário sem baixa.</p>
        )}
        {dados && dados.total > 0 && (
          <>
            <p className={styles.alerta}>
              <AlertTriangle size={18} /> {dados.total} horário{dados.total > 1 ? "s" : ""} sem baixa · {preco(dados.valor)}
            </p>
            <ul className={styles.lista}>
              {dados.porBarbeiro.map((b) => (
                <li key={b.barbeiroId} className={styles.cartao}>
                  <button type="button" className={styles.cartaoTopo} onClick={() => setAberto(aberto === b.barbeiroId ? null : b.barbeiroId)}
                          aria-expanded={aberto === b.barbeiroId}>
                    <strong>{b.barbeiro}</strong>
                    <span>{b.quantidade} sem baixa · {preco(b.valor)}</span>
                    <span className={styles.ver}>{aberto === b.barbeiroId ? "Fechar" : "Ver"}</span>
                  </button>
                  {aberto === b.barbeiroId && (
                    <ul className={styles.itens}>
                      {b.horarios.map((h) => (
                        <li key={h.id}>
                          <span>{dataCurta(h.inicio)} · {hora(h.inicio.slice(11))}</span>
                          <span>{h.cliente}</span>
                          <span>{h.servico} · {preco(h.preco)}</span>
                          <span className={styles.mudo}>{FORMA[h.formaPagamento] || h.formaPagamento}{h.pago ? " · pago" : ""}</span>
                        </li>
                      ))}
                    </ul>
                  )}
                </li>
              ))}
            </ul>
          </>
        )}
      </div>
    </section>
  );
}

function Caixa() {
  const [data, setData] = useState(hojeISO());
  const [caixa, setCaixa] = useState(null);
  const [erro, setErro] = useState("");

  useEffect(() => {
    setErro("");
    api.get("/painel/controle/caixa", { params: { data } })
      .then((r) => setCaixa(r.data))
      .catch((e) => setErro(mensagemDeErro(e)));
  }, [data]);

  return (
    <section className={ui.section}>
      <div>
        <h2 className={ui.sectionTitle}>Caixa do dia</h2>
        <p className={ui.sectionHint}>
          "Na barbearia" é o que cada barbeiro deveria ter recebido em mãos (dinheiro ou maquininha):
          confira com a gaveta e o extrato da maquininha. O online já caiu direto na sua conta.
        </p>
      </div>
      <div className={ui.sectionBody}>
        <label className={styles.data}>
          Dia
          <input type="date" value={data} max={hojeISO()} onChange={(e) => setData(e.target.value)} />
        </label>
        {erro && <p className={ui.error}>{erro}</p>}
        {caixa && (
          <>
            <div className={styles.totais}>
              <div><span>Na barbearia</span><strong>{preco(caixa.naBarbearia)}</strong></div>
              <div><span>Online</span><strong>{preco(caixa.online)}</strong></div>
              <div><span>Produtos</span><strong>{preco(caixa.produtos)}</strong></div>
              <div className={caixa.pendentes ? styles.totalAlerta : ""}>
                <span>Sem baixa</span><strong>{caixa.pendentes}</strong>
              </div>
            </div>
            {caixa.porBarbeiro.length === 0 ? (
              <p className={styles.mudo}>Nenhum atendimento neste dia.</p>
            ) : (
              // Um cartão por barbeiro: as informações quebram linha sozinhas (nada de rolar para o lado)
              <ul className={styles.barbeiros}>
                {caixa.porBarbeiro.map((b) => (
                  <li key={b.barbeiroId} className={styles.barbeiroCaixa}>
                    <strong className={styles.barbeiroNome}>{b.barbeiro}</strong>
                    <dl className={styles.numerosBarbeiro}>
                      <div className={styles.destaque}>
                        <dt>Na barbearia</dt>
                        <dd>{preco(b.naBarbearia)} <small>({b.atendimentosNaBarbearia})</small></dd>
                      </div>
                      <div><dt>Online</dt><dd>{preco(b.online)} <small>({b.atendimentosOnline})</small></dd></div>
                      <div><dt>Plano</dt><dd>{b.atendimentosPlano}</dd></div>
                      <div><dt>Crédito</dt><dd>{b.atendimentosCredito}</dd></div>
                      <div><dt>Faltas</dt><dd>{b.faltas}</dd></div>
                      <div className={b.pendentes ? styles.itemAlerta : ""}><dt>Sem baixa</dt><dd>{b.pendentes}</dd></div>
                      <div><dt>Produtos</dt><dd>{preco(b.produtos)}</dd></div>
                    </dl>
                  </li>
                ))}
              </ul>
            )}
          </>
        )}
      </div>
    </section>
  );
}

function Atividades() {
  const [periodo, setPeriodo] = useState(7);
  const [autorId, setAutorId] = useState("");
  const [soRisco, setSoRisco] = useState(false);
  const [lista, setLista] = useState(null);
  const [erro, setErro] = useState("");
  const { dados: barbeiros } = useLista("/painel/barbeiros", []);

  useEffect(() => {
    setErro("");
    api.get("/painel/controle/atividades", {
      params: { de: diasAtras(periodo - 1), ate: hojeISO(), autorId: autorId || undefined, soRisco },
    })
      .then((r) => setLista(r.data))
      .catch((e) => setErro(mensagemDeErro(e)));
  }, [periodo, autorId, soRisco]);

  const pessoas = useMemo(() => barbeiros || [], [barbeiros]);

  return (
    <section className={ui.section}>
      <div>
        <h2 className={ui.sectionTitle}>Histórico de ações</h2>
        <p className={ui.sectionHint}>
          Quem fez o quê na agenda. Em vermelho, o que merece atenção (ex.: desfazer "pago").
          Ninguém consegue apagar este histórico. Ele fica guardado por 12 meses.
        </p>
      </div>
      <div className={ui.sectionBody}>
        <div className={styles.filtros}>
          <select value={periodo} onChange={(e) => setPeriodo(Number(e.target.value))} aria-label="Período">
            <option value={1}>Hoje</option>
            <option value={7}>Últimos 7 dias</option>
            <option value={30}>Últimos 30 dias</option>
          </select>
          <select value={autorId} onChange={(e) => setAutorId(e.target.value)} aria-label="Pessoa">
            <option value="">Todas as pessoas</option>
            {pessoas.map((p) => <option key={p.id} value={p.id}>{p.name}</option>)}
          </select>
          <label className={styles.checkbox}>
            <input type="checkbox" checked={soRisco} onChange={(e) => setSoRisco(e.target.checked)} />
            Só o que merece atenção
          </label>
        </div>

        {erro && <p className={ui.error}>{erro}</p>}
        {lista && lista.length === 0 && <p className={styles.mudo}>Nada registrado neste período.</p>}
        {lista && lista.length > 0 && (
          <ol className={styles.historico}>
            {lista.map((r) => (
              <li key={r.id} className={r.risco ? styles.risco : ""}>
                <span className={styles.quando}>{quando(r.quando)}</span>
                <span className={styles.autor}>{r.autorNome} <small>({PAPEL[r.autorPapel] || r.autorPapel})</small></span>
                <span className={styles.descricao}>
                  {r.risco && <AlertTriangle size={14} aria-label="Atenção" />} {r.descricao}
                </span>
              </li>
            ))}
          </ol>
        )}
      </div>
    </section>
  );
}
