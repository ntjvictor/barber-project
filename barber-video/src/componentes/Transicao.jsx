// Transição entre cenas: blocos retos (como os botões do site) varrem a tela e escondem o corte.
import { AbsoluteFill, useCurrentFrame } from "remotion";
import { COR } from "../tema";
import { EASE_IN_OUT, mover } from "./base";

/** Dura 24 quadros; o corte de cena acontece no quadro 12 (tela coberta). */
export function Transicao({ cores = [COR.preto, COR.cinza700, COR.fundo], direcao = 1 }) {
  const frame = useCurrentFrame();
  const faixas = [0, 1, 2, 3, 4];
  return (
    <AbsoluteFill style={{ pointerEvents: "none", zIndex: 100 }}>
      {faixas.map((i) => {
        const atraso = i * 1.5;
        const entra = mover(frame, [atraso, 12 + atraso * 0.3], [-110, 0], EASE_IN_OUT);
        const sai = mover(frame, [12 + atraso * 0.6, 24], [0, 110], EASE_IN_OUT);
        const x = (frame < 12 + atraso * 0.6 ? entra : sai) * direcao;
        return (
          <div
            key={i}
            style={{
              position: "absolute", left: 0, right: 0, top: `${i * 20}%`, height: "20.5%",
              background: cores[i % cores.length], transform: `translateX(${x}%)`,
            }}
          />
        );
      })}
    </AbsoluteFill>
  );
}
