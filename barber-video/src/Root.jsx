// Montagem do vídeo: as 5 cenas em sequência, transições, legendas, narração, trilha e efeitos.
import { AbsoluteFill, Audio, Composition, Sequence, getStaticFiles, interpolate, staticFile } from "remotion";
import { ALTURA, CENAS, DURACAO_TOTAL, FPS, LARGURA } from "./tema";
import { Transicao } from "./componentes/Transicao";
import { INICIO_FALAS, Legendas } from "./componentes/Legendas";
import { Cena1Problema } from "./cenas/Cena1Problema";
import { Cena2Solucao } from "./cenas/Cena2Solucao";
import { Cena3Demonstracao } from "./cenas/Cena3Demonstracao";
import { Cena4Beneficios } from "./cenas/Cena4Beneficios";
import { Cena5Encerramento } from "./cenas/Cena5Encerramento";
import { AJUSTE_SOM, EFEITOS, TRILHA, VOLUME_TRILHA } from "./sons";
import legendas from "./legendas.json";

const existe = (arquivo) => getStaticFiles().some((f) => f.name === arquivo);

// intervalos em que a voz está falando (para abaixar a trilha nesses trechos)
const FALANDO = INICIO_FALAS.map(({ arquivo, f }) => {
  const nome = arquivo.replace("narracao/", "").replace(/\.(wav|mp3)$/, "");
  const ws = legendas[nome] || [];
  const fim = ws.length ? ws[ws.length - 1].t + ws[ws.length - 1].d : 0;
  return [f, f + Math.round(fim * 30) + 6];
});

function volumeTrilha(f) {
  // suaviza a troca entre "com voz" e "sem voz" (meio segundo)
  let fator = 0;
  for (const [a, b] of FALANDO) {
    fator = Math.max(fator, interpolate(f, [a - 15, a, b, b + 15], [0, 1, 1, 0], { extrapolateLeft: "clamp", extrapolateRight: "clamp" }));
  }
  const base = VOLUME_TRILHA.semVoz + (VOLUME_TRILHA.comVoz - VOLUME_TRILHA.semVoz) * fator;
  const fimDoVideo = interpolate(f, [DURACAO_TOTAL - 50, DURACAO_TOTAL], [1, 0], { extrapolateLeft: "clamp", extrapolateRight: "clamp" });
  const comeco = interpolate(f, [0, 15], [0, 1], { extrapolateRight: "clamp" });
  return base * fimDoVideo * comeco;
}

function Promo({ comNarracao = true }) {
  const c = CENAS;
  return (
    <AbsoluteFill style={{ backgroundColor: "#0a0a0a" }}>
      <Sequence from={c.problema.inicio} durationInFrames={c.problema.duracao + 12}><Cena1Problema /></Sequence>
      <Sequence from={c.solucao.inicio} durationInFrames={c.solucao.duracao + 12}><Cena2Solucao /></Sequence>
      <Sequence from={c.demonstracao.inicio} durationInFrames={c.demonstracao.duracao + 12}><Cena3Demonstracao /></Sequence>
      <Sequence from={c.beneficios.inicio} durationInFrames={c.beneficios.duracao}><Cena4Beneficios /></Sequence>
      <Sequence from={c.encerramento.inicio} durationInFrames={c.encerramento.duracao}><Cena5Encerramento /></Sequence>

      <Sequence from={c.beneficios.inicio - 12} durationInFrames={24}><Transicao direcao={-1} /></Sequence>

      {comNarracao && <Legendas />}

      {existe(`audio/${TRILHA}.wav`) && <Audio src={staticFile(`audio/${TRILHA}.wav`)} volume={volumeTrilha} />}
      {EFEITOS.map((e, i) => {
        if (!existe(`audio/${e.som}.wav`)) return null;
        const aj = AJUSTE_SOM[e.som] ?? {};
        return (
          <Sequence key={i} from={e.f} durationInFrames={aj.dur ?? e.dur ?? 60}>
            <Audio src={staticFile(`audio/${e.som}.wav`)} startFrom={aj.corte ?? 0} volume={e.volume ?? 0.4} />
          </Sequence>
        );
      })}
      {comNarracao && INICIO_FALAS.map((n, i) =>
        existe(n.arquivo) ? (
          <Sequence key={i} from={n.f}><Audio src={staticFile(n.arquivo)} volume={1} /></Sequence>
        ) : null,
      )}
    </AbsoluteFill>
  );
}

export function Root() {
  return (
    <>
      {/* com narração e legendas */}
      <Composition id="Promo" component={Promo} durationInFrames={DURACAO_TOTAL} fps={FPS} width={LARGURA} height={ALTURA} defaultProps={{ comNarracao: true }} />
      {/* só trilha e efeitos (sem voz e sem legendas) */}
      <Composition id="PromoSemNarracao" component={Promo} durationInFrames={DURACAO_TOTAL} fps={FPS} width={LARGURA} height={ALTURA} defaultProps={{ comNarracao: false }} />
    </>
  );
}
