// Peças visuais reutilizadas por todas as cenas.
import {
  AbsoluteFill, Easing, Img, interpolate, spring, staticFile, useCurrentFrame, useVideoConfig,
} from "remotion";
import { COR, FONTE, RAIO, RAIO_BOTAO, TRACKING } from "../tema";

export const EASE = Easing.bezier(0.2, 0, 0, 1);
export const EASE_IN_OUT = Easing.bezier(0.65, 0, 0.35, 1);

/** Interpolação suave, sem passar dos limites. */
export function mover(frame, [a, b], [de, para], easing = EASE) {
  return interpolate(frame, [a, b], [de, para], { easing, extrapolateLeft: "clamp", extrapolateRight: "clamp" });
}

/** Mola (entradas com "peso"). */
export function useMola(atraso = 0, { amortecimento = 200, massa = 0.9, rigidez = 120 } = {}) {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  return spring({ frame: frame - atraso, fps, config: { damping: amortecimento, mass: massa, stiffness: rigidez } });
}

// ---------------------------------------------------------------------------------
// Fundo: degradê que "respira" + partículas de luz + granulado
// ---------------------------------------------------------------------------------
export function Fundo({ tema = "escuro", foto = false, intensidade = 1, particulas = true }) {
  const frame = useCurrentFrame();
  const t = frame / 30;
  const escuro = tema === "escuro";
  const base = escuro ? COR.preto : COR.fundo;
  const m1 = escuro ? "rgba(58,58,58,0.75)" : "rgba(255,255,255,0.95)";
  const m2 = escuro ? "rgba(30,30,30,1)" : "rgba(214,212,207,0.95)";
  const m3 = escuro ? "rgba(239,238,234,0.07)" : "rgba(228,226,221,0.9)";
  const x1 = 28 + Math.sin(t * 0.35) * 20 * intensidade, y1 = 22 + Math.cos(t * 0.28) * 14 * intensidade;
  const x2 = 72 + Math.cos(t * 0.31) * 18 * intensidade, y2 = 80 + Math.sin(t * 0.24) * 12 * intensidade;
  const x3 = 50 + Math.sin(t * 0.2) * 25, y3 = 50 + Math.cos(t * 0.18) * 20;

  return (
    <AbsoluteFill style={{ backgroundColor: base, overflow: "hidden" }}>
      {foto && (
        <Img
          src={staticFile("marca/bannerhome.jpg")}
          style={{
            position: "absolute", inset: 0, width: "100%", height: "100%", objectFit: "cover",
            filter: "grayscale(1) contrast(1.1) brightness(0.85)", opacity: 0.2,
            transform: `scale(${1.15 + t * 0.006}) translateY(${-t * 4}px)`,
          }}
        />
      )}
      <AbsoluteFill
        style={{
          background: `radial-gradient(60% 42% at ${x1}% ${y1}%, ${m1} 0%, transparent 70%),
                       radial-gradient(55% 40% at ${x2}% ${y2}%, ${m2} 0%, transparent 70%),
                       radial-gradient(40% 30% at ${x3}% ${y3}%, ${m3} 0%, transparent 70%)`,
        }}
      />
      {particulas && <Particulas escuro={escuro} />}
      <Granulado escuro={escuro} />
    </AbsoluteFill>
  );
}

/** Pontinhos de luz subindo devagar (profundidade). */
function Particulas({ escuro, quantidade = 26 }) {
  const frame = useCurrentFrame();
  return (
    <AbsoluteFill style={{ pointerEvents: "none" }}>
      {Array.from({ length: quantidade }).map((_, i) => {
        const semente = ((i * 9301 + 49297) % 233280) / 233280;
        const x = (semente * 1080 + Math.sin(frame / 60 + i) * 30 + 1080) % 1080;
        const vel = 0.4 + ((i * 7) % 10) / 12;
        const y = 1960 - ((frame * vel + semente * 1960) % 2000);
        const tam = 3 + ((i * 13) % 9);
        return (
          <span
            key={i}
            style={{
              position: "absolute", left: x, top: y, width: tam, height: tam, borderRadius: "50%",
              background: escuro ? "rgba(239,238,234,0.5)" : "rgba(10,10,10,0.16)",
              filter: `blur(${tam > 8 ? 2 : 0.5}px)`, opacity: 0.25 + ((i * 3) % 7) / 12,
            }}
          />
        );
      })}
    </AbsoluteFill>
  );
}

function Granulado({ escuro }) {
  const frame = useCurrentFrame();
  return (
    <AbsoluteFill style={{ opacity: escuro ? 0.06 : 0.04, mixBlendMode: escuro ? "screen" : "multiply", pointerEvents: "none" }}>
      <svg width="100%" height="100%">
        <filter id={`grao${frame % 4}`}>
          <feTurbulence type="fractalNoise" baseFrequency="0.85" numOctaves="2" seed={frame % 4} />
          <feColorMatrix type="saturate" values="0" />
        </filter>
        <rect width="100%" height="100%" filter={`url(#grao${frame % 4})`} />
      </svg>
    </AbsoluteFill>
  );
}

// ---------------------------------------------------------------------------------
// Títulos: cada palavra sobe de dentro de uma máscara. *palavra* = destaque (fina e itálica)
// ---------------------------------------------------------------------------------
export function Titulo({
  linhas, inicio = 0, saida = null, tamanho = 96, cor = COR.branco, corDestaque = COR.cinza300,
  alinhamento = "center", intervalo = 3, largura = 940, entrelinha = 1.08,
}) {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  let indice = 0;
  const sai = saida != null ? mover(frame, [saida, saida + 12], [0, 1], EASE_IN_OUT) : 0;

  return (
    <div style={{ width: largura, textAlign: alinhamento, fontFamily: FONTE.titulo, fontSize: tamanho, lineHeight: entrelinha, color: cor, letterSpacing: "-0.035em" }}>
      {linhas.map((texto, li) => {
        // *várias palavras* = destaque em todas elas
        let dentro = false;
        const palavras = texto.split(" ").map((bruta) => {
          let w = bruta;
          if (w.startsWith("*")) { dentro = true; w = w.slice(1); }
          const marcada = dentro;
          if (w.endsWith("*")) { dentro = false; w = w.slice(0, -1); }
          return { palavra: w, marcada };
        });
        return (
        <div key={li}>
          {palavras.map(({ palavra, marcada }, pi) => {
            const atraso = inicio + indice++ * intervalo;
            const p = spring({ frame: frame - atraso, fps, config: { damping: 200, stiffness: 140, mass: 0.8 } });
            const y = (1 - p) * 110 + sai * -110;
            return (
              <span key={pi} style={{ display: "inline-block", overflow: "hidden", verticalAlign: "top", padding: "0.16em 0 0.14em", margin: "-0.16em 0.22em -0.14em 0" }}>
                <span
                  style={{
                    display: "inline-block", transform: `translateY(${y}%) rotate(${(1 - p) * 4}deg)`,
                    fontStyle: marcada ? "italic" : "normal", fontWeight: marcada ? 300 : 800,
                    color: marcada ? corDestaque : cor, filter: `blur(${(1 - p) * 6}px)`,
                  }}
                >
                  {palavra}
                </span>
              </span>
            );
          })}
        </div>
        );
      })}
    </div>
  );
}

/** Rótulo em pílula: número/ícone + texto em caixa alta. */
export function Rotulo({ children, inicio = 0, escuro = false, numero, icone }) {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const p = spring({ frame: frame - inicio, fps, config: { damping: 16, stiffness: 160, mass: 0.7 } });
  return (
    <div
      style={{
        display: "inline-flex", alignItems: "center", gap: 14, padding: "12px 26px 12px 12px",
        borderRadius: RAIO_BOTAO, background: escuro ? "rgba(255,255,255,0.08)" : COR.branco,
        border: `1px solid ${escuro ? "rgba(255,255,255,0.14)" : COR.cinza100}`,
        boxShadow: escuro ? "none" : "0 12px 30px rgba(0,0,0,0.08)",
        transform: `translateY(${(1 - p) * 30}px) scale(${0.85 + p * 0.15})`, opacity: Math.min(1, p * 1.4),
      }}
    >
      {(numero || icone) && (
        <span style={{ minWidth: 46, height: 46, padding: "0 10px", borderRadius: RAIO_BOTAO, display: "grid", placeItems: "center", background: escuro ? COR.fundo : COR.preto, color: escuro ? COR.preto : COR.branco, fontFamily: FONTE.texto, fontWeight: 700, fontSize: 20 }}>
          {icone ?? numero}
        </span>
      )}
      <span style={{ fontFamily: FONTE.texto, fontWeight: 700, fontSize: 22, letterSpacing: TRACKING, textTransform: "uppercase", color: escuro ? COR.fundo : COR.cinza700 }}>
        {children}
      </span>
    </div>
  );
}

// ---------------------------------------------------------------------------------
// Celular com telas reais
// ---------------------------------------------------------------------------------
export const CEL_LARGURA = 640;
export const CEL_ALTURA = Math.round(640 * 2796 / 1290);

export function Celular({ telas, children, sombra = 1 }) {
  const borda = 22;
  return (
    <div
      style={{
        position: "relative", width: CEL_LARGURA + borda * 2, height: CEL_ALTURA + borda * 2,
        borderRadius: 100, background: "linear-gradient(145deg, #2a2a2a, #0a0a0a 40%, #1a1a1a)", padding: borda,
        boxShadow: `0 ${70 * sombra}px ${150 * sombra}px rgba(0,0,0,${0.42 * sombra}), inset 0 0 0 2px #3a3a3a, inset 0 0 0 6px #0a0a0a`,
      }}
    >
      <div style={{ position: "relative", width: CEL_LARGURA, height: CEL_ALTURA, borderRadius: 78, overflow: "hidden", background: COR.fundo }}>
        {telas.map((t, i) => (
          <Img
            key={i}
            src={staticFile(`telas/${t.src}.png`)}
            style={{
              position: "absolute", inset: 0, width: "100%", height: "100%", objectFit: "cover",
              opacity: t.opacidade ?? 1, transform: `translate(${t.x ?? 0}%, ${t.y ?? 0}%) scale(${t.escala ?? 1})`,
            }}
          />
        ))}
        {children}
        <div style={{ position: "absolute", top: 22, left: "50%", width: 190, height: 54, marginLeft: -95, borderRadius: 40, background: "#000" }} />
        <div style={{ position: "absolute", inset: 0, background: "linear-gradient(125deg, rgba(255,255,255,0.10) 0%, transparent 35%)", pointerEvents: "none" }} />
      </div>
    </div>
  );
}

// ---------------------------------------------------------------------------------
// Janela de navegador (painel no computador) — cantos arredondados
// ---------------------------------------------------------------------------------
export const NAV_L = 1000;
export const NAV_TELA = Math.round(NAV_L * 1800 / 2880);
export const NAV_BARRA = Math.round(NAV_L * 0.05);
export const NAV_H = NAV_TELA + NAV_BARRA;

export function Navegador({ src, largura = NAV_L, camadas, children, endereco = "barberclube.com.br/painel" }) {
  const altura = Math.round(largura * 1800 / 2880);
  const barra = Math.round(largura * 0.05);
  return (
    <div style={{ width: largura, borderRadius: RAIO * 1.2, overflow: "hidden", background: COR.cinza900, boxShadow: "0 60px 130px rgba(0,0,0,0.35), 0 0 0 1px rgba(0,0,0,0.12)" }}>
      <div style={{ height: barra, display: "flex", alignItems: "center", gap: barra * 0.2, padding: `0 ${barra * 0.5}px`, background: COR.cinza900 }}>
        {["#5a5a5a", "#454545", "#333"].map((c, i) => <span key={i} style={{ width: barra * 0.24, height: barra * 0.24, borderRadius: "50%", background: c }} />)}
        <span style={{ margin: `0 ${barra * 0.6}px`, flex: 1, height: barra * 0.52, borderRadius: RAIO_BOTAO, background: "#232323", color: COR.cinza300, fontFamily: FONTE.texto, fontWeight: 500, fontSize: barra * 0.27, display: "flex", alignItems: "center", justifyContent: "center" }}>
          {endereco}
        </span>
      </div>
      <div style={{ position: "relative", width: largura, height: altura, overflow: "hidden", background: COR.fundo }}>
        {(camadas ?? [{ src }]).map((c, i) => (
          <Img
            key={i}
            src={staticFile(`telas/${c.src}.png`)}
            style={{
              position: "absolute", inset: 0, width: "100%", height: "100%", objectFit: "cover",
              opacity: c.opacidade ?? 1, transform: `translate(${c.x ?? 0}%, ${c.y ?? 0}%) scale(${c.escala ?? 1})`,
            }}
          />
        ))}
        {children}
      </div>
    </div>
  );
}

// ---------------------------------------------------------------------------------
// Câmera virtual: zoom e movimento entre pontos-chave
// ---------------------------------------------------------------------------------
export function Camera({ chaves, children, desfoque = true }) {
  const frame = useCurrentFrame();
  const fs = chaves.map((k) => k.f);
  const em = (f, campo, padrao) => (chaves.length === 1 ? chaves[0][campo] ?? padrao
    : interpolate(f, fs, chaves.map((k) => k[campo] ?? padrao), { easing: EASE_IN_OUT, extrapolateLeft: "clamp", extrapolateRight: "clamp" }));
  const vel = chaves.length > 1 ? Math.min(6, Math.hypot(em(frame, "x", 0) - em(frame - 1, "x", 0), em(frame, "y", 0) - em(frame - 1, "y", 0)) / 6) : 0;
  return (
    <AbsoluteFill style={{ alignItems: "center", justifyContent: "center" }}>
      <div
        style={{
          transform: `translate(${em(frame, "x", 0)}px, ${em(frame, "y", 0)}px) scale(${em(frame, "s", 1)}) rotate(${em(frame, "r", 0)}deg)`,
          filter: desfoque && vel > 1 ? `blur(${Math.min(1.5, vel * 0.2)}px)` : undefined,
        }}
      >
        {children}
      </div>
    </AbsoluteFill>
  );
}

// ---------------------------------------------------------------------------------
// Cursor com clique
// ---------------------------------------------------------------------------------
export function Cursor({ caminho, cliques = [], escala = 1.4, aparece = 0, some = Infinity }) {
  const frame = useCurrentFrame();
  const fs = caminho.map((p) => p.f);
  const x = interpolate(frame, fs, caminho.map((p) => p.x), { easing: EASE_IN_OUT, extrapolateLeft: "clamp", extrapolateRight: "clamp" });
  const y = interpolate(frame, fs, caminho.map((p) => p.y), { easing: EASE_IN_OUT, extrapolateLeft: "clamp", extrapolateRight: "clamp" });
  const somindo = Number.isFinite(some) ? mover(frame, [some, some + 8], [0, 1]) : 0;
  const o = Math.min(mover(frame, [aparece, aparece + 8], [0, 1]), 1 - somindo);
  if (o <= 0) return null;
  const apertando = cliques.some((c) => frame >= c && frame < c + 5);
  return (
    <div style={{ position: "absolute", left: x, top: y, opacity: o, pointerEvents: "none", zIndex: 50 }}>
      {cliques.map((c) => {
        const p = mover(frame, [c, c + 18], [0, 1]);
        if (frame < c || p >= 1) return null;
        return <span key={c} style={{ position: "absolute", left: -70, top: -70, width: 140, height: 140, borderRadius: "50%", border: `3px solid ${COR.preto}`, background: "rgba(10,10,10,0.10)", transform: `scale(${0.15 + p})`, opacity: 1 - p }} />;
      })}
      <svg width={36 * escala} height={48 * escala} viewBox="0 0 36 48" style={{ transform: `scale(${apertando ? 0.85 : 1})`, transformOrigin: "0 0", filter: "drop-shadow(0 8px 12px rgba(0,0,0,0.35))" }}>
        <path d="M2 2 L2 38 L11 29 L17 44 L23 41.5 L17 27 L30 27 Z" fill={COR.branco} stroke={COR.preto} strokeWidth="2.5" strokeLinejoin="round" />
      </svg>
    </div>
  );
}

/** Moldura arredondada que "desenha" em volta de um componente, com brilho pulsando. */
export function Moldura({ x, y, w, h, inicio, fim = Infinity, cor = COR.preto, espessura = 4, raio = 22 }) {
  const frame = useCurrentFrame();
  if (frame < inicio || frame > fim) return null;
  const p = mover(frame, [inicio, inicio + 18], [0, 1]);
  const pulso = 0.5 + Math.sin((frame - inicio) / 5) * 0.5;
  const perimetro = 2 * (w + h + 40);
  return (
    <svg style={{ position: "absolute", left: x - 12, top: y - 12, overflow: "visible", zIndex: 40 }} width={w + 24} height={h + 24}>
      <rect x={espessura / 2} y={espessura / 2} width={w + 24 - espessura} height={h + 24 - espessura} rx={raio}
        fill="none" stroke={cor} strokeOpacity={0.18 * pulso * p} strokeWidth={espessura * 4} />
      <rect x={espessura / 2} y={espessura / 2} width={w + 24 - espessura} height={h + 24 - espessura} rx={raio}
        fill="none" stroke={cor} strokeWidth={espessura} strokeDasharray={perimetro} strokeDashoffset={perimetro * (1 - p)} strokeLinecap="round" />
    </svg>
  );
}

/** Etiqueta flutuante em formato de pílula (com ✓ opcional). */
export function Etiqueta({ children, inicio, x, y, invertida = false, tamanho = 30, check = false }) {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const p = spring({ frame: frame - inicio, fps, config: { damping: 13, stiffness: 160, mass: 0.7 } });
  const flutua = Math.sin((frame - inicio) / 14) * 6;
  return (
    <div
      style={{
        position: "absolute", left: x, top: y, transform: `translateY(${(1 - p) * 40 + flutua}px) scale(${0.6 + p * 0.4})`,
        opacity: Math.min(1, p * 1.4), zIndex: 45, background: invertida ? COR.branco : COR.preto,
        color: invertida ? COR.preto : COR.branco, borderRadius: RAIO_BOTAO, padding: `${tamanho * 0.55}px ${tamanho * 1.1}px ${tamanho * 0.55}px ${tamanho * 0.6}px`,
        fontFamily: FONTE.texto, fontWeight: 700, fontSize: tamanho, whiteSpace: "nowrap",
        boxShadow: "0 24px 60px rgba(0,0,0,0.3)", display: "flex", alignItems: "center", gap: tamanho * 0.5,
      }}
    >
      {check && <Check inicio={inicio + 6} tamanho={tamanho * 1.4} invertido={!invertida} />}
      {children}
    </div>
  );
}

/** Visto (✓) que se desenha. */
export function Check({ inicio, tamanho = 40, invertido = false }) {
  const frame = useCurrentFrame();
  const p = mover(frame, [inicio, inicio + 14], [0, 1]);
  return (
    <svg width={tamanho} height={tamanho} viewBox="0 0 40 40">
      <circle cx="20" cy="20" r="19" fill={invertido ? COR.branco : COR.preto} />
      <path d="M11 20.5 L17.5 27 L29 14" fill="none" stroke={invertido ? COR.preto : COR.branco} strokeWidth="4" strokeLinecap="round" strokeLinejoin="round" strokeDasharray="30" strokeDashoffset={30 * (1 - p)} />
    </svg>
  );
}

/**
 * Balão explicativo: um cartão com título + texto e uma linha pontilhada até o ponto que ele explica.
 * x/y = canto do balão; alvoX/alvoY = ponto apontado (na mesma área).
 */
export function Balao({ inicio, fim = Infinity, x, y, alvoX, alvoY, titulo, texto, escuro = true, largura = 440 }) {
  const frame = useCurrentFrame();
  const { fps } = useVideoConfig();
  const sai = Number.isFinite(fim) ? mover(frame, [fim, fim + 10], [0, 1], EASE_IN_OUT) : 0;
  if (frame < inicio || sai >= 1) return null;
  const p = spring({ frame: frame - inicio, fps, config: { damping: 15, stiffness: 150, mass: 0.7 } });
  const linha = mover(frame, [inicio, inicio + 14], [0, 1]);
  const cx = x + largura / 2, cy = alvoY > y ? y + 60 : y;
  const corLinha = escuro ? COR.preto : COR.branco;
  return (
    <div style={{ position: "absolute", inset: 0, pointerEvents: "none", zIndex: 60, opacity: 1 - sai }}>
      {alvoX != null && (
        <svg style={{ position: "absolute", left: 0, top: 0, overflow: "visible" }} width={1} height={1}>
          <line x1={alvoX} y1={alvoY} x2={alvoX + (cx - alvoX) * linha} y2={alvoY + (cy - alvoY) * linha} stroke={corLinha} strokeWidth={3} strokeDasharray="3 9" strokeLinecap="round" />
          <circle cx={alvoX} cy={alvoY} r={(9 + Math.sin(frame / 4) * 2) * linha} fill={corLinha} />
          <circle cx={alvoX} cy={alvoY} r={26 * linha} fill="none" stroke={corLinha} strokeOpacity={0.3} strokeWidth={3} />
        </svg>
      )}
      <div
        style={{
          position: "absolute", left: x, top: y, width: largura, transform: `translateY(${(1 - p) * 30}px) scale(${0.8 + p * 0.2})`,
          transformOrigin: "50% 0%", opacity: Math.min(1, p * 1.5), background: escuro ? COR.preto : COR.branco,
          color: escuro ? COR.branco : COR.preto, borderRadius: RAIO, padding: "24px 30px",
          boxShadow: "0 30px 70px rgba(0,0,0,0.28)", fontFamily: FONTE.texto,
        }}
      >
        <div style={{ fontWeight: 800, fontSize: 32, letterSpacing: "-0.02em", lineHeight: 1.15 }}>{titulo}</div>
        {texto && <div style={{ marginTop: 8, fontWeight: 400, fontSize: 24, lineHeight: 1.4, color: escuro ? COR.cinza300 : COR.cinza500 }}>{texto}</div>}
      </div>
    </div>
  );
}

/** Número que conta até o valor final. */
export function Contador({ de = 0, ate, inicio, duracao = 40, prefixo = "", sufixo = "" }) {
  const frame = useCurrentFrame();
  const v = mover(frame, [inicio, inicio + duracao], [de, ate], Easing.out(Easing.cubic));
  return <>{prefixo}{Math.round(v).toLocaleString("pt-BR")}{sufixo}</>;
}
