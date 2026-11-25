import { useState } from "react";
import PageHeader from "../../components/admin/PageHeader";
import Drawer from "../../components/admin/Drawer";
import ConfirmButton from "../../components/admin/ConfirmButton";
import { Badge, Button, Field } from "../../components/ui";
import api, { mensagemDeErro } from "../../services/api";
import useLista from "../../services/useLista";
import * as formatar from "../../services/formatar";
import ui from "../../components/admin/admin.module.css";

const VAZIO = { nome: "", descricao: "", preco: "", estoque: "", ativo: true };

export default function Produtos() {
  const { dados: produtos, carregando, erro, recarregar } = useLista("/painel/produtos");
  const [editando, setEditando] = useState(null);

  async function remover(id) {
    await api.delete(`/painel/produtos/${id}`);
    recarregar();
  }

  return (
    <>
      <PageHeader
        eyebrow="Catálogo"
        title="Produtos"
        description="Pomadas, óleos e tudo que a barbearia vende no balcão."
        action={<Button onClick={() => setEditando(VAZIO)}>Novo produto</Button>}
      />

      {erro && <p className={ui.error}>{erro}</p>}
      {carregando ? (
        <p className={ui.loading}>Carregando…</p>
      ) : produtos.length === 0 ? (
        <div className={ui.empty}>
          <p className={ui.emptyTitle}>Nenhum produto cadastrado.</p>
          <p className={ui.emptyText}>Cadastre os produtos para acompanhar estoque e vendas.</p>
          <Button variant="outline" onClick={() => setEditando(VAZIO)}>Cadastrar produto</Button>
        </div>
      ) : (
        <table className={ui.table}>
          <thead>
            <tr>
              <th>Produto</th>
              <th className={ui.num}>Estoque</th>
              <th className={ui.num}>Preço</th>
              <th>Status</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {produtos.map((p) => (
              <tr key={p.id} className={p.ativo ? "" : ui.inactive}>
                <td>
                  <span className={ui.primary}>{p.nome}</span>
                  {p.descricao && <span className={ui.secondary}>{p.descricao}</span>}
                </td>
                <td className={ui.num}>{p.estoque ?? "—"}</td>
                <td className={ui.num}>{formatar.preco(p.preco)}</td>
                <td>{p.ativo ? <Badge>À venda</Badge> : <Badge variant="muted">Inativo</Badge>}</td>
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

      <ProdutoForm
        produto={editando}
        onClose={() => setEditando(null)}
        onSaved={() => {
          setEditando(null);
          recarregar();
        }}
      />
    </>
  );
}

function ProdutoForm({ produto, onClose, onSaved }) {
  const [form, setForm] = useState(VAZIO);
  const [erro, setErro] = useState("");
  const [salvando, setSalvando] = useState(false);
  const [aberto, setAberto] = useState(null);

  if (produto !== aberto) {
    setAberto(produto);
    setForm(produto ? { ...VAZIO, ...produto, descricao: produto.descricao || "", estoque: produto.estoque ?? "" } : VAZIO);
    setErro("");
  }

  const set = (campo) => (e) =>
    setForm((f) => ({ ...f, [campo]: e.target.type === "checkbox" ? e.target.checked : e.target.value }));

  async function salvar(e) {
    e.preventDefault();
    setSalvando(true);
    setErro("");
    const corpo = {
      ...form,
      preco: Number(String(form.preco).replace(",", ".")),
      estoque: form.estoque === "" ? null : Number(form.estoque),
    };
    try {
      if (produto.id) await api.put(`/painel/produtos/${produto.id}`, corpo);
      else await api.post("/painel/produtos", corpo);
      onSaved();
    } catch (err) {
      setErro(mensagemDeErro(err));
    } finally {
      setSalvando(false);
    }
  }

  return (
    <Drawer
      open={!!produto}
      onClose={onClose}
      eyebrow="Produto"
      title={produto?.id ? produto.nome : "Novo produto"}
      footer={
        <>
          {erro ? <p className={ui.error}>{erro}</p> : <span />}
          <Button type="submit" form="form-produto" disabled={salvando}>
            {salvando ? "Salvando…" : "Salvar"}
          </Button>
        </>
      }
    >
      <form id="form-produto" onSubmit={salvar} className={ui.sectionBody}>
        <Field label="Nome" name="nome" required value={form.nome} onChange={set("nome")} placeholder="Ex.: Pomada modeladora" />
        <Field label="Descrição" name="descricao" as="textarea" value={form.descricao} onChange={set("descricao")} hint="Opcional." />
        <div className={ui.grid2}>
          <Field label="Preço (R$)" name="preco" inputMode="decimal" required value={form.preco} onChange={set("preco")} placeholder="39,90" />
          <Field
            label="Estoque"
            name="estoque"
            type="number"
            min="0"
            value={form.estoque}
            onChange={set("estoque")}
            hint="Deixe vazio se não controla."
          />
        </div>
        <label className={ui.check}>
          <input type="checkbox" checked={form.ativo} onChange={set("ativo")} />
          À venda
        </label>
      </form>
    </Drawer>
  );
}
