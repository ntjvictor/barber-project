import { useEffect, useState } from "react";
import PageHeader from "../../components/admin/PageHeader";
import ConfirmButton from "../../components/admin/ConfirmButton";
import { Badge, Button, Field } from "../../components/ui";
import api, { mensagemDeErro } from "../../services/api";
import useLista from "../../services/useLista";
import * as formatar from "../../services/formatar";
import ui from "../../components/admin/admin.module.css";
import styles from "./Horarios.module.css";

const TIPOS = {
  FERIADO: { label: "Feriado", hint: "A barbearia toda fecha." },
  FOLGA: { label: "Folga", hint: "Um barbeiro não atende." },
  BLOQUEIO: { label: "Bloqueio", hint: "Período sem atendimento, da barbearia ou de um barbeiro." },
};

export default function Horarios() {
  return (
    <>
      <PageHeader
        eyebrow="Agenda"
        title="Horários"
        description="Defina quando a barbearia atende. O site só vai oferecer horários dentro destes períodos."
      />
      <Funcionamento />
      <Bloqueios />
    </>
  );
}

// ---------- Horário de funcionamento ----------

function Funcionamento() {
  const { dados, carregando, erro: erroCarregar } = useLista("/painel/horarios");
  const [dias, setDias] = useState([]);
  const [salvando, setSalvando] = useState(false);
  const [mensagem, setMensagem] = useState({ ok: "", erro: "" });

  useEffect(() => {
    setDias(dados.map((d) => ({
      ...d,
      abre: formatar.hora(d.abre),
      fecha: formatar.hora(d.fecha),
      pausaInicio: formatar.hora(d.pausaInicio),
      pausaFim: formatar.hora(d.pausaFim),
    })));
  }, [dados]);

  function alterar(i, campo, valor) {
    setMensagem({ ok: "", erro: "" });
    setDias((atual) => atual.map((d, j) => {
      if (j !== i) return d;
      const novo = { ...d, [campo]: valor };
      // Ao abrir um dia que estava fechado, sugere um horário.
      if (campo === "aberto" && valor && !d.abre) Object.assign(novo, { abre: "09:00", fecha: "19:00" });
      return novo;
    }));
  }

  async function salvar() {
    setSalvando(true);
    setMensagem({ ok: "", erro: "" });
    const corpo = dias.map((d) => ({
      diaSemana: d.diaSemana,
      aberto: d.aberto,
      abre: d.aberto ? d.abre || null : null,
      fecha: d.aberto ? d.fecha || null : null,
      pausaInicio: d.aberto ? d.pausaInicio || null : null,
      pausaFim: d.aberto ? d.pausaFim || null : null,
    }));
    try {
      await api.put("/painel/horarios", { dias: corpo });
      setMensagem({ ok: "Horários salvos.", erro: "" });
    } catch (err) {
      setMensagem({ ok: "", erro: mensagemDeErro(err) });
    } finally {
      setSalvando(false);
    }
  }

  return (
    <section className={ui.section}>
      <div>
        <h2 className={ui.sectionTitle}>Funcionamento</h2>
        <p className={ui.sectionHint}>A pausa é opcional, por exemplo o horário de almoço.</p>
      </div>
      <div className={ui.sectionBody}>
        {erroCarregar && <p className={ui.error}>{erroCarregar}</p>}
        {carregando ? (
          <p className={ui.loading}>Carregando…</p>
        ) : (
          <>
            <div className={styles.week}>
              <div className={`${styles.row} ${styles.head}`}>
                <span>Dia</span>
                <span>Abre</span>
                <span>Fecha</span>
                <span>Pausa</span>
                <span />
              </div>
              {dias.map((d, i) => (
                <div key={d.diaSemana} className={`${styles.row} ${d.aberto ? "" : styles.closed}`}>
                  <label className={ui.check}>
                    <input type="checkbox" checked={d.aberto} onChange={(e) => alterar(i, "aberto", e.target.checked)} />
                    <span className={styles.day}>{formatar.DIAS_SEMANA[d.diaSemana]}</span>
                  </label>
                  {d.aberto ? (
                    <>
                      <input className={styles.time} type="time" value={d.abre} onChange={(e) => alterar(i, "abre", e.target.value)} aria-label="Abre" />
                      <input className={styles.time} type="time" value={d.fecha} onChange={(e) => alterar(i, "fecha", e.target.value)} aria-label="Fecha" />
                      <span className={styles.pause}>
                        <input className={styles.time} type="time" value={d.pausaInicio} onChange={(e) => alterar(i, "pausaInicio", e.target.value)} aria-label="Início da pausa" />
                        <span className={styles.dash}>–</span>
                        <input className={styles.time} type="time" value={d.pausaFim} onChange={(e) => alterar(i, "pausaFim", e.target.value)} aria-label="Fim da pausa" />
                      </span>
                    </>
                  ) : (
                    <span className={styles.closedLabel}>Fechado</span>
                  )}
                </div>
              ))}
            </div>
            <div className={ui.actions}>
              <Button onClick={salvar} disabled={salvando}>{salvando ? "Salvando…" : "Salvar horários"}</Button>
              {mensagem.ok && <p className={ui.ok}>{mensagem.ok}</p>}
              {mensagem.erro && <p className={ui.error}>{mensagem.erro}</p>}
            </div>
          </>
        )}
      </div>
    </section>
  );
}

// ---------- Folgas, feriados e bloqueios ----------

const NOVO = { tipo: "FERIADO", barbeiroId: "", diaInteiro: true, dataInicio: "", dataFim: "", horaInicio: "09:00", horaFim: "12:00", motivo: "" };

function proximoDia(data) {
  const [ano, mes, dia] = data.split("-").map(Number);
  return new Date(Date.UTC(ano, mes - 1, dia + 1)).toISOString().slice(0, 10);
}

function Bloqueios() {
  const { dados: bloqueios, recarregar } = useLista("/painel/bloqueios");
  const { dados: barbeiros } = useLista("/painel/barbeiros");
  const [form, setForm] = useState(NOVO);
  const [erro, setErro] = useState("");
  const [salvando, setSalvando] = useState(false);

  const set = (campo) => (e) => {
    const valor = e.target.type === "checkbox" ? e.target.checked : e.target.value;
    setForm((f) => ({ ...f, [campo]: valor, ...(campo === "tipo" && valor === "FERIADO" ? { barbeiroId: "", diaInteiro: true } : {}) }));
  };

  async function adicionar(e) {
    e.preventDefault();
    setErro("");
    if (!form.dataInicio) return setErro("Escolha a data.");
    const dataFim = form.dataFim || form.dataInicio;

    // Dia inteiro: de 00:00 do primeiro dia até 00:00 do dia seguinte ao último.
    const inicio = form.diaInteiro ? `${form.dataInicio}T00:00:00` : `${form.dataInicio}T${form.horaInicio}:00`;
    const fim = form.diaInteiro ? `${proximoDia(dataFim)}T00:00:00` : `${dataFim}T${form.horaFim}:00`;

    setSalvando(true);
    try {
      await api.post("/painel/bloqueios", {
        tipo: form.tipo,
        barbeiroId: form.barbeiroId ? Number(form.barbeiroId) : null,
        inicio,
        fim,
        motivo: form.motivo || null,
      });
      setForm({ ...NOVO, tipo: form.tipo });
      recarregar();
    } catch (err) {
      setErro(mensagemDeErro(err));
    } finally {
      setSalvando(false);
    }
  }

  async function remover(id) {
    await api.delete(`/painel/bloqueios/${id}`);
    recarregar();
  }

  function periodo(b) {
    const inicio = new Date(b.inicio);
    const fim = new Date(b.fim);
    const diaInteiro = inicio.getHours() === 0 && inicio.getMinutes() === 0 && fim.getHours() === 0 && fim.getMinutes() === 0;
    if (diaInteiro) {
      const ultimo = new Date(fim.getTime() - 1);
      const a = formatar.dataHora(b.inicio, false);
      const z = formatar.dataHora(ultimo, false);
      return a === z ? `${a} · dia inteiro` : `${a} até ${z}`;
    }
    return `${formatar.dataHora(b.inicio)} até ${formatar.dataHora(b.fim)}`;
  }

  return (
    <section className={ui.section}>
      <div>
        <h2 className={ui.sectionTitle}>Folgas, feriados e bloqueios</h2>
        <p className={ui.sectionHint}>{TIPOS[form.tipo].hint}</p>
      </div>
      <div className={ui.sectionBody}>
        <form onSubmit={adicionar} className={styles.blockForm}>
          <div className={ui.grid2}>
            <Field label="Tipo" name="tipo" as="select" value={form.tipo} onChange={set("tipo")}>
              {Object.entries(TIPOS).map(([v, t]) => <option key={v} value={v}>{t.label}</option>)}
            </Field>
            {form.tipo !== "FERIADO" ? (
              <Field label="Barbeiro" name="barbeiroId" as="select" value={form.barbeiroId} onChange={set("barbeiroId")}>
                {form.tipo === "BLOQUEIO" && <option value="">Barbearia toda</option>}
                {form.tipo === "FOLGA" && <option value="">Escolha…</option>}
                {barbeiros.filter((b) => b.ativo).map((b) => <option key={b.id} value={b.id}>{b.name}</option>)}
              </Field>
            ) : (
              <Field label="Motivo" name="motivo" value={form.motivo} onChange={set("motivo")} placeholder="Ex.: Natal" />
            )}
          </div>

          <label className={ui.check}>
            <input type="checkbox" checked={form.diaInteiro} onChange={set("diaInteiro")} disabled={form.tipo === "FERIADO"} />
            Dia inteiro
          </label>

          <div className={ui.grid2}>
            <Field label="De" name="dataInicio" type="date" value={form.dataInicio} onChange={set("dataInicio")} />
            <Field label="Até" name="dataFim" type="date" value={form.dataFim} onChange={set("dataFim")} hint="Vazio = mesmo dia." />
          </div>
          {!form.diaInteiro && (
            <div className={ui.grid2}>
              <Field label="Das" name="horaInicio" type="time" value={form.horaInicio} onChange={set("horaInicio")} />
              <Field label="Às" name="horaFim" type="time" value={form.horaFim} onChange={set("horaFim")} />
            </div>
          )}
          {form.tipo !== "FERIADO" && (
            <Field label="Motivo" name="motivo" value={form.motivo} onChange={set("motivo")} hint="Opcional." />
          )}

          <div className={ui.actions}>
            <Button type="submit" variant="outline" disabled={salvando}>{salvando ? "Adicionando…" : "Adicionar"}</Button>
            {erro && <p className={ui.error}>{erro}</p>}
          </div>
        </form>

        {bloqueios.length > 0 && (
          <table className={ui.table}>
            <thead>
              <tr>
                <th>Período</th>
                <th>Tipo</th>
                <th>Quem</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {bloqueios.map((b) => (
                <tr key={b.id}>
                  <td>
                    <span className={ui.primary}>{periodo(b)}</span>
                    {b.motivo && <span className={ui.secondary}>{b.motivo}</span>}
                  </td>
                  <td><Badge variant={b.tipo === "FERIADO" ? "solid" : "outline"}>{TIPOS[b.tipo].label}</Badge></td>
                  <td>{b.barbeiroNome || "Barbearia toda"}</td>
                  <td className={ui.num}><ConfirmButton onConfirm={() => remover(b.id)} /></td>
                </tr>
              ))}
            </tbody>
          </table>
        )}
      </div>
    </section>
  );
}
