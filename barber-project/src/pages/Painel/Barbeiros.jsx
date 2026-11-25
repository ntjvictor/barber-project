import { useEffect, useState } from "react";
import { useBarbearia } from "../../components/BarbeariaLayout";
import PageHeader from "../../components/admin/PageHeader";
import Drawer from "../../components/admin/Drawer";
import { Badge, Button, Field } from "../../components/ui";
import api, { mensagemDeErro } from "../../services/api";
import useLista from "../../services/useLista";
import { arquivoUrl } from "../../services/formatar";
import Avatar from "../../components/site/Avatar";
import ConfirmButton from "../../components/admin/ConfirmButton";
import { FotoPerfil } from "../../components/admin/Upload";
import ui from "../../components/admin/admin.module.css";

const VAZIO = { name: "", email: "", cpf: "", phone: "", comissaoPercentual: "40", password: "", ativo: true, fotoUrl: null };

const porcentagem = (v) => `${Number(v ?? 0).toLocaleString("pt-BR", { maximumFractionDigits: 2 })}%`;

export default function Barbeiros() {
  const { dados: barbeiros, carregando, erro, recarregar } = useLista("/painel/barbeiros");
  const barbearia = useBarbearia();
  const [erroAcao, setErroAcao] = useState("");
  const [editando, setEditando] = useState(null);

  return (
    <>
      <PageHeader
        eyebrow="Equipe"
        title="Barbeiros"
        description="Cada barbeiro entra no sistema com o próprio e-mail e a senha que você definir. Só você pode trocar essa senha."
        action={<Button onClick={() => setEditando(VAZIO)}>Novo barbeiro</Button>}
      />

      <DonoAtende />

      {erro && <p className={ui.error}>{erro}</p>}
      {erroAcao && <p className={ui.error}>{erroAcao}</p>}
      {carregando ? (
        <p className={ui.loading}>Carregando…</p>
      ) : barbeiros.length === 0 ? (
        <div className={ui.empty}>
          <p className={ui.emptyTitle}>Nenhum barbeiro na equipe.</p>
          <p className={ui.emptyText}>Cadastre quem atende para os clientes poderem escolher na hora de agendar.</p>
          <Button variant="outline" onClick={() => setEditando(VAZIO)}>Cadastrar barbeiro</Button>
        </div>
      ) : (
        <table className={ui.table}>
          <thead>
            <tr>
              <th>Barbeiro</th>
              <th>Telefone</th>
              <th className={ui.num}>Comissão</th>
              <th>Status</th>
              <th />
            </tr>
          </thead>
          <tbody>
            {barbeiros.map((b) => (
              <tr key={b.id} className={b.ativo ? "" : ui.inactive}>
                <td>
                  <span className={ui.who}>
                    <Avatar nome={b.name} fotoUrl={b.fotoUrl ? arquivoUrl(b.fotoUrl) : null} tamanho={40} />
                    <span>
                      <span className={ui.primary}>{b.name}</span>
                      <span className={ui.secondary}>{b.email}</span>
                    </span>
                  </span>
                </td>
                <td>{b.phone || "—"}</td>
                <td className={ui.num}>{porcentagem(b.comissaoPercentual)}</td>
                <td>{b.ativo ? <Badge>Ativo</Badge> : <Badge variant="muted">Desativado</Badge>}</td>
                <td className={ui.num}>
                  <div className={ui.actions} style={{ justifyContent: "flex-end" }}>
                    <button className={ui.rowAction} onClick={() => setEditando(b)}>Editar</button>
                    <ConfirmButton
                      label="Remover"
                      confirmLabel="Remover da equipe?"
                      onConfirm={async () => {
                        setErroAcao("");
                        try {
                          await api.delete(`/painel/barbeiros/${b.id}`);
                          recarregar();
                          barbearia.recarregar();
                        } catch (err) {
                          setErroAcao(mensagemDeErro(err));
                        }
                      }}
                    />
                  </div>
                </td>
              </tr>
            ))}
          </tbody>
        </table>
      )}

      <BarbeiroForm
        barbeiro={editando}
        onClose={() => setEditando(null)}
        onSaved={() => {
          setEditando(null);
          recarregar();
        }}
      />
    </>
  );
}

function BarbeiroForm({ barbeiro, onClose, onSaved }) {
  const [form, setForm] = useState(VAZIO);
  const [erro, setErro] = useState("");
  const [salvando, setSalvando] = useState(false);
  const [aberto, setAberto] = useState(null);
  const novo = !barbeiro?.id;

  if (barbeiro !== aberto) {
    setAberto(barbeiro);
    setForm(barbeiro ? { ...VAZIO, ...barbeiro, phone: barbeiro.phone || "", cpf: "", password: "", comissaoPercentual: String(barbeiro.comissaoPercentual ?? "") } : VAZIO);
    setErro("");
  }

  const set = (campo) => (e) =>
    setForm((f) => ({ ...f, [campo]: e.target.type === "checkbox" ? e.target.checked : e.target.value }));

  async function salvar(e) {
    e.preventDefault();
    setErro("");
    if (novo && form.password.length < 8) return setErro("Defina uma senha com pelo menos 8 caracteres.");
    if (!novo && form.password && form.password.length < 8) return setErro("A nova senha precisa ter pelo menos 8 caracteres.");

    setSalvando(true);
    const corpo = {
      name: form.name,
      email: form.email,
      cpf: form.cpf || null,
      phone: form.phone || null,
      comissaoPercentual: Number(String(form.comissaoPercentual).replace(",", ".")),
      password: form.password || null,
      ativo: form.ativo,
      fotoUrl: form.fotoUrl || null,
    };
    try {
      if (novo) await api.post("/painel/barbeiros", corpo);
      else await api.put(`/painel/barbeiros/${barbeiro.id}`, corpo);
      onSaved();
    } catch (err) {
      setErro(mensagemDeErro(err));
    } finally {
      setSalvando(false);
    }
  }

  return (
    <Drawer
      open={!!barbeiro}
      onClose={onClose}
      eyebrow="Barbeiro"
      title={novo ? "Novo barbeiro" : barbeiro.name}
      footer={
        <>
          {erro ? <p className={ui.error}>{erro}</p> : <span />}
          <Button type="submit" form="form-barbeiro" disabled={salvando}>
            {salvando ? "Salvando…" : "Salvar"}
          </Button>
        </>
      }
    >
      <form id="form-barbeiro" onSubmit={salvar} className={ui.sectionBody}>
        <FotoPerfil nome={form.name} fotoUrl={form.fotoUrl} onChange={(url) => setForm((f) => ({ ...f, fotoUrl: url }))} />
        <Field label="Nome completo" name="name" required value={form.name} onChange={set("name")} />
        <Field label="E-mail (usado para entrar)" name="email" type="email" required value={form.email} onChange={set("email")} />
        <div className={ui.grid2}>
          <Field label="Telefone" name="phone" type="tel" value={form.phone} onChange={set("phone")} />
          <Field
            label="Comissão (%)"
            name="comissaoPercentual"
            inputMode="decimal"
            required
            value={form.comissaoPercentual}
            onChange={set("comissaoPercentual")}
            hint="Parte do valor de cada serviço."
          />
        </div>
        {novo && <Field label="CPF" name="cpf" value={form.cpf} onChange={set("cpf")} hint="Opcional." />}

        <Field
          label={novo ? "Senha" : "Nova senha"}
          name="password"
          type="password"
          autoComplete="new-password"
          value={form.password}
          onChange={set("password")}
          hint={novo ? "Mínimo de 8 caracteres. Passe esta senha ao barbeiro." : "Deixe em branco para manter a senha atual."}
        />

        {!novo && (
          <label className={ui.check}>
            <input type="checkbox" checked={form.ativo} onChange={set("ativo")} />
            Conta ativa (desmarque se o barbeiro saiu da equipe)
          </label>
        )}
      </form>
    </Drawer>
  );
}

/** "Eu também atendo clientes": o dono aparece na lista de barbeiros do site. */
function DonoAtende() {
  const barbearia = useBarbearia();
  const [atende, setAtende] = useState(null);
  const [foto, setFoto] = useState(null);

  useEffect(() => {
    api.get("/painel/dono/atende").then((res) => {
      setAtende(res.data.atende);
      setFoto(res.data.fotoUrl || null);
    });
  }, []);

  async function trocarFoto(url) {
    setFoto(url);
    await api.put("/painel/dono/foto", { fotoUrl: url });
    barbearia.recarregar();
  }

  async function alterar(e) {
    const valor = e.target.checked;
    setAtende(valor);
    await api.put("/painel/dono/atende", { atende: valor });
    barbearia.recarregar();
  }

  if (atende === null) return null;
  return (
    <div className={ui.ownerRow}>
      <label className={ui.check}>
        <input type="checkbox" checked={atende} onChange={alterar} />
        Eu também atendo clientes
      </label>
      <span className={ui.secondary}>Marque se você corta cabelo: seu nome aparece para o cliente escolher na hora de agendar.</span>
      {atende && <FotoPerfil nome="Você" fotoUrl={foto} onChange={trocarFoto} />}
    </div>
  );
}
