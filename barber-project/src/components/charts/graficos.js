// Configuração única dos gráficos (chart.js) do painel.
// Regras: um eixo só por gráfico, linhas de grade discretas, tooltip ao passar o mouse,
// legenda sempre que houver 2+ séries, e cada barbeiro com uma cor FIXA (pela ordem, nunca "reciclada").
import {
  Chart as ChartJS,
  CategoryScale,
  LinearScale,
  BarElement,
  LineElement,
  PointElement,
  Tooltip,
  Legend,
  Filler,
} from "chart.js";

ChartJS.register(CategoryScale, LinearScale, BarElement, LineElement, PointElement, Tooltip, Legend, Filler);

ChartJS.defaults.font.family = '"Manrope Variable", "Manrope", system-ui, sans-serif';
ChartJS.defaults.font.size = 12;
ChartJS.defaults.color = "#505050";

// Tinta da marca (preto e cinzas) para totais da barbearia.
export const TINTA = "#0b0b0b";
export const CINZA = "#8f8d88";
export const CINZA_CLARO = "#c8c6c0";
const GRADE = "#dcdad5";

// Paleta categórica validada (daltonismo e contraste), na ordem fixa. Uma cor por barbeiro.
export const CORES_SERIE = ["#2a78d6", "#eb6834", "#1baf7a", "#eda100", "#e87ba4", "#008300", "#6250d6", "#e34948"];

const moeda = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });
const moedaCurta = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL", maximumFractionDigits: 0 });

export const reais = (v) => moeda.format(Number(v) || 0);

/** Opções base. tipo = "moeda" | "numero". */
export function opcoes({ tipo = "moeda", legenda = true, empilhado = false, horizontal = false } = {}) {
  // Valores pequenos ganham centavos; o resto sem centavos (eixo mais limpo).
  const formatar =
    tipo === "moeda"
      ? (v) => (Math.abs(v) < 10 && v % 1 !== 0 ? moeda.format(v) : moedaCurta.format(v))
      : (v) => Number(v).toLocaleString("pt-BR");
  const eixoValor = {
    beginAtZero: true,
    // Com tudo zerado, mostra uma escala "cheia" (0 a 100 / 0 a 5) em vez de frações.
    suggestedMax: tipo === "moeda" ? 100 : 5,
    stacked: empilhado,
    grid: { color: GRADE, drawTicks: false },
    border: { display: false },
    ticks: { padding: 8, callback: formatar, maxTicksLimit: 6, precision: tipo === "numero" ? 0 : undefined },
  };
  const eixoCategoria = {
    stacked: empilhado,
    grid: { display: false },
    border: { color: CINZA_CLARO },
    ticks: { padding: 6, autoSkip: true, maxRotation: 0 },
  };
  return {
    responsive: true,
    maintainAspectRatio: false,
    indexAxis: horizontal ? "y" : "x",
    interaction: { mode: horizontal ? "nearest" : "index", intersect: false },
    animation: { duration: 250 },
    scales: horizontal ? { x: eixoValor, y: eixoCategoria } : { x: eixoCategoria, y: eixoValor },
    plugins: {
      legend: {
        display: legenda,
        position: "top",
        align: "start",
        labels: { usePointStyle: true, pointStyle: "rectRounded", boxWidth: 10, boxHeight: 10, padding: 16, color: "#0b0b0b" },
      },
      tooltip: {
        backgroundColor: "#0b0b0b",
        titleColor: "#ffffff",
        bodyColor: "#ffffff",
        padding: 12,
        cornerRadius: 2,
        boxPadding: 4,
        usePointStyle: true,
        callbacks: {
          label: (ctx) => {
            const v = horizontal ? ctx.parsed.x : ctx.parsed.y;
            const nome = ctx.dataset.label ? `${ctx.dataset.label}: ` : "";
            return ` ${nome}${tipo === "moeda" ? reais(v) : Number(v).toLocaleString("pt-BR")}`;
          },
        },
      },
    },
  };
}

/** Série de barras com o visual padrão (fina, cantos arredondados só na ponta). */
export function barras(label, data, cor) {
  return {
    label,
    data,
    backgroundColor: cor,
    hoverBackgroundColor: cor,
    borderRadius: { topLeft: 4, topRight: 4, bottomLeft: 0, bottomRight: 0 },
    borderSkipped: "start",
    maxBarThickness: 28,
    categoryPercentage: 0.7,
    barPercentage: 0.9,
  };
}

/** Série de linha (2px, marcador só no hover). */
export function linha(label, data, cor, { tracejada = false } = {}) {
  return {
    label,
    data,
    borderColor: cor,
    backgroundColor: cor,
    borderWidth: 2,
    borderDash: tracejada ? [6, 4] : [],
    pointRadius: 0,
    pointHoverRadius: 5,
    pointHitRadius: 12,
    pointBorderColor: "#ffffff",
    pointBorderWidth: 2,
    tension: 0.25,
  };
}
