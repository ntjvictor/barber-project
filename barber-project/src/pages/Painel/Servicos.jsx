import { useState } from "react";
import PageHeader from "../../components/admin/PageHeader";
import Drawer from "../../components/admin/Drawer";
import ConfirmButton from "../../components/admin/ConfirmButton";
import { Badge, Button, Field } from "../../components/ui";
import api, { mensagemDeErro } from "../../services/api";
import useLista from "../../services/useLista";
import * as formatar from "../../services/formatar";
import ui from "../../components/admin/admin.module.css";

const VAZIO = { nome: "", descricao: "", preco: "", duracaoMinutos: 30, ativo: true };
const DURACOES = [15, 20, 30, 40, 45, 60, 75, 90, 120];

export default function Servicos() {
  const { dados: servicos, carregando, erro, recarregar } = useLista("/painel/servicos");
  const [editando, setEditando] = useState(null); // null = fechado · {} = novo · {id...} = editar

  async function remover(id) {
    await api.delete(`/painel/servicos/${id}`);
    recarregar();
  }

  return (
    <>
      <PageHeader
        eyebrow="Catálogo"
        title="Serviços"
        description="O que o cliente pode agendar pelo site. Serviços inativos ficam guardados, mas não aparecem para o cliente."
        action={<Button onClick={() => setEditando(VAZIO)}>Novo serviço</Button>}
      />

      {erro && <p className={ui.error}>{erro}</p>}
      {carregando ? (
        <p className={ui.loading}>Carregando…</p>
      ) : servicos.length === 0 ? (
        <div className={ui.empty}>
          <p className={ui.emptyTitle}>Nenhum serviço cadastrado.</p>
          <p className={ui.emptyText}>Comece pelo corte mais pedido da casa.</p>
          <Button variant="outline" onClick={() => setEditando(VAZIO)}>Cadastrar serviço</Button>
        </div>
      ) : (
        <table className={ui.table}>
          <thead>
            <tr>
              <th>Serviço</th>
              <th className={ui.num}>Duração</th>
              <th className={ui.num}>Preço</th>
              <th>Status</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {servicos.map((s) => (
              <tr key={s.id} className={s.ativo ? "" : ui.inactive}>
                <td>
                  <span className={ui.primary}>{s.nome}</span>
                  {s.descricao && <span className={ui.secondary}>{s.descricao}</span>}
                </td>
                <td className={ui.num}>{formatar.duracao(s.duracaoMinutos)}</td>
                <td className={ui.num}>{formatar.preco(s.preco)}</td>
                <td>{s.ativo ? <Badge>Ativo</Badge> : <Badge variant="muted">Inativo</Badge>}</td>
                <td className={ui.num}>
                  <div className={ui.actions} style={{ justifyContent: "flex-end" }}>
                    <button className={ui.rowAction} onClick={() => setEditando(s)}>Editar</button>
                    <ConfirmButton onConfirm={() => remover(s.id)} />
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      <ServicoForm
        servico={editando}
        onClose={() => setEditando(null)}
        onSaved={() => {
          setEditando(null);
          recarregar();
        }}
      />
    </>
  );
}

function ServicoForm({ servico, onClose, onSaved }) {
  const [form, setForm] = useState(VAZIO);
  const [erro, setErro] = useState("");
  const [salvando, setSalvando] = useState(false);
  const [aberto, setAberto] = useState(null);

  // Quando abre o formulário, copia os dados do serviço escolhido.
  if (servico !== aberto) {
    setAberto(servico);
    setForm(servico ? { ...VAZIO, ...servico, descricao: servico.descricao || "" } : VAZIO);
    setErro("");
  }

  const set = (campo) => (e) =>
    setForm((f) => ({ ...f, [campo]: e.target.type === "checkbox" ? e.target.checked : e.target.value }));

  async function salvar(e) {
    e.preventDefault();
    setSalvando(true);
    setErro("");
    const corpo = { ...form, preco: Number(String(form.preco).replace(",", ".")), duracaoMinutos: Number(form.duracaoMinutos) };
    try {
      if (servico.id) await api.put(`/painel/servicos/${servico.id}`, corpo);
      else await api.post("/painel/servicos", corpo);
      onSaved();
    } catch (err) {
      setErro(mensagemDeErro(err));
    } finally {
      setSalvando(false);
    }
  }

  return (
    <Drawer
      open={!!servico}
      onClose={onClose}
      eyebrow="Serviço"
      title={servico?.id ? servico.nome : "Novo serviço"}
      footer={
        <>
          {erro ? <p className={ui.error}>{erro}</p> : <span />}
          <Button type="submit" form="form-servico" disabled={salvando}>
            {salvando ? "Salvando…" : "Salvar"}
          </Button>
        </>
      }
    >
      <form id="form-servico" onSubmit={salvar} className={ui.sectionBody}>
        <Field label="Nome" name="nome" required value={form.nome} onChange={set("nome")} placeholder="Ex.: Corte masculino" />
        <Field
          label="Descrição"
          name="descricao"
          as="textarea"
          value={form.descricao}
          onChange={set("descricao")}
          hint="Opcional. Uma frase curta que ajude o cliente a escolher."
        />
        <div className={ui.grid2}>
          <Field label="Preço (R$)" name="preco" inputMode="decimal" required value={form.preco} onChange={set("preco")} placeholder="45,00" />
          <Field label="Duração" name="duracaoMinutos" as="select" value={form.duracaoMinutos} onChange={set("duracaoMinutos")}>
            {[...new Set([...DURACOES, Number(form.duracaoMinutos)])].sort((a, b) => a - b).map((m) => (
              <option key={m} value={m}>{formatar.duracao(m)}</option>
            ))}
          </Field>
        </div>
        <label className={ui.check}>
          <input type="checkbox" checked={form.ativo} onChange={set("ativo")} />
          Disponível para agendamento
        </label>
      </form>
    </Drawer>
  );
}
