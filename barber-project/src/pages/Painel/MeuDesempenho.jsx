import { useEffect, useState } from "react";
import { Bar } from "react-chartjs-2";
import PageHeader from "../../components/admin/PageHeader";
import Periodo, { hojeIso, tituloPeriodo } from "../../components/charts/Periodo";
import { TINTA, CINZA, barras, opcoes, reais } from "../../components/charts/graficos";
import api, { mensagemDeErro } from "../../services/api";
import ui from "../../components/admin/admin.module.css";
import styles from "./Financeiro.module.css";

/** Dashboard do barbeiro: só os números DELE (atendimentos, faturamento gerado e comissão). */
export default function MeuDesempenho() {
  const [periodo, setPeriodo] = useState("MES");
  const [data, setData] = useState(hojeIso());
  const [d, setD] = useState(null);
  const [erro, setErro] = useState("");

  useEffect(() => {
    let ativo = true;
    api
      .get("/equipe/desempenho", { params: { periodo, data } })
      .then((res) => ativo && (setD(res.data), setErro("")))
      .catch((err) => ativo && setErro(mensagemDeErro(err)));
    return () => {
      ativo = false;
    };
  }, [periodo, data]);

  const rotulos = d?.serie.map((p) => p.rotulo) || [];

  return (
    <>
      <PageHeader
        eyebrow="Meu desempenho"
        title="Seus números"
        description="Atendimentos, faturamento que você gerou e a sua comissão. Comissão conta quando o atendimento já aconteceu (concluído ou pago)."
      />

      {erro && <p className={ui.error}>{erro}</p>}
      {!d ? (
        !erro && <p className={ui.loading}>Carregando…</p>
      ) : (
        <>
          <Periodo periodo={periodo} data={data} onPeriodo={setPeriodo} onData={setData} titulo={tituloPeriodo(periodo, d.inicio, d.fim)} />

          <div className={styles.kpis}>
            <div className={`${styles.kpi} ${styles.kpiStrong}`}>
              <span className={styles.kpiLabel}>Sua comissão</span>
              <span className={styles.kpiValue}>{reais(d.comissao)}</span>
              <span className={styles.delta}>
                {d.variacaoComissao == null
                  ? `${Number(d.comissaoPercentual ?? 0)}% sobre os serviços`
                  : `${d.variacaoComissao > 0 ? "▲" : d.variacaoComissao < 0 ? "▼" : "•"} ${Math.abs(d.variacaoComissao).toLocaleString("pt-BR")}% vs. período anterior`}
              </span>
            </div>
            <div className={styles.kpi}>
              <span className={styles.kpiLabel}>Atendimentos</span>
              <span className={styles.kpiValue}>{d.atendimentos}</span>
              <span className={styles.delta}>{d.concluidos} concluídos · {d.proximos} por vir</span>
            </div>
            <div className={styles.kpi}>
              <span className={styles.kpiLabel}>Faturamento gerado</span>
              <span className={styles.kpiValue}>{reais(d.faturamento)}</span>
            </div>
            <div className={styles.kpi}>
              <span className={styles.kpiLabel}>Ticket médio</span>
              <span className={styles.kpiValue}>{reais(d.ticketMedio)}</span>
            </div>
          </div>
          <div className={styles.kpisSmall}>
            <div className={styles.kpi}>
              <span className={styles.kpiLabel}>Clientes atendidos</span>
              <span className={styles.kpiValue}>{d.clientesAtendidos}</span>
            </div>
            <div className={styles.kpi}>
              <span className={styles.kpiLabel}>Cancelados</span>
              <span className={styles.kpiValue}>{d.cancelados}</span>
            </div>
            <div className={styles.kpi}>
              <span className={styles.kpiLabel}>Percentual</span>
              <span className={styles.kpiValue}>{Number(d.comissaoPercentual ?? 0)}%</span>
            </div>
            <div className={styles.kpi}>
              <span className={styles.kpiLabel}>Próximos</span>
              <span className={styles.kpiValue}>{d.proximos}</span>
            </div>
          </div>

          {/* Valores em R$ num gráfico, quantidade em outro: um eixo por gráfico. */}
          <section className={styles.block}>
            <h2 className={styles.blockTitle}>Faturamento e comissão</h2>
            <div className={styles.chartTall}>
              <Bar
                data={{
                  labels: rotulos,
                  datasets: [
                    barras("Faturamento gerado", d.serie.map((p) => Number(p.faturamento)), CINZA),
                    barras("Sua comissão", d.serie.map((p) => Number(p.comissao)), TINTA),
                  ],
                }}
                options={opcoes()}
              />
            </div>
          </section>

          <section className={styles.block}>
            <h2 className={styles.blockTitle}>Atendimentos</h2>
            <div className={styles.chart}>
              <Bar
                data={{ labels: rotulos, datasets: [barras("Atendimentos", d.serie.map((p) => p.atendimentos), TINTA)] }}
                options={opcoes({ tipo: "numero", legenda: false })}
              />
            </div>
          </section>

          <section className={styles.block}>
            <h2 className={styles.blockTitle}>Seus serviços</h2>
            {d.topServicos.length === 0 ? (
              <p className={ui.secondary}>Nenhum atendimento no período.</p>
            ) : (
              <ol className={styles.ranking}>
                {d.topServicos.map((s, n) => (
                  <li key={s.nome}>
                    <span className={styles.rankN}>{String(n + 1).padStart(2, "0")}</span>
                    <span className={styles.rankName}>{s.nome}</span>
                    <span className={ui.secondary} style={{ marginTop: 0 }}>{s.quantidade} atend.</span>
                    <span className={styles.rankValue}>{reais(s.valor)}</span>
                  </li>
                ))}
              </ol>
            )}
          </section>
        </>
      )}
    </>
  );
}
