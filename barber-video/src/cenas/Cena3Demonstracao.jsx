// CENA 3 — DEMONSTRAÇÃO (~21 s): as telas REAIS, uma função por vez, no ritmo da narração.
//   Lado do cliente (celular): conta → serviço → dia → horário → pagamento
//   Lado do dono (painel):     visão geral → agenda do barbeiro → planos → despesas → equipe → financeiro
import { AbsoluteFill, interpolate, useCurrentFrame } from "remotion";
import { COR, FONTE } from "../tema";
import {
  Balao, CEL_ALTURA, CEL_LARGURA, Camera, Celular, Cursor, EASE, EASE_IN_OUT, Etiqueta, Fundo, Moldura,
  NAV_BARRA, NAV_H, NAV_L, NAV_TELA, Navegador, Rotulo, Titulo, mover, useMola,
} from "../componentes/base";

// ------------------------------------------------------------------ cabeçalho de cada passo
const PASSOS = [
  { de: 36, ate: 185, n: "01", rot: "Para o cliente", titulo: ["Agendamentos", "*online.*"] },
  { de: 185, ate: 262, n: "02", rot: "Para o cliente", titulo: ["Pagamentos", "*integrados.*"] },
  { de: 300, ate: 335, n: "03", rot: "Para você", titulo: ["Seu painel", "*completo.*"] },
  { de: 335, ate: 385, n: "04", rot: "Para você", titulo: ["Agenda individual", "*do barbeiro.*"] },
  { de: 385, ate: 440, n: "05", rot: "Para você", titulo: ["Planos", "*personalizados.*"] },
  { de: 440, ate: 480, n: "06", rot: "Para você", titulo: ["Controle de", "*despesas.*"] },
  { de: 480, ate: 624, n: "07", rot: "Para você", titulo: ["Relatórios", "*financeiros.*"] },
];

function Cabecalho() {
  const frame = useCurrentFrame();
  const passo = PASSOS.find((p) => frame >= p.de && frame < p.ate);
  if (!passo) return null;
  return (
    <AbsoluteFill style={{ alignItems: "center", paddingTop: 120, zIndex: 20 }}>
      <div key={passo.n} style={{ display: "flex", flexDirection: "column", alignItems: "center", gap: 22 }}>
        <Rotulo inicio={passo.de} numero={passo.n}>{passo.rot}</Rotulo>
        <Titulo linhas={passo.titulo} inicio={passo.de + 3} saida={passo.ate - 12} tamanho={78} cor={COR.preto} corDestaque={COR.cinza500} />
      </div>
    </AbsoluteFill>
  );
}

// ------------------------------------------------------------------ cartão de passagem entre os lados
function Passagem({ de, ate, icone, pequeno, grande, texto }) {
  const frame = useCurrentFrame();
  if (frame < de || frame > ate) return null;
  const entra = mover(frame, [de, de + 14], [0, 1], EASE);
  const sai = mover(frame, [ate - 12, ate], [0, 1], EASE_IN_OUT);
  return (
    <AbsoluteFill style={{ alignItems: "center", justifyContent: "center", zIndex: 80 }}>
      <AbsoluteFill style={{ background: COR.preto, opacity: entra * (1 - sai) * 0.94 }} />
      <div style={{ textAlign: "center", transform: `scale(${0.85 + entra * 0.15 - sai * 0.1})`, opacity: entra * (1 - sai) }}>
        <div style={{ width: 150, height: 150, margin: "0 auto 40px", borderRadius: "50%", background: COR.fundo, display: "grid", placeItems: "center", fontSize: 72, transform: `rotate(${(1 - entra) * -30}deg)` }}>
          {icone}
        </div>
        <div style={{ fontFamily: FONTE.texto, fontWeight: 300, fontStyle: "italic", fontSize: 54, color: COR.cinza300 }}>{pequeno}</div>
        <div style={{ fontFamily: FONTE.titulo, fontWeight: 800, fontSize: 130, letterSpacing: "-0.04em", color: COR.branco, lineHeight: 1 }}>{grande}</div>
        <div style={{ marginTop: 26, fontFamily: FONTE.texto, fontWeight: 500, fontSize: 32, color: COR.cinza300 }}>{texto}</div>
      </div>
    </AbsoluteFill>
  );
}

// ------------------------------------------------------------------ utilitários de câmera
function valorCamera(chaves, frame, campo, padrao) {
  return interpolate(frame, chaves.map((k) => k.f), chaves.map((k) => k[campo] ?? padrao), {
    easing: EASE_IN_OUT, extrapolateLeft: "clamp", extrapolateRight: "clamp",
  });
}
/** Converte um ponto dentro do objeto filmado (lx, ly; objeto de w × h) para a posição na tela do vídeo. */
function naTela(chaves, frame, lx, ly, w, h) {
  const s = valorCamera(chaves, frame, "s", 1);
  return { x: 540 + valorCamera(chaves, frame, "x", 0) + s * (lx - w / 2), y: 960 + valorCamera(chaves, frame, "y", 0) + s * (ly - h / 2) };
}

// ------------------------------------------------------------------ LADO DO CLIENTE (celular)
const BORDA = 22;
const CEL_W = CEL_LARGURA + BORDA * 2, CEL_H = CEL_ALTURA + BORDA * 2;
const P = (fx, fy) => ({ x: fx * CEL_LARGURA, y: fy * CEL_ALTURA });
const CAM_CEL = [
  { f: 30, y: 120, s: 0.72 }, { f: 80, y: 100, s: 0.75 }, { f: 125, y: 110, s: 0.74 },
  { f: 185, y: 100, s: 0.75 }, { f: 240, y: 90, s: 0.77 },
];

/** Efeito de digitação: uma faixa da cor do fundo do formulário recua e revela o texto. */
function Digitando({ linhas, inicio }) {
  const frame = useCurrentFrame();
  return linhas.map((fy, i) => {
    const p = mover(frame, [inicio + i * 7, inicio + i * 7 + 10], [0, 1]);
    if (p >= 1) return null;
    return <div key={i} style={{ position: "absolute", left: CEL_LARGURA * (0.035 + 0.6 * p), width: CEL_LARGURA * 0.6 * (1 - p) + 4, top: CEL_ALTURA * (fy - 0.016), height: CEL_ALTURA * 0.032, background: COR.preto }} />;
  });
}

function LadoCliente() {
  const frame = useCurrentFrame();
  const entra = useMola(30, { amortecimento: 22, rigidez: 90 });
  const troca = (i, d = 12) => mover(frame, [i, i + d], [0, 1], EASE_IN_OUT);
  const t1 = troca(84), t2 = troca(124), t3 = troca(156), t4 = troca(186);
  const telas = [
    { src: "cel-criar-conta", x: -t1 * 100 },
    { src: "cel-agendar-servico", x: (1 - t1) * 100, y: -t2 * 100 },
    { src: "cel-agendar-dia", y: (1 - t2) * 100 - t3 * 100 },
    { src: "cel-agendar-horario", y: (1 - t3) * 100 - t4 * 100 },
    { src: "cel-agendar-resumo", y: (1 - t4) * 100 },
  ];
  const sai = mover(frame, [252, 278], [0, 1], EASE_IN_OUT);
  const conta = P(0.5, 0.824), servico = P(0.45, 0.59), dia = P(0.61, 0.31), hora = P(0.16, 0.286), pix = P(0.42, 0.672), pagar = P(0.5, 0.9);

  return (
    <>
      <Camera chaves={CAM_CEL} desfoque={false}>
        <div style={{ transform: `translateY(${(1 - entra) * 1300}px) translateX(${-sai * 1000}px) rotate(${-sai * 12}deg)`, opacity: 1 - sai }}>
          <Celular telas={telas}>
            <Digitando linhas={[0.252, 0.353, 0.454, 0.563, 0.665]} inicio={40} />
            <Cursor
              aparece={42}
              caminho={[
                { f: 42, x: CEL_LARGURA * 0.85, y: CEL_ALTURA * 0.98 }, { f: 72, ...conta }, { f: 88, ...conta },
                { f: 108, ...servico }, { f: 128, ...servico }, { f: 142, ...dia }, { f: 160, ...dia }, { f: 170, ...hora },
                { f: 190, ...hora }, { f: 202, ...pix }, { f: 214, ...pix }, { f: 224, ...pagar },
              ]}
              cliques={[76, 112, 146, 174, 206, 226]}
            />
            <Moldura x={40} y={servico.y - 85} w={CEL_LARGURA - 80} h={170} inicio={110} fim={124} raio={18} />
            <Moldura x={dia.x - 82} y={dia.y - 85} w={164} h={170} inicio={144} fim={156} raio={18} />
            <Moldura x={hora.x - 85} y={hora.y - 50} w={170} h={100} inicio={172} fim={186} raio={18} />
            {frame >= 228 && <div style={{ position: "absolute", inset: 0, background: `rgba(10,10,10,${mover(frame, [228, 238], [0, 0.6])})` }} />}
          </Celular>
        </div>
      </Camera>

      {/* parte do cliente: sem balões explicativos (só a tela, o cursor e os destaques) */}
      {frame >= 230 && sai < 1 && (
        <div style={{ opacity: 1 - sai }}>
          <Etiqueta inicio={232} x={200} y={900} invertida tamanho={38} check>Pagamento confirmado</Etiqueta>
        </div>
      )}
    </>
  );
}

// ------------------------------------------------------------------ LADO DO DONO (painel)
function foco(f, nx, ny, s, baseY = 90) {
  return { f, s, x: -(nx * NAV_L - NAV_L / 2) * s, y: baseY - (NAV_BARRA + ny * NAV_TELA - NAV_H / 2) * s };
}
const CAM_PC = [
  foco(292, 0.5, 0.5, 0.92), foco(310, 0.55, 0.35, 1.25), foco(334, 0.6, 0.36, 1.35),        // visão geral
  foco(346, 0.62, 0.45, 1.3), foco(366, 0.72, 0.38, 1.55), foco(384, 0.66, 0.6, 1.5),       // agenda
  foco(396, 0.5, 0.45, 1.1), foco(414, 0.82, 0.4, 1.55), foco(438, 0.82, 0.62, 1.6),        // planos
  foco(450, 0.55, 0.42, 1.4), foco(466, 0.45, 0.5, 1.6), foco(480, 0.8, 0.66, 1.75),        // despesas
  foco(492, 0.6, 0.3, 1.35, 60), foco(532, 0.6, 0.32, 1.45, 60),                              // equipe
  foco(548, 0.6, 0.56, 1.2), foco(590, 0.78, 0.68, 1.75), foco(624, 0.78, 0.68, 1.8),       // financeiro
];
const pt = (nx, ny) => ({ x: nx * NAV_L, y: ny * NAV_TELA });

function LadoDono() {
  const frame = useCurrentFrame();
  const entra = mover(frame, [286, 318], [0, 1], EASE);
  const vis = (de, ate, dur = 10) => Math.min(mover(frame, [de, de + dur], [0, 1]), 1 - mover(frame, [ate - dur, ate], [0, 1]));
  const camadas = [
    { src: "pc-inicio", opacidade: vis(280, 342) },
    { src: "pc-agenda", opacidade: vis(334, 366) },
    { src: "pc-agenda-barbeiro", opacidade: vis(358, 392) },
    { src: "pc-planos", opacidade: vis(384, 412) },
    { src: "pc-planos-novo", opacidade: vis(404, 448) },
    { src: "pc-despesas", opacidade: vis(440, 488) },
    { src: "pc-financeiro-equipe", opacidade: vis(480, 545) },
    { src: "pc-financeiro-ano", opacidade: vis(536, 700) },
  ];
  const barras = mover(frame, [494, 526], [1, 0], EASE_IN_OUT);
  const alvo = (nx, ny) => naTela(CAM_PC, frame, nx * NAV_L, NAV_BARRA + ny * NAV_TELA, NAV_L, NAV_H);

  return (
    <>
      <Camera chaves={CAM_PC}>
        <div style={{ opacity: entra, transform: `translateY(${(1 - entra) * 600}px) perspective(2200px) rotateX(${(1 - entra) * 30}deg)` }}>
          <Navegador camadas={camadas}>
            <Moldura x={pt(0.835, 0.33).x} y={pt(0.835, 0.33).y} w={NAV_L * 0.12} h={NAV_TELA * 0.045} inicio={362} fim={380} espessura={3} raio={14} />
            <Cursor aparece={452} some={482} escala={0.85}
              caminho={[{ f: 452, ...pt(0.6, 0.62) }, { f: 466, ...pt(0.29, 0.52) }, { f: 476, ...pt(0.29, 0.52) }]} cliques={[468]} />
            <Moldura x={pt(0.815, 0.64).x} y={pt(0.815, 0.64).y} w={NAV_L * 0.145} h={NAV_TELA * 0.075} inicio={468} fim={478} espessura={3} raio={14} />
            {frame >= 480 && frame < 545 && (
              <>
                <div style={{ position: "absolute", left: NAV_L * (0.25 + 0.68 * (1 - barras)), width: NAV_L * 0.69 * barras, top: NAV_TELA * 0.192, height: NAV_TELA * 0.018, background: COR.branco }} />
                <div style={{ position: "absolute", left: NAV_L * (0.25 + 0.68 * (1 - barras)), width: NAV_L * 0.69 * barras, top: NAV_TELA * 0.306, height: NAV_TELA * 0.018, background: COR.branco }} />
              </>
            )}
            <Moldura x={pt(0.725, 0.63).x} y={pt(0.725, 0.63).y} w={NAV_L * 0.205} h={NAV_TELA * 0.14} inicio={578} espessura={3} raio={16} />
          </Navegador>
        </div>
      </Camera>

      <Balao inicio={312} fim={334} x={40} y={1300} alvoX={alvo(0.63, 0.34).x} alvoY={alvo(0.63, 0.34).y} titulo="Visão geral" texto="Clientes, serviços e equipe num só lugar." />
      <Balao inicio={366} fim={378} x={40} y={1320} alvoX={alvo(0.89, 0.35).x} alvoY={alvo(0.89, 0.35).y} titulo="Filtre por barbeiro" texto="Cada um vê a própria agenda." />
      <Balao inicio={414} fim={432} x={40} y={1300} alvoX={alvo(0.75, 0.26).x} alvoY={alvo(0.75, 0.26).y} titulo="Monte seus planos" texto="Preço, serviços e limite por mês." />
      <Balao inicio={466} fim={474} x={40} y={1320} alvoX={alvo(0.88, 0.68).x} alvoY={alvo(0.88, 0.68).y} titulo="Cada gasto somado" texto="Luz, aluguel, produtos…" />
      <Balao inicio={500} fim={532} x={560} y={1320} alvoX={alvo(0.9, 0.2).x} alvoY={alvo(0.9, 0.2).y} titulo="Por barbeiro" texto="Faturamento, atendimentos e comissão." largura={460} />
      <Balao inicio={584} x={40} y={1330} alvoX={alvo(0.8, 0.7).x} alvoY={alvo(0.8, 0.7).y} titulo="Lucro da barbearia" texto="Faturamento − despesas − comissões." largura={480} />
    </>
  );
}

export function Cena3Demonstracao() {
  const frame = useCurrentFrame();
  return (
    <AbsoluteFill>
      <Fundo tema="claro" />
      {frame < 285 && <LadoCliente />}
      {frame >= 280 && <LadoDono />}
      <AbsoluteFill style={{ background: `linear-gradient(180deg, ${COR.fundo} 0%, ${COR.fundo} 20%, rgba(239,238,234,0) 26%)`, zIndex: 10, pointerEvents: "none" }} />
      <Cabecalho />
      <Passagem de={0} ate={40} icone="📱" pequeno="do lado do" grande="cliente" texto="tudo pelo celular" />
      <Passagem de={258} ate={304} icone="✂️" pequeno="do lado do" grande="dono" texto="tudo no seu painel" />
    </AbsoluteFill>
  );
}
