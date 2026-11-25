// Onde cada efeito sonoro entra. Os tempos são relativos ao começo de cada cena.
import { CENAS } from "./tema";

const em = (cena, f) => CENAS[cena].inicio + f;

// formato dos arquivos de narração em public/narracao: "wav" (Chatterbox) ou "mp3" (ElevenLabs)
export const NARRACAO_FORMATO = "wav";

// trilha escolhida (arquivo em public/audio): trilha-1-lofi | trilha-2-moderna | trilha-3-trap
export const TRILHA = "trilha-1-lofi";

// volume geral da trilha: baixa por baixo da voz, um pouco mais alta onde não há fala
export const VOLUME_TRILHA = { comVoz: 0.1, semVoz: 0.22 };

// Os seus sons têm um pequeno silêncio no começo: "corte" pula esse trecho (em quadros)
// para o som bater exatamente no momento; "dur" é quanto do som tocar.
export const AJUSTE_SOM = {
  clique: { corte: 6, dur: 14 },
  notificacao: { corte: 6, dur: 40 },
  deslize: { corte: 3, dur: 24 },
  whoosh: { corte: 1, dur: 26 },
};

export const EFEITOS = [
  // cena 1: notificações chegando
  ...[6, 22, 38, 54, 70, 86, 102, 118, 140, 160, 190, 220].map((f) => ({ f: em("problema", f), som: "notificacao", volume: 0.22, dur: 20 })),
  { f: em("problema", 372), som: "subida", volume: 0.3, dur: 40 },
  // cena 2: revelação
  { f: em("solucao", 0), som: "whoosh", volume: 0.4 },
  { f: em("solucao", 20), som: "impacto-suave", volume: 0.3 },
  ...[96, 120, 144].map((f) => ({ f: em("solucao", f), som: "pop", volume: 0.25, dur: 20 })),
  // cena 3: passagens, cliques, pagamento, trocas de tela
  { f: em("demonstracao", 0), som: "whoosh", volume: 0.4 },
  ...[76, 112, 146, 174, 206, 226].map((f) => ({ f: em("demonstracao", f), som: "clique", volume: 0.35, dur: 12 })),
  { f: em("demonstracao", 232), som: "sucesso", volume: 0.3, dur: 40 },
  { f: em("demonstracao", 258), som: "whoosh", volume: 0.4 },
  ...[334, 384, 440, 480, 536].map((f) => ({ f: em("demonstracao", f), som: "deslize", volume: 0.25, dur: 30 })),
  { f: em("demonstracao", 468), som: "clique", volume: 0.35, dur: 12 },
  // cena 4
  { f: em("beneficios", 0), som: "whoosh", volume: 0.4 },
  ...[52, 92, 158, 214].map((f) => ({ f: em("beneficios", f), som: "pop", volume: 0.25, dur: 20 })),
  // cena 5: subida e entrada do nome
  { f: em("encerramento", 96), som: "subida", volume: 0.3, dur: 50 },
  { f: em("encerramento", 136), som: "impacto", volume: 0.45, dur: 120 },
];
