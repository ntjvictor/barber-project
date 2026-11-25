// CENA 1 — O PROBLEMA (~13,5 s): notificações se amontoando, a rotina saindo do controle.
import { AbsoluteFill, interpolate, spring, useCurrentFrame, useVideoConfig } from "remotion";
import { COR, FONTE, RAIO } from "../tema";
import { EASE_IN_OUT, Fundo, Titulo, mover } from "../componentes/base";

// Notificações (estilo das notificações do celular: cantos arredondados, ícone, título e texto)
const CARTOES = [
  { x: 50, y: 150, r: -5, f: 6, icone: "💬", app: "Mensagens · agora", txt: "Tem horário às 15h?" },
  { x: 540, y: 250, r: 5, f: 22, icone: "📅", app: "Agenda", txt: "Conflito: 2 clientes às 15h", escuro: true },
  { x: 70, y: 470, r: 4, f: 38, icone: "💸", app: "Pagamento", txt: "Pendente · R$ 70,00" },
  { x: 560, y: 520, r: -6, f: 54, icone: "✂️", app: "Equipe", txt: "Comissão do mês?", escuro: true },
  { x: 40, y: 1300, r: 5, f: 70, icone: "🧾", app: "Caixa do dia", txt: "R$ ??? — não bateu" },
  { x: 560, y: 1230, r: -4, f: 86, icone: "📵", app: "Cliente", txt: "Desmarcou em cima da hora", escuro: true },
  { x: 100, y: 1480, r: -3, f: 102, icone: "💬", app: "Mensagens · 12 não lidas", txt: "Oi, ainda tem vaga?", escuro: true },
  { x: 580, y: 1440, r: 6, f: 118, icone: "📒", app: "Caderno", txt: "Horários rabiscados…", risco: true },
  { x: 300, y: 70, r: 3, f: 140, icone: "⏰", app: "Lembrete", txt: "Pagar o fornecedor!" },
  { x: 330, y: 1600, r: -5, f: 160, icone: "📅", app: "Agenda", txt: "Quem atende o João?" },
  { x: 610, y: 60, r: -3, f: 190, icone: "⚠️", app: "Estoque", txt: "Pomada acabou", escuro: true },
  { x: 20, y: 640, r: 6, f: 220, icone: "💬", app: "Mensagens", txt: "Posso pagar no Pix?" },
];

function Cartao({ c, colapso }) {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const p = spring({ frame: frame - c.f, fps, config: { damping: 12, stiffness: 170, mass: 0.6 } });
  const tremor = Math.sin((frame + c.f * 7) / 2.3) * 2 + Math.cos((frame + c.f) / 3.1) * 1.4;
  const x = interpolate(colapso, [0, 1], [c.x, 540 - 220]);
  const y = interpolate(colapso, [0, 1], [c.y, 960 - 70]);
  return (
    <div
      style={{
        position: "absolute", left: x, top: y, width: 440, display: "flex", gap: 20, alignItems: "center",
        transform: `rotate(${c.r + tremor * 0.4}deg) translate(${tremor}px, ${(1 - p) * -90}px) scale(${(0.75 + p * 0.25) * (1 - colapso * 0.85)})`,
        opacity: Math.min(1, p * 1.5) * (1 - colapso),
        background: c.escuro ? "rgba(40,40,40,0.92)" : "rgba(239,238,234,0.96)", color: c.escuro ? COR.branco : COR.preto,
        borderRadius: RAIO, padding: "22px 24px", boxShadow: "0 30px 70px rgba(0,0,0,0.5)",
        border: c.escuro ? "1px solid rgba(255,255,255,0.08)" : "none",
      }}
    >
      <span style={{ flexShrink: 0, width: 64, height: 64, borderRadius: 18, display: "grid", placeItems: "center", fontSize: 34, background: c.escuro ? "rgba(255,255,255,0.1)" : COR.branco }}>
        {c.icone}
      </span>
      <div style={{ minWidth: 0 }}>
        <div style={{ fontFamily: FONTE.texto, fontWeight: 600, fontSize: 20, color: c.escuro ? COR.cinza300 : COR.cinza500 }}>{c.app}</div>
        <div style={{ marginTop: 4, fontFamily: FONTE.texto, fontWeight: 700, fontSize: 28, lineHeight: 1.2, letterSpacing: "-0.01em", textDecoration: c.risco ? "line-through" : "none" }}>
          {c.txt}
        </div>
      </div>
    </div>
  );
}

// Frases na tela, no ritmo da narração
const FRASES = [
  { de: 14, ate: 100, linhas: ["Muitos", "*detalhes.*"] },
  { de: 112, ate: 212, linhas: ["Agendamentos", "*desorganizados?*"] },
  { de: 222, ate: 302, linhas: ["Dificuldade no", "controle", "*financeiro?*"] },
  { de: 312, ate: 384, linhas: ["Gestão de", "atendimentos", "*complicada?*"] },
];

export function Cena1Problema() {
  const frame = useCurrentFrame();
  const colapso = mover(frame, [384, 404], [0, 1], EASE_IN_OUT);
  const forca = interpolate(frame, [0, 360], [0.4, 3], { extrapolateRight: "clamp" }) * (1 - colapso);
  const sx = Math.sin(frame * 1.7) * forca, sy = Math.cos(frame * 1.3) * forca;
  const zoom = interpolate(frame, [0, 400], [1.08, 1]);

  return (
    <AbsoluteFill>
      <Fundo tema="escuro" foto intensidade={1.4} />
      <AbsoluteFill style={{ transform: `translate(${sx}px, ${sy}px) scale(${zoom})` }}>
        {CARTOES.map((c, i) => <Cartao key={i} c={c} colapso={colapso} />)}
      </AbsoluteFill>
      <AbsoluteFill style={{ background: "radial-gradient(52% 26% at 50% 50%, rgba(10,10,10,0.95) 0%, rgba(10,10,10,0.6) 60%, transparent 100%)" }} />
      <AbsoluteFill style={{ alignItems: "center", justifyContent: "center", transform: `translate(${sx * 0.5}px, ${sy * 0.5}px)` }}>
        {FRASES.map((fr, i) =>
          frame >= fr.de - 2 && frame < fr.ate + 14 ? (
            <div key={i} style={{ position: "absolute" }}>
              <Titulo linhas={fr.linhas} inicio={fr.de} saida={fr.ate} tamanho={104} />
            </div>
          ) : null,
        )}
      </AbsoluteFill>
    </AbsoluteFill>
  );
}
