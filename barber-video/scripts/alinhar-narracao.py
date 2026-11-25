# Encaixa áudios de narração feitos FORA do projeto (ex.: baixados do site do ElevenLabs)
# e monta as legendas, medindo onde cada trecho de fala cai no áudio.
#
# Coloque em public/narracao/: cena1.mp3, cena2.mp3, cena3a.mp3, cena3b.mp3, cena4.mp3, cena5.mp3
# Rode (na pasta barber-video):  .tts\Scripts\python.exe scripts\alinhar-narracao.py
#
# Saída: src/legendas.json e src/duracoes-narracao.json (o vídeo se ajusta sozinho)
import json, os, re, sys
import numpy as np, librosa

RAIZ = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PASTA = os.path.join(RAIZ, "public", "narracao")
sys.path.insert(0, os.path.join(RAIZ, "scripts"))
from importlib.util import spec_from_file_location, module_from_spec
_spec = spec_from_file_location("el", os.path.join(RAIZ, "scripts", "gerar-narracao-elevenlabs.py"))
_el = module_from_spec(_spec); _spec.loader.exec_module(_el)
FALAS = _el.FALAS

def trechos_de_fala(y, sr):
    """Intervalos (início, fim) em segundos onde há voz, separando nas pausas."""
    ivs = librosa.effects.split(y, top_db=32, frame_length=1024, hop_length=256)
    return [(a / sr, b / sr) for a, b in ivs if (b - a) / sr > 0.06]

def frases(texto):
    return [p.strip() for p in re.split(r"(?<=[,.:])\s+|\.\.\.\s*", texto) if p.strip()]

def agrupar(ivs, n):
    """Junta intervalos de fala até sobrarem n grupos (fundindo sempre a menor pausa)."""
    ivs = [list(i) for i in ivs]
    while len(ivs) > n:
        pausas = [ivs[i + 1][0] - ivs[i][1] for i in range(len(ivs) - 1)]
        k = int(np.argmin(pausas)); ivs[k][1] = ivs[k + 1][1]; del ivs[k + 1]
    return ivs

def main():
    legendas, duracoes = {}, {}
    for nome, texto in FALAS.items():
        arq = next((os.path.join(PASTA, f"{nome}.{ext}") for ext in ("mp3", "wav", "m4a") if os.path.exists(os.path.join(PASTA, f"{nome}.{ext}"))), None)
        if not arq:
            sys.exit(f"Falta o arquivo public/narracao/{nome}.mp3")
        y, sr = librosa.load(arq, sr=22050, mono=True)
        ivs = trechos_de_fala(y, sr)
        fr = frases(texto)
        # um intervalo de fala por frase, quando possível; senão, a fala inteira dividida proporcionalmente
        grupos = agrupar(ivs, len(fr)) if len(ivs) >= len(fr) else [[ivs[0][0], ivs[-1][1]]]
        if len(grupos) != len(fr):
            fr = [" ".join(fr)]
        palavras = []
        for (ini, fim), frase in zip(grupos, fr):
            ws = frase.replace("...", "").split()
            pesos = [len(re.sub(r"[^\wÀ-ÿ]", "", w)) + 2 for w in ws]
            total, acum = sum(pesos), 0
            for w, p in zip(ws, pesos):
                t = ini + (fim - ini) * acum / total
                palavras.append({"t": round(t, 3), "d": round((fim - ini) * p / total * 0.92, 3), "p": re.sub(r"[,.:]+$", "", w)})
                acum += p
        legendas[nome] = palavras
        duracoes[nome] = round(ivs[-1][1] + 0.1, 3)
        print(f"ok {nome}: {duracoes[nome]:.2f}s de fala, {len(grupos)} trecho(s), {len(palavras)} palavras")
    json.dump(legendas, open(os.path.join(RAIZ, "src", "legendas.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    json.dump(duracoes, open(os.path.join(RAIZ, "src", "duracoes-narracao.json"), "w", encoding="utf-8"), indent=1)

if __name__ == "__main__":
    main()
