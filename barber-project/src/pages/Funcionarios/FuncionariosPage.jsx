import { useMemo, useState } from "react";
import { Link } from "react-router-dom";
import { LayoutDashboard, Users, UserRound, Package, Settings, Search, Scissors, Calendar, Phone, Mail, Briefcase, Star, Plus, X } from "lucide-react";
import styles from "./FuncionariosPage.module.css";

const funcionariosIniciais = [

];

const cores = [
  "linear-gradient(135deg,#6366f1,#8b5cf6)",
  "linear-gradient(135deg,#0ea5e9,#3b82f6)",
  "linear-gradient(135deg,#10b981,#14b8a6)",
  "linear-gradient(135deg,#f59e0b,#f97316)",
  "linear-gradient(135deg,#ec4899,#f43f5e)",
  "linear-gradient(135deg,#06b6d4,#0ea5e9)",
];

export default function FuncionariosPage() {
  const [funcionarios, setFuncionarios] = useState(funcionariosIniciais);
  const [filtro, setFiltro] = useState("todos");
  const [busca, setBusca] = useState("");
  const [modalAberto, setModalAberto] = useState(false);
  const [form, setForm] = useState({ nome: "", cargo: "Barbeiro", email: "", telefone: "" });

  const filtrados = useMemo(() => {
    return funcionarios.filter((f) => {
      if (filtro === "online" && !f.online) return false;
      if (filtro === "barbeiros" && !f.cargo.toLowerCase().includes("barbeiro")) return false;
      if (busca && !`${f.nome} ${f.email} ${f.telefone}`.toLowerCase().includes(busca.toLowerCase())) return false;
      return true;
    });
  }, [funcionarios, filtro, busca]);

  const total = funcionarios.length;
  const online = funcionarios.filter((f) => f.online).length;
  const cortesMes = funcionarios.reduce((s, f) => s + f.cortesMes, 0);
  const mediaAvaliacao = (funcionarios.reduce((s, f) => s + f.avaliacao, 0) / total).toFixed(2);

  function salvar(e) {
    e.preventDefault();
    if (!form.nome.trim()) return;
    const iniciais = form.nome.split(" ").map((p) => p[0]).slice(0, 2).join("").toUpperCase();
    const novo = {
      id: Date.now(),
      nome: form.nome,
      cargo: form.cargo,
      email: form.email,
      telefone: form.telefone,
      admissao: new Date().toLocaleDateString("pt-BR", { day: "2-digit", month: "short", year: "numeric" }),
      ultimoCorte: "—",
      cortesMes: 0,
      avaliacao: 5,
      online: true,
      iniciais,
      cor: cores[Math.floor(Math.random() * cores.length)],
    };
    setFuncionarios([novo, ...funcionarios]);
    setForm({ nome: "", cargo: "Barbeiro", email: "", telefone: "" });
    setModalAberto(false);
  }

  return (
    <div className={styles.layout}>
      <aside className={styles.sidebar}>
        <h1 className={styles.logo}>Painel<br />Administrador</h1>
        <nav className={styles.nav}>
          <NavLink to="/SchedulingAdmin" icon={LayoutDashboard} label="Dashboard" />
          <NavLink to="/FuncionariosAdmin" icon={UserRound} label="Funcionários" active />
          <NavLink to="/ClientesAdmin" icon={Users} label="Clientes" />
          <NavLink to="/ProdutosAdmin" icon={Package} label="Produtos" />
          <NavLink to="/ConfigAdmin" icon={Settings} label="Configurações" />
        </nav>
      </aside>

      <main className={styles.main}>
        <div className={styles.header}>
          <div>
            <h2 className={styles.title}>Funcionários</h2>
            <p className={styles.subtitle}>Acompanhe sua equipe, performance e últimos atendimentos</p>
          </div>
          <button className={styles.primaryBtn} onClick={() => setModalAberto(true)}>
            <Plus style={{ width: 14, height: 14, marginRight: 6, verticalAlign: "-2px" }} />
            Novo Funcionário
          </button>
        </div>

        <div className={styles.stats}>
          <StatCard label="TOTAL DA EQUIPE" value={total} hint="funcionários ativos" accent={styles.statAccentIndigo} />
          <StatCard label="CORTES NO MÊS" value={cortesMes} hint="somatório da equipe" accent={styles.statAccentAmber} />
        </div>

        <div className={styles.filters}>
          <div className={styles.searchWrap}>
            <Search className={styles.searchIcon} />
            <input className={styles.searchInput} type="text" placeholder="Buscar por nome, email ou telefone..." value={busca} onChange={(e) => setBusca(e.target.value)} />
          </div>
          <div className={styles.chipGroup}>
            <button className={`${styles.chip} ${filtro === "todos" ? styles.chipActive : ""}`} onClick={() => setFiltro("todos")}>Todos</button>
            <button className={`${styles.chip} ${filtro === "online" ? styles.chipActive : ""}`} onClick={() => setFiltro("online")}>Online</button>
            <button className={`${styles.chip} ${filtro === "barbeiros" ? styles.chipActive : ""}`} onClick={() => setFiltro("barbeiros")}>Barbeiros</button>
          </div>
        </div>

        <div className={styles.grid}>
          {filtrados.map((f) => (
            <div key={f.id} className={styles.card}>
              <div className={styles.cardTop}>
                <div className={styles.avatar} style={{ background: f.cor }}>{f.iniciais}</div>
                <div>
                  <div className={styles.cardName}>{f.nome}</div>
                  <div className={styles.cardRole}>
                    <span className={`${styles.statusDot} ${f.online ? styles.statusOnline : styles.statusOff}`}></span>
                    <Briefcase style={{ width: 12, height: 12 }} />
                    {f.cargo}
                  </div>
                </div>
              </div>

              <div className={styles.cardInfo}>
                <div className={styles.infoRow}>
                  <Scissors className={styles.infoIcon} />
                  <div>
                    <div className={styles.infoLabel}>Último corte</div>
                    <div className={styles.infoValue}>{f.ultimoCorte}</div>
                  </div>
                </div>
                <div className={styles.infoRow}>
                  <Mail className={styles.infoIcon} />
                  <span>{f.email}</span>
                </div>
                <div className={styles.infoRow}>
                  <Phone className={styles.infoIcon} />
                  <span>{f.telefone}</span>
                </div>
                <div className={styles.infoRow}>
                  <Calendar className={styles.infoIcon} />
                  <span>Admissão: {f.admissao}</span>
                </div>
              </div>

              <div className={styles.cardStats}>
                <div className={styles.miniStat}>
                  <div className={styles.miniStatValue}>{f.cortesMes}</div>
                  <div className={styles.miniStatLabel}>Cortes/mês</div>
                </div>
                <div className={styles.miniStat}>
                  <div className={styles.miniStatValue}>
                    <Star style={{ width: 14, height: 14, color: "#f59e0b", verticalAlign: "-2px", marginRight: 2 }} />
                    {f.avaliacao}
                  </div>
                  <div className={styles.miniStatLabel}>Avaliação</div>
                </div>
              </div>

              <div className={styles.cardActions}>
                <button className={styles.btnGhost}>Agenda</button>
                <button className={styles.btnSolid}>Ver perfil</button>
              </div>
            </div>
          ))}
        </div>
      </main>

      {modalAberto && (
        <div className={styles.modalOverlay} onClick={() => setModalAberto(false)}>
          <div className={styles.modal} onClick={(e) => e.stopPropagation()}>
            <div style={{ display: "flex", justifyContent: "space-between", alignItems: "flex-start" }}>
              <div>
                <h3 className={styles.modalTitle}>Adicionar funcionário</h3>
                <p className={styles.modalSubtitle}>Preencha os dados para cadastrar na equipe</p>
              </div>
              <button className={styles.btnGhost} style={{ flex: "none", padding: 6 }} onClick={() => setModalAberto(false)}>
                <X style={{ width: 16, height: 16 }} />
              </button>
            </div>
            <form onSubmit={salvar}>
              <div className={styles.formGroup}>
                <label className={styles.formLabel}>Nome completo</label>
                <input className={styles.formInput} value={form.nome} onChange={(e) => setForm({ ...form, nome: e.target.value })} placeholder="Ex: João da Silva" required />
              </div>
              <div className={styles.formGroup}>
                <label className={styles.formLabel}>Cargo</label>
                <select className={styles.formInput} value={form.cargo} onChange={(e) => setForm({ ...form, cargo: e.target.value })}>
                  <option>Barbeiro Sênior</option>
                  <option>Barbeiro</option>
                  <option>Aprendiz</option>
                  <option>Recepcionista</option>
                </select>
              </div>
              <div className={styles.formGroup}>
                <label className={styles.formLabel}>Email</label>
                <input className={styles.formInput} type="email" value={form.email} onChange={(e) => setForm({ ...form, email: e.target.value })} placeholder="email@barbearia.com" />
              </div>
              <div className={styles.formGroup}>
                <label className={styles.formLabel}>Telefone</label>
                <input className={styles.formInput} value={form.telefone} onChange={(e) => setForm({ ...form, telefone: e.target.value })} placeholder="(11) 99999-9999" />
              </div>
              <div className={styles.modalActions}>
                <button type="button" className={styles.btnGhost} onClick={() => setModalAberto(false)}>Cancelar</button>
                <button type="submit" className={styles.btnSolid}>Adicionar</button>
              </div>
            </form>
          </div>
        </div>
      )}
    </div>
  );
}

function NavLink({ to, icon: Icon, label, active }) {
  return (
    <Link to={to} className={`${styles.navItem} ${active ? styles.navItemActive : ""}`}>
      <Icon className={styles.navIcon} />
      {label}
    </Link>
  );
}

function StatCard({ label, value, hint, accent }) {
  return (
    <div className={`${styles.statCard} ${accent}`}>
      <div className={styles.statLabel}>{label}</div>
      <div className={styles.statValue}>{value}</div>
      {hint && <div className={styles.statHint}>{hint}</div>}
    </div>
  );
}