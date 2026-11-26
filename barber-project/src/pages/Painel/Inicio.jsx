import { Link } from "react-router-dom";
import { useBarbearia } from "../../components/BarbeariaLayout";
import PageHeader from "../../components/admin/PageHeader";
import { Stat } from "../../components/ui";
import { getUsuario } from "../../services/auth";
import useLista from "../../services/useLista";
import styles from "./Inicio.module.css";
import { rota } from "../../services/site";

function saudacao() {
  const h = new Date().getHours();
  if (h < 12) return "Bom dia";
  if (h < 18) return "Boa tarde";
  return "Boa noite";
}

export default function Inicio() {
  const usuario = getUsuario();
  const primeiroNome = usuario?.name?.split(" ")[0] || "";
  const hoje = new Date().toLocaleDateString("pt-BR", { weekday: "long", day: "numeric", month: "long" });

  return (
    <>
      <PageHeader eyebrow={hoje} title={`${saudacao()}, ${primeiroNome}.`} />
      <VisaoDono />
    </>
  );
}

function VisaoDono() {
  const barbearia = useBarbearia();
  const { dados: resumo, carregando } = useLista("/painel/resumo", null);
  const { dados: pendencias } = useLista("/painel/controle/pendencias", null);
  const base = rota(barbearia.slug, "admin");

  if (carregando || !resumo) return <p className={styles.loading}>Carregando…</p>;

  // Lista do que falta configurar antes de abrir a agenda online.
  const passos = [
    { feito: !!(barbearia.sobre && barbearia.endereco), titulo: "Dados da barbearia", texto: "Texto de apresentação, endereço, contatos e fotos que aparecem no site.", to: "barbearia" },
    { feito: true, titulo: "Horário de funcionamento", texto: "Dias e horários em que a barbearia atende, folgas e feriados.", to: "horarios" },
    { feito: resumo.servicosAtivos > 0, titulo: "Serviços", texto: "O que o cliente pode agendar, com preço e duração.", to: "servicos" },
    { feito: resumo.barbeirosAtivos > 0, titulo: "Barbeiros", texto: "Quem atende, com login próprio e comissão.", to: "barbeiros" },
  ];

  return (
    <>
      {pendencias?.total > 0 && (
        <Link className={styles.alertaPendencias} to={`${base}/controle`}>
          <strong>{pendencias.total} horário{pendencias.total > 1 ? "s" : ""} sem baixa</strong>
          <span>
            Já passaram e ninguém marcou como concluído, pago ou "faltou"
            ({pendencias.porBarbeiro.map((b) => `${b.barbeiro}: ${b.quantidade}`).join(", ")}). Ver em Controle →
          </span>
        </Link>
      )}

      <div className={styles.stats}>
        <Stat label="Serviços ativos" value={resumo.servicosAtivos} />
        <Stat label="Barbeiros" value={resumo.barbeirosAtivos} />
        <Stat label="Clientes" value={resumo.clientes} />
        <Stat label="Produtos" value={resumo.produtosAtivos} />
      </div>

      {/* Lugar reservado para a dashboard financeira (faturamento, cortes, ranking e comissão). */}
      <div className={styles.finance}>
        <span className="eyebrow">Financeiro</span>
        <p className={styles.noteTitle}>Faturamento, despesas, lucro e o desempenho de cada barbeiro.</p>
        <Link className={styles.stepLink} to={`${base}/financeiro`}>Abrir o financeiro →</Link>
      </div>

      <section className={styles.steps}>
        <h2 className={styles.stepsTitle}>Preparar a barbearia</h2>
        <ol className={styles.list}>
          {passos.map((p, i) => (
            <li key={p.to} className={styles.step}>
              <span className={styles.stepIndex}>{String(i + 1).padStart(2, "0")}</span>
              <div className={styles.stepText}>
                <span className={styles.stepTitle}>{p.titulo}</span>
                <span className={styles.stepHint}>{p.texto}</span>
              </div>
              <span className={styles.stepStatus}>{p.feito ? "Feito" : "Pendente"}</span>
              <Link className={styles.stepLink} to={`${base}/${p.to}`}>
                {p.feito ? "Revisar" : "Configurar"} →
              </Link>
            </li>
          ))}
        </ol>
      </section>
    </>
  );
}
