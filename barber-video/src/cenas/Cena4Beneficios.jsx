// CENA 4 — BENEFÍCIOS (~11,5 s): tudo organizado — o painel e a agenda flutuando, com os números reais.
import { AbsoluteFill, useCurrentFrame } from "remotion";
import { COR, FONTE, RAIO, TRACKING } from "../tema";
import { Celular, Contador, EASE_IN_OUT, Fundo, Navegador, Titulo, mover, useMola } from "../componentes/base";

// cada frase entra quando a narração fala a palavra
const LINHAS = [
  { inicio: 38, txt: "Mais *controle.*" },
  { inicio: 148, txt: "Mais *organização.*" },
  { inicio: 205, txt: "Mais *tranquilidade.*" },
];

function Indicador({ inicio, x, y, rotulo, icone, children, escuro = false }) {
  const frame = useCurrentFrame();
  const p = useMola(inicio, { amortecimento: 13, rigidez: 150, massa: 0.7 });
  const flutua = Math.sin((frame - inicio) / 18) * 8;
  return (
    <div
      style={{
        position: "absolute", left: x, top: y, transform: `translateY(${(1 - p) * 60 + flutua}px) scale(${0.7 + p * 0.3})`,
        opacity: Math.min(1, p * 1.4), background: escuro ? COR.preto : COR.branco, color: escuro ? COR.branco : COR.preto,
        borderRadius: RAIO, padding: "24px 30px", boxShadow: "0 30px 70px rgba(0,0,0,0.18)", zIndex: 20,
        display: "flex", alignItems: "center", gap: 20,
      }}
    >
      <span style={{ width: 64, height: 64, borderRadius: 20, display: "grid", placeItems: "center", fontSize: 32, background: escuro ? "rgba(255,255,255,0.1)" : COR.fundo }}>{icone}</span>
      <div>
        <div style={{ fontFamily: FONTE.texto, fontWeight: 700, fontSize: 18, letterSpacing: TRACKING, textTransform: "uppercase", color: escuro ? COR.cinza300 : COR.cinza500 }}>{rotulo}</div>
        <div style={{ marginTop: 4, fontFamily: FONTE.titulo, fontWeight: 800, fontSize: 52, lineHeight: 1, letterSpacing: "-0.03em" }}>{children}</div>
      </div>
    </div>
  );
}

export function Cena4Beneficios() {
  const frame = useCurrentFrame();
  const entra = useMola(4, { amortecimento: 24, rigidez: 80, massa: 1 });
  const giro = Math.sin(frame / 60) * 2;
  const cel = useMola(28, { amortecimento: 22, rigidez: 90 });
  const sai = mover(frame, [334, 348], [0, 1], EASE_IN_OUT);

  return (
    <AbsoluteFill>
      <Fundo tema="claro" />

      <AbsoluteFill style={{ paddingTop: 130, alignItems: "center", zIndex: 30 }}>
        {LINHAS.map((l, i) => {
          const ativo = frame >= l.inicio && (i === LINHAS.length - 1 || frame < LINHAS[i + 1].inicio);
          return frame >= l.inicio - 2 ? (
            <div key={i} style={{ opacity: ativo ? 1 : 0.3, marginBottom: -4 }}>
              <Titulo linhas={[l.txt]} inicio={l.inicio} tamanho={84} cor={COR.preto} corDestaque={COR.cinza500} largura={1000} />
            </div>
          ) : null;
        })}
      </AbsoluteFill>

      <AbsoluteFill style={{ alignItems: "center", justifyContent: "center", transform: `translateY(${240 + (1 - entra) * 600 + sai * -80}px)`, opacity: 1 - sai }}>
        <div style={{ transform: `perspective(2200px) rotateX(${12 - entra * 4}deg) rotateY(${-14 + giro}deg) rotateZ(-2deg) scale(${0.9 + entra * 0.06})` }}>
          <Navegador src="pc-financeiro-ano" largura={980} />
        </div>
      </AbsoluteFill>

      <AbsoluteFill style={{ alignItems: "flex-end", justifyContent: "flex-end", padding: "0 40px 210px 0", opacity: 1 - sai }}>
        <div style={{ transform: `translateY(${(1 - cel) * 900}px) rotate(${6 - giro}deg) scale(0.4)`, transformOrigin: "100% 100%" }}>
          <Celular telas={[{ src: "cel-agendar-resumo" }]} />
        </div>
      </AbsoluteFill>

      <div style={{ opacity: 1 - sai }}>
        <Indicador inicio={52} x={50} y={560} rotulo="Faturamento no ano" icone="📈">
          <Contador prefixo="R$ " ate={100450} inicio={56} duracao={50} />
        </Indicador>
        <Indicador inicio={92} x={560} y={700} rotulo="Lucro" icone="💰" escuro>
          <Contador prefixo="R$ " ate={38651} inicio={96} duracao={50} />
        </Indicador>
        <Indicador inicio={158} x={60} y={1380} rotulo="Atendimentos" icone="✂️">
          <Contador ate={1744} inicio={162} duracao={44} />
        </Indicador>
        <Indicador inicio={214} x={110} y={1150} rotulo="Planos ativos" icone="⭐" escuro>
          <Contador ate={33} inicio={218} duracao={36} />
        </Indicador>
      </div>
    </AbsoluteFill>
  );
}
