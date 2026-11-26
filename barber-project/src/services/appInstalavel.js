// App instalável (PWA) da barbearia: só funciona no plano "Mensal + App" (ligado pelo super admin).
// Quem decide é o backend: para quem não tem o plano, o cartão do app (manifest) responde 404
// e este arquivo nem coloca as marcações na página.

import { API_URL } from "./api";
import { noDominioProprio } from "./site";

// O Chrome/Android avisa "dá para instalar" uma única vez, logo que a página carrega.
// Guardamos o aviso para usar quando a pessoa tocar em "Instalar app".
let pedidoGuardado = null;
const ouvintes = new Set();

window.addEventListener("beforeinstallprompt", (e) => {
  e.preventDefault(); // não mostra a barrinha automática do Chrome: usamos o nosso botão
  pedidoGuardado = e;
  ouvintes.forEach((f) => f());
});
window.addEventListener("appinstalled", () => {
  pedidoGuardado = null;
  ouvintes.forEach((f) => f());
});

export function podeInstalarDireto() {
  return pedidoGuardado != null;
}

export function aoMudarInstalacao(f) {
  ouvintes.add(f);
  return () => ouvintes.delete(f);
}

/** Abre a janela de instalação do Chrome/Android. Devolve true se a pessoa instalou. */
export async function instalar() {
  if (!pedidoGuardado) return false;
  const pedido = pedidoGuardado;
  pedidoGuardado = null;
  pedido.prompt();
  const { outcome } = await pedido.userChoice;
  ouvintes.forEach((f) => f());
  return outcome === "accepted";
}

/**
 * Botão de instalar da barra do topo: abre a instalação do navegador, se ele permitir agora;
 * senão (iPhone, ou o Chrome ainda não liberou de novo depois de desinstalar) mostra a faixa
 * com o passo a passo.
 */
export async function pedirInstalacao() {
  if (pedidoGuardado) return instalar();
  window.dispatchEvent(new CustomEvent("barber:mostrar-instalar"));
  return false;
}

// O app instalado abre com "?origem=app" (o backend coloca isso no cartão do app).
// Guardamos na sessão desta janela e tiramos do endereço, para não ficar aparecendo.
const CHAVE_APP = "barber-aberto-como-app";
{
  const url = new URL(window.location.href);
  if (url.searchParams.get("origem") === "app") {
    sessionStorage.setItem(CHAVE_APP, "1");
    url.searchParams.delete("origem");
    window.history.replaceState(window.history.state, "", url.pathname + url.search + url.hash);
  }
}

/**
 * Já está aberto como app (instalado)? Três jeitos de saber, porque nem todo navegador
 * avisa o modo da janela (ex.: Chrome com as ferramentas de desenvolvedor abertas):
 *  - o modo de janela de app (standalone, tela cheia, etc.);
 *  - o iPhone (navigator.standalone);
 *  - a marca "?origem=app" com que o app abre.
 */
export function abertoComoApp() {
  const modosDeApp = ["standalone", "fullscreen", "minimal-ui", "window-controls-overlay"];
  return modosDeApp.some((m) => window.matchMedia(`(display-mode: ${m})`).matches)
    || window.navigator.standalone === true
    || sessionStorage.getItem(CHAVE_APP) === "1";
}

/** iPhone/iPad: lá não existe o botão automático; a pessoa usa Compartilhar → "Adicionar à Tela de Início". */
export function ehIphone() {
  const ua = window.navigator.userAgent;
  return /iphone|ipad|ipod/i.test(ua) || (ua.includes("Macintosh") && "ontouchend" in document);
}

const MARCA = "data-app-barbearia";

function colocar(tag, atributos) {
  const el = document.createElement(tag);
  Object.entries(atributos).forEach(([k, v]) => el.setAttribute(k, v));
  el.setAttribute(MARCA, "");
  document.head.appendChild(el);
}

/**
 * Liga ou desliga o app desta barbearia na página.
 * Ligado: coloca o cartão do app, os ícones e a cor da barra, e registra o ajudante (sw.js).
 * Desligado: tira tudo e desregistra o ajudante.
 */
export function configurarApp(barbearia, corBarra) {
  document.querySelectorAll(`[${MARCA}]`).forEach((el) => el.remove());

  if (!barbearia?.appInstalavel) {
    navigator.serviceWorker?.getRegistrations?.().then((regs) => regs.forEach((r) => r.unregister()));
    return;
  }

  const slug = encodeURIComponent(barbearia.slug);
  const base = noDominioProprio() ? window.location.origin : `${window.location.origin}/${barbearia.slug}`;
  const app = `${API_URL}/public/barbearias/${slug}/app`;

  colocar("link", { rel: "manifest", href: `${app}/manifest?base=${encodeURIComponent(base)}` });
  // ?v= muda junto com a paleta/logo: assim o celular busca o ícone novo
  const versao = encodeURIComponent(`${barbearia.paleta || "CLASSICO"}-${barbearia.logoUrl || "semlogo"}`);
  colocar("link", { rel: "apple-touch-icon", href: `${app}/icone-180.png?v=${versao}` });
  colocar("meta", { name: "theme-color", content: corBarra || "#0a0a0a" });
  colocar("meta", { name: "apple-mobile-web-app-capable", content: "yes" });
  colocar("meta", { name: "mobile-web-app-capable", content: "yes" });
  colocar("meta", { name: "apple-mobile-web-app-title", content: barbearia.nome });
  colocar("meta", { name: "apple-mobile-web-app-status-bar-style", content: "black-translucent" });

  if ("serviceWorker" in navigator) {
    navigator.serviceWorker.register("/sw.js").catch(() => {});
  }
}
