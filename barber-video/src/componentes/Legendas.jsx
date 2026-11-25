// Legendas da narração: a frase aparece embaixo e cada palavra "acende" quando é falada.
// Os tempos vêm de src/legendas.json (gerado junto com a narração).
import { AbsoluteFill, useCurrentFrame, useVideoConfig, spring } from "remotion";
import legendas from "../legendas.json";
import { CENAS, COR, FALAS, FONTE, RAIO_BOTAO } from "../tema";
import { NARRACAO_FORMATO } from "../sons";

/** Divide as palavras em frases curtas (até 6 palavras, ou quando a voz faz pausa). */
function blocos(palavras) {
  const out = [];
  let atual = [];
  palavras.forEach((w, i) => {
    const anterior = palavras[i - 1];
    const pausa = anterior && w.t - (anterior.t + anterior.d) > 0.28;
    if (atual.length && (atual.length >= 6 || pausa)) { out.push(atual); atual = []; }
    atual.push(w);
  });
  if (atual.length) out.push(atual);
  return out;
}

const TODOS = FALAS.flatMap((f) => {
  const inicio = CENAS[f.cena].inicio + f.em;
  return blocos(legendas[f.arquivo] || []).map((b) => ({
    palavras: b.map((w) => ({ ...w, f: inicio + Math.round(w.t * 30) })),
    de: inicio + Math.round(b[0].t * 30),
    ate: inicio + Math.round((b[b.length - 1].t + b[b.length - 1].d) * 30) + 8,
  }));
});

export function Legendas() {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const bloco = TODOS.find((b) => frame >= b.de - 2 && frame <= b.ate);
  if (!bloco) return null;
  const entra = spring({ frame: frame - bloco.de + 2, fps, config: { damping: 18, stiffness: 200, mass: 0.6 } });
  return (
    <AbsoluteFill style={{ justifyContent: "flex-end", alignItems: "center", paddingBottom: 120, pointerEvents: "none", zIndex: 200 }}>
      <div
        style={{
          maxWidth: 920, padding: "20px 34px", borderRadius: 36, background: "rgba(10,10,10,0.82)",
          backdropFilter: "blur(10px)", boxShadow: "0 20px 50px rgba(0,0,0,0.25)",
          transform: `translateY(${(1 - entra) * 24}px) scale(${0.94 + entra * 0.06})`, opacity: entra,
          fontFamily: FONTE.texto, fontSize: 40, fontWeight: 700, lineHeight: 1.3, textAlign: "center", letterSpacing: "-0.01em", wordSpacing: "0.14em",
        }}
      >
        {bloco.palavras.map((w, i) => {
          const dita = frame >= w.f;
          const agora = frame >= w.f && frame < w.f + Math.max(6, Math.round(w.d * 30));
          return (
            <span key={i}>
              <span style={{ display: "inline-block", color: dita ? COR.branco : "rgba(255,255,255,0.38)", transform: `scale(${agora ? 1.06 : 1})` }}>{w.p}</span>
              {i < bloco.palavras.length - 1 ? " " : ""}
            </span>
          );
        })}
      </div>
    </AbsoluteFill>
  );
}

/** Quadro em que cada fala começa (para o áudio). */
export const INICIO_FALAS = FALAS.map((f) => ({ arquivo: `narracao/${f.arquivo}.${NARRACAO_FORMATO}`, f: CENAS[f.cena].inicio + f.em }));

/** Ajuda para posicionar coisas na fala: quadro (dentro da cena) em que uma palavra é dita. */
export function quadroDaPalavra(arquivo, palavra, ocorrencia = 1, emCena = 0) {
  let n = 0;
  for (const w of legendas[arquivo] || []) {
    if (w.p.toLowerCase() === palavra.toLowerCase() && ++n === ocorrencia) return emCena + Math.round(w.t * 30);
  }
  return null;
}
