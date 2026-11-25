# Gera a narração com voz neural (Microsoft Edge TTS, voz pt-BR-AntonioNeural).
# Uso: python scripts/gerar-narracao.py   ->  public/narracao/cena1.mp3 ... cena5.mp3
import asyncio, json, edge_tts

VOZ = "pt-BR-AntonioNeural"
FALAS = {
    "cena1": "Gerenciar uma barbearia exige atenção a muitos detalhes. Agendamentos, atendimentos, controle financeiro... E quando tudo isso não está organizado, a rotina acaba se tornando muito mais complicada.",
    "cena2": "Pensando em tudo isso, apresentamos uma nova forma de administrar sua barbearia: seu próprio site, desenvolvido para unir elegância, modernidade e praticidade.",
    "cena3a": "Seus clientes podem criar uma conta, escolher seus serviços, agendar e realizar pagamentos diretamente pelo site.",
    "cena3b": "E, pelo seu painel, você acompanha a agenda de cada barbeiro, configura seus próprios planos, registra despesas e acompanha relatórios financeiros individuais e da barbearia como um todo.",
    "cena4": "Tenha sua barbearia sob controle, com configurações feitas do seu jeito. Mais organização, mais praticidade e a tranquilidade de saber exatamente o que acontece no seu negócio.",
    "cena5": "Sua barbearia merece uma experiência à altura do seu trabalho. Mais do que um site, uma nova maneira de administrar e evoluir.",
}

LEGENDAS = {}

async def main():
    for nome, texto in FALAS.items():
        for tentativa in range(5):  # o serviço às vezes falha: tenta de novo
            try:
                com = edge_tts.Communicate(texto, VOZ, rate="+12%", pitch="-2Hz", boundary="WordBoundary")
                audio, palavras = bytearray(), []
                async for m in com.stream():
                    if m["type"] == "audio":
                        audio.extend(m["data"])
                    elif m["type"] == "WordBoundary":
                        # tempos em unidades de 100 ns -> segundos
                        palavras.append({"t": m["offset"] / 1e7, "d": m["duration"] / 1e7, "p": m["text"]})
                if not audio:
                    raise edge_tts.exceptions.NoAudioReceived("vazio")
                open(f"public/narracao/{nome}.mp3", "wb").write(audio)
                LEGENDAS[nome] = palavras
                print("ok", nome, len(palavras), "palavras")
                break
            except edge_tts.exceptions.NoAudioReceived:
                await asyncio.sleep(2 + tentativa * 2)
        else:
            raise SystemExit(f"falhou: {nome}")

asyncio.run(main())
# tempos de cada palavra, para as legendas animadas do vídeo
json.dump(LEGENDAS, open("src/legendas.json", "w", encoding="utf-8"), ensure_ascii=False, indent=1)
