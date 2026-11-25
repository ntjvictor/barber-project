import { useState } from "react";
import PageHeader from "../../components/admin/PageHeader";
import Drawer from "../../components/admin/Drawer";
import ConfirmButton from "../../components/admin/ConfirmButton";
import { Badge, Button, Field } from "../../components/ui";
import api, { mensagemDeErro } from "../../services/api";
import useLista from "../../services/useLista";
import { dataHora, preco } from "../../services/formatar";
import ui from "../../components/admin/admin.module.css";

const VAZIO = { nome: "", descricao: "", preco: "", usosPorMes: "", servicoIds: [], ativo: true };

const STATUS = {
  PENDENTE: ["Aguardando 1º pagamento", "muted"],
  ATIVA: ["Ativa", "solid"],
  SUSPENSA: ["Suspensa", "outline"],
  CANCELADA: ["Cancelada", "muted"],
};

export default function Planos() {
  const { dados: planos, carregando, erro, recarregar } = useLista("/painel/planos");
  const { dados: assinaturas, recarregar: recarregarAssinaturas } = useLista("/painel/assinaturas");
  const [erroAssinatura, setErroAssinatura] = useState("");

  async function cancelarAssinatura(id, reembolsar) {
    setErroAssinatura("");
    try {
      await api.post(`/painel/assinaturas/${id}/cancelar`, { reembolsar });
      recarregarAssinaturas();
    } catch (err) {
      setErroAssinatura(mensagemDeErro(err));
    }
  }
  const { dados: servicos } = useLista("/painel/servicos");
  const [editando, setEditando] = useState(null);

  return (
    <>
      <PageHeader
        eyebrow="Vendas"
        title="Planos"
        description="Mensalidade cobrada todo mês, automaticamente, no Pix ou cartão. Quem assina agenda sem pagar na hora. Se o pagamento falhar, o plano fica suspenso até ser pago; se o cliente cancelar, ele vale até o fim do mês já pago."
        action={<Button onClick={() => setEditando(VAZIO)}>Novo plano</Button>}
      />

      {erro && <p className={ui.error}>{erro}</p>}
      {carregando ? (
        <p className={ui.loading}>Carregando…</p>
      ) : planos.length === 0 ? (
        <div className={ui.empty}>
          <p className={ui.emptyTitle}>Nenhum plano criado.</p>
          <p className={ui.emptyText}>Ex.: “Mensal”, 4 cortes por mês por R$ 120,00.</p>
          <Button variant="outline" onClick={() => setEditando(VAZIO)}>Criar plano</Button>
        </div>
      ) : (
        <table className={ui.table}>
          <thead>
            <tr>
              <th>Plano</th>
              <th>Cobre</th>
              <th className={ui.num}>Por mês</th>
              <th>Status</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {planos.map((p) => (
              <tr key={p.id} className={p.ativo ? "" : ui.inactive}>
                <td>
                  <span className={ui.primary}>{p.nome}</span>
                  {p.descricao && <span className={ui.secondary}>{p.descricao}</span>}
                </td>
                <td>
                  <span className={ui.primary}>{p.servicoNomes.join(", ")}</span>
                  <span className={ui.secondary}>{p.usosPorMes ? `${p.usosPorMes} por mês` : "Ilimitado"}</span>
                </td>
                <td className={ui.num}>{preco(p.preco)}</td>
                <td>{p.ativo ? <Badge>À venda</Badge> : <Badge variant="muted">Fora de venda</Badge>}</td>
                <td className={ui.num}>
                  <button className={ui.rowAction} onClick={() => setEditando(p)}>Editar</button>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      {assinaturas.length > 0 && (
        <section style={{ marginTop: 64 }}>
          <h2 className={ui.sectionTitle} style={{ marginBottom: 24 }}>Assinantes</h2>
          <p className={ui.secondary} style={{ marginBottom: 16 }}>
            Cancelar: para de cobrar e o plano vale até o fim do mês já pago. Reembolsar: devolve a última mensalidade
            (Pix/cartão) e o plano acaba na hora.
          </p>
          {erroAssinatura && <p className={ui.error}>{erroAssinatura}</p>}
          <table className={ui.table}>
            <thead>
              <tr>
                <th>Cliente</th>
                <th>Plano</th>
                <th>Válido até</th>
                <th className={ui.num}>Usos no mês</th>
                <th>Status</th>
                <th />
              </tr>
            </thead>
            <tbody>
              {assinaturas.map((a) => (
                <tr key={a.id} className={a.status === "CANCELADA" ? ui.inactive : ""}>
                  <td><span className={ui.primary}>{a.cliente}</span></td>
                  <td>{a.planoNome} · {preco(a.preco)}</td>
                  <td>{a.validaAte ? dataHora(`${a.validaAte}T12:00:00`, false) : "—"}</td>
                  <td className={ui.num}>{a.usosNoMes}{a.usosPorMes ? ` de ${a.usosPorMes}` : ""}</td>
                  <td><Badge variant={STATUS[a.status][1]}>{STATUS[a.status][0]}</Badge></td>
                  <td className={ui.num}>
                    <div className={ui.actions} style={{ justifyContent: "flex-end" }}>
                      {a.status !== "CANCELADA" && (
                        <ConfirmButton
                          label="Cancelar"
                          confirmLabel="Cancelar (vale até o fim do mês pago)?"
                          onConfirm={() => cancelarAssinatura(a.id, false)}
                        />
                      )}
                      {(a.status === "ATIVA" || a.status === "SUSPENSA" || a.status === "CANCELADA") && a.validaAte && (
                        <ConfirmButton
                          label="Reembolsar"
                          confirmLabel="Devolver a última mensalidade e encerrar?"
                          onConfirm={() => cancelarAssinatura(a.id, true)}
                        />
                      )}
                    </div>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
        </section>
      )}

      <PlanoForm
        plano={editando}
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

function PlanoForm({ plano, servicos, onClose, onSaved }) {
  const [form, setForm] = useState(VAZIO);
  const [erro, setErro] = useState("");
  const [salvando, setSalvando] = useState(false);
  const [aberto, setAberto] = useState(null);

  if (plano !== aberto) {
    setAberto(plano);
    setForm(plano ? { ...VAZIO, ...plano, descricao: plano.descricao || "", usosPorMes: plano.usosPorMes ?? "", preco: String(plano.preco ?? "") } : VAZIO);
    setErro("");
  }

  const set = (campo) => (e) =>
    setForm((f) => ({ ...f, [campo]: e.target.type === "checkbox" ? e.target.checked : e.target.value }));

  function alternarServico(id) {
    setForm((f) => ({
      ...f,
      servicoIds: f.servicoIds.includes(id) ? f.servicoIds.filter((x) => x !== id) : [...f.servicoIds, id],
    }));
  }

  async function salvar(e) {
    e.preventDefault();
    setErro("");
    setSalvando(true);
    const corpo = {
      ...form,
      preco: Number(String(form.preco).replace(",", ".")),
      usosPorMes: form.usosPorMes === "" ? null : Number(form.usosPorMes),
    };
    try {
      if (plano.id) await api.put(`/painel/planos/${plano.id}`, corpo);
      else await api.post("/painel/planos", corpo);
      onSaved();
    } catch (err) {
      setErro(mensagemDeErro(err));
    } finally {
      setSalvando(false);
    }
  }

  return (
    <Drawer
      open={!!plano}
      onClose={onClose}
      eyebrow="Plano"
      title={plano?.id ? plano.nome : "Novo plano"}
      footer={
        <>
          {erro ? <p className={ui.error}>{erro}</p> : <span />}
          <Button type="submit" form="form-plano" disabled={salvando}>{salvando ? "Salvando…" : "Salvar"}</Button>
        </>
      }
    >
      <form id="form-plano" onSubmit={salvar} className={ui.sectionBody}>
        <Field label="Nome" name="nome" required value={form.nome} onChange={set("nome")} placeholder="Ex.: Mensal" />
        <Field label="Descrição" name="descricao" as="textarea" value={form.descricao} onChange={set("descricao")} hint="Opcional. Aparece para o cliente." />
        <div className={ui.grid2}>
          <Field label="Preço por mês (R$)" name="preco" inputMode="decimal" required value={form.preco} onChange={set("preco")} placeholder="120,00" />
          <Field label="Atendimentos por mês" name="usosPorMes" type="number" min="1" value={form.usosPorMes} onChange={set("usosPorMes")} hint="Vazio = ilimitado." />
        </div>
        <div>
          <span className="eyebrow">Serviços incluídos</span>
          <div style={{ display: "flex", flexDirection: "column", gap: 12, marginTop: 12 }}>
            {servicos.map((s) => (
              <label key={s.id} className={ui.check}>
                <input type="checkbox" checked={form.servicoIds.includes(s.id)} onChange={() => alternarServico(s.id)} />
                {s.nome} <span className={ui.secondary} style={{ marginTop: 0 }}>· {preco(s.preco)}</span>
              </label>
            ))}
          </div>
        </div>
        <label className={ui.check}>
          <input type="checkbox" checked={form.ativo} onChange={set("ativo")} />
          À venda (desmarque para parar de vender; quem já assina continua)
        </label>
      </form>
    </Drawer>
  );
}
