import { useMemo, useState } from "react";
import PageHeader from "../../components/admin/PageHeader";
import { Field } from "../../components/ui";
import useLista from "../../services/useLista";
import ui from "../../components/admin/admin.module.css";

export default function Clientes() {
  const { dados: clientes, carregando, erro } = useLista("/clientes");
  const [busca, setBusca] = useState("");

  const filtrados = useMemo(() => {
    const termo = busca.trim().toLowerCase();
    if (!termo) return clientes;
    return clientes.filter((c) =>
      [c.name, c.email, c.phone].some((v) => v && v.toLowerCase().includes(termo))
    );
  }, [clientes, busca]);

  return (
    <>
      <PageHeader
        eyebrow="Relacionamento"
        title="Clientes"
        description="Pessoas que criaram conta no site da barbearia."
        action={
          <div style={{ width: 280 }}>
            <Field name="busca" placeholder="Buscar por nome, e-mail ou telefone" value={busca} onChange={(e) => setBusca(e.target.value)} />
          </div>
        }
      />

      {erro && <p className={ui.error}>{erro}</p>}
      {carregando ? (
        <p className={ui.loading}>Carregando…</p>
      ) : clientes.length === 0 ? (
        <div className={ui.empty}>
          <p className={ui.emptyTitle}>Ainda não há clientes.</p>
          <p className={ui.emptyText}>Eles aparecem aqui quando criam conta pelo site.</p>
        </div>
      ) : (
        <table className={ui.table}>
          <thead>
            <tr>
              <th>Cliente</th>
              <th>Telefone</th>
            </tr>
          </thead>
          <tbody>
            {filtrados.map((c) => (
              <tr key={c.id}>
                <td>
                  <span className={ui.primary}>{c.name}</span>
                  <span className={ui.secondary}>{c.email}</span>
                </td>
                <td>{c.phone || "—"}</td>
              </tr>
            ))}
            {filtrados.length === 0 && (
              <tr>
                <td colSpan={2} className={ui.secondary}>Nenhum cliente encontrado para “{busca}”.</td>
              </tr>
            )}
          </tbody>
        </table>
      )}
    </>
  );
}
