import { useState, useMemo } from "react";
import { LayoutDashboard, Users, UserRound, Package, Settings, Plus, Check, Pencil, Trash2, Scissors } from "lucide-react";
import styles from "./ProdutosAdmin.module.css";
import { Link } from "react-router-dom";

const produtosIniciais = [

];

const planosIniciais = [

];

export default function ProdutosPage() {
  const [tab, setTab] = useState("produtos");
  const [produtos, setProdutos] = useState(produtosIniciais);
  const [planos, setPlanos] = useState(planosIniciais);
  const [modalAberto, setModalAberto] = useState(false);
  const [editando, setEditando] = useState(null); // produto/plano em edição

  const stats = useMemo(() => {
    const totalProdutos = produtos.length;
    const valorEstoque = produtos.reduce((s, p) => s + p.preco * p.estoque, 0);
    const semEstoque = produtos.filter((p) => p.estoque === 0).length;
    const totalPlanos = planos.length;
    return { totalProdutos, valorEstoque, semEstoque, totalPlanos };
  }, [produtos, planos]);

  const adicionarProduto = (data) => {
    setProdutos((prev) => [...prev, { id: Date.now(), ...data }]);
    setModalAberto(false);
  };

  const adicionarPlano = (data) => {
    setPlanos((prev) => [...prev, { id: Date.now(), destaque: false, ...data }]);
    setModalAberto(false);
  };

  const removerProduto = (id) => setProdutos((prev) => prev.filter((p) => p.id !== id));
  const removerPlano = (id) => setPlanos((prev) => prev.filter((p) => p.id !== id));

  const salvarProduto = (data) => {
    if (editando) {
      setProdutos((prev) => prev.map((p) => (p.id === editando.id ? { ...p, ...data } : p)));
    } else {
      setProdutos((prev) => [...prev, { id: Date.now(), ...data }]);
    }
    fecharModal();
  };

  const salvarPlano = (data) => {
    if (editando) {
      setPlanos((prev) => prev.map((p) => (p.id === editando.id ? { ...p, ...data } : p)));
    } else {
      setPlanos((prev) => [...prev, { id: Date.now(), destaque: false, ...data }]);
    }
    fecharModal();
  };

  const ajustarEstoque = (id, delta) => {
    setProdutos((prev) => prev.map((p) => (p.id === id ? { ...p, estoque: Math.max(0, p.estoque + delta) } : p)));
  };

  const abrirEdicao = (item) => { setEditando(item); setModalAberto(true); };
  const abrirNovo = () => { setEditando(null); setModalAberto(true); };
  const fecharModal = () => { setModalAberto(false); setEditando(null); };

  return (
    <div className={styles.layout}>
      <aside className={styles.sidebar}>
        <h1 className={styles.logo}>Painel<br />Administrador</h1>
        <nav className={styles.nav}>
          <NavItem to="/SchedulingAdmin" icon={LayoutDashboard} label="Dashboard" />
          <NavItem to="/FuncionariosAdmin" icon={UserRound} label="Funcionários" />
          <NavItem to="/ClientesAdmin" icon={Users} label="Clientes" />
          <NavItem to="/ProdutosAdmin" icon={Package} label="Produtos" active />
          <NavItem to="/ConfigAdmin" icon={Settings} label="Configurações" />
        </nav>
      </aside>

      <main className={styles.main}>
        <div className={styles.header}>
          <div>
            <h2 className={styles.title}>Produtos & Planos</h2>
            <p className={styles.subtitle}>Gerencie seu catálogo e os planos de assinatura</p>
          </div>
          <button className={styles.primaryBtn} onClick={abrirNovo}>
            <Plus className={styles.btnIcon} />
            {tab === "produtos" ? "Adicionar produto" : "Adicionar plano"}
          </button>
        </div>

        <div className={styles.stats}>
          <div className={`${styles.statCard} ${styles.statAccentIndigo}`}>
            <div className={styles.statLabel}>Produtos</div>
            <div className={styles.statValue}>{stats.totalProdutos}</div>
            <div className={styles.statHint}>itens no catálogo</div>
          </div>
          <div className={`${styles.statCard} ${styles.statAccentEmerald}`}>
            <div className={styles.statLabel}>Valor em estoque</div>
            <div className={styles.statValue}>R$ {stats.valorEstoque.toLocaleString("pt-BR", { minimumFractionDigits: 2 })}</div>
            <div className={styles.statHint}>somatório do inventário</div>
          </div>
          <div className={`${styles.statCard} ${styles.statAccentRose}`}>
            <div className={styles.statLabel}>Sem estoque</div>
            <div className={styles.statValue}>{stats.semEstoque}</div>
            <div className={styles.statHint}>produtos zerados</div>
          </div>
          <div className={`${styles.statCard} ${styles.statAccentAmber}`}>
            <div className={styles.statLabel}>Planos ativos</div>
            <div className={styles.statValue}>{stats.totalPlanos}</div>
            <div className={styles.statHint}>assinaturas disponíveis</div>
          </div>
        </div>

        <div className={styles.tabs}>
          <button className={tab === "produtos" ? styles.active : ""} onClick={() => setTab("produtos")}>Produtos</button>
          <button className={tab === "planos" ? styles.active : ""} onClick={() => setTab("planos")}>Planos</button>
        </div>

        {tab === "produtos" ? (
          produtos.length === 0 ? (
            <div className={styles.empty}>
              <Package className={styles.emptyIcon} />
              <p>Nenhum produto cadastrado ainda.</p>
            </div>
          ) : (
            <div className={styles.grid}>
              {produtos.map((p) => (
                <div key={p.id} className={styles.card}>
                  <div className={styles.cardTop}>
                    <div className={styles.thumb}><Scissors className={styles.thumbIcon} /></div>
                    <div>
                      <div className={styles.cardName}>{p.nome}</div>
                      <div className={styles.cardCat}>{p.categoria}</div>
                    </div>
                  </div>
                  <div className={styles.priceRow}>
                    <span className={styles.price}>R$ {p.preco.toFixed(2).replace(".", ",")}</span>
                    <span className={`${styles.stockBadge} ${p.estoque === 0 ? styles.stockOut : p.estoque <= 5 ? styles.stockLow : styles.stockOk}`}>
                      {p.estoque === 0 ? "Sem estoque" : `${p.estoque} em estoque`}
                    </span>
                  </div>
                  <div className={styles.stockControls}>
                    <button type="button" className={styles.stockBtn} onClick={() => ajustarEstoque(p.id, -1)} disabled={p.estoque === 0}>−</button>
                    <span className={styles.stockLabel}>Ajustar estoque</span>
                    <button type="button" className={styles.stockBtn} onClick={() => ajustarEstoque(p.id, 1)}>+</button>
                  </div>
                  <div className={styles.cardActions}>
                    <button className={styles.btnGhost} onClick={() => abrirEdicao(p)}><Pencil size={14} style={{ marginRight: 6 }} />Editar</button>
                    <button className={styles.btnDanger} onClick={() => removerProduto(p.id)}><Trash2 size={14} /></button>
                  </div>
                </div>
              ))}
            </div>
          )
        ) : (
          <div className={styles.grid}>
            {planos.map((pl) => (
              <div key={pl.id} className={`${styles.planoCard} ${pl.destaque ? styles.planoDestaque : ""}`}>
                {pl.destaque && <span className={styles.planoBadge}>Popular</span>}
                <div>
                  <div className={styles.planoNome}>{pl.nome}</div>
                  <div className={styles.planoDesc}>{pl.descricao}</div>
                </div>
                <div className={styles.planoPreco}>
                  <span className={styles.planoPrecoValor}>R$ {pl.preco.toFixed(2).replace(".", ",")}</span>
                  <span className={styles.planoPrecoCiclo}>{pl.ciclo}</span>
                </div>
                <ul className={styles.planoLista}>
                  {pl.beneficios.map((b, i) => (
                    <li key={i} className={styles.planoItem}>
                      <Check className={styles.planoCheck} />{b}
                    </li>
                  ))}
                </ul>
                <div className={styles.cardActions}>
                  <button className={styles.btnGhost} onClick={() => abrirEdicao(pl)}><Pencil size={14} style={{ marginRight: 6 }} />Editar</button>
                  <button className={styles.btnDanger} onClick={() => removerPlano(pl.id)}><Trash2 size={14} /></button>
                </div>
              </div>
            ))}
          </div>
        )}

        {modalAberto && (
          tab === "produtos"
            ? <ProdutoModal onClose={fecharModal} onSave={salvarProduto} initial={editando} />
            : <PlanoModal onClose={fecharModal} onSave={salvarPlano} initial={editando} />
        )}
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

function ProdutoModal({ onClose, onSave, initial }) {
  const [nome, setNome] = useState(initial?.nome ?? "");
  const [categoria, setCategoria] = useState(initial?.categoria ?? "");
  const [preco, setPreco] = useState(initial?.preco?.toString() ?? "");
  const [estoque, setEstoque] = useState(initial?.estoque?.toString() ?? "");

  const submit = (e) => {
    e.preventDefault();
    if (!nome || !preco) return;
    onSave({ nome, categoria: categoria || "Geral", preco: parseFloat(preco), estoque: parseInt(estoque || "0", 10) });
  };

  return (
    <div className={styles.modalOverlay} onClick={onClose}>
      <form className={styles.modal} onClick={(e) => e.stopPropagation()} onSubmit={submit}>
        <h3 className={styles.modalTitle}>{initial ? "Editar produto" : "Novo produto"}</h3>
        <p className={styles.modalSubtitle}>{initial ? "Atualize as informações do produto" : "Adicione um item ao seu catálogo"}</p>

        <div className={styles.formGroup}>
          <label className={styles.formLabel}>Nome</label>
          <input className={styles.formInput} value={nome} onChange={(e) => setNome(e.target.value)} placeholder="Ex: Pomada Modeladora" />
        </div>
        <div className={styles.formGroup}>
          <label className={styles.formLabel}>Categoria</label>
          <input className={styles.formInput} value={categoria} onChange={(e) => setCategoria(e.target.value)} placeholder="Ex: Cabelo, Barba, Acessórios" />
        </div>
        <div className={styles.formRow}>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>Preço (R$)</label>
            <input className={styles.formInput} type="number" step="0.01" value={preco} onChange={(e) => setPreco(e.target.value)} placeholder="0,00" />
          </div>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>Estoque</label>
            <input className={styles.formInput} type="number" value={estoque} onChange={(e) => setEstoque(e.target.value)} placeholder="0" />
          </div>
        </div>

        <div className={styles.modalActions}>
          <button type="button" className={styles.btnGhost} onClick={onClose}>Cancelar</button>
          <button type="submit" className={styles.primaryBtn}>{initial ? "Salvar alterações" : "Salvar produto"}</button>
        </div>
      </form>
    </div>
  );
}

function PlanoModal({ onClose, onSave, initial }) {
  const [nome, setNome] = useState(initial?.nome ?? "");
  const [descricao, setDescricao] = useState(initial?.descricao ?? "");
  const [preco, setPreco] = useState(initial?.preco?.toString() ?? "");
  const [ciclo, setCiclo] = useState(initial?.ciclo ?? "/mês");
  const [beneficios, setBeneficios] = useState(initial?.beneficios?.join("\n") ?? "");

  const submit = (e) => {
    e.preventDefault();
    if (!nome || !preco) return;
    onSave({
      nome,
      descricao,
      preco: parseFloat(preco),
      ciclo,
      beneficios: beneficios.split("\n").map((b) => b.trim()).filter(Boolean),
    });
  };

  return (
    <div className={styles.modalOverlay} onClick={onClose}>
      <form className={styles.modal} onClick={(e) => e.stopPropagation()} onSubmit={submit}>
        <h3 className={styles.modalTitle}>{initial ? "Editar plano" : "Novo plano"}</h3>
        <p className={styles.modalSubtitle}>{initial ? "Atualize as informações do plano" : "Crie um plano de assinatura"}</p>

        <div className={styles.formGroup}>
          <label className={styles.formLabel}>Nome do plano</label>
          <input className={styles.formInput} value={nome} onChange={(e) => setNome(e.target.value)} placeholder="Ex: Premium" />
        </div>
        <div className={styles.formGroup}>
          <label className={styles.formLabel}>Descrição</label>
          <input className={styles.formInput} value={descricao} onChange={(e) => setDescricao(e.target.value)} placeholder="Curta descrição do plano" />
        </div>
        <div className={styles.formRow}>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>Preço (R$)</label>
            <input className={styles.formInput} type="number" step="0.01" value={preco} onChange={(e) => setPreco(e.target.value)} placeholder="0,00" />
          </div>
          <div className={styles.formGroup}>
            <label className={styles.formLabel}>Ciclo</label>
            <select className={styles.formInput} value={ciclo} onChange={(e) => setCiclo(e.target.value)}>
              <option value="/mês">Mensal</option>
              <option value="/tri">Trimestral</option>
              <option value="/ano">Anual</option>
            </select>
          </div>
        </div>
        <div className={styles.formGroup}>
          <label className={styles.formLabel}>Benefícios (um por linha)</label>
          <textarea className={styles.formTextarea} value={beneficios} onChange={(e) => setBeneficios(e.target.value)} placeholder={"4 cortes por mês\nBarba inclusa\nPrioridade na agenda"} />
        </div>

        <div className={styles.modalActions}>
          <button type="button" className={styles.btnGhost} onClick={onClose}>Cancelar</button>
          <button type="submit" className={styles.primaryBtn}>{initial ? "Salvar alterações" : "Salvar plano"}</button>
        </div>
      </form>
    </div>
  );
}