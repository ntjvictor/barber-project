// Formatação de valores para mostrar na tela.

const moeda = new Intl.NumberFormat("pt-BR", { style: "currency", currency: "BRL" });

/** 45 -> "R$ 45,00" */
export function preco(valor) {
  if (valor === null || valor === undefined || valor === "") return "—";
  return moeda.format(Number(valor));
}

/** 90 -> "1h30" · 40 -> "40 min" */
export function duracao(minutos) {
  const m = Number(minutos) || 0;
  if (m < 60) return `${m} min`;
  const h = Math.floor(m / 60);
  const resto = m % 60;
  return resto ? `${h}h${String(resto).padStart(2, "0")}` : `${h}h`;
}

/** "09:00:00" -> "09:00" */
export function hora(valor) {
  return valor ? String(valor).slice(0, 5) : "";
}

/** "2030-01-10T14:00:00" -> "10 jan 2030, 14:00" */
export function dataHora(valor, comHora = true) {
  if (!valor) return "";
  const d = new Date(valor);
  const data = d.toLocaleDateString("pt-BR", { day: "2-digit", month: "short", year: "numeric" }).replace(".", "");
  return comHora ? `${data}, ${d.toLocaleTimeString("pt-BR", { hour: "2-digit", minute: "2-digit" })}` : data;
}

/** Endereço completo de uma imagem enviada (o backend guarda só "/uploads/..."). */
export function arquivoUrl(caminho) {
  if (!caminho) return null;
  const api = import.meta.env.VITE_API_URL || "http://localhost:8080/api";
  return new URL(caminho, new URL(api).origin).toString();
}

export const DIAS_SEMANA = {
  MONDAY: "Segunda",
  TUESDAY: "Terça",
  WEDNESDAY: "Quarta",
  THURSDAY: "Quinta",
  FRIDAY: "Sexta",
  SATURDAY: "Sábado",
  SUNDAY: "Domingo",
};
