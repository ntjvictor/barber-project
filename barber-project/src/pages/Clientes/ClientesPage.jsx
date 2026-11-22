import { LayoutDashboard, Users, UserRound, Package, Settings, Search, Crown, Calendar, MoreVertical } from "lucide-react";
import styles from "./ClientesPage.module.css";
import { Link } from "react-router-dom";

const clientes = [
  
];

export default function ClientesPage() {
  const total = clientes.length;
  const totalPlanos = clientes.filter((c) => c.tipo === "plano").length;
  const totalNormais = total - totalPlanos;

  return (
    <div className={styles.layout}>
      <aside className={styles.sidebar}>
        <h1 className={styles.logo}>Painel<br />Administrador</h1>
        <nav className={styles.nav}>
          <NavLink to="/SchedulingAdmin" icon={LayoutDashboard} label="Dashboard" />
          <NavLink to="/FuncionariosAdmin" icon={UserRound} label="Funcionários" />
          <NavLink to="/ClientesAdmin" icon={Users} label="Clientes" active />
          <NavLink to="/ProdutosAdmin" icon={Package} label="Produtos" />
          <NavLink to="/ConfigAdmin" icon={Settings} label="Configurações" />
          
        </nav>
      </aside>

      <main className={styles.main}>
        <div className={styles.header}>
          <div>
            <h2 className={styles.title}>Clientes</h2>
            <p className={styles.subtitle}>Gerencie todos os seus clientes em um só lugar</p>
          </div>
          <button className={styles.primaryBtn}>+ Novo Cliente</button>
        </div>

        <div className={styles.stats}>
          <StatCard label="TOTAL DE CLIENTES" value={total} accent={styles.statAccentIndigo} />
          <StatCard label="COM PLANO" value={totalPlanos} accent={styles.statAccentAmber} />
          <StatCard label="CLIENTES NORMAIS" value={totalNormais} accent={styles.statAccentSky} />
        </div>

        <div className={styles.filters}>
          <div className={styles.searchWrap}>
            <Search className={styles.searchIcon} />
            <input className={styles.searchInput} type="text" placeholder="Buscar cliente por nome, email ou telefone..." />
          </div>
          <div className={styles.chipGroup}>
            <button className={`${styles.chip} ${styles.chipActive}`}>Todos</button>
            <button className={styles.chip}>Com Plano</button>
            <button className={styles.chip}>Normais</button>
          </div>
        </div>

        <div className={styles.tableCard}>
          <table className={styles.table}>
            <thead>
              <tr>
                <th>Cliente</th>
                <th>Contato</th>
                <th>Tipo</th>
                <th>Último Agendamento</th>
                <th style={{ width: 48 }}></th>
              </tr>
            </thead>
            <tbody>
              {clientes.map((c) => (
                <tr key={c.id}>
                  <td>
                    <div className={styles.clientCell}>
                      <div className={styles.avatar} style={{ background: c.cor }}>{c.iniciais}</div>
                      <div>
                        <div className={styles.clientName}>{c.nome}</div>
                        <div className={styles.clientId}>ID #{String(c.id).padStart(4, "0")}</div>
                      </div>
                    </div>
                  </td>
                  <td>
                    <div className={styles.contactPrimary}>{c.email}</div>
                    <div className={styles.contactSecondary}>{c.telefone}</div>
                  </td>
                  <td>
                    {c.tipo === "plano" ? (
                      <span className={`${styles.badge} ${styles.badgePlano}`}>
                        <Crown className={styles.badgeIcon} />
                        {c.plano}
                      </span>
                    ) : (
                      <span className={`${styles.badge} ${styles.badgeNormal}`}>Normal</span>
                    )}
                  </td>
                  <td>
                    <div className={styles.lastAppt}>
                      <Calendar className={styles.lastApptIcon} />
                      {c.ultimoAgendamento}
                    </div>
                  </td>
                  <td>
                    <button className={styles.iconBtn}><MoreVertical style={{ width: 16, height: 16 }} /></button>
                  </td>
                </tr>
              ))}
            </tbody>
          </table>
          <div className={styles.pagination}>
            <span>Mostrando {total} de {total} clientes</span>
            <div className={styles.pageBtns}>
              <button className={styles.pageBtn}>Anterior</button>
              <button className={`${styles.pageBtn} ${styles.pageBtnActive}`}>1</button>
              <button className={styles.pageBtn}>Próximo</button>
            </div>
          </div>
        </div>
      </main>
    </div>
  );
}

function NavLink({ icon: Icon, label, to, active }) {
  return (
    <Link
      to={to}
      className={`${styles.navItem} ${active ? styles.navItemActive : ""}`}
    >
      <Icon className={styles.navIcon} />
      {label}
    </Link>
  );
}

function StatCard({ label, value, accent }) {
  return (
    <div className={`${styles.statCard} ${accent}`}>
      <div className={styles.statLabel}>{label}</div>
      <div className={styles.statValue}>{value}</div>
    </div>
  );
}
