// Gera 3 OPÇÕES de trilha sonora por código (100% livres para uso comercial) e
// só cria os efeitos sonoros que NÃO existirem (nunca apaga os sons que você colocou).
//
// Uso:  npm run trilha             -> public/audio/trilha-1-lofi.wav, trilha-2-moderna.wav, trilha-3-trap.wav
//       npm run trilha -- 2        -> gera só a opção 2
//
// A trilha usada no vídeo é a definida em src/sons.js (TRILHA).
import fs from "node:fs";
import path from "node:path";

const SR = 44100;
const SAIDA = path.resolve("public/audio");
fs.mkdirSync(SAIDA, { recursive: true });

// As partes da música acompanham as cenas do vídeo (segundos) — mesma conta de src/tema.js
const dn = JSON.parse(fs.readFileSync(path.resolve("src/duracoes-narracao.json"), "utf8"));
const q = (s) => Math.round(s * 30);
const EM_3B = Math.max(270, 9 + q(dn.cena3a) + 12);
const QD = {
  problema: Math.max(405, 9 + q(dn.cena1) + 20), solucao: Math.max(312, 9 + q(dn.cena2) + 18),
  demonstracao: Math.max(624, EM_3B + q(dn.cena3b) + 24), beneficios: Math.max(348, 9 + q(dn.cena4) + 20),
  encerramento: Math.max(330, 12 + q(dn.cena5) + 60),
};
const C2 = QD.problema / 30, C3 = C2 + QD.solucao / 30, C4 = C3 + QD.demonstracao / 30, C5 = C4 + QD.beneficios / 30;
const NOME = C5 + 136 / 30, DUR = C5 + QD.encerramento / 30 + 0.3;
console.log(`cenas: ${[0, C2, C3, C4, C5].map((x) => x.toFixed(1)).join(" | ")} · nome ${NOME.toFixed(1)} · total ${DUR.toFixed(1)}s`);

// =====================================================================================
// Utilidades de áudio
// =====================================================================================
let semente = 12345;
const rnd = () => ((semente = (semente * 1103515245 + 12345) & 0x7fffffff) / 0x7fffffff) * 2 - 1;
const nota = (m) => 440 * Math.pow(2, (m - 69) / 12);
const at = (s) => Math.round(s * SR);

class Mix {
  constructor(seg) { this.n = Math.round(seg * SR); this.L = new Float32Array(this.n); this.R = new Float32Array(this.n); }
  add(x, t, ganho = 1, pan = 0) {
    const i0 = at(t), gl = ganho * Math.cos((pan + 1) * Math.PI / 4), gr = ganho * Math.sin((pan + 1) * Math.PI / 4);
    for (let i = 0; i < x.length; i++) { const k = i0 + i; if (k < 0 || k >= this.n) continue; this.L[k] += x[i] * gl; this.R[k] += x[i] * gr; }
  }
  addEstereo(l, r, t, ganho = 1) {
    const i0 = at(t);
    for (let i = 0; i < l.length; i++) { const k = i0 + i; if (k < 0 || k >= this.n) continue; this.L[k] += l[i] * ganho; this.R[k] += r[i] * ganho; }
  }
  somar(outro, ganho = 1) { for (let i = 0; i < this.n; i++) { this.L[i] += outro.L[i] * ganho; this.R[i] += outro.R[i] * ganho; } }
}

/** Filtro biquad (RBJ). tipo: lp | hp | bp. corte pode ser número ou função do índice (filtro que se move). */
function biquad(x, tipo, corte, q = 0.707) {
  const y = new Float32Array(x.length);
  let x1 = 0, x2 = 0, y1 = 0, y2 = 0, b0, b1, b2, a1, a2;
  const coef = (f) => {
    f = Math.min(Math.max(f, 20), SR * 0.45);
    const w = 2 * Math.PI * f / SR, c = Math.cos(w), s = Math.sin(w), al = s / (2 * q);
    let B0, B1, B2; const A0 = 1 + al;
    if (tipo === "lp") { B0 = (1 - c) / 2; B1 = 1 - c; B2 = (1 - c) / 2; }
    else if (tipo === "hp") { B0 = (1 + c) / 2; B1 = -(1 + c); B2 = (1 + c) / 2; }
    else { B0 = al; B1 = 0; B2 = -al; }
    b0 = B0 / A0; b1 = B1 / A0; b2 = B2 / A0; a1 = (-2 * c) / A0; a2 = (1 - al) / A0;
  };
  const movel = typeof corte === "function";
  if (!movel) coef(corte);
  for (let i = 0; i < x.length; i++) {
    if (movel && i % 64 === 0) coef(corte(i));
    const v = b0 * x[i] + b1 * x1 + b2 * x2 - a1 * y1 - a2 * y2;
    x2 = x1; x1 = x[i]; y2 = y1; y1 = v; y[i] = v;
  }
  return y;
}
function env(n, ataque, queda, sustentar = 0, soltar = 0.05) {
  const e = new Float32Array(n), a = Math.max(1, at(ataque)), r = Math.max(1, at(soltar));
  for (let i = 0; i < n; i++) {
    const t = i / SR;
    let v = i < a ? i / a : sustentar + (1 - sustentar) * Math.exp(-(t - ataque) / Math.max(queda, 1e-3));
    if (i > n - r) v *= (n - i) / r;
    e[i] = v;
  }
  return e;
}
const sat = (x, k = 1.5) => { for (let i = 0; i < x.length; i++) x[i] = Math.tanh(x[i] * k) / Math.tanh(k); return x; };
const mult = (x, e) => { for (let i = 0; i < x.length; i++) x[i] *= e[i]; return x; };

/** Reverb estéreo (Freeverb simplificado). */
function reverb(mix, tamanho = 0.82, amortecer = 0.35, mistura = 0.28, largura = 1) {
  const combs = [1116, 1188, 1277, 1356, 1422, 1491, 1557, 1617], alls = [556, 441, 341, 225];
  const proc = (x, esp) => {
    const out = new Float32Array(x.length);
    for (const d0 of combs) {
      const d = d0 + esp, b = new Float32Array(d); let idx = 0, f = 0;
      for (let i = 0; i < x.length; i++) {
        const y = b[idx]; f = y * (1 - amortecer) + f * amortecer; b[idx] = x[i] * 0.015 + f * tamanho; idx = (idx + 1) % d; out[i] += y;
      }
    }
    for (const d0 of alls) {
      const d = d0 + esp, b = new Float32Array(d); let idx = 0;
      for (let i = 0; i < x.length; i++) { const bv = b[idx]; const y = -out[i] + bv; b[idx] = out[i] + bv * 0.5; idx = (idx + 1) % d; out[i] = y; }
    }
    return out;
  };
  const wl = proc(mix.L, 0), wr = proc(mix.R, 23);
  const res = new Mix(mix.n / SR);
  for (let i = 0; i < mix.n; i++) {
    const l = wl[i] * (0.5 + largura / 2) + wr[i] * (0.5 - largura / 2), r = wr[i] * (0.5 + largura / 2) + wl[i] * (0.5 - largura / 2);
    res.L[i] = mix.L[i] * (1 - mistura) + l * mistura * 3;
    res.R[i] = mix.R[i] * (1 - mistura) + r * mistura * 3;
  }
  return res;
}
/** Eco estéreo (ping-pong). */
function eco(mix, tempo, retorno = 0.35, mistura = 0.25) {
  const d = at(tempo); const res = new Mix(mix.n / SR);
  for (let i = 0; i < mix.n; i++) {
    const dl = i >= d ? res.R[i - d] : 0, dr = i >= d ? res.L[i - d] : 0;
    res.L[i] = mix.L[i] + dl * retorno; res.R[i] = mix.R[i] + dr * retorno;
  }
  for (let i = 0; i < mix.n; i++) { res.L[i] = mix.L[i] * (1 - mistura) + res.L[i] * mistura; res.R[i] = mix.R[i] * (1 - mistura) + res.R[i] * mistura; }
  return res;
}
/** "Respiração" no ritmo do bumbo (sidechain): abaixa o canal quando o bumbo bate. */
function sidechain(mix, batidas, profundidade = 0.55, solta = 0.22) {
  const g = new Float32Array(mix.n).fill(1);
  for (const t of batidas) {
    const i0 = at(t), n = at(solta);
    for (let i = 0; i < n && i0 + i < mix.n; i++) g[i0 + i] = Math.min(g[i0 + i], 1 - profundidade * Math.pow(1 - i / n, 2));
  }
  for (let i = 0; i < mix.n; i++) { mix.L[i] *= g[i]; mix.R[i] *= g[i]; }
}
/** Volume ao longo do tempo: pontos [[segundo, ganho], ...] */
function automacao(mix, pontos) {
  let k = 0;
  for (let i = 0; i < mix.n; i++) {
    const t = i / SR;
    while (k < pontos.length - 2 && t > pontos[k + 1][0]) k++;
    const [t0, g0] = pontos[k], [t1, g1] = pontos[Math.min(k + 1, pontos.length - 1)];
    const g = t <= t0 ? g0 : t >= t1 ? g1 : g0 + (g1 - g0) * (t - t0) / (t1 - t0);
    mix.L[i] *= g; mix.R[i] *= g;
  }
}
function masterizar(mix) {
  // tira graves inúteis, compressor suave e limitador; volume final padronizado
  const l = biquad(mix.L, "hp", 28), r = biquad(mix.R, "hp", 28);
  let rms = 0; for (let i = 0; i < mix.n; i++) rms += l[i] * l[i] + r[i] * r[i];
  rms = Math.sqrt(rms / (2 * mix.n));
  const alvo = 0.16 / Math.max(rms, 1e-6);
  let gEnv = 1;
  for (let i = 0; i < mix.n; i++) {
    let a = l[i] * alvo, b = r[i] * alvo;
    const nivel = Math.max(Math.abs(a), Math.abs(b));
    const gDesejado = nivel > 0.7 ? 0.7 / nivel : 1;
    gEnv = gDesejado < gEnv ? gDesejado : gEnv + (1 - gEnv) * 0.0005;
    a *= gEnv; b *= gEnv;
    mix.L[i] = Math.tanh(a * 1.2) / Math.tanh(1.2) * 0.97; mix.R[i] = Math.tanh(b * 1.2) / Math.tanh(1.2) * 0.97;
  }
  // entra e sai suave
  for (let i = 0; i < at(0.3); i++) { const g = i / at(0.3); mix.L[i] *= g; mix.R[i] *= g; }
  for (let i = 0; i < at(1.5); i++) { const k = mix.n - 1 - i, g = i / at(1.5); mix.L[k] *= g; mix.R[k] *= g; }
}
function salvarWav(nome, L, R = L) {
  const n = L.length, buf = Buffer.alloc(44 + n * 4);
  buf.write("RIFF", 0); buf.writeUInt32LE(36 + n * 4, 4); buf.write("WAVE", 8); buf.write("fmt ", 12);
  buf.writeUInt32LE(16, 16); buf.writeUInt16LE(1, 20); buf.writeUInt16LE(2, 22); buf.writeUInt32LE(SR, 24);
  buf.writeUInt32LE(SR * 4, 28); buf.writeUInt16LE(4, 32); buf.writeUInt16LE(16, 34); buf.write("data", 36); buf.writeUInt32LE(n * 4, 40);
  for (let i = 0; i < n; i++) {
    buf.writeInt16LE(Math.round(Math.max(-1, Math.min(1, L[i])) * 32767), 44 + i * 4);
    buf.writeInt16LE(Math.round(Math.max(-1, Math.min(1, R[i])) * 32767), 46 + i * 4);
  }
  fs.writeFileSync(path.join(SAIDA, `${nome}.wav`), buf);
  console.log("ok", nome, (n / SR).toFixed(1) + "s");
}

// =====================================================================================
// Instrumentos
// =====================================================================================
/** Piano elétrico (FM, estilo Rhodes). */
function rhodes(f, dur, vel = 1) {
  const n = at(dur + 1.2), x = new Float32Array(n);
  for (let i = 0; i < n; i++) {
    const t = i / SR, ind = 1.8 * Math.exp(-t * 6) + 0.25;
    const mod = Math.sin(2 * Math.PI * f * t) * ind;
    const tine = Math.sin(2 * Math.PI * f * 7.1 * t) * Math.exp(-t * 30) * 0.12;
    x[i] = (Math.sin(2 * Math.PI * f * t + mod) + tine) * Math.exp(-t * (1.1 + f / 900)) * (1 + 0.04 * Math.sin(2 * Math.PI * 4.5 * t));
  }
  mult(x, env(n, 0.004, 99, 1, 0.25)); // corta suave no fim
  for (let i = at(dur); i < n; i++) x[i] *= Math.exp(-(i - at(dur)) / SR * 6);
  return sat(x, 1.2).map((v) => v * vel * 0.5);
}
/** Piano acústico (aditivo, levemente desafinado como piano real). */
function piano(f, dur, vel = 1) {
  const n = at(dur + 1.5), x = new Float32Array(n);
  for (let h = 1; h <= 9; h++) {
    const fh = f * h * Math.sqrt(1 + 0.0004 * h * h); if (fh > SR / 2.2) break;
    const amp = Math.pow(h, -1.25) * (h === 1 ? 1 : 0.8), dec = 0.9 + h * 0.45 + f / 700;
    const fase = Math.random() * 6.28;
    for (let i = 0; i < n; i++) { const t = i / SR; x[i] += Math.sin(2 * Math.PI * fh * t + fase) * amp * Math.exp(-t * dec); }
  }
  for (let i = 0; i < 400; i++) x[i] += rnd() * 0.15 * (1 - i / 400); // martelo
  for (let i = at(dur); i < n; i++) x[i] *= Math.exp(-(i - at(dur)) / SR * 8);
  mult(x, env(n, 0.002, 99, 1, 0.05));
  return x.map((v) => v * vel * 0.35);
}
/** Corda dedilhada (Karplus-Strong). */
function dedilhado(f, dur = 1.2, brilho = 0.5, vel = 1) {
  const n = at(dur), x = new Float32Array(n), N = SR / f, tam = Math.ceil(N) + 2, b = new Float32Array(tam);
  for (let i = 0; i < tam; i++) b[i] = rnd();
  let ant = 0; const lp = biquad(b, "lp", 1500 + brilho * 6000);
  for (let i = 0; i < tam; i++) b[i] = lp[i];
  let w = 0;
  for (let i = 0; i < n; i++) {
    const r = (w - N + tam * 4) % tam, i0 = Math.floor(r), fr = r - i0;
    const v = b[i0 % tam] * (1 - fr) + b[(i0 + 1) % tam] * fr;
    const novo = (v + ant) * 0.5 * 0.996; ant = v;
    b[w % tam] = novo; x[i] = v; w++;
  }
  return mult(x, env(n, 0.001, 99, 1, 0.08)).map((v) => v * vel * 0.6);
}
/** Pad (vários dente-de-serra desafinados, filtrados). */
function pad(freqs, dur, corte = 1800, ataque = 0.8) {
  const n = at(dur), x = new Float32Array(n);
  for (const f of freqs) for (const d of [-0.09, -0.03, 0.04, 0.1]) {
    const fr = f * Math.pow(2, d / 12); let p = Math.random();
    for (let i = 0; i < n; i++) { p += fr / SR; p -= Math.floor(p); x[i] += (2 * p - 1) * 0.05; }
  }
  const y = biquad(x, "lp", (i) => corte * (0.75 + 0.25 * Math.sin(i / SR * 0.7)), 0.9);
  return mult(y, env(n, Math.min(ataque, dur * 0.4), 99, 1, Math.min(1.2, dur * 0.35)));
}
/** Sino (FM). */
function sino(f, dur = 2.5, vel = 1) {
  const n = at(dur), x = new Float32Array(n);
  for (let i = 0; i < n; i++) { const t = i / SR; x[i] = Math.sin(2 * Math.PI * f * t + Math.sin(2 * Math.PI * f * 3.5 * t) * 2 * Math.exp(-t * 3)) * Math.exp(-t * 2.2); }
  return mult(x, env(n, 0.002, 99, 1, 0.1)).map((v) => v * vel * 0.3);
}
/** Grave redondo. */
function baixo(f, dur, vel = 1) {
  const n = at(dur), x = new Float32Array(n); let p = 0;
  for (let i = 0; i < n; i++) { p += f / SR; x[i] = Math.sin(2 * Math.PI * p) + 0.3 * Math.sin(4 * Math.PI * p) + 0.12 * Math.sin(6 * Math.PI * p); }
  return sat(mult(x, env(n, 0.006, dur * 0.8, 0.5, 0.04)), 1.4).map((v) => v * vel * 0.55);
}
/** 808 com deslize de altura. */
function grave808(f, dur, de = null, vel = 1) {
  const n = at(dur), x = new Float32Array(n); let p = 0;
  for (let i = 0; i < n; i++) {
    const t = i / SR, fr = de ? f + (de - f) * Math.exp(-t * 18) : f * (1 + 1.5 * Math.exp(-t * 60));
    p += fr / SR; x[i] = Math.sin(2 * Math.PI * p);
  }
  mult(x, env(n, 0.002, Math.max(0.3, dur * 0.6), 0.35, 0.06));
  return sat(x, 2.2).map((v) => v * vel * 0.6);
}
function bumbo(vel = 1, grave = 1) {
  const n = at(0.5), x = new Float32Array(n); let p = 0;
  for (let i = 0; i < n; i++) { const t = i / SR; p += (45 + 120 * Math.exp(-t * 35)) / SR; x[i] = Math.sin(2 * Math.PI * p) * Math.exp(-t * (6 / grave)) + (i < 220 ? rnd() * 0.3 * (1 - i / 220) : 0); }
  return sat(x, 1.6).map((v) => v * vel * 0.9);
}
function caixa(vel = 1, tom = 190) {
  const n = at(0.35), x = new Float32Array(n), r = new Float32Array(n);
  for (let i = 0; i < n; i++) r[i] = rnd();
  const ruido = biquad(biquad(r, "hp", 1200), "lp", 7000);
  for (let i = 0; i < n; i++) { const t = i / SR; x[i] = Math.sin(2 * Math.PI * tom * t) * Math.exp(-t * 28) * 0.6 + ruido[i] * Math.exp(-t * 16) * 0.7; }
  return x.map((v) => v * vel * 0.55);
}
function palma(vel = 1) {
  const n = at(0.3), r = new Float32Array(n);
  for (let i = 0; i < n; i++) { const t = i / SR; const e = [0, 0.009, 0.019, 0.03].reduce((s, o) => s + (t >= o ? Math.exp(-(t - o) * (o === 0.03 ? 14 : 80)) : 0), 0); r[i] = rnd() * e; }
  return biquad(biquad(r, "bp", 1300, 1.2), "hp", 600).map((v) => v * vel * 0.9);
}
function chimbal(vel = 1, aberto = false) {
  const n = at(aberto ? 0.35 : 0.07), r = new Float32Array(n);
  for (let i = 0; i < n; i++) r[i] = rnd() * Math.exp(-(i / SR) * (aberto ? 9 : 55));
  return biquad(biquad(r, "hp", 7500), "lp", 14000).map((v) => v * vel * 0.4);
}
function shaker(vel = 1) {
  const n = at(0.12), r = new Float32Array(n);
  for (let i = 0; i < n; i++) { const t = i / SR; r[i] = rnd() * Math.sin(Math.PI * Math.min(1, t / 0.12)) ; }
  return biquad(r, "bp", 6000, 1.5).map((v) => v * vel * 0.25);
}
function subida(dur = 2.5) {
  const n = at(dur), r = new Float32Array(n);
  for (let i = 0; i < n; i++) r[i] = rnd() * Math.pow(i / n, 2.2);
  return biquad(r, "bp", (i) => 400 + 7000 * Math.pow(i / n, 2), 1.4).map((v) => v * 0.5);
}
function impacto(dur = 3) {
  const n = at(dur), x = new Float32Array(n); let p = 0;
  for (let i = 0; i < n; i++) { const t = i / SR; p += (32 + 60 * Math.exp(-t * 8)) / SR; x[i] = Math.sin(2 * Math.PI * p) * Math.exp(-t * 1.6) + (i < 3000 ? rnd() * Math.exp(-t * 40) * 0.5 : 0); }
  return sat(x, 1.4).map((v) => v * 0.8);
}
function vinil(dur) {
  const n = at(dur), x = new Float32Array(n);
  for (let i = 0; i < n; i++) { x[i] = rnd() * 0.012; if (Math.random() < 0.0004) x[i] += rnd() * 0.5; }
  return biquad(x, "bp", 3000, 0.5);
}

// grade de tempo: lista de batidas de um trecho
function batidas(de, ate, bpm, divisao = 1) {
  const out = []; const passo = 60 / bpm / divisao;
  for (let t = de; t < ate - 1e-6; t += passo) out.push(t);
  return out;
}
const quantizar = (t, bpm, origem = 0) => origem + Math.ceil((t - origem) / (60 / bpm) - 1e-6) * (60 / bpm);

// =====================================================================================
// OPÇÃO 1 — LO-FI ELEGANTE (84 BPM, piano elétrico jazzístico, batida suave, vinil)
// =====================================================================================
function opcaoLofi() {
  const BPM = 84, B = 60 / BPM, COMP = B * 4, swing = B * 0.08;
  const acordes = [
    { raiz: 38, notas: [53, 57, 60, 64] },   // Ré menor 9
    { raiz: 43, notas: [53, 57, 59, 64] },   // Sol 13
    { raiz: 36, notas: [52, 55, 59, 62] },   // Dó maior 9
    { raiz: 45, notas: [55, 58, 61, 64] },   // Lá 7(b9)
  ];
  const teclas = new Mix(DUR), bat = new Mix(DUR), grave = new Mix(DUR), extra = new Mix(DUR);
  const t3 = quantizar(C3, BPM), t4 = quantizar(C4, BPM), t2 = quantizar(C2, BPM);
  // acordes: um por compasso, levemente arpejados
  for (let t = 0, k = 0; t < NOME + 4; t += COMP, k++) {
    const ac = acordes[k % 4], intro = t < t2;
    ac.notas.forEach((m, i) => teclas.add(rhodes(nota(m), COMP * (intro ? 0.9 : 0.95), intro ? 0.6 : 0.8), t + i * 0.025 + (k % 2 ? 0 : 0), 1, (i - 1.5) * 0.25));
    if (!intro) {
      // pequena melodia de resposta no fim de cada compasso
      const mel = [ac.notas[3] + 12, ac.notas[2] + 12, ac.notas[1] + 12];
      mel.forEach((m, i) => teclas.add(rhodes(nota(m), B * 0.45, 0.35), t + B * (2.5 + i * 0.5) + (i % 2 ? swing : 0), 1, 0.4));
    }
    if (t >= t2) grave.add(baixo(nota(ac.raiz), B * 1.8, 0.9), t, 1);
    if (t >= t2) grave.add(baixo(nota(ac.raiz + 7), B * 0.9, 0.6), t + B * 2.5 + swing, 1);
  }
  // batida boom-bap com swing (entra na demonstração)
  const kicks = [];
  for (let t = t3; t < C5 + 2; t += COMP) {
    const leve = t >= t4 ? 1.1 : 1;
    [[0, 1], [B * 1.5 + swing, 0.7], [B * 2.75, 0.5]].forEach(([o, v]) => { bat.add(bumbo(v * leve, 1.3), t + o, 1); kicks.push(t + o); });
    [B, B * 3].forEach((o) => bat.add(caixa(0.8), t + o, 1, 0.05));
    for (let i = 0; i < 8; i++) bat.add(chimbal(i % 2 ? 0.35 : 0.6), t + i * B / 2 + (i % 2 ? swing : 0), 1, 0.3);
  }
  // pré-batida na solução: só aro e shaker
  for (let t = t2; t < t3; t += B) bat.add(shaker(0.8), t + (Math.round((t - t2) / B) % 2 ? swing : 0), 1, -0.3);
  extra.add(subida(2.2), t3 - 2.2, 0.5);
  extra.add(impacto(4), NOME, 0.5);
  extra.add(vinil(DUR), 0, 1);
  // final: acorde longo resolvendo
  [50, 53, 57, 60, 64, 69].forEach((m, i) => teclas.add(rhodes(nota(m), 4, 0.7), NOME + i * 0.04, 1, (i - 2.5) * 0.2));
  grave.add(baixo(nota(38), 3, 1), NOME, 1);

  sidechain(teclas, kicks, 0.25, 0.25);
  const t = reverb(eco(teclas, B * 0.75, 0.3, 0.18), 0.84, 0.4, 0.3);
  const lofiL = biquad(t.L, "lp", 5500), lofiR = biquad(t.R, "lp", 5500);
  t.L = lofiL; t.R = lofiR;
  automacao(t, [[0, 0.75], [C2 - 0.5, 0.85], [C2, 1], [DUR, 1]]);
  const final = new Mix(DUR);
  final.somar(t, 1); final.somar(reverb(bat, 0.6, 0.5, 0.12), 0.9); final.somar(grave, 1); final.somar(extra, 1);
  masterizar(final);
  return final;
}

// =====================================================================================
// OPÇÃO 2 — MODERNA / TECNOLOGIA (112 BPM, dedilhados brilhantes, pad com respiração, 4/4)
// =====================================================================================
function opcaoModerna() {
  const BPM = 112, B = 60 / BPM, COMP = B * 4;
  const acordes = [
    { raiz: 33, notas: [57, 60, 64, 71] },   // Lá menor (9)
    { raiz: 29, notas: [53, 57, 60, 64] },   // Fá maior 7
    { raiz: 36, notas: [55, 60, 62, 64] },   // Dó (9)
    { raiz: 31, notas: [55, 59, 62, 64] },   // Sol 6
  ];
  const pads = new Mix(DUR), arp = new Mix(DUR), bat = new Mix(DUR), grave = new Mix(DUR), extra = new Mix(DUR);
  const t2 = quantizar(C2, BPM), t3 = quantizar(C3, BPM), t4 = quantizar(C4, BPM);
  // tensão: pulsação grave filtrada em semicolcheias + pad escuro
  pads.add(pad([nota(45), nota(52), nota(57), nota(58)], t2 + 0.5, 700, 3), 0, 0.8);
  for (let t = 0.2; t < t2; t += B / 4) grave.add(baixo(nota(33), B / 4 * 0.9, 0.35 + 0.4 * (t / t2)), t, 1);
  for (let t = B * 2; t < t2; t += B) bat.add(chimbal(0.25 + 0.3 * (t / t2)), t, 1, 0.2);
  extra.add(subida(3), t2 - 3, 0.6);
  // harmonia + arpejos
  const kicks = [];
  for (let t = t2, k = 0; t < NOME; t += COMP * 2, k++) {
    const ac = acordes[k % 4];
    pads.add(pad(ac.notas.map(nota), COMP * 2 + 0.4, t >= t4 ? 3200 : 2200, 0.4), t, 1);
    for (let i = 0; i < 16; i++) {
      const m = [0, 2, 3, 1, 2, 3, 0, 3][i % 8];
      arp.add(dedilhado(nota(ac.notas[m] + 12), 1.0, t >= t4 ? 0.85 : 0.6, i % 4 === 0 ? 1 : 0.7), t + i * B / 2, 1, i % 2 ? 0.35 : -0.35);
    }
    if (t >= t3) for (let b = 0; b < 8; b++) grave.add(baixo(nota(ac.raiz + 12), B * 0.9, 0.9), t + b * B + B / 2, 1);
  }
  for (let t = t3; t < C5; t += B) {
    const b = Math.round((t - t3) / B);
    bat.add(bumbo(1), t, 1); kicks.push(t);
    if (b % 2 === 1) bat.add(palma(0.8), t, 1);
    bat.add(chimbal(t >= t4 ? 0.55 : 0.45, t >= t4 && b % 2 === 1), t + B / 2, 1, 0.2);
  }
  extra.add(subida(2), t3 - 2, 0.6);
  extra.add(subida(2), t4 - 2, 0.5);
  extra.add(impacto(4), t3, 0.4);
  // final: pad aberto + sinos
  pads.add(pad([nota(45), nota(52), nota(57), nota(60), nota(64), nota(71)], DUR - NOME, 2600, 0.3), NOME, 1.1);
  [76, 79, 83, 88].forEach((m, i) => extra.add(sino(nota(m), 3, 0.8), NOME + i * 0.22, 1));
  extra.add(impacto(4), NOME, 0.55);
  grave.add(baixo(nota(33), 3, 1), NOME, 1);

  sidechain(pads, kicks, 0.6, 0.24); sidechain(arp, kicks, 0.3, 0.2); sidechain(grave, kicks, 0.5, 0.18);
  const final = new Mix(DUR);
  final.somar(reverb(pads, 0.86, 0.3, 0.3), 0.9);
  final.somar(reverb(eco(arp, B * 0.75, 0.38, 0.3), 0.8, 0.35, 0.25), 0.8);
  final.somar(bat, 0.9); final.somar(grave, 1); final.somar(reverb(extra, 0.88, 0.3, 0.35), 1);
  masterizar(final);
  return final;
}

// =====================================================================================
// OPÇÃO 3 — TRAP / HIP-HOP (140 BPM em meio tempo, piano escuro, 808, chimbal acelerado)
// =====================================================================================
function opcaoTrap() {
  const BPM = 140, B = 60 / BPM, COMP = B * 4;
  const acordes = [
    { raiz: 29, notas: [56, 60, 63, 67] },   // Fá menor 9
    { raiz: 37, notas: [56, 60, 61, 65] },   // Ré bemol maior 7
    { raiz: 34, notas: [56, 61, 65, 68] },   // Si bemol menor 9
    { raiz: 36, notas: [55, 58, 61, 64] },   // Dó 7(b9)
  ];
  const teclas = new Mix(DUR), bat = new Mix(DUR), g808 = new Mix(DUR), extra = new Mix(DUR);
  const t2 = quantizar(C2, BPM), t3 = quantizar(C3, BPM), t4 = quantizar(C4, BPM);
  // melodia de piano em loop (2 compassos por acorde)
  const desenho = [0, 2, 3, 2, 1, 3, 2, 0];
  for (let t = 0, k = 0; t < NOME + 2; t += COMP * 2, k++) {
    const ac = acordes[k % 4];
    for (let i = 0; i < 8; i++) {
      const m = ac.notas[desenho[i]] + (i === 4 ? 12 : 0);
      teclas.add(piano(nota(m), B * 0.95, i % 4 === 0 ? 0.9 : 0.65), t + i * B, 1, (desenho[i] - 1.5) * 0.25);
    }
    teclas.add(piano(nota(ac.notas[0] - 12), COMP * 2, 0.5), t, 1, -0.2);
    if (t >= t2) teclas.add(pad(ac.notas.map((m) => nota(m - 12)), COMP * 2 + 0.3, 900, 0.6), t, 0.45);
  }
  // 808 e bateria a partir da demonstração
  const kicks = [];
  for (let t = t3, k = Math.floor((t3 - 0) / (COMP * 2)); t < C5; t += COMP * 2, k++) {
    const ac = acordes[k % 4];
    for (const [o, d, desl] of [[0, B * 1.5, null], [B * 1.5, B, null], [B * 3, B * 1, null], [COMP, B * 2.5, null], [COMP + B * 3, B, nota(ac.raiz + 12)]]) {
      if (t + o >= C5) continue;
      g808.add(grave808(nota(ac.raiz), d, desl, 1), t + o, 1); bat.add(bumbo(0.7, 0.6), t + o, 1); kicks.push(t + o);
    }
    [B * 2, COMP + B * 2].forEach((o) => { if (t + o < C5) { bat.add(palma(0.9), t + o, 1); bat.add(caixa(0.6, 210), t + o, 1); } });
    // chimbal em colcheias com rajadas (rolls)
    for (let i = 0; i < 16; i++) {
      const tt = t + i * B / 2; if (tt >= C5) continue;
      if (i === 7 || i === 15) { for (let r = 0; r < (i === 15 ? 6 : 3); r++) bat.add(chimbal(0.35 + r * 0.05), tt + r * B / (i === 15 ? 6 : 3) / 2, 1, 0.25); }
      else bat.add(chimbal(i % 2 ? 0.4 : 0.55), tt, 1, 0.25);
    }
    if (t >= t4) bat.add(chimbal(0.4, true), t + COMP - B / 2, 1, -0.2);
  }
  extra.add(subida(2.4), t3 - 2.4, 0.6);
  extra.add(impacto(3), t3, 0.5);
  // final: piano sozinho + 808 longo no nome
  g808.add(grave808(nota(29), 3, nota(41), 1), NOME, 1);
  [53, 56, 60, 63, 67, 72].forEach((m, i) => teclas.add(piano(nota(m), 4, 0.8), NOME + i * 0.05, 1, (i - 2.5) * 0.2));
  extra.add(impacto(4), NOME, 0.45);

  sidechain(teclas, kicks, 0.2, 0.2);
  const tq = reverb(teclas, 0.86, 0.35, 0.3);
  automacao(tq, [[0, 0.7], [t2, 0.85], [t3, 1], [DUR, 1]]);
  // intro: piano abafado (como se viesse de longe), abrindo na solução
  const abre = (i) => (i / SR < t2 ? 900 + 1500 * (i / SR) / t2 : 12000);
  tq.L = biquad(tq.L, "lp", abre); tq.R = biquad(tq.R, "lp", abre);
  const final = new Mix(DUR);
  final.somar(tq, 0.9); final.somar(bat, 0.85); final.somar(g808, 1); final.somar(reverb(extra, 0.85, 0.3, 0.3), 1);
  masterizar(final);
  return final;
}

// =====================================================================================
// Efeitos: só cria se NÃO existir (os seus sons nunca são substituídos)
// =====================================================================================
function efeitoSeFaltar(nome, gerar) {
  if (fs.existsSync(path.join(SAIDA, `${nome}.wav`))) return;
  const x = gerar(); salvarWav(nome, x, x);
}
efeitoSeFaltar("pop", () => { const n = at(0.15), x = new Float32Array(n); let p = 0; for (let i = 0; i < n; i++) { const t = i / SR; p += (300 + 500 * Math.exp(-t * 40)) / SR; x[i] = Math.sin(2 * Math.PI * p) * Math.exp(-t * 30) * 0.8; } return x; });
efeitoSeFaltar("sucesso", () => { const n = at(1), x = new Float32Array(n); for (let i = 0; i < n; i++) { const t = i / SR; x[i] = (Math.sin(2 * Math.PI * 1046.5 * t) * Math.exp(-t * 5) + (t > 0.09 ? Math.sin(2 * Math.PI * 1568 * (t - 0.09)) * Math.exp(-(t - 0.09) * 4) : 0)) * 0.4; } return x; });
efeitoSeFaltar("subida", () => subida(1.6));
efeitoSeFaltar("impacto", () => impacto(3));
efeitoSeFaltar("impacto-suave", () => impacto(1.5).map((v) => v * 0.6));

// =====================================================================================
const OPCOES = { 1: ["trilha-1-lofi", opcaoLofi], 2: ["trilha-2-moderna", opcaoModerna], 3: ["trilha-3-trap", opcaoTrap] };
const escolhidas = process.argv.slice(2).length ? process.argv.slice(2) : Object.keys(OPCOES);
for (const k of escolhidas) {
  const [nome, fazer] = OPCOES[k];
  const m = fazer();
  salvarWav(nome, m.L, m.R);
}
