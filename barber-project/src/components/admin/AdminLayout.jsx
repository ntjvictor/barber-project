import { useEffect, useState } from "react";
import { Navigate, NavLink, Outlet, useLocation, useNavigate } from "react-router-dom";
import { useBarbearia } from "../BarbeariaLayout";
import { getUsuario, sair } from "../../services/auth";
import styles from "./AdminLayout.module.css";
import { rota } from "../../services/site";

const PAPEL = { DONO: "Proprietário", BARBEIRO: "Barbeiro" };

// Itens do menu. "dono: true" = só o dono vê.
const MENU = [
  { to: "inicio", label: "Visão geral", dono: true },
  { to: "agenda", label: "Agenda" },
  { to: "financeiro", label: "Financeiro", dono: true },
  { to: "controle", label: "Controle", dono: true },
  { to: "desempenho", label: "Meu desempenho", barbeiro: true },
  { to: "servicos", label: "Serviços", dono: true },
  { to: "barbeiros", label: "Barbeiros", dono: true },
  { to: "horarios", label: "Horários", dono: true },
  { to: "promocoes", label: "Promoções", dono: true },
  { to: "planos", label: "Planos", dono: true },
  { to: "produtos", label: "Produtos", dono: true },
  { to: "clientes", label: "Clientes", dono: true },
  { to: "barbearia", label: "Barbearia", dono: true },
];

/** Moldura de todas as telas do painel: menu lateral + conteúdo. */
export default function AdminLayout() {
  const barbearia = useBarbearia();
  const usuario = getUsuario();
  const navigate = useNavigate();
  const ehDono = usuario?.papel === "DONO";
  const location = useLocation();
  const [menuAberto, setMenuAberto] = useState(false); // só faz diferença no celular

  // Ao trocar de página, o menu do celular fecha sozinho.
  useEffect(() => {
    setMenuAberto(false);
  }, [location.pathname]);

  // Segunda trava (a primeira é o RequireAuth): só dono ou barbeiro DESTA barbearia vê o painel.
  // O backend também recusa qualquer dado do painel para quem não é da equipe.
  const daEquipe = (usuario?.papel === "DONO" || usuario?.papel === "BARBEIRO")
    && usuario?.barbearia?.slug === barbearia.slug;
  if (!daEquipe) {
    return <Navigate to={rota(barbearia.slug, "login")} replace />;
  }

  const itens = MENU.filter((item) => (!item.dono || ehDono) && (!item.barbeiro || !ehDono));
  const atual = itens.find((item) => location.pathname.endsWith(`/admin/${item.to}`));

  function handleSair() {
    sair();
    navigate(rota(barbearia.slug), { replace: true });
  }

  return (
    <div className={styles.shell}>
      <aside className={`${styles.sidebar} ${menuAberto ? styles.open : ""}`}>
        <div className={styles.brand}>
          <span className="eyebrow">Painel</span>
          <span className={styles.brandName}>{barbearia.nome}</span>
        </div>

        {/* Só no celular: página atual + botão que abre/fecha o menu */}
        <button
          type="button"
          className={styles.menuButton}
          aria-expanded={menuAberto}
          aria-controls="menu-painel"
          onClick={() => setMenuAberto((v) => !v)}
        >
          <span className={styles.menuCurrent}>{atual?.label || "Menu"}</span>
          <span className={styles.menuIcon} aria-hidden="true">{menuAberto ? "✕" : "☰"}</span>
          <span className={styles.menuText}>{menuAberto ? "Fechar" : "Menu"}</span>
        </button>

        <nav id="menu-painel" className={styles.nav} aria-label="Menu do painel">
          {itens.map((item, i) => (
            <NavLink
              key={item.to}
              to={rota(barbearia.slug, `admin/${item.to}`)}
              className={({ isActive }) => `${styles.navItem} ${isActive ? styles.active : ""}`}
            >
              <span className={styles.navIndex}>{String(i + 1).padStart(2, "0")}</span>
              {item.label}
            </NavLink>
          ))}
        </nav>

        <div className={styles.footer}>
          <a className={styles.footerLink} href={rota(barbearia.slug)} target="_blank" rel="noreferrer">
            Ver site ↗
          </a>
          <div className={styles.user}>
            <span className={styles.userName}>{usuario?.name}</span>
            <span className={styles.userRole}>{PAPEL[usuario?.papel] || ""}</span>
          </div>
          <button type="button" className={styles.footerLink} onClick={handleSair}>
            Sair
          </button>
        </div>
      </aside>

      <main className={styles.main}>
        <Outlet />
      </main>
    </div>
  );
}
