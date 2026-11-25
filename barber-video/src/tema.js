// Cores do site (barber-project/src/styles/tokens.css) + tipografia e formas do vídeo.
import { loadFont } from "@remotion/google-fonts/PlusJakartaSans";

// Fonte moderna e limpa (estilo SaaS), com itálico para as palavras de destaque
const { fontFamily } = loadFont("normal", { weights: ["300", "400", "500", "600", "700", "800"], subsets: ["latin", "latin-ext"] });
loadFont("italic", { weights: ["300", "400"], subsets: ["latin", "latin-ext"] });

export const COR = {
  preto: "#0a0a0a",
  branco: "#ffffff",
  papel: "#e4e2dd",
  fundo: "#efeeea",
  cinza900: "#161616",
  cinza700: "#2e2e2e",
  cinza500: "#505050",
  cinza300: "#a3a19c",
  cinza100: "#d6d4cf",
};

export const FONTE = {
  titulo: `${fontFamily}, system-ui, sans-serif`,
  texto: `${fontFamily}, system-ui, sans-serif`,
};

export const TRACKING = "0.16em";
export const RAIO = 28;          // cartões e janelas: cantos bem arredondados
export const RAIO_BOTAO = 999;   // botões em formato de pílula

export const FPS = 30;
export const LARGURA = 1080;
export const ALTURA = 1920;

// Linha do tempo (quadros, 30 por segundo). Cada cena tem uma duração mínima (a das animações)
// e cresce sozinha se a narração for mais longa.
import duracoes from "./duracoes-narracao.json";
const q = (seg) => Math.round(seg * 30);
const EM_3B = Math.max(270, 9 + q(duracoes.cena3a) + 12);
const DUR = {
  problema: Math.max(405, 9 + q(duracoes.cena1) + 20),
  solucao: Math.max(312, 9 + q(duracoes.cena2) + 18),
  demonstracao: Math.max(624, EM_3B + q(duracoes.cena3b) + 24),
  beneficios: Math.max(348, 9 + q(duracoes.cena4) + 20),
  encerramento: Math.max(330, 12 + q(duracoes.cena5) + 60),
};
let t = 0;
export const CENAS = {};
for (const [nome, d] of Object.entries(DUR)) { CENAS[nome] = { inicio: t, duracao: d }; t += d; }
export const DURACAO_TOTAL = t;

// Quando cada fala começa (quadro dentro da cena) — usado pelo áudio e pelas legendas
export const FALAS = [
  { cena: "problema", arquivo: "cena1", em: 9 },
  { cena: "solucao", arquivo: "cena2", em: 9 },
  { cena: "demonstracao", arquivo: "cena3a", em: 9 },
  { cena: "demonstracao", arquivo: "cena3b", em: EM_3B },
  { cena: "beneficios", arquivo: "cena4", em: 9 },
  { cena: "encerramento", arquivo: "cena5", em: 12 },
];
