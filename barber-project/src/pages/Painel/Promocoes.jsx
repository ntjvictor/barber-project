import { useState } from "react";
import PageHeader from "../../components/admin/PageHeader";
import Drawer from "../../components/admin/Drawer";
import ConfirmButton from "../../components/admin/ConfirmButton";
import { Badge, Button, Field } from "../../components/ui";
import api, { mensagemDeErro } from "../../services/api";
import useLista from "../../services/useLista";
import { DIAS_SEMANA, dataHora } from "../../services/formatar";
import ui from "../../components/admin/admin.module.css";

const DIAS = Object.keys(DIAS_SEMANA); // MONDAY ... SUNDAY

function hojeIso() {
  const d = new Date();
  return `${d.getFullYear()}-${String(d.getMonth() + 1).padStart(2, "0")}-${String(d.getDate()).padStart(2, "0")}`;
}

const VAZIO = { nome: "", percentual: "10", servicoId: "", inicio: hojeIso(), fim: "", diasSemana: [], ativa: true };

function periodo(p) {
  const de = dataHora(`${p.inicio}T12:00:00`, false);
  const ate = dataHora(`${p.fim}T12:00:00`, false);
  return de === ate ? de : `${de} até ${ate}`;
}

function situacao(p) {
  const hoje = hojeIso();
  if (!p.ativa) return <Badge variant="muted">Pausada</Badge>;
  if (p.fim < hoje) return <Badge variant="muted">Encerrada</Badge>;
  if (p.inicio > hoje) return <Badge>Agendada</Badge>;
  return <Badge variant="solid">Valendo</Badge>;
}

export default function Promocoes() {
  const { dados: promocoes, carregando, erro, recarregar } = useLista("/painel/promocoes");
  const { dados: servicos } = useLista("/painel/servicos");
  const [editando, setEditando] = useState(null);

  async function remover(id) {
    await api.delete(`/painel/promocoes/${id}`);
    recarregar();
  }

  return (
    <>
      <PageHeader
        eyebrow="Vendas"
        title="Promoções"
        description="Desconto em porcentagem, aplicado sozinho no site. Vale pelo dia do atendimento. Se duas promoções valerem no mesmo dia, o cliente ganha a maior (elas não se somam)."
        action={<Button onClick={() => setEditando(VAZIO)}>Nova promoção</Button>}
      />

      {erro && <p className={ui.error}>{erro}</p>}
      {carregando ? (
        <p className={ui.loading}>Carregando…</p>
      ) : promocoes.length === 0 ? (
        <div className={ui.empty}>
          <p className={ui.emptyTitle}>Nenhuma promoção criada.</p>
          <p className={ui.emptyText}>Ex.: “Terça do corte”, 20% de desconto toda terça-feira.</p>
          <Button variant="outline" onClick={() => setEditando(VAZIO)}>Criar promoção</Button>
        </div>
      ) : (
        <table className={ui.table}>
          <thead>
            <tr>
              <th>Promoção</th>
              <th className={ui.num}>Desconto</th>
              <th>Vale para</th>
              <th>Situação</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {promocoes.map((p) => (
              <tr key={p.id}>
                <td>
                  <span className={ui.primary}>{p.nome}</span>
                  <span className={ui.secondary}>{periodo(p)}</span>
                </td>
                <td className={ui.num}>{p.percentual}%</td>
                <td>
                  <span className={ui.primary}>{p.servicoNome || "Todos os serviços"}</span>
                  <span className={ui.secondary}>
                    {p.diasSemana.length === 0 ? "Todos os dias" : p.diasSemana.map((d) => DIAS_SEMANA[d]).join(", ")}
                  </span>
                </td>
                <td>{situacao(p)}</td>
                <td className={ui.num}>
                  <div className={ui.actions} style={{ justifyContent: "flex-end" }}>
                    <button className={ui.rowAction} onClick={() => setEditando(p)}>Editar</button>
                    <ConfirmButton onConfirm={() => remover(p.id)} />
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      <PromocaoForm
        promocao={editando}
        servicos={servicos}
        onClose={() => setEditando(null)}
        onSaved={() => {
          setEditando(null);
          recarregar();
        }}
      />
    </>
  );
}

function PromocaoForm({ promocao, servicos, onClose, onSaved }) {
  const [form, setForm] = useState(VAZIO);
  const [erro, setErro] = useState("");
  const [salvando, setSalvando] = useState(false);
  const [aberto, setAberto] = useState(null);

  if (promocao !== aberto) {
    setAberto(promocao);
    setForm(promocao ? { ...VAZIO, ...promocao, percentual: String(promocao.percentual), servicoId: promocao.servicoId ?? "" } : VAZIO);
    setErro("");
  }

  const set = (campo) => (e) =>
    setForm((f) => ({ ...f, [campo]: e.target.type === "checkbox" ? e.target.checked : e.target.value }));

  function alternarDia(dia) {
    setForm((f) => ({
      ...f,
      diasSemana: f.diasSemana.includes(dia) ? f.diasSemana.filter((d) => d !== dia) : [...f.diasSemana, dia],
    }));
  }

  async function salvar(e) {
    e.preventDefault();
    setErro("");
    if (!form.fim) return setErro("Informe até quando a promoção vale.");
    setSalvando(true);
    const corpo = {
      ...form,
      percentual: Number(form.percentual),
      servicoId: form.servicoId ? Number(form.servicoId) : null,
    };
    try {
      if (promocao.id) await api.put(`/painel/promocoes/${promocao.id}`, corpo);
      else await api.post("/painel/promocoes", corpo);
      onSaved();
    } catch (err) {
      setErro(mensagemDeErro(err));
    } finally {
      setSalvando(false);
    }
  }

  return (
    <Drawer
      open={!!promocao}
      onClose={onClose}
      eyebrow="Promoção"
      title={promocao?.id ? promocao.nome : "Nova promoção"}
      footer={
        <>
          {erro ? <p className={ui.error}>{erro}</p> : <span />}
          <Button type="submit" form="form-promocao" disabled={salvando}>{salvando ? "Salvando…" : "Salvar"}</Button>
        </>
      }
    >
      <form id="form-promocao" onSubmit={salvar} className={ui.sectionBody}>
        <Field label="Nome" name="nome" required value={form.nome} onChange={set("nome")} placeholder="Ex.: Terça do corte" hint="Aparece para o cliente no site." />
        <div className={ui.grid2}>
          <Field label="Desconto (%)" name="percentual" type="number" min="1" max="90" required value={form.percentual} onChange={set("percentual")} />
          <Field label="Serviço" name="servicoId" as="select" value={form.servicoId} onChange={set("servicoId")}>
            <option value="">Todos os serviços</option>
            {servicos.map((s) => <option key={s.id} value={s.id}>{s.nome}</option>)}
          </Field>
        </div>
        <div className={ui.grid2}>
          <Field label="Vale de" name="inicio" type="date" required value={form.inicio} onChange={set("inicio")} />
          <Field label="Até" name="fim" type="date" required value={form.fim} onChange={set("fim")} />
        </div>

        <div>
          <span className="eyebrow">Só nestes dias da semana</span>
          <div style={{ display: "flex", flexWrap: "wrap", gap: "12px 20px", marginTop: 12 }}>
            {DIAS.map((d) => (
              <label key={d} className={ui.check}>
                <input type="checkbox" checked={form.diasSemana.includes(d)} onChange={() => alternarDia(d)} />
                {DIAS_SEMANA[d]}
              </label>
            ))}
          </div>
          <p className={ui.secondary} style={{ marginTop: 8 }}>Nenhum marcado = vale todos os dias.</p>
        </div>

        <label className={ui.check}>
          <input type="checkbox" checked={form.ativa} onChange={set("ativa")} />
          Promoção ativa
        </label>
      </form>
    </Drawer>
  );
}
