# Narração com o ElevenLabs (API), com o tempo exato de cada palavra para as legendas.
#
# 1) Crie uma conta em elevenlabs.io e copie a sua chave de API (Perfil > API Keys).
# 2) Salve a chave SOZINHA no arquivo  barber-video/elevenlabs.key  (ele não vai para o GitHub).
# 3) Rode, na pasta barber-video:
#      python scripts/gerar-narracao-elevenlabs.py vozes        -> lista as vozes da sua conta
#      python scripts/gerar-narracao-elevenlabs.py amostras [IDs] -> amostra curta (out/amostras-voz)
#      python scripts/gerar-narracao-elevenlabs.py <ID_DA_VOZ>  -> gera a narração completa com essa voz
#
# Plano gratuito: uso NÃO comercial e com crédito ao ElevenLabs. Para uso comercial, plano pago.
import base64, json, os, sys, urllib.request, urllib.error

RAIZ = os.path.dirname(os.path.dirname(os.path.abspath(__file__)))
PASTA = os.path.join(RAIZ, "public", "narracao")
API = "https://api.elevenlabs.io/v1"
MODELO = "eleven_multilingual_v2"
AJUSTES = {"stability": 0.45, "similarity_boost": 0.8, "style": 0.25, "use_speaker_boost": True, "speed": 1.05}

FALAS = {
    "cena1": "Gerenciar uma barbearia exige atenção a muitos detalhes. Agendamentos, atendimentos, controle financeiro... E quando tudo isso não está organizado, a rotina acaba se tornando muito mais complicada.",
    "cena2": "Pensando em tudo isso, apresentamos uma nova forma de administrar sua barbearia: seu próprio site, desenvolvido para unir elegância, modernidade e praticidade.",
    "cena3a": "Seus clientes podem criar uma conta, escolher seus serviços, agendar e realizar pagamentos diretamente pelo site.",
    "cena3b": "E, pelo seu painel, você acompanha a agenda de cada barbeiro, configura seus próprios planos, registra despesas e acompanha relatórios financeiros individuais e da barbearia como um todo.",
    "cena4": "Tenha sua barbearia sob controle, com configurações feitas do seu jeito. Mais organização, mais praticidade e a tranquilidade de saber exatamente o que acontece no seu negócio.",
    "cena5": "Sua barbearia merece uma experiência à altura do seu trabalho. Mais do que um site, uma nova maneira de administrar e evoluir.",
}
AMOSTRA = "Pensando em tudo isso, apresentamos uma nova forma de administrar sua barbearia."

def chave():
    caminho = os.path.join(RAIZ, "elevenlabs.key")
    if not os.path.exists(caminho):
        sys.exit("Crie o arquivo barber-video/elevenlabs.key com a sua chave de API do ElevenLabs.")
    return open(caminho, encoding="utf-8").read().strip()

def pedir(metodo, rota, corpo=None):
    req = urllib.request.Request(API + rota, method=metodo, headers={"xi-api-key": chave(), "Content-Type": "application/json", "Accept": "application/json"},
                                 data=json.dumps(corpo).encode() if corpo is not None else None)
    try:
        with urllib.request.urlopen(req, timeout=120) as r:
            return json.loads(r.read())
    except urllib.error.HTTPError as e:
        sys.exit(f"ElevenLabs respondeu {e.code}: {e.read().decode(errors='replace')[:400]}")

def falar(voz, texto):
    """Gera o áudio e devolve (mp3 em bytes, lista de palavras com tempo)."""
    r = pedir("POST", f"/text-to-speech/{voz}/with-timestamps?output_format=mp3_44100_128",
              {"text": texto, "model_id": MODELO, "language_code": "pt", "voice_settings": AJUSTES})
    al = r.get("alignment") or r.get("normalized_alignment")
    palavras, atual, ini, fim = [], "", None, 0.0
    for ch, t0, t1 in zip(al["characters"], al["character_start_times_seconds"], al["character_end_times_seconds"]):
        if ch.strip() == "":
            if atual:
                palavras.append({"t": round(ini, 3), "d": round(fim - ini, 3), "p": atual.strip(",.:")})
            atual, ini = "", None
            continue
        if ini is None:
            ini = t0
        atual += ch; fim = t1
    if atual:
        palavras.append({"t": round(ini, 3), "d": round(fim - ini, 3), "p": atual.strip(",.:")})
    palavras = [w for w in palavras if w["p"] and w["p"] != "..."]
    return base64.b64decode(r["audio_base64"]), palavras

def main():
    if len(sys.argv) < 2:
        sys.exit(__doc__ or "Uso: vozes | amostras | <ID_DA_VOZ>")
    alvo = sys.argv[1]
    if alvo == "vozes":
        for v in pedir("GET", "/voices")["voices"]:
            rot = v.get("labels", {})
            print(f'{v["voice_id"]}  {v["name"]:<22} {rot.get("gender", ""):<8} {rot.get("accent", ""):<14} {rot.get("description", "")}')
        return
    if alvo == "amostras":
        todas = pedir("GET", "/voices")["voices"]
        ids = sys.argv[2:]  # opcional: IDs das vozes que quer ouvir
        vozes = [v for v in todas if v["voice_id"] in ids] if ids else [v for v in todas if v.get("labels", {}).get("gender") == "male"][:3]
        pasta = os.path.join(RAIZ, "out", "amostras-voz"); os.makedirs(pasta, exist_ok=True)
        for v in vozes:
            audio, _ = falar(v["voice_id"], AMOSTRA)
            nome = f'{v["name"].split()[0].lower()}-{v["voice_id"]}.mp3'
            open(os.path.join(pasta, nome), "wb").write(audio)
            print("amostra:", nome)
        return
    legendas, duracoes = {}, {}
    for nome, texto in FALAS.items():
        audio, palavras = falar(alvo, texto)
        open(os.path.join(PASTA, f"{nome}.mp3"), "wb").write(audio)
        legendas[nome] = palavras
        duracoes[nome] = round(palavras[-1]["t"] + palavras[-1]["d"] + 0.15, 3)
        print("ok", nome, f'{duracoes[nome]:.2f}s', len(palavras), "palavras")
    json.dump(legendas, open(os.path.join(RAIZ, "src", "legendas.json"), "w", encoding="utf-8"), ensure_ascii=False, indent=1)
    json.dump(duracoes, open(os.path.join(RAIZ, "src", "duracoes-narracao.json"), "w", encoding="utf-8"), indent=1)
    # o vídeo lê a narração no formato configurado em src/sons.js (NARRACAO_FORMATO)
    print("Pronto. Em src/sons.js deixe NARRACAO_FORMATO = \"mp3\" e rode: npm run trilha -- 1 ; npm run render")

if __name__ == "__main__":
    main()
