// Fotografa as TELAS REAIS do sistema (site + painel) para usar no vídeo.
// Precisa do site (npm run dev) e do backend ligados, com os dados de demonstração.
// Uso: npm run capturar   ->  salva em public/telas/*.png
import fs from "node:fs";
import path from "node:path";
import puppeteer from "puppeteer-core";

const SITE = "http://localhost:5173";
const API = "http://localhost:8080/api";
const SLUG = "barberclube";
const CHROME = "C:/Program Files/Google/Chrome/Application/chrome.exe";
const SAIDA = path.resolve("public/telas");
fs.mkdirSync(SAIDA, { recursive: true });

// Contas de teste: lidas do local.properties (nunca escritas aqui)
const props = fs.readFileSync(path.resolve("../barber-backend/local.properties"), "utf8");
function conta(papel) {
  const m = props.match(new RegExp(`#\\s*${papel}:\\s*(\\S+)(?:\\s*\\([^)]*\\))?\\s*/\\s*(\\S+)`));
  if (!m) throw new Error(`conta ${papel} não encontrada no local.properties`);
  return { login: m[1], password: m[2] };
}
async function entrar(papel) {
  const r = await fetch(`${API}/auth/${SLUG}/login`, {
    method: "POST", headers: { "Content-Type": "application/json" }, body: JSON.stringify(conta(papel)),
  });
  if (!r.ok) throw new Error(`login ${papel} falhou: ${r.status}`);
  return r.json();
}

const CELULAR = { width: 430, height: 932, deviceScaleFactor: 3, isMobile: true, hasTouch: true };
const PC = { width: 1440, height: 900, deviceScaleFactor: 2 };
const esperar = (ms) => new Promise((r) => setTimeout(r, ms));

const browser = await puppeteer.launch({ executablePath: CHROME, headless: true, args: ["--hide-scrollbars"] });

async function pagina(viewport, sessao) {
  const p = await browser.newPage();
  await p.setViewport(viewport);
  await p.goto(`${SITE}/${SLUG}`, { waitUntil: "networkidle0" });
  await p.evaluate((s) => {
    localStorage.clear();
    if (s) { localStorage.setItem("token", s.token); localStorage.setItem("user", JSON.stringify(s.user)); }
  }, sessao);
  return p;
}
async function ir(p, rota) {
  await p.goto(`${SITE}/${SLUG}${rota}`, { waitUntil: "networkidle0" });
  await esperar(900);
}
async function clicarTexto(p, seletor, texto) {
  const ok = await p.evaluate((sel, t) => {
    const el = [...document.querySelectorAll(sel)].find((e) => e.textContent.replace(/\s+/g, " ").includes(t) && !e.disabled);
    if (el) { el.click(); return true; }
    return false;
  }, seletor, texto);
  if (!ok) console.warn(`  (não achei "${texto}" em ${seletor})`);
  await esperar(500);
}
async function rolarAte(p, seletor, margem = 120) {
  await p.evaluate((sel, m) => {
    const el = typeof sel === "string" ? document.querySelector(sel) : null;
    if (el) window.scrollTo(0, el.getBoundingClientRect().top + window.scrollY - m);
  }, seletor, margem);
  await esperar(500);
}
async function rolarAteTexto(p, texto, margem = 120) {
  await p.evaluate((t, m) => {
    const el = [...document.querySelectorAll("h1,h2,h3,legend,span,p")].find((e) => e.textContent.trim() === t);
    if (el) window.scrollTo(0, el.getBoundingClientRect().top + window.scrollY - m);
  }, texto, margem);
  await esperar(500);
}
// Antes de cada foto: tira da tela (só na imagem) linhas com dados reais de testes,
// para o vídeo mostrar apenas os dados de demonstração.
const ESCONDER = [/victor arthur/i, /novemd/i, /cliente teste/i, /teste visual|teste lgpd/i];
async function limpar(p) {
  await p.evaluate((fontes) => {
    const regras = fontes.map((f) => new RegExp(f, "i"));
    document.querySelectorAll("tr, li").forEach((l) => {
      if (regras.some((r) => r.test(l.textContent))) l.remove();
    });
  }, ESCONDER.map((r) => r.source));
}
async function foto(p, nome, opcoes = {}) {
  await limpar(p);
  await p.screenshot({ path: path.join(SAIDA, `${nome}.png`), ...opcoes });
  console.log("ok", nome);
}

const cliente = await entrar("cliente");
const dono = await entrar("dono");

// ---------------- Celular: o que o CLIENTE vê ----------------
{
  const p = await pagina(CELULAR, null);
  await ir(p, "");
  // a foto é tirada numa segunda (dia de folga): mostra o horário de um dia de funcionamento
  await p.evaluate(() => {
    document.querySelectorAll("p").forEach((e) => { if (e.textContent.trim() === "Fechado hoje") e.textContent = "Aberto hoje · 09:00 às 19:00"; });
  });
  await foto(p, "cel-home");
  await rolarAte(p, "#servicos", 40);
  await foto(p, "cel-home-servicos");

  await ir(p, "/login");
  await clicarTexto(p, "[role=tab],button", "Criar conta");
  const campos = { name: "Rafael Costa", email: "rafael.costa@email.com", cpf: "529.982.247-25", phone: "(31) 98765-4321", password: "minhasenha" };
  for (const [nome, valor] of Object.entries(campos)) {
    await p.type(`input[name=${nome}]`, valor, { delay: 0 });
  }
  await p.evaluate(() => { const c = document.querySelector("input[type=checkbox]"); if (c && !c.checked) c.click(); });
  await esperar(300);
  await foto(p, "cel-criar-conta");
  await p.close();
}
{
  const p = await pagina(CELULAR, cliente);
  await ir(p, "/agendar");
  await clicarTexto(p, "button", "Corte + Barba");
  await foto(p, "cel-agendar-servico");
  // primeiro dia disponível
  await p.evaluate(() => {
    // quarta-feira 25 (um dia com horários livres)
    const dias = [...document.querySelectorAll("button")].filter((b) => /^(ter|qua|qui|sex|sáb)\s*\d/i.test(b.textContent.trim()) && !b.disabled);
    (dias.find((b) => /^qua/i.test(b.textContent.trim())) || dias[0])?.click();
  });
  await esperar(700);
  // primeiro barbeiro da lista
  const nomes = await p.evaluate(() => {
    const bs = [...document.querySelectorAll("button")].filter((b) => /_barber_/.test(b.className));
    bs[0]?.click();
    return bs.map((b) => b.textContent.trim());
  });
  console.log("  barbeiros na tela:", nomes.join(" | "));
  await esperar(1200);
  await rolarAteTexto(p, "Dia", 160);
  await foto(p, "cel-agendar-dia");
  // um horário no fim da tarde (costuma estar livre)
  await p.evaluate(() => {
    const hs = [...document.querySelectorAll("button")].filter((b) => /^\d{2}:\d{2}$/.test(b.textContent.trim()) && !b.disabled);
    (hs.find((b) => b.textContent.trim() >= "16:00") || hs[hs.length - 1])?.click();
  });
  await esperar(500);
  await rolarAteTexto(p, "Horário", 160);
  await foto(p, "cel-agendar-horario");
  await p.evaluate(() => {
    const pix = [...document.querySelectorAll("label")].find((l) => l.textContent.includes("Pix"));
    pix?.querySelector("input")?.click();
  });
  await esperar(400);
  await rolarAte(p, "aside", 0);
  await foto(p, "cel-agendar-resumo");
  await p.close();
}

// ---------------- Computador: o PAINEL do dono ----------------
{
  const p = await pagina(PC, dono);
  await ir(p, "/admin/inicio");
  await foto(p, "pc-inicio");
  await foto(p, "pc-inicio-inteira", { fullPage: true });

  await ir(p, "/admin/agenda");
  await clicarTexto(p, "button", "Próximo →"); // amanhã: agenda já com horários marcados
  await esperar(900);
  await foto(p, "pc-agenda");
  // agenda de UM barbeiro
  await p.evaluate(() => {
    const s = document.querySelector("select[name=barbeiro]");
    const opt = [...(s?.options || [])].find((o) => o.textContent.includes("Lucas"));
    if (s && opt) { s.value = opt.value; s.dispatchEvent(new Event("change", { bubbles: true })); }
  });
  await esperar(1000);
  await foto(p, "pc-agenda-barbeiro");

  await ir(p, "/admin/planos");
  await foto(p, "pc-planos");
  await clicarTexto(p, "button", "Novo plano");
  await esperar(600);
  await p.evaluate(() => {
    const set = (sel, v) => {
      const el = document.querySelector(sel);
      if (!el) return;
      const proto = el.tagName === "TEXTAREA" ? HTMLTextAreaElement.prototype : HTMLInputElement.prototype;
      Object.getOwnPropertyDescriptor(proto, "value").set.call(el, v);
      el.dispatchEvent(new Event("input", { bubbles: true }));
    };
    set("input[name=nome]", "Plano Black");
    set("input[name=preco]", "220");
    set("textarea[name=descricao]", "Corte, barba e sobrancelha ilimitados.");
    // marca os serviços incluídos no plano
    [...document.querySelectorAll("label")].forEach((l) => {
      if (/^(Corte \+ Barba|Barba|Sobrancelha)/.test(l.textContent.trim())) {
        const c = l.querySelector("input[type=checkbox]");
        if (c && !c.checked) c.click();
      }
    });
  });
  await esperar(400);
  await foto(p, "pc-planos-novo");

  await ir(p, "/admin/financeiro");
  await clicarTexto(p, "[role=tab],button", "Despesas");
  await esperar(800);
  await p.evaluate(() => {
    const set = (el, v) => {
      if (!el) return;
      const proto = el.tagName === "SELECT" ? HTMLSelectElement.prototype : HTMLInputElement.prototype;
      Object.getOwnPropertyDescriptor(proto, "value").set.call(el, v);
      el.dispatchEvent(new Event(el.tagName === "SELECT" ? "change" : "input", { bubbles: true }));
    };
    set(document.querySelector("input[name=descricao]"), "Conta de luz");
    set(document.querySelector("input[name=valor]"), "412,90");
    set(document.querySelector("select[name=categoria]"), "CONTAS");
    // esconde (só na foto) lançamentos de teste feitos à mão, que não são dos dados de demonstração
    document.querySelectorAll("tr, li").forEach((l) => { if (/novemd/i.test(l.textContent)) l.remove(); });
  });
  await esperar(400);
  await foto(p, "pc-despesas");

  await ir(p, "/admin/financeiro");
  await clicarTexto(p, "[role=tab],button", "Ano");
  await esperar(1500);
  await foto(p, "pc-financeiro-ano");
  await foto(p, "pc-financeiro-inteira", { fullPage: true });
  await rolarAteTexto(p, "Equipe", 40);
  await foto(p, "pc-financeiro-equipe");
  await p.close();
}

await browser.close();
console.log("Telas salvas em", SAIDA);
