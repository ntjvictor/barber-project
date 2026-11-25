# Narração com o Chatterbox (Resemble AI, código aberto, roda no seu PC/placa de vídeo).
# Imita a voz da gravação public/narracao/voz-referencia.(wav|mp3|m4a).
#
# Uso (na pasta barber-video):
#   .tts\Scripts\python.exe scripts\gerar-narracao-chatterbox.py
#
# Saída: public/narracao/cena*.wav  +  src/legendas.json (tempo de cada palavra, para as legendas)
import glob, json, os, re, subprocess, sys
import torch
import soundfile as sf

AQUI = os.path.dirname(os.path.abspath(__file__))
RAIZ = os.path.dirname(AQUI)
PASTA = os.path.join(RAIZ, "public", "narracao")
FFMPEG = os.path.join(RAIZ, "node_modules", "@remotion", "compositor-win32-x64-msvc", "ffmpeg.exe")

FALAS = {
    "cena1": "Gerenciar uma barbearia exige atenção a muitos detalhes. Agendamentos, atendimentos, controle financeiro... E quando tudo isso não está organizado, a rotina acaba se tornando muito mais complicada.",
    "cena2": "Pensando em tudo isso, apresentamos uma nova forma de administrar sua barbearia: seu próprio site, desenvolvido para unir elegância, modernidade e praticidade.",
    "cena3a": "Seus clientes podem criar uma conta, escolher seus serviços, agendar e realizar pagamentos diretamente pelo site.",
    "cena3b": "E, pelo seu painel, você acompanha a agenda de cada barbeiro, configura seus próprios planos, registra despesas e acompanha relatórios financeiros individuais e da barbearia como um todo.",
    "cena4": "Tenha sua barbearia sob controle, com configurações feitas do seu jeito. Mais organização, mais praticidade e a tranquilidade de saber exatamente o que acontece no seu negócio.",
    "cena5": "Sua barbearia merece uma experiência à altura do seu trabalho. Mais do que um site, uma nova maneira de administrar e evoluir.",
}
# Ajustes da voz (Chatterbox): expressividade e "fidelidade ao ritmo"
EXPRESSIVIDADE = 0.6
CFG = 0.5
# tempo ideal de cada fala (segundos) para caber na cena; se passar, acelera levemente (máx. 25%, sem mudar o tom)
ALVO = {"cena1": 12.7, "cena2": 9.6, "cena3a": 7.3, "cena3b": 10.9, "cena4": 10.7, "cena5": 7.8}
ACELERAR_MAX = 1.25
PAUSA = {",": 0.16, ":": 0.22, "...": 0.35, ".": 0.38, "": 0.0}

def referencia():
    arquivos = [f for f in glob.glob(os.path.join(PASTA, "voz-referencia.*")) if not f.endswith("-24k.wav")]
    if not arquivos:
        sys.exit("Coloque o áudio do locutor em public/narracao/voz-referencia.(wav|mp3|m4a)")
    saida = os.path.join(PASTA, "voz-referencia-24k.wav")
    # padroniza: mono, 24 kHz, sem silêncio sobrando (o Chatterbox prefere 10–20 s de fala limpa)
    subprocess.run([FFMPEG, "-v", "error", "-y", "-i", arquivos[0], "-ac", "1", "-ar", "24000", "-t", "20", saida], check=True)
    return saida

def pedacos(texto):
    """Divide em frases curtas, guardando a pontuação que vem depois (para a pausa)."""
    partes = [(p.strip(), pont) for p, pont in re.findall(r"(.+?)(\.\.\.|[,.:]|$)\s*", texto) if p.strip()]
    # junta pedaços curtos demais (o modelo erra com 1-2 palavras) ao seguinte
    juntos = []
    for frase, pont in partes:
        if juntos and len(juntos[-1][0].split()) < 3:
            ant, pont_ant = juntos.pop()
            frase = f"{ant}{'' if pont_ant == '' else pont_ant if pont_ant != '...' else '...'} {frase}"
        juntos.append((frase, pont))
    if len(juntos) > 1 and len(juntos[-1][0].split()) < 3:
        ult, pont = juntos.pop(); ant, p_ant = juntos.pop(); juntos.append((f"{ant}{p_ant} {ult}", pont))
    return juntos

def aparar(w, sr):
    """Corta silêncio/respiração do começo e do fim, pela energia da fala (janelas de 20 ms)."""
    x = w.squeeze(0)
    jan = int(0.02 * sr)
    n = x.shape[0] // jan
    if n < 3:
        return w
    rms = x[: n * jan].reshape(n, jan).pow(2).mean(dim=1).sqrt()
    ativo = (rms > rms.max() * 0.08).nonzero().squeeze(-1)
    if len(ativo) == 0:
        return w
    a = max(0, int(ativo[0]) * jan - int(0.03 * sr)); b = min(x.shape[0], (int(ativo[-1]) + 1) * jan + int(0.08 * sr))
    return w[:, a:b]

def main():
    from chatterbox.mtl_tts import ChatterboxMultilingualTTS
    dispositivo = "cuda" if torch.cuda.is_available() else "cpu"
    print("dispositivo:", dispositivo, torch.cuda.get_device_name(0) if dispositivo == "cuda" else "")
    modelo = ChatterboxMultilingualTTS.from_pretrained(device=dispositivo)
    sr = modelo.sr
    ref = referencia()
    legendas, duracoes = {}, {}
    for nome, texto in FALAS.items():
        torch.manual_seed(7)
        trechos, palavras, t = [], [], 0.0
        for frase, pont in pedacos(texto):
            # confere o tamanho: se o pedaço saiu bem mais longo que o texto pede (som "inventado"), gera de novo
            esperado = len(frase) * 0.072 + 0.3
            melhor = None
            for tentativa in range(4):
                torch.manual_seed(7 + tentativa * 101)
                w = modelo.generate(frase, language_id="pt", audio_prompt_path=ref, exaggeration=EXPRESSIVIDADE, cfg_weight=CFG)
                w = aparar(w.cpu(), sr)
                if melhor is None or w.shape[1] < melhor.shape[1]:
                    melhor = w
                if w.shape[1] / sr <= esperado * 1.35:
                    break
                print(f"    (refazendo: {w.shape[1] / sr:.2f}s para ~{esperado:.2f}s)")
            w = melhor
            dur = w.shape[1] / sr
            # distribui as palavras do pedaço pelo tempo dele, proporcional ao tamanho de cada palavra
            ws = frase.replace("...", "").split()
            pesos = [len(re.sub(r"[^\wÀ-ÿ]", "", p)) + 2 for p in ws]
            total, acum = sum(pesos), 0
            for p, peso in zip(ws, pesos):
                ini = t + dur * acum / total; d = dur * peso / total
                palavras.append({"t": round(ini, 3), "d": round(d * 0.92, 3), "p": re.sub(r"[,.:]+$", "", p)})
                acum += peso
            pausa = PAUSA.get(pont, 0.0)
            trechos += [w, torch.zeros(1, int(pausa * sr))]
            t += dur + pausa
            print(f"  {nome}: {frase[:50]}… {dur:.2f}s")
        audio = torch.cat(trechos, dim=1).squeeze(0).numpy()
        dur = len(audio) / sr
        if dur > ALVO[nome]:
            import librosa
            fator = min(ACELERAR_MAX, dur / ALVO[nome])
            audio = librosa.effects.time_stretch(audio, rate=fator)
            for w in palavras:
                w["t"] = round(w["t"] / fator, 3); w["d"] = round(w["d"] / fator, 3)
            print(f"  {nome}: acelerada {fator:.2f}x")
        sf.write(os.path.join(PASTA, f"{nome}.wav"), audio, sr)
        duracoes[nome] = round(len(audio) / sr, 3)
        legendas[nome] = palavras
        print("ok", nome, f"{duracoes[nome]:.2f}s")
    with open(os.path.join(RAIZ, "src", "legendas.json"), "w", encoding="utf-8") as f:
        json.dump(legendas, f, ensure_ascii=False, indent=1)
    with open(os.path.join(RAIZ, "src", "duracoes-narracao.json"), "w", encoding="utf-8") as f:
        json.dump(duracoes, f, indent=1)

if __name__ == "__main__":
    main()
