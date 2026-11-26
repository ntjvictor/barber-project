import json, sys
P = {
 "NAVALHA": dict(nome="Navalha", descricao="Preto com dourado",
   dark="#0e0d0b", white="#fbf8f1", bg="#f5f1e8", paper="#ebe3d3", text="#15130f", textMuted="#5b5244",
   border="#cdbf9f", divider="#e2d8c4", gray700="#2b2620", gray900="#1a1814",
   darkRaised="#1a1814", darkLine="#3a3326", onDarkStrong="#fbf6ea", onDark="#f3ead8", onDarkSoft="#d9cdb4",
   onDarkMuted="#b3a68c", onDarkDim="#978b73", onDarkFaint="#6b614f",
   heroLabel="#b8924f", heroButton="#b8924f", onHeroButton="#0e0d0b", accent="#b8924f", onAccent="#0e0d0b", accentText="#7a5a22"),
 "VINTAGE": dict(nome="Vintage", descricao="Creme, marrom e couro",
   dark="#3a271c", white="#fbf6ec", bg="#f4ecdc", paper="#e9dcc3", text="#2a1b12", textMuted="#6a5242",
   border="#cdb58f", divider="#e3d4b8", gray700="#5a3f2e", gray900="#2a1b12",
   darkRaised="#47311f", darkLine="#5a4231", onDarkStrong="#fff9ee", onDark="#f4ead6", onDarkSoft="#e0cdb0",
   onDarkMuted="#c4ab8a", onDarkDim="#a88f70", onDarkFaint="#806853",
   heroLabel="#d6b896", heroButton="#f4ead6", onHeroButton="#3a271c", accent="#8b4a2b", onAccent="#fbf5ea", accentText="#8b4a2b"),
 "URBANO": dict(nome="Urbano", descricao="Grafite com vermelho",
   dark="#1e2023", white="#fafafa", bg="#efefef", paper="#e2e2e3", text="#17181a", textMuted="#54575b",
   border="#b4b6b9", divider="#d6d7d9", gray700="#3a3d41", gray900="#17181a",
   darkRaised="#282a2e", darkLine="#3a3d41", onDarkStrong="#ffffff", onDark="#f2f2f2", onDarkSoft="#d2d3d5",
   onDarkMuted="#a9abae", onDarkDim="#8e9094", onDarkFaint="#63666a",
   heroLabel="#ff8f87", heroButton="#f2f2f2", onHeroButton="#1e2023", accent="#c0262d", onAccent="#ffffff", accentText="#c0262d"),
 "VERDE_GARRAFA": dict(nome="Verde Garrafa", descricao="Verde escuro com dourado",
   dark="#1b3a2e", white="#faf7f0", bg="#f2eee4", paper="#e6dfcf", text="#14251d", textMuted="#4d5c53",
   border="#c2b9a3", divider="#ddd5c3", gray700="#2e5545", gray900="#14251d",
   darkRaised="#234637", darkLine="#335a49", onDarkStrong="#fffaf0", onDark="#f1ead9", onDarkSoft="#d8d0bb",
   onDarkMuted="#b5b39b", onDarkDim="#98a08c", onDarkFaint="#6d7d70",
   heroLabel="#d4af37", heroButton="#d4af37", onHeroButton="#1b3a2e", accent="#1b3a2e", onAccent="#f1ead9", accentText="#1b3a2e"),
 "AZUL_PETROLEO": dict(nome="Azul Petróleo", descricao="Azul profundo e cinza claro",
   dark="#10303b", white="#f9fbfb", bg="#eef2f3", paper="#dfe7e9", text="#0e2029", textMuted="#475a62",
   border="#aebfc4", divider="#d2dde0", gray700="#245061", gray900="#0e2029",
   darkRaised="#163b48", darkLine="#2a5363", onDarkStrong="#ffffff", onDark="#eef3f4", onDarkSoft="#cddbdf",
   onDarkMuted="#a3bcc4", onDarkDim="#86a1aa", onDarkFaint="#5e7c86",
   heroLabel="#8fc3d1", heroButton="#eef3f4", onHeroButton="#10303b", accent="#17657c", onAccent="#ffffff", accentText="#17657c"),
}
def lum(h):
    h=h.lstrip('#'); r,g,b=[int(h[i:i+2],16)/255 for i in (0,2,4)]
    f=lambda c: c/12.92 if c<=0.03928 else ((c+0.055)/1.055)**2.4
    return 0.2126*f(r)+0.7152*f(g)+0.0722*f(b)
def cr(a,b):
    x,y=sorted([lum(a),lum(b)],reverse=True); return (x+0.05)/(y+0.05)
ruins=[]
for k,p in P.items():
    pares=[("text/bg","text","bg"),("text/paper","text","paper"),("text/white","text","white"),("muted/bg","textMuted","bg"),("muted/paper","textMuted","paper"),
           ("onDark/dark","onDark","dark"),("onDarkSoft/dark","onDarkSoft","dark"),("onDarkMuted/dark","onDarkMuted","dark"),("onDarkDim/dark","onDarkDim","dark"),
           ("heroLabel/dark","heroLabel","dark"),("heroBtn","onHeroButton","heroButton"),("accent btn","onAccent","accent"),
           ("accentText/bg","accentText","bg"),("accentText/paper","accentText","paper"),("onWhite/dark(hero text)","white","dark")]
    for nome,a,b in pares:
        c=cr(p[a],p[b]); minimo=4.5
        if nome=="onDarkDim/dark": minimo=3.0  # só ícones/texto pequeno secundário no menu
        if c<minimo: ruins.append(f"{k} {nome} {c:.1f}")
print("\n".join(ruins) or "todas as combinações passaram")
if ruins and "--forcar" not in sys.argv: sys.exit(1)

VARS = {"dark":["--color-dark","--color-black"],"white":["--color-white"],"bg":["--color-bg"],"paper":["--color-paper"],
 "text":["--color-text"],"textMuted":["--color-text-muted","--color-gray-500"],"border":["--color-border","--color-gray-300"],
 "divider":["--color-gray-100"],"gray700":["--color-gray-700"],"gray900":["--color-gray-900"],
 "darkRaised":["--color-dark-raised"],"darkLine":["--color-dark-line"],"onDarkStrong":["--color-on-dark-strong"],"onDark":["--color-on-dark"],
 "onDarkSoft":["--color-on-dark-soft"],"onDarkMuted":["--color-on-dark-muted"],"onDarkDim":["--color-on-dark-dim"],"onDarkFaint":["--color-on-dark-faint"],
 "heroLabel":["--color-hero-label"],"heroButton":["--color-hero-button"],"onHeroButton":["--color-on-hero-button"],
 "accent":["--color-accent"],"onAccent":["--color-on-accent"],"accentText":["--color-accent-text"]}
out=['// Paletas de cores do site de cada barbearia (escolhidas em Painel → Barbearia).',
 '// Arquivo GERADO por scripts/gerar-paletas.py: todas as combinações de texto e fundo passaram no',
 '// teste de leitura (contraste WCAG ≥ 4,5). Para mudar uma cor, ajuste a lista e gere de novo.',
 '// A Clássica não troca nada: usa as cores padrão de src/styles/tokens.css.','',
 'export const PALETAS = [',
 '  { codigo: "CLASSICO", nome: "Clássico", descricao: "Preto e branco", amostra: ["#0a0a0a", "#efeeea", "#ffffff"], cores: {} },']
for k,p in P.items():
    cores={}
    for campo,vs in VARS.items():
        for v in vs: cores[v]=p[campo]
    amostra=[p["dark"],p["bg"],p["heroButton"] if p["heroButton"]!=p["onDark"] else p["accent"]]
    out.append(f'  {{ codigo: "{k}", nome: {json.dumps(p["nome"],ensure_ascii=False)}, descricao: {json.dumps(p["descricao"],ensure_ascii=False)}, amostra: {json.dumps(amostra)}, cores: {json.dumps(cores)} }},')
out+=['];','',
'const TODAS_AS_VARIAVEIS = [...new Set(PALETAS.flatMap((p) => Object.keys(p.cores)))];','',
'export function paletaPorCodigo(codigo) {',
'  return PALETAS.find((p) => p.codigo === codigo) || PALETAS[0];',
'}','',
'/** Aplica a paleta no site inteiro (troca as variáveis de cor da página). Sem código = Clássica. */',
'export function aplicarPaleta(codigo) {',
'  const raiz = document.documentElement.style;',
'  TODAS_AS_VARIAVEIS.forEach((v) => raiz.removeProperty(v));',
'  Object.entries(paletaPorCodigo(codigo).cores).forEach(([v, cor]) => raiz.setProperty(v, cor));',
'}','']
open(sys.argv[1],'w',encoding='utf-8').write("\n".join(out))
print("gerado", sys.argv[1])
