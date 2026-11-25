import { useEffect, useState } from "react";
import { Bar } from "react-chartjs-2";
import PageHeader from "../../components/admin/PageHeader";
import ConfirmButton from "../../components/admin/ConfirmButton";
import Periodo, { hojeIso, tituloPeriodo } from "../../components/charts/Periodo";
import { CINZA_CLARO, CORES_SERIE, TINTA, barras, opcoes, reais } from "../../components/charts/graficos";
import { Button, Field } from "../../components/ui";
import api, { mensagemDeErro } from "../../services/api";
import useLista from "../../services/useLista";
import { dataHora } from "../../services/formatar";
import ui from "../../components/admin/admin.module.css";
import styles from "./Financeiro.module.css";

const ABAS = [
  ["resumo", "Resumo"],
  ["despesas", "Despesas"],
  ["vendas", "Vendas de produtos"],
];

export default function Financeiro() {
  const [aba, setAba] = useState("resumo");
  return (
    <>
      <PageHeader
        eyebrow="Gestão"
        title="Financeiro"
        description="Faturamento, despesas, comissões e lucro da barbearia, por semana, mês ou ano."
      />
      <div className={styles.tabs} role="tablist">
        {ABAS.map(([v, l]) => (
          <button key={v} role="tab" aria-selected={aba === v} className={aba === v ? styles.tabOn : ""} onClick={() => setAba(v)}>
            {l}
          </button>
        ))}
      </div>
      {aba === "resumo" && <Resumo />}
      {aba === "despesas" && <Despesas />}
      {aba === "vendas" && <Vendas />}
    </>
  );
}

// =================== Resumo ===================

function Variacao({ valor }) {
  if (valor === null || valor === undefined) return <span className={styles.delta}>sem período anterior para comparar</span>;
  const sinal = valor > 0 ? "▲" : valor < 0 ? "▼" : "•";
  return (
    <span className={styles.delta}>
      {sinal} {Math.abs(valor).toLocaleString("pt-BR")}% em relação ao período anterior
    </span>
  );
}

/** Um quadro branco com título: cada assunto do resumo fica num desses. */
function Bloco({ titulo, descricao, acao, children, className = "" }) {
  return (
    <section className={`${styles.card} ${className}`}>
      {(titulo || acao) && (
        <header className={styles.cardHead}>
          <div>
            {titulo && <h2 className={styles.cardTitle}>{titulo}</h2>}
            {descricao && <p className={styles.cardDesc}>{descricao}</p>}
          </div>
          {acao}
        </header>
      )}
      {children}
    </section>
  );
}

function Resumo() {
  const [periodo, setPeriodo] = useState("MES");
  const [data, setData] = useState(hojeIso());
  const [barbeiroId, setBarbeiroId] = useState("");
  const [d, setD] = useState(null);
  const [erro, setErro] = useState("");
  const [verTabela, setVerTabela] = useState(false);

  useEffect(() => {
    let ativo = true;
    api
      .get("/painel/financeiro/dashboard", { params: { periodo, data, barbeiroId: barbeiroId || undefined } })
      .then((res) => ativo && (setD(res.data), setErro("")))
      .catch((err) => ativo && setErro(mensagemDeErro(err)));
    return () => {
      ativo = false;
    };
  }, [periodo, data, barbeiroId]);

  if (erro) return <p className={ui.error}>{erro}</p>;
  if (!d) return <p className={ui.loading}>Carregando…</p>;

  const r = d.resumo;
  const filtrado = !!barbeiroId;
  const gastos = Number(r.despesas) + Number(r.comissoes);
  const rotulos = d.serie.map((p) => p.rotulo);
  const corDe = (id) => CORES_SERIE[d.barbeiros.findIndex((b) => b.id === id) % CORES_SERIE.length];
  const equipe = [...d.barbeiros]
    .filter((b) => !filtrado || String(b.id) === String(barbeiroId))
    .map((b) => ({ ...b, total: Number(b.servicos) + Number(b.produtos) }))
    .sort((a, b) => b.total - a.total);
  const maiorEquipe = Math.max(1, ...equipe.map((b) => b.total));

  return (
    <>
      <Periodo periodo={periodo} data={data} onPeriodo={setPeriodo} onData={setData} titulo={tituloPeriodo(periodo, d.inicio, d.fim)}>
        <Field name="barbeiro" as="select" value={barbeiroId} onChange={(e) => setBarbeiroId(e.target.value)} aria-label="Barbeiro">
          <option value="">Todos os barbeiros</option>
          {d.barbeiros.map((b) => <option key={b.id} value={b.id}>{b.nome}</option>)}
        </Field>
      </Periodo>

      {filtrado && (
        <p className={styles.notice}>Filtrando por barbeiro: despesas e mensalidades de planos são da barbearia toda e não entram aqui.</p>
      )}

      {/* ---------- 1. Resultado: quanto entrou, quanto saiu, quanto sobrou ---------- */}
      <Bloco titulo="Resultado do período">
        <div className={styles.result}>
          <div className={styles.resultItem}>
            <span className={styles.kpiLabel}>Faturamento</span>
            <span className={styles.resultValue}>{reais(r.bruto)}</span>
            <Variacao valor={r.variacaoBruto} />
          </div>
          <span className={styles.resultOp} aria-hidden="true">−</span>
          <div className={styles.resultItem}>
            <span className={styles.kpiLabel}>Gastos</span>
            <span className={styles.resultValue}>{reais(gastos)}</span>
            <span className={styles.delta}>despesas {reais(r.despesas)} · comissões {reais(r.comissoes)}</span>
          </div>
          <span className={styles.resultOp} aria-hidden="true">=</span>
          <div className={`${styles.resultItem} ${styles.resultProfit}`}>
            <span className={styles.kpiLabel}>Lucro</span>
            <span className={styles.resultValue}>{reais(r.liquido)}</span>
            <Variacao valor={r.variacaoLiquido} />
          </div>
        </div>

        <ul className={styles.strip}>
          <li><strong>{r.atendimentos}</strong> atendimentos <small>({r.concluidos} concluídos)</small></li>
          <li><strong>{reais(r.ticketMedio)}</strong> ticket médio</li>
          <li><strong>{r.clientesAtendidos}</strong> clientes atendidos</li>
          <li><strong>{r.cancelados}</strong> cancelados</li>
        </ul>
      </Bloco>

      {/* ---------- 2. Evolução ---------- */}
      <Bloco
        titulo={periodo === "ANO" ? "Mês a mês" : "Dia a dia"}
        descricao="Barras pretas: o que entrou. Barras cinza: despesas + comissões."
        acao={<button className={ui.rowAction} onClick={() => setVerTabela((v) => !v)}>{verTabela ? "Ver gráfico" : "Ver tabela"}</button>}
      >
        {verTabela ? (
          <table className={ui.table}>
            <thead>
              <tr>
                <th>{periodo === "ANO" ? "Mês" : "Dia"}</th>
                <th className={ui.num}>Entrou</th>
                <th className={ui.num}>Saiu</th>
                <th className={ui.num}>Lucro</th>
              </tr>
            </thead>
            <tbody>
              {d.serie.map((p) => (
                <tr key={p.inicio}>
                  <td>{p.rotulo}</td>
                  <td className={ui.num}>{reais(Number(p.servicos) + Number(p.produtos) + Number(p.planos))}</td>
                  <td className={ui.num}>{reais(Number(p.despesas) + Number(p.comissoes))}</td>
                  <td className={ui.num}><strong>{reais(p.liquido)}</strong></td>
                </tr>
              ))}
            </tbody>
          </table>
        ) : (
          <div className={styles.chartTall}>
            <Bar
              data={{
                labels: rotulos,
                datasets: [
                  barras("Entrou", d.serie.map((p) => Number(p.servicos) + Number(p.produtos) + Number(p.planos)), TINTA),
                  barras("Saiu", d.serie.map((p) => Number(p.despesas) + Number(p.comissoes)), CINZA_CLARO),
                ],
              }}
              options={opcoes()}
            />
          </div>
        )}
      </Bloco>

      {/* ---------- 3. De onde vem / para onde vai ---------- */}
      <div className={styles.twoCols}>
        <Bloco titulo="Faturamento">
          <Barras itens={d.receitaPorOrigem} vazio="Sem entradas no período." />
        </Bloco>
        <Bloco titulo="Despesas">
          <Barras
            itens={[...d.despesasPorCategoria, ...(Number(r.comissoes) > 0 ? [{ nome: "Comissões", valor: r.comissoes, quantidade: 0 }] : [])]}
            vazio={filtrado ? "Despesas não entram no filtro por barbeiro." : "Nenhuma despesa lançada no período."}
            cinza
          />
        </Bloco>
      </div>

      {/* ---------- 4. Equipe ---------- */}
      {equipe.length > 0 && (
        <Bloco titulo="Equipe" descricao="Faturamento de cada barbeiro (serviços + produtos que vendeu).">
          <ul className={styles.team}>
            {equipe.map((b) => (
              <li key={b.id}>
                <div className={styles.teamTop}>
                  <span className={styles.teamName}>
                    <span className={styles.swatch} style={{ background: corDe(b.id) }} aria-hidden="true" />
                    {b.nome}
                  </span>
                  <strong>{reais(b.total)}</strong>
                </div>
                <span className={styles.teamTrack}>
                  <span className={styles.teamFill} style={{ width: `${(b.total / maiorEquipe) * 100}%`, background: corDe(b.id) }} />
                </span>
                <span className={styles.teamMeta}>
                  {b.atendimentos} atendimentos · ticket {reais(b.ticketMedio)} · comissão {reais(b.comissao)}
                  {b.comissaoPercentual != null && ` (${Number(b.comissaoPercentual)}%)`}
                </span>
              </li>
            ))}
          </ul>
        </Bloco>
      )}

      {/* ---------- 5. Planos ---------- */}
      <Bloco
        titulo="Planos"
        descricao={`${d.planos.suspensas} suspensa(s) por falta de pagamento · ${d.planos.pendentes} aguardando o 1º pagamento`}
      >
        <ul className={styles.strip}>
          <li><strong>{d.planos.ativas}</strong> assinaturas ativas</li>
          <li><strong>{reais(d.planos.receitaMensalRecorrente)}</strong> por mês garantidos</li>
          <li><strong>{d.planos.novasNoPeriodo}</strong> novas · <strong>{d.planos.canceladasNoPeriodo}</strong> canceladas</li>
          <li><strong>{d.planos.usosNoPeriodo}</strong> cortes pelo plano</li>
        </ul>
        {d.planos.porPlano.length > 0 && (
          <ul className={styles.planList}>
            {d.planos.porPlano.map((p) => (
              <li key={p.nome}>
                <span>{p.nome} <small>{reais(p.preco)}/mês</small></span>
                <span>{p.ativas} assinante(s)</span>
                <strong>{reais(p.mensal)}</strong>
              </li>
            ))}
          </ul>
        )}
      </Bloco>

      {/* ---------- 6. Mais vendidos ---------- */}
      <div className={styles.twoCols}>
        <Bloco titulo="Serviços mais feitos">
          <Ranking itens={d.topServicos} unidade="atend." vazio="Nenhum atendimento no período." />
        </Bloco>
        <Bloco titulo="Produtos mais vendidos">
          <Ranking itens={d.topProdutos} unidade="un." vazio="Nenhuma venda registrada no período." />
        </Bloco>
      </div>

      <p className={styles.footnote}>
        Como calculamos: serviços contam quando pagos ou concluídos, pelo dia do atendimento; cortes do plano entram pela mensalidade
        recebida. Comissão é a % de cada barbeiro sobre os serviços já realizados. Lucro = faturamento − despesas − comissões.
      </p>
    </>
  );
}

/** Barras horizontais simples em HTML (valor escrito ao lado: legível sem depender da cor). */
function Barras({ itens, vazio, cinza = false }) {
  const max = Math.max(0, ...itens.map((i) => Number(i.valor)));
  if (max === 0) return <p className={ui.secondary}>{vazio}</p>;
  return (
    <ul className={styles.hbars}>
      {itens.map((i) => (
        <li key={i.nome}>
          <span className={styles.hLabel}>{i.nome}</span>
          <span className={styles.hTrack}>
            {Number(i.valor) > 0 && (
              <span className={`${styles.hFill} ${cinza ? styles.hFillGray : ""}`} style={{ width: `${(Number(i.valor) / max) * 100}%` }} />
            )}
          </span>
          <span className={styles.hValue}>{reais(i.valor)}</span>
        </li>
      ))}
    </ul>
  );
}

function Ranking({ itens, unidade, vazio }) {
  if (!itens.length) return <p className={ui.secondary}>{vazio}</p>;
  return (
    <ol className={styles.ranking}>
      {itens.map((i, n) => (
        <li key={i.nome}>
          <span className={styles.rankN}>{String(n + 1).padStart(2, "0")}</span>
          <span className={styles.rankName}>{i.nome}</span>
          <span className={ui.secondary} style={{ marginTop: 0 }}>{i.quantidade} {unidade}</span>
          <span className={styles.rankValue}>{reais(i.valor)}</span>
        </li>
      ))}
    </ol>
  );
}

// =================== Despesas ===================

const CATEGORIAS = {
  ALUGUEL: "Aluguel",
  CONTAS: "Contas (luz, água, internet)",
  SALARIOS: "Salários",
  PRODUTOS: "Compra de produtos",
  MARKETING: "Marketing",
  EQUIPAMENTOS: "Equipamentos",
  IMPOSTOS: "Impostos",
  OUTROS: "Outros",
};

function mesAtual() {
  const d = new Date();
  const ini = new Date(d.getFullYear(), d.getMonth(), 1);
  const fim = new Date(d.getFullYear(), d.getMonth() + 1, 0);
  const iso = (x) => `${x.getFullYear()}-${String(x.getMonth() + 1).padStart(2, "0")}-${String(x.getDate()).padStart(2, "0")}`;
  return { de: iso(ini), ate: iso(fim) };
}

function Despesas() {
  const [faixa, setFaixa] = useState(mesAtual());
  const { dados: despesas, recarregar } = useLista(`/painel/financeiro/despesas?de=${faixa.de}&ate=${faixa.ate}`);
  const { dados: produtos } = useLista("/painel/produtos");
  const vazio = { descricao: "", categoria: "ALUGUEL", valor: "", data: hojeIso(), produtoId: "", quantidade: "" };
  const [form, setForm] = useState(vazio);
  const [erro, setErro] = useState("");
  const set = (c) => (e) => setForm((f) => ({ ...f, [c]: e.target.value }));
  const total = despesas.reduce((t, d) => t + Number(d.valor), 0);

  async function salvar(e) {
    e.preventDefault();
    setErro("");
    try {
      await api.post("/painel/financeiro/despesas", {
        ...form,
        valor: Number(String(form.valor).replace(",", ".")),
        produtoId: form.categoria === "PRODUTOS" && form.produtoId ? Number(form.produtoId) : null,
        quantidade: form.categoria === "PRODUTOS" && form.quantidade ? Number(form.quantidade) : null,
      });
      setForm({ ...vazio, categoria: form.categoria });
      recarregar();
    } catch (err) {
      setErro(mensagemDeErro(err));
    }
  }

  return (
    <>
      <form onSubmit={salvar} className={styles.entry}>
        <Field label="Descrição" name="descricao" required value={form.descricao} onChange={set("descricao")} placeholder="Ex.: Aluguel de novembro" />
        <Field label="Categoria" name="categoria" as="select" value={form.categoria} onChange={set("categoria")}>
          {Object.entries(CATEGORIAS).map(([v, l]) => <option key={v} value={v}>{l}</option>)}
        </Field>
        <Field label="Valor (R$)" name="valor" inputMode="decimal" required value={form.valor} onChange={set("valor")} />
        <Field label="Data" name="data" type="date" required value={form.data} onChange={set("data")} />
        {form.categoria === "PRODUTOS" && (
          <>
            <Field label="Produto (opcional)" name="produtoId" as="select" value={form.produtoId} onChange={set("produtoId")}>
              <option value="">—</option>
              {produtos.map((p) => <option key={p.id} value={p.id}>{p.nome}</option>)}
            </Field>
            <Field label="Unidades" name="quantidade" type="number" min="1" value={form.quantidade} onChange={set("quantidade")} hint="Somam no estoque." />
          </>
        )}
        <div className={styles.entryActions}>
          <Button type="submit">Lançar despesa</Button>
          {erro && <p className={ui.error}>{erro}</p>}
        </div>
      </form>

      <Lista faixa={faixa} setFaixa={setFaixa} total={total} vazio="Nenhuma despesa neste período.">
        {despesas.map((d) => (
          <tr key={d.id}>
            <td>{dataHora(`${d.data}T12:00:00`, false)}</td>
            <td>
              <span className={ui.primary}>{d.descricao}</span>
              {d.produtoNome && <span className={ui.secondary}>{d.quantidade} un. de {d.produtoNome}</span>}
            </td>
            <td>{CATEGORIAS[d.categoria]}</td>
            <td className={ui.num}>{reais(d.valor)}</td>
            <td className={ui.num}>
              <ConfirmButton onConfirm={async () => { await api.delete(`/painel/financeiro/despesas/${d.id}`); recarregar(); }} />
            </td>
          </tr>
        ))}
      </Lista>
    </>
  );
}

// =================== Vendas ===================

function Vendas() {
  const [faixa, setFaixa] = useState(mesAtual());
  const { dados: vendas, recarregar } = useLista(`/painel/financeiro/vendas?de=${faixa.de}&ate=${faixa.ate}`);
  const { dados: produtos, recarregar: recarregarProdutos } = useLista("/painel/produtos");
  const { dados: barbeiros } = useLista("/painel/barbeiros");
  const vazio = { produtoId: "", quantidade: "1", valorUnitario: "", data: hojeIso(), barbeiroId: "" };
  const [form, setForm] = useState(vazio);
  const [erro, setErro] = useState("");
  const set = (c) => (e) => setForm((f) => ({ ...f, [c]: e.target.value }));
  const produto = produtos.find((p) => String(p.id) === String(form.produtoId));
  const total = vendas.reduce((t, v) => t + Number(v.total), 0);

  async function salvar(e) {
    e.preventDefault();
    setErro("");
    try {
      await api.post("/painel/financeiro/vendas", {
        produtoId: Number(form.produtoId),
        quantidade: Number(form.quantidade),
        valorUnitario: form.valorUnitario ? Number(String(form.valorUnitario).replace(",", ".")) : null,
        data: form.data,
        barbeiroId: form.barbeiroId ? Number(form.barbeiroId) : null,
      });
      setForm(vazio);
      recarregar();
      recarregarProdutos();
    } catch (err) {
      setErro(mensagemDeErro(err));
    }
  }

  return (
    <>
      <form onSubmit={salvar} className={styles.entry}>
        <Field label="Produto" name="produtoId" as="select" required value={form.produtoId} onChange={set("produtoId")}>
          <option value="">Escolha…</option>
          {produtos.filter((p) => p.ativo).map((p) => (
            <option key={p.id} value={p.id}>{p.nome}{p.estoque != null ? ` (${p.estoque} em estoque)` : ""}</option>
          ))}
        </Field>
        <Field label="Quantidade" name="quantidade" type="number" min="1" required value={form.quantidade} onChange={set("quantidade")} />
        <Field
          label="Valor unitário (R$)"
          name="valorUnitario"
          inputMode="decimal"
          value={form.valorUnitario}
          onChange={set("valorUnitario")}
          placeholder={produto ? String(produto.preco).replace(".", ",") : ""}
          hint="Vazio = preço do cadastro."
        />
        <Field label="Data" name="data" type="date" required value={form.data} onChange={set("data")} />
        <Field label="Vendido por (opcional)" name="barbeiroId" as="select" value={form.barbeiroId} onChange={set("barbeiroId")}>
          <option value="">—</option>
          {barbeiros.map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
        </Field>
        <div className={styles.entryActions}>
          <Button type="submit">Registrar venda</Button>
          {erro && <p className={ui.error}>{erro}</p>}
        </div>
      </form>

      <Lista faixa={faixa} setFaixa={setFaixa} total={total} vazio="Nenhuma venda neste período.">
        {vendas.map((v) => (
          <tr key={v.id}>
            <td>{dataHora(`${v.data}T12:00:00`, false)}</td>
            <td>
              <span className={ui.primary}>{v.quantidade}× {v.produtoNome}</span>
              <span className={ui.secondary}>{reais(v.valorUnitario)} cada</span>
            </td>
            <td>{v.barbeiroNome || "—"}</td>
            <td className={ui.num}>{reais(v.total)}</td>
            <td className={ui.num}>
              <ConfirmButton onConfirm={async () => { await api.delete(`/painel/financeiro/vendas/${v.id}`); recarregar(); recarregarProdutos(); }} />
            </td>
          </tr>
        ))}
      </Lista>
    </>
  );
}

/** Tabela de lançamentos com filtro de datas e total. */
function Lista({ faixa, setFaixa, total, vazio, children }) {
  const linhas = Array.isArray(children) ? children : [children];
  return (
    <section className={styles.block}>
      <div className={styles.listHead}>
        <div className={styles.range}>
          <Field label="De" name="de" type="date" value={faixa.de} onChange={(e) => setFaixa((f) => ({ ...f, de: e.target.value }))} />
          <Field label="Até" name="ate" type="date" value={faixa.ate} onChange={(e) => setFaixa((f) => ({ ...f, ate: e.target.value }))} />
        </div>
        <div className={styles.total}>
          <span>Total no período</span>
          <strong>{reais(total)}</strong>
        </div>
      </div>
      {linhas.length === 0 ? (
        <p className={ui.secondary}>{vazio}</p>
      ) : (
        <table className={ui.table}>
          <tbody>{children}</tbody>
        </table>
      )}
    </section>
  );
}
