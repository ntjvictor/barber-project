# Vídeo promocional (Remotion)

Comercial vertical de ~67 s para WhatsApp, feito **em código** com [Remotion](https://www.remotion.dev) (React).
Fica separado do site: nada aqui altera o SaaS.

- Formato: **1080 × 1920 (9:16), 30 fps, MP4 H.264 + áudio AAC**
- Cores do site (`tokens.css`), fonte **Plus Jakarta Sans**, cantos e botões arredondados
- Telas: **fotos reais** do sistema (`public/telas`), com dados de demonstração
- Narração: **Chatterbox** (roda na placa de vídeo, imitando `public/narracao/voz-referencia.wav`) + **legendas animadas**
- Trilha e efeitos: **criados por código** (sem direitos de terceiros)

## Como usar (PowerShell, dentro da pasta `barber-video`)

| O que | Comando |
|---|---|
| Instalar (só na 1ª vez) | `npm install` |
| Abrir o editor ao vivo | `npm run studio` |
| Gerar o vídeo final (2 versões) | `npm run render` → `out/promo-com-narracao.mp4` e `out/promo-sem-narracao.mp4` |
| Fotografar as telas de novo (site e backend ligados) | `npm run capturar` |
| Gerar a narração de novo (Chatterbox, na placa de vídeo) | `.tts\Scripts\python.exe scripts\gerar-narracao-chatterbox.py` |
| Gerar as 3 opções de trilha (não mexe nos seus efeitos) | `npm run trilha` |

## Onde mudar cada coisa

| O que | Arquivo |
|---|---|
| Duração de cada cena e quando cada fala começa | `src/tema.js` |
| Texto das falas (depois rode a narração de novo) | `scripts/gerar-narracao.py` |
| Nome, frase e botão do final | `src/marca.js` |
| Trilha escolhida, volumes e efeitos sonoros | `src/sons.js` |
| Cada cena | `src/cenas/Cena1Problema.jsx` … `Cena5Encerramento.jsx` |
| Peças visuais (títulos, celular, navegador, balões, câmera) | `src/componentes/base.jsx` |
| Legendas | `src/componentes/Legendas.jsx` |

## Linha do tempo

| Cena | Tempo | O que acontece |
|---|---|---|
| 1 · Problema | 0–13,5 s | Notificações se amontoando; 3 perguntas, ~3,5 s cada |
| 2 · Solução | 13,5–23,9 s | Revelação; o site da barbearia no celular |
| 3 · Demonstração | 23,9–44,7 s | "Do lado do cliente" (conta, serviço, dia, horário, pagamento) e "do lado do dono" (visão geral, agenda, planos, despesas, equipe, lucro), com balões explicando cada tela |
| 4 · Benefícios | 44,7–56,3 s | Mais controle / organização / tranquilidade, com os números reais |
| 5 · Encerramento | 56,3–67,3 s | "Sua barbearia em um novo nível" e "Barber Clube" |

## Observações

- Os números são **dados de demonstração**: use uma legenda "dados ilustrativos" ao divulgar.
- A narração foi gerada pelo serviço de voz da Microsoft (edge-tts). Para trocar por outra voz, mude `VOZ` em `scripts/gerar-narracao.py`
  (ex.: `pt-BR-FranciscaNeural`) e gere de novo.
- Na captura das telas, linhas com dados reais de testes são escondidas **só na imagem**, e o "Fechado hoje" vira "Aberto hoje".
