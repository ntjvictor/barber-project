import { useEffect, useState } from "react";
import { useBarbearia } from "../../components/BarbeariaLayout";
import PageHeader from "../../components/admin/PageHeader";
import { Button, Field } from "../../components/ui";
import api, { mensagemDeErro } from "../../services/api";
import useLista from "../../services/useLista";
import { arquivoUrl } from "../../services/formatar";
import { UploadButton, enviarImagem } from "../../components/admin/Upload";
import ui from "../../components/admin/admin.module.css";
import styles from "./Barbearia.module.css";
import ContaAsaas from "./ContaAsaas";
import { rota } from "../../services/site";
import { PALETAS, aplicarPaleta } from "../../services/paletas";

const PRAZOS = [
  [0, "Até o horário marcado"],
  [30, "30 minutos antes"],
  [60, "1 hora antes"],
  [120, "2 horas antes"],
  [180, "3 horas antes"],
  [360, "6 horas antes"],
  [720, "12 horas antes"],
  [1440, "1 dia antes"],
  [2880, "2 dias antes"],
];

const INTERVALOS = [
  [15, "De 15 em 15 minutos"],
  [20, "De 20 em 20 minutos"],
  [30, "De 30 em 30 minutos"],
  [60, "De hora em hora"],
];

const POLITICAS = [
  ["CLIENTE_ESCOLHE", "O cliente escolhe: dinheiro de volta ou crédito"],
  ["CREDITO", "Sempre vira crédito para o próximo corte"],
  ["REEMBOLSO", "Sempre devolve o dinheiro"],
];

const MAX_FOTOS = 4;


export default function Barbearia() {
  const barbearia = useBarbearia();
  const { dados, carregando, erro: erroCarregar } = useLista("/painel/barbearia", null);
  const [form, setForm] = useState(null);
  const [salvando, setSalvando] = useState(false);
  const [enviando, setEnviando] = useState(false);
  const [mensagem, setMensagem] = useState({ ok: "", erro: "" });
  const [conta, setConta] = useState(null); // conta Asaas da barbearia (seção Pagamentos)

  useEffect(() => {
    api.get("/painel/asaas").then((res) => setConta(res.data)).catch(() => setConta(null));
  }, []);

  // Prévia: a paleta clicada já pinta a tela. Se sair sem salvar, volta para a paleta salva.
  const paletaSalva = barbearia.paleta;
  const paletaEscolhida = form?.paleta;
  useEffect(() => {
    if (paletaEscolhida) aplicarPaleta(paletaEscolhida);
  }, [paletaEscolhida]);
  useEffect(() => () => aplicarPaleta(paletaSalva), [paletaSalva]);

  useEffect(() => {
    if (dados) {
      setForm({
        ...dados,
        sobre: dados.sobre || "",
        apresentacao: dados.apresentacao || "",
        endereco: dados.endereco || "",
        whatsapp: dados.whatsapp || "",
        telefone: dados.telefone || "",
        instagram: dados.instagram || "",
        email: dados.email || "",
        fotos: dados.fotos || [],
        paleta: dados.paleta || "CLASSICO",
      });
    }
  }, [dados]);

  if (carregando || !form) {
    return (
      <>
        <PageHeader eyebrow="Configurações" title="Barbearia" />
        {erroCarregar ? <p className={ui.error}>{erroCarregar}</p> : <p className={ui.loading}>Carregando…</p>}
      </>
    );
  }

  const set = (campo) => (e) => {
    setMensagem({ ok: "", erro: "" });
    setForm((f) => ({ ...f, [campo]: e.target.value }));
  };

  async function upload(arquivos, onde) {
    setEnviando(true);
    setMensagem({ ok: "", erro: "" });
    try {
      if (onde === "logo") {
        const url = await enviarImagem(arquivos[0]);
        setForm((f) => ({ ...f, logoUrl: url }));
      } else if (onde === "topo" || onde === "login") {
        const url = await enviarImagem(arquivos[0]);
        setForm((f) => ({ ...f, [onde === "topo" ? "imagemTopoUrl" : "imagemLoginUrl"]: url }));
      } else {
        const espaco = MAX_FOTOS - form.fotos.length;
        const urls = [];
        for (const a of Array.from(arquivos).slice(0, espaco)) urls.push(await enviarImagem(a));
        setForm((f) => ({ ...f, fotos: [...f.fotos, ...urls] }));
      }
    } catch (err) {
      setMensagem({ ok: "", erro: mensagemDeErro(err, "Não foi possível enviar a imagem.") });
    } finally {
      setEnviando(false);
    }
  }

  async function salvar(e) {
    e.preventDefault();
    setSalvando(true);
    setMensagem({ ok: "", erro: "" });
    try {
      await api.put("/painel/barbearia", {
        ...form,
        prazoCancelamentoMinutos: Number(form.prazoCancelamentoMinutos),
        intervaloAgendaMinutos: Number(form.intervaloAgendaMinutos),
      });
      await barbearia.recarregar();
      setMensagem({ ok: "Alterações salvas. O site já está atualizado.", erro: "" });
    } catch (err) {
      setMensagem({ ok: "", erro: mensagemDeErro(err) });
    } finally {
      setSalvando(false);
    }
  }

  return (
    <>
    <form onSubmit={salvar}>
      <PageHeader
        eyebrow="Configurações"
        title="Barbearia"
        description="Estas informações aparecem no site da barbearia."
        action={
          <a className={ui.rowAction} href={rota(barbearia.slug)} target="_blank" rel="noreferrer">
            Ver site ↗
          </a>
        }
      />

      <section className={ui.section}>
        <div>
          <h2 className={ui.sectionTitle}>Identidade</h2>
          <p className={ui.sectionHint}>Nome e logo exibidos no topo do site.</p>
        </div>
        <div className={ui.sectionBody}>
          <Field label="Nome da barbearia" name="nome" required value={form.nome} onChange={set("nome")} />
          <div className={styles.logoRow}>
            <div className={styles.logoBox}>
              {form.logoUrl ? <img src={arquivoUrl(form.logoUrl)} alt="Logo" /> : <span>Sem logo</span>}
            </div>
            <div className={styles.logoActions}>
              <UploadButton label={form.logoUrl ? "Trocar logo" : "Enviar logo"} disabled={enviando} onFiles={(f) => upload(f, "logo")} />
              {form.logoUrl && (
                <button type="button" className={ui.rowAction} onClick={() => setForm((f) => ({ ...f, logoUrl: null }))}>
                  Remover
                </button>
              )}
              <span className={styles.hint}>Aparece num círculo no topo do site. Imagem quadrada fica melhor. Até 5 MB.</span>
            </div>
          </div>
          <Field
            label="Apresentação curta"
            name="apresentacao"
            as="textarea"
            rows={3}
            maxLength={240}
            value={form.apresentacao}
            onChange={set("apresentacao")}
            hint={`Uma ou duas frases que aparecem no topo do site, embaixo da logo. ${form.apresentacao.length} de 240.`}
            placeholder="Ex.: Corte clássico, barba na navalha e um bom café, no centro de BH desde 2025."
          />
        </div>
      </section>

      <section className={ui.section}>
        <div>
          <h2 className={ui.sectionTitle}>Cores do site</h2>
          <p className={ui.sectionHint}>
            Clique para ver como fica. O site só muda depois de salvar.
          </p>
        </div>
        <div className={ui.sectionBody}>
          <div className={styles.paletas} role="radiogroup" aria-label="Paleta de cores do site">
            {PALETAS.map((p) => {
              const ativa = form.paleta === p.codigo;
              return (
                <button
                  key={p.codigo}
                  type="button"
                  role="radio"
                  aria-checked={ativa}
                  className={`${styles.paleta} ${ativa ? styles.paletaAtiva : ""}`}
                  onClick={() => { setMensagem({ ok: "", erro: "" }); setForm((f) => ({ ...f, paleta: p.codigo })); }}
                >
                  <span className={styles.amostra} aria-hidden="true">
                    {p.amostra.map((cor, i) => <span key={i} style={{ background: cor }} />)}
                  </span>
                  <span className={styles.paletaNome}>{p.nome}</span>
                  <span className={styles.paletaDescricao}>{p.descricao}</span>
                  {ativa && <span className={styles.paletaMarca}>✓ Escolhida</span>}
                </button>
              );
            })}
          </div>
        </div>
      </section>

      <section className={ui.section}>
        <div>
          <h2 className={ui.sectionTitle}>Imagens de fundo</h2>
          <p className={ui.sectionHint}>
            Para combinar com o site, a imagem fica em preto e branco com a cor da sua paleta por cima.
            A prévia já mostra como vai ficar.
          </p>
        </div>
        <div className={ui.sectionBody}>
          <div className={styles.fundos}>
            {[
              { onde: "topo", campo: "imagemTopoUrl", titulo: "Topo da página inicial", padrao: "Sem imagem: fundo na cor sólida da paleta." },
              { onde: "login", campo: "imagemLoginUrl", titulo: "Tela de entrar", padrao: "Sem imagem: fundo na cor sólida da paleta." },
            ].map(({ onde, campo, titulo, padrao }) => (
              <div key={onde} className={styles.fundo}>
                <span className={styles.fundoTitulo}>{titulo}</span>
                <div className={styles.fundoPrevia}>
                  {form[campo] && (
                    <span className={styles.fundoFoto} style={{ backgroundImage: `url(${arquivoUrl(form[campo])})` }} />
                  )}
                  <span className={styles.fundoCamada} />
                  <span className={styles.fundoTexto}>{form.nome}</span>
                </div>
                <div className={styles.logoActions}>
                  <UploadButton label={form[campo] ? "Trocar imagem" : "Enviar imagem"} disabled={enviando}
                                onFiles={(f) => upload(f, onde)} />
                  {form[campo] && (
                    <button type="button" className={ui.rowAction} onClick={() => setForm((f) => ({ ...f, [campo]: null }))}>
                      Remover
                    </button>
                  )}
                  <span className={styles.hint}>{form[campo] ? "Imagem deitada (horizontal) fica melhor. Até 5 MB." : padrao}</span>
                </div>
              </div>
            ))}
          </div>
        </div>
      </section>

      <section className={ui.section}>
        <div>
          <h2 className={ui.sectionTitle}>Sobre</h2>
          <p className={ui.sectionHint}>Conte a história da casa, com as suas palavras.</p>
        </div>
        <div className={ui.sectionBody}>
          <Field
            label="Texto de apresentação"
            name="sobre"
            as="textarea"
            rows={7}
            maxLength={2000}
            value={form.sobre}
            onChange={set("sobre")}
            hint={`${form.sobre.length} de 2000 caracteres`}
          />
        </div>
      </section>

      <section className={ui.section}>
        <div>
          <h2 className={ui.sectionTitle}>Contato</h2>
          <p className={ui.sectionHint}>Os botões do site só aparecem para os campos preenchidos.</p>
        </div>
        <div className={ui.sectionBody}>
          <Field label="Endereço" name="endereco" value={form.endereco} onChange={set("endereco")} placeholder="Rua, número, bairro, cidade" />
          <div className={ui.grid2}>
            <Field label="WhatsApp" name="whatsapp" type="tel" value={form.whatsapp} onChange={set("whatsapp")} placeholder="(31) 99999-0000" />
            <Field label="Telefone" name="telefone" type="tel" value={form.telefone} onChange={set("telefone")} />
            <Field label="Instagram" name="instagram" value={form.instagram} onChange={set("instagram")} placeholder="@suabarbearia" />
            <Field label="E-mail" name="email" type="email" value={form.email} onChange={set("email")} />
          </div>
        </div>
      </section>

      <section className={ui.section}>
        <div>
          <h2 className={ui.sectionTitle}>Fotos</h2>
          <p className={ui.sectionHint}>Até {MAX_FOTOS} fotos. Elas aparecem no site do jeito que você enviar (coloridas ou em preto e branco).</p>
        </div>
        <div className={ui.sectionBody}>
          {form.fotos.length > MAX_FOTOS && (
            <p className={ui.error}>
              Agora o limite é de {MAX_FOTOS} fotos. Remova {form.fotos.length - MAX_FOTOS} para poder salvar (o site já mostra só as {MAX_FOTOS} primeiras).
            </p>
          )}
          <div className={styles.photos}>
            {form.fotos.map((url, i) => (
              <figure key={url} className={styles.photo}>
                <img src={arquivoUrl(url)} alt={`Foto ${i + 1}`} />
                <figcaption className={styles.photoBar}>
                  <span>{i === 0 ? "Principal" : String(i + 1).padStart(2, "0")}</span>
                  <span className={styles.photoActions}>
                    {i > 0 && (
                      <button type="button" onClick={() => setForm((f) => ({ ...f, fotos: [url, ...f.fotos.filter((x) => x !== url)] }))}>
                        Tornar principal
                      </button>
                    )}
                    <button type="button" onClick={() => setForm((f) => ({ ...f, fotos: f.fotos.filter((x) => x !== url) }))}>
                      Remover
                    </button>
                  </span>
                </figcaption>
              </figure>
            ))}
            {form.fotos.length < MAX_FOTOS && (
              <div className={styles.addPhoto}>
                <UploadButton label="Adicionar fotos" multiple disabled={enviando} onFiles={(f) => upload(f, "fotos")} />
              </div>
            )}
          </div>
        </div>
      </section>

      <section className={ui.section}>
        <div>
          <h2 className={ui.sectionTitle}>Agendamento</h2>
          <p className={ui.sectionHint}>Como os horários aparecem para o cliente e até quando ele pode desmarcar.</p>
        </div>
        <div className={ui.sectionBody}>
          <Field
            label="Horários oferecidos"
            name="intervaloAgendaMinutos"
            as="select"
            value={form.intervaloAgendaMinutos}
            onChange={set("intervaloAgendaMinutos")}
            hint="Ex.: de 30 em 30 minutos mostra 09:00, 09:30, 10:00…"
          >
            {INTERVALOS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
          </Field>
          <Field
            label="Cancelar ou remarcar até"
            name="prazoCancelamentoMinutos"
            as="select"
            value={form.prazoCancelamentoMinutos}
            onChange={set("prazoCancelamentoMinutos")}
          >
            {PRAZOS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
          </Field>
          <label className={ui.check}>
            <input
              type="checkbox"
              checked={!!form.aceitaPagamentoOnline && !!conta?.conectada}
              disabled={!conta?.conectada}
              onChange={(e) => setForm((f) => ({ ...f, aceitaPagamentoOnline: e.target.checked }))}
            />
            Aceitar pagamento online (Pix ou cartão)
          </label>
          {conta && !conta.conectada && (
            <p className={ui.sectionHint}>
              Para ligar, conecte antes a conta Asaas da barbearia em <a href="#pagamentos">Pagamentos</a>, logo abaixo.
            </p>
          )}
          <Field
            label="Corte pago e cancelado dentro do prazo"
            name="politicaCancelamentoPago"
            as="select"
            value={form.politicaCancelamentoPago}
            onChange={set("politicaCancelamentoPago")}
          >
            {POLITICAS.map(([v, l]) => <option key={v} value={v}>{l}</option>)}
          </Field>
        </div>
      </section>

      <div className={styles.saveBar}>
        <div>
          {enviando && <p className={ui.loading}>Enviando imagem…</p>}
          {mensagem.ok && <p className={ui.ok}>{mensagem.ok}</p>}
          {mensagem.erro && <p className={ui.error}>{mensagem.erro}</p>}
        </div>
        <Button type="submit" size="lg" disabled={salvando || enviando}>
          {salvando ? "Salvando…" : "Salvar alterações"}
        </Button>
      </div>
    </form>

    <ContaAsaas
      conta={conta}
      onMudou={(c) => {
        setConta(c);
        if (!c.conectada) setForm((f) => ({ ...f, aceitaPagamentoOnline: false }));
      }}
    />
    </>
  );
}
