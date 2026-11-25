import styles from "./Periodo.module.css";

const PERIODOS = [
  ["SEMANA", "Semana"],
  ["MES", "Mês"],
  ["ANO", "Ano"],
];

/** Primeiro dia com dados no sistema: não deixa navegar para antes disso. */
export const DATA_MINIMA = "2026-01-01";
/** Último dia permitido: não deixa navegar para depois disso. */
export const DATA_MAXIMA = "2100-12-31";

function isoLocal(d) {
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}

/** Anda para trás/frente um período a partir de uma data "aaaa-mm-dd". */
export function moverData(iso, periodo, passos) {
  const [a, m, d] = iso.split("-").map(Number);
  let nova;
  if (periodo === "SEMANA") nova = isoLocal(new Date(a, m - 1, d + 7 * passos));
  else if (periodo === "ANO") nova = isoLocal(new Date(a + passos, m - 1, 1));
  else nova = isoLocal(new Date(a, m - 1 + passos, 1));
  if (nova < DATA_MINIMA) return DATA_MINIMA;
  if (nova > DATA_MAXIMA) return DATA_MAXIMA;
  return nova;
}

/** Já está no último período possível? (aí a seta "avançar" fica desligada) */
function noFim(iso, periodo) {
  const [a, m, d] = iso.split("-").map(Number);
  const [xa, xm] = DATA_MAXIMA.split("-").map(Number);
  if (periodo === "ANO") return a >= xa;
  if (periodo === "MES") return a > xa || (a === xa && m >= xm);
  const dia = new Date(a, m - 1, d);
  const domingo = new Date(a, m - 1, d + (6 - ((dia.getDay() + 6) % 7)));
  return isoLocal(domingo) >= DATA_MAXIMA;
}

/** Já está no primeiro período possível? (aí a seta "voltar" fica desligada) */
function noInicio(iso, periodo) {
  const [a, m, d] = iso.split("-").map(Number);
  const [ma, mm] = DATA_MINIMA.split("-").map(Number);
  if (periodo === "ANO") return a <= ma;
  if (periodo === "MES") return a < ma || (a === ma && m <= mm);
  // Semana: a segunda-feira desta semana já é antes (ou igual) da data mínima
  const dia = new Date(a, m - 1, d);
  const segunda = new Date(a, m - 1, d - ((dia.getDay() + 6) % 7));
  return isoLocal(segunda) <= DATA_MINIMA;
}

export function hojeIso() {
  return isoLocal(new Date());
}

/** Título legível do período, ex.: "novembro de 2026", "2026", "24 – 30 nov". */
export function tituloPeriodo(periodo, inicio, fim) {
  if (!inicio) return "";
  const i = new Date(`${inicio}T12:00:00`);
  const f = new Date(`${fim}T12:00:00`);
  if (periodo === "ANO") return String(i.getFullYear());
  if (periodo === "MES") return i.toLocaleDateString("pt-BR", { month: "long", year: "numeric" });
  const mes = (x) => x.toLocaleDateString("pt-BR", { month: "short" }).replace(".", "");
  return `${i.getDate()} ${mes(i)} – ${f.getDate()} ${mes(f)} ${f.getFullYear()}`;
}

/** Filtros numa linha só: Semana | Mês | Ano, setas e (opcional) mais controles à direita. */
export default function Periodo({ periodo, data, onPeriodo, onData, titulo, children }) {
  return (
    <div className={styles.bar}>
      <div className={styles.group} role="tablist" aria-label="Período">
        {PERIODOS.map(([v, l]) => (
          <button
            key={v}
            role="tab"
            aria-selected={periodo === v}
            className={periodo === v ? styles.on : ""}
            onClick={() => onPeriodo(v)}
          >
            {l}
          </button>
        ))}
      </div>
      <div className={styles.nav}>
        <button
          onClick={() => onData(moverData(data, periodo, -1))}
          disabled={noInicio(data, periodo)}
          aria-label="Período anterior"
        >
          ←
        </button>
        <span className={styles.title}>{titulo}</span>
        <button
          onClick={() => onData(moverData(data, periodo, 1))}
          disabled={noFim(data, periodo)}
          aria-label="Próximo período"
        >
          →
        </button>
        <button className={styles.today} onClick={() => onData(hojeIso())}>Hoje</button>
      </div>
      {children && <div className={styles.extra}>{children}</div>}
    </div>
  );
}
