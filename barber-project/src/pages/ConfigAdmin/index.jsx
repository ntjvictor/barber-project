import { useState, useMemo } from "react";
import { LayoutDashboard, Users, UserRound, Package, Settings, Plus, Trash2, Wallet } from "lucide-react";
import styles from "./ConfigAdmin.module.css";
import { Link } from "react-router-dom";

const receitasIniciais = [

];

const despesasIniciais = [

];

export default function ConfiguracoesPage() {
  const [tab, setTab] = useState("receitas");
  const [receitas, setReceitas] = useState(receitasIniciais);
  const [despesas, setDespesas] = useState(despesasIniciais);
  const [modal, setModal] = useState(null); // "receita" | "despesa" | null

  const totais = useMemo(() => {
    const totalReceitas = receitas.reduce((s, r) => s + r.valor, 0);
    const totalDespesas = despesas.reduce((s, d) => s + d.valor, 0);
    return { totalReceitas, totalDespesas, saldo: totalReceitas - totalDespesas };
  }, [receitas, despesas]);

  const addReceita = (data) => { setReceitas((p) => [{ id: Date.now(), ...data }, ...p]); setModal(null); };
  const addDespesa = (data) => { setDespesas((p) => [{ id: Date.now(), ...data }, ...p]); setModal(null); };
  const removerReceita = (id) => setReceitas((p) => p.filter((r) => r.id !== id));
  const removerDespesa = (id) => setDespesas((p) => p.filter((d) => d.id !== id));

  const lista = tab === "receitas" ? receitas : despesas;

  return (
    <div className={styles.layout}>
      <aside className={styles.sidebar}>
        <h1 className={styles.logo}>Painel<br />Administrador</h1>
        <nav className={styles.nav}>
          <NavItem to="/SchedulingAdmin" icon={LayoutDashboard} label="Dashboard" />
          <NavItem to="/FuncionariosAdmin" icon={UserRound} label="Funcionários" />
          <NavItem to="/ClientesAdmin" icon={Users} label="Clientes" />
          <NavItem to="/ProdutosAdmin" icon={Package} label="Produtos" />
          <NavItem to="/ConfigAdmin" icon={Settings} label="Configurações" active  />
        </nav>
      </aside>

      <main className={styles.main}>
        <div className={styles.header}>
          <div>
            <h2 className={styles.title}>Configurações Financeiras</h2>
            <p className={styles.subtitle}>Controle suas receitas e despesas em um só lugar</p>
          </div>
          <div className={styles.headerActions}>
            <button className={`${styles.primaryBtn} ${styles.successBtn}`} onClick={() => setModal("receita")}>
              <Plus className={styles.btnIcon} /> Receita
            </button>
            <button className={`${styles.primaryBtn} ${styles.dangerBtn}`} onClick={() => setModal("despesa")}>
              <Plus className={styles.btnIcon} /> Despesa
            </button>
          </div>
        </div>

        <div className={styles.resumo}>
          <div className={`${styles.resumoCard} ${styles.accentReceita}`}>
            <div className={styles.resumoLabel}>Total de receitas</div>
            <div className={`${styles.resumoValor} ${styles.positivo}`}>R$ {totais.totalReceitas.toLocaleString("pt-BR", { minimumFractionDigits: 2 })}</div>
            <div className={styles.resumoHint}>{receitas.length} lançamentos</div>
          </div>
          <div className={`${styles.resumoCard} ${styles.accentDespesa}`}>
            <div className={styles.resumoLabel}>Total de despesas</div>
            <div className={`${styles.resumoValor} ${styles.negativo}`}>R$ {totais.totalDespesas.toLocaleString("pt-BR", { minimumFractionDigits: 2 })}</div>
            <div className={styles.resumoHint}>{despesas.length} lançamentos</div>
          </div>
          <div className={`${styles.resumoCard} ${styles.accentSaldo}`}>
            <div className={styles.resumoLabel}>Saldo</div>
            <div className={`${styles.resumoValor} ${totais.saldo >= 0 ? styles.positivo : styles.negativo}`}>
              R$ {totais.saldo.toLocaleString("pt-BR", { minimumFractionDigits: 2 })}
            </div>
            <div className={styles.resumoHint}>receitas − despesas</div>
          </div>
        </div>

        <div className={styles.tabs}>
          <button className={tab === "receitas" ? styles.active : ""} onClick={() => setTab("receitas")}>Receitas</button>
          <button className={tab === "despesas" ? styles.active : ""} onClick={() => setTab("despesas")}>Despesas</button>
        </div>

        <div className={styles.tabelaWrap}>
          {lista.length === 0 ? (
            <div className={styles.empty}>
              <Wallet className={styles.emptyIcon} />
              <p>Nenhum lançamento ainda.</p>
            </div>
          ) : (
            <table className={styles.tabela}>
              <thead>
                <tr>
                  <th>Descrição</th>
                  <th>Categoria</th>
                  <th>Data</th>
                  <th style={{ textAlign: "right" }}>Valor</th>
                  <th></th>
                </tr>
              </thead>
              <tbody>
                {lista.map((item) => (
                  <tr key={item.id}>
                    <td>{item.descricao}</td>
                    <td><span className={styles.categoria}>{item.categoria}</span></td>
                    <td>{formatarData(item.data)}</td>
                    <td style={{ textAlign: "right" }} className={tab === "receitas" ? styles.valorReceita : styles.valorDespesa}>
                      {tab === "receitas" ? "+" : "−"} R$ {item.valor.toLocaleString("pt-BR", { minimumFractionDigits: 2 })}
                    </td>
                    <td style={{ width: 48, textAlign: "right" }}>
                      <button className={styles.iconBtn} onClick={() => tab === "receitas" ? removerReceita(item.id) : removerDespesa(item.id)}>
                        <Trash2 size={16} />
                      </button>
                    </td>
                  </tr>
                ))}
              </tbody>
            </table>
          )}
        </div>

        {modal === "receita" && <LancamentoModal tipo="receita" onClose={() => setModal(null)} onSave={addReceita} />}
        {modal === "despesa" && <LancamentoModal tipo="despesa" onClose={() => setModal(null)} onSave={addDespesa} />}
      </main>
    </div>
  );
}

function NavItem({ to, icon: Icon, label, active }) {
  return (
    <Link to={to} className={`${styles.navItem} ${active ? styles.navItemActive : ""}`}>
      <Icon className={styles.navIcon} />
      {label}
    </Link>
  );
}

function formatarData(iso) {
  if (!iso) return "—";
  const [y, m, d] = iso.split("-");
  return `${d}/${m}/${y}`;
}

function LancamentoModal({ tipo, onClose, onSave }) {
  const isReceita = tipo === "receita";
  const [descricao, setDescricao] = useState("");
  const [categoria, setCategoria] = useState("");
  const [valor, setValor] = useState("");
  const [data, setData] = useState(new Date().toISOString().slice(0, 10));

  const submit = (e) => {
    e.preventDefault();
    if (!descricao || !valor) return;
    onSave({ descricao, categoria: categoria || "Outros", valor: parseFloat(valor), data });
  };

  return (
    <div className={styles.modalOverlay} onClick={onClose}>
      <form className={styles.modal} onClick={(e) => e.stopPropagation()} onSubmit={submit}>
        <h3 className={styles.modalTitle}>Nova {isReceita ? "receita" : "despesa"}</h3>
        <p className={styles.modalSubtitle}>
          {isReceita ? "Registre uma entrada de dinheiro" : "Registre uma saída do caixa"}
        </p>

        <div className={styles.formGroup}>
          <label className={styles.formLabel}>Descrição</label>
          <input className={styles.formInput} value={descricao} onChange={(e) => setDescricao(e.target.value)} placeholder={isReceita ? "Ex: Plano Premium" : "Ex: Aluguel"} />
        </div>
        <div className={styles.formGroup}>
          <label className={styles.formLabel}>Categoria</label>
          <input className={styles.formInput} value={categoria} onChange={(e) => setCategoria(e.target.value)} placeholder={isReceita ? "Assinatura, Produto, Serviço…" : "Fixo, Estoque, Marketing…"} />
        </div>
        <div className={styles.formRow}>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>Valor (R$)</label>
            <input className={styles.formInput} type="number" step="0.01" value={valor} onChange={(e) => setValor(e.target.value)} placeholder="0,00" />
          </div>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>Data</label>
            <input className={styles.formInput} type="date" value={data} onChange={(e) => setData(e.target.value)} />
          </div>
        </div>

        <div className={styles.modalActions}>
          <button type="button" className={styles.btnGhost} onClick={onClose}>Cancelar</button>
          <button type="submit" className={`${styles.primaryBtn} ${isReceita ? styles.successBtn : styles.dangerBtn}`}>
            Salvar {isReceita ? "receita" : "despesa"}
          </button>
        </div>
      </form>
    </div>
  );
}