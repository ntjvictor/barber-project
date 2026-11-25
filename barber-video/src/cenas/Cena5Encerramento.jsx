// CENA 5 — ENCERRAMENTO (~11 s): a interface se afasta e entra o nome "Barber Clube".
import { AbsoluteFill, spring, useCurrentFrame, useVideoConfig } from "remotion";
import { COR, FONTE, RAIO_BOTAO } from "../tema";
import { MARCA } from "../marca";
import { EASE, EASE_IN_OUT, Fundo, Navegador, Titulo, mover, useMola } from "../componentes/base";

/** Nome escrito letra por letra, com um brilho passando por cima. */
function NomeAnimado({ texto, inicio }) {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const brilho = mover(frame, [inicio + 24, inicio + 60], [-30, 130], EASE_IN_OUT);
  return (
    <div style={{ position: "relative", fontFamily: FONTE.titulo, fontWeight: 800, fontSize: 150, letterSpacing: "-0.05em", color: COR.branco, lineHeight: 1, whiteSpace: "nowrap" }}>
      {texto.split("").map((letra, i) => {
        const p = spring({ frame: frame - inicio - i * 2, fps, config: { damping: 14, stiffness: 160, mass: 0.6 } });
        return (
          <span key={i} style={{ display: "inline-block", transform: `translateY(${(1 - p) * 80}px) scale(${0.6 + p * 0.4})`, opacity: Math.min(1, p * 1.4), filter: `blur(${(1 - p) * 8}px)`, minWidth: letra === " " ? "0.28em" : undefined }}>
            {letra}
          </span>
        );
      })}
      <div style={{ position: "absolute", inset: "-10% 0", background: `linear-gradient(100deg, transparent ${brilho - 12}%, rgba(255,255,255,0.55) ${brilho}%, transparent ${brilho + 12}%)`, mixBlendMode: "overlay", pointerEvents: "none" }} />
    </div>
  );
}

export function Cena5Encerramento() {
  const frame = useCurrentFrame();
  const afasta = mover(frame, [0, 64], [0, 1], EASE_IN_OUT);
  const escurece = mover(frame, [0, 40], [0, 1], EASE_IN_OUT);
  const tituloSai = mover(frame, [122, 138], [0, 1], EASE_IN_OUT);
  const linha = mover(frame, [176, 210], [0, 1], EASE);
  const slogan = mover(frame, [184, 204], [0, 1], EASE);
  const cta = useMola(208, { amortecimento: 14, rigidez: 140, massa: 0.8 });
  const raios = mover(frame, [140, 200], [0, 1], EASE);

  return (
    <AbsoluteFill>
      <Fundo tema="claro" />
      <AbsoluteFill style={{ opacity: escurece }}>
        <Fundo tema="escuro" foto intensidade={0.6} />
      </AbsoluteFill>

      <AbsoluteFill style={{ alignItems: "center", justifyContent: "center", opacity: 1 - afasta }}>
        <div style={{ transform: `perspective(2000px) rotateX(${afasta * 22}deg) scale(${1 - afasta * 0.6}) translateY(${afasta * 220}px)`, filter: `blur(${afasta * 8}px)` }}>
          <Navegador src="pc-inicio" largura={980} />
        </div>
      </AbsoluteFill>

      <AbsoluteFill style={{ alignItems: "center", justifyContent: "center", opacity: 1 - tituloSai, transform: `translateY(${-tituloSai * 60}px)` }}>
        <Titulo linhas={["Sua barbearia", "em um", "*novo nível.*"]} inicio={20} tamanho={112} cor={COR.branco} corDestaque={COR.cinza300} intervalo={5} />
      </AbsoluteFill>

      {/* luz suave atrás do nome */}
      <AbsoluteFill style={{ background: `radial-gradient(40% 18% at 50% 44%, rgba(239,238,234,${0.16 * raios}) 0%, transparent 70%)` }} />

      {frame >= 132 && (
        <AbsoluteFill style={{ alignItems: "center", justifyContent: "center", flexDirection: "column", gap: 34, paddingBottom: 140 }}>
          <NomeAnimado texto={MARCA.nome} inicio={136} />
          <div style={{ width: 420 * linha, height: 2, borderRadius: 2, background: "rgba(239,238,234,0.35)" }} />
          <div style={{ opacity: slogan, transform: `translateY(${(1 - slogan) * 20}px)`, fontFamily: FONTE.texto, fontWeight: 300, fontStyle: "italic", fontSize: 44, color: COR.cinza300 }}>
            {MARCA.slogan}
          </div>
          <div
            style={{
              marginTop: 24, transform: `scale(${0.8 + cta * 0.2})`, opacity: Math.min(1, cta * 1.3),
              padding: "30px 60px", background: COR.fundo, color: COR.preto, borderRadius: RAIO_BOTAO,
              fontFamily: FONTE.texto, fontWeight: 800, fontSize: 34, letterSpacing: "-0.01em",
              boxShadow: `0 0 ${40 + Math.sin(frame / 8) * 15}px rgba(239,238,234,0.25)`,
            }}
          >
            {MARCA.chamada} →
          </div>
        </AbsoluteFill>
      )}
    </AbsoluteFill>
  );
}
