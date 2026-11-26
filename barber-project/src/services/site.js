// O site de uma barbearia pode abrir de dois jeitos:
//  1. No endereço da plataforma: seusite.com/bardoze/agendar  (o "slug" fica no caminho)
//  2. No domínio próprio dela:   bardoze.com/agendar          (sem slug no caminho)
// Este arquivo guarda em qual dos dois estamos e monta os links certos.

let slugDoDominio = null;

/** Chamado uma vez ao abrir o site, quando ele foi aberto num domínio próprio. */
export function definirSlugDoDominio(slug) {
  slugDoDominio = slug;
}

/** Slug da barbearia quando o site está no domínio próprio (senão null). */
export function getSlugDoDominio() {
  return slugDoDominio;
}

export function noDominioProprio() {
  return slugDoDominio != null;
}

/**
 * Link para uma página da barbearia.
 *   rota("bardoze")            -> "/bardoze"          (ou "/" no domínio próprio)
 *   rota("bardoze", "agendar") -> "/bardoze/agendar"  (ou "/agendar")
 */
export function rota(slug, caminho = "") {
  const base = slugDoDominio ? "" : `/${slug}`;
  const resto = caminho ? `/${String(caminho).replace(/^\/+/, "")}` : "";
  return base + resto || "/";
}

/**
 * Endereços que são da PLATAFORMA (onde o slug vai no caminho).
 * Qualquer outro endereço é tratado como domínio próprio de uma barbearia.
 * Produção: VITE_HOSTS_PLATAFORMA=seusite.com,www.seusite.com
 */
const HOSTS_PLATAFORMA = (import.meta.env.VITE_HOSTS_PLATAFORMA || "localhost,127.0.0.1")
  .split(",")
  .map((h) => h.trim().toLowerCase())
  .filter(Boolean);

export function ehHostDaPlataforma(host) {
  return HOSTS_PLATAFORMA.includes((host || "").toLowerCase());
}
