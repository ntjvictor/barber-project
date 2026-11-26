export const reais = (v) =>
  v == null ? "—" : Number(v).toLocaleString("pt-BR", { style: "currency", currency: "BRL" });

export const data = (iso) =>
  iso ? new Date(iso).toLocaleDateString("pt-BR", { day: "2-digit", month: "short", year: "numeric" }) : "—";

/** "Barbearia do Zé" -> "barbearia-do-ze" */
export function slugDe(texto) {
  return (texto || "")
    .normalize("NFD")
    .replace(/[̀-ͯ]/g, "")
    .toLowerCase()
    .replace(/[^a-z0-9]+/g, "-")
    .replace(/^-+|-+$/g, "")
    .slice(0, 40)
    .replace(/-+$/g, "");
}

/** Só os números do telefone, com 55 na frente para o link do WhatsApp. */
export function linkWhatsapp(numero) {
  const n = (numero || "").replace(/\D/g, "");
  if (!n) return null;
  return `https://wa.me/${n.startsWith("55") ? n : "55" + n}`;
}
