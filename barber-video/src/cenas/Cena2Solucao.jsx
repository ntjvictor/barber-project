// CENA 2 — A SOLUÇÃO (~10 s): do caos para uma composição limpa; o site da barbearia no celular.
import { AbsoluteFill, useCurrentFrame } from "remotion";
import { COR } from "../tema";
import { Camera, Celular, EASE_IN_OUT, Etiqueta, Fundo, Rotulo, Titulo, mover, useMola } from "../componentes/base";

export function Cena2Solucao() {
  const frame = useCurrentFrame();
  const raio = mover(frame, [0, 24], [0, 140], EASE_IN_OUT);
  const sobe = useMola(18, { amortecimento: 24, rigidez: 80, massa: 1 });
  const rola = mover(frame, [176, 206], [0, 1], EASE_IN_OUT);
  const giro = Math.sin(frame / 40) * 2.5;

  return (
    <AbsoluteFill style={{ background: COR.preto }}>
      <AbsoluteFill style={{ clipPath: `circle(${raio}% at 50% 55%)` }}>
        <Fundo tema="claro" />

        <AbsoluteFill style={{ alignItems: "center", paddingTop: 140, zIndex: 10 }}>
          <Rotulo inicio={12} icone="✦">Apresentamos</Rotulo>
          <div style={{ position: "absolute", top: 240 }}>
            {frame < 186 && (
              <Titulo linhas={["Seu negócio.", "Sua marca.", "*Seu site.*"]} inicio={20} saida={172} tamanho={92} cor={COR.preto} corDestaque={COR.cinza500} intervalo={5} />
            )}
            {frame >= 184 && (
              <Titulo linhas={["Elegância.", "Modernidade.", "*Praticidade.*"]} inicio={186} tamanho={92} cor={COR.preto} corDestaque={COR.cinza500} intervalo={7} />
            )}
          </div>
        </AbsoluteFill>

        <Camera chaves={[{ f: 0, y: 330, s: 0.7 }, { f: 160, y: 300, s: 0.72 }, { f: 312, y: 280, s: 0.75 }]} desfoque={false}>
          <div style={{ transform: `translateY(${(1 - sobe) * 1400}px) perspective(2000px) rotateY(${giro}deg) rotateX(${(1 - sobe) * 25}deg)` }}>
            <Celular telas={[{ src: "cel-home", y: -rola * 100 }, { src: "cel-home-servicos", y: (1 - rola) * 100 }]} />
          </div>
        </Camera>

        {/* o que o site traz, em etiquetas que flutuam ao redor do celular */}
        <Etiqueta inicio={96} x={40} y={1010} invertida tamanho={28} check>Sua identidade</Etiqueta>
        <Etiqueta inicio={120} x={620} y={1160} tamanho={28} check>Agenda 24h</Etiqueta>
        <Etiqueta inicio={144} x={70} y={1400} tamanho={28} check>Pix e cartão</Etiqueta>
      </AbsoluteFill>
    </AbsoluteFill>
  );
}
