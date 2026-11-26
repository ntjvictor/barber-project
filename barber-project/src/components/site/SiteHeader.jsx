import { useState } from "react";
import { Download } from "lucide-react";
import { abertoComoApp, pedirInstalacao } from "../../services/appInstalavel";
import { Link, useNavigate } from "react-router-dom";
import { useBarbearia } from "../BarbeariaLayout";
import { getUsuario, sair } from "../../services/auth";
import { arquivoUrl } from "../../services/formatar";
import styles from "./Site.module.css";
import { rota } from "../../services/site";

/** Usuário logado nesta barbearia (ou null). */
export function useUsuarioDaBarbearia() {
  const barbearia = useBarbearia();
  const u = getUsuario();
  return u?.barbearia?.slug === barbearia.slug ? u : null;
}

/**
 * Topo do site público. tema="escuro" para ficar sobre o hero preto da Home.
 * links = âncoras da Home (só na Home).
 */
export default function SiteHeader({ tema = "claro", links = false }) {
  const barbearia = useBarbearia();
  const navigate = useNavigate();
  const logado = useUsuarioDaBarbearia();
  const [usuario, setUsuario] = useState(logado);
  const base = rota(barbearia.slug).replace(/\/$/, ""); // "" no domínio próprio
  const equipe = usuario?.papel === "DONO" || usuario?.papel === "BARBEIRO";

  function handleSair() {
    sair();
    setUsuario(null);
    navigate(base || "/");
  }

  return (
    <header className={`${styles.header} ${tema === "escuro" ? styles.dark : ""}`}>
      <div className={styles.headerInner}>
        <Link to={base || "/"} className={styles.brand}>
          {barbearia.logoUrl ? (
            <img src={arquivoUrl(barbearia.logoUrl)} alt={barbearia.nome} className={styles.brandLogo} />
          ) : (
            barbearia.nome
          )}
        </Link>

        <nav className={styles.nav} aria-label="Menu principal">
          {/* Plano Mensal + App: setinha para instalar o app, sempre a primeira à esquerda (some quando já está aberto como app) */}
          {barbearia.appInstalavel && !abertoComoApp() && (
            <button type="button" className={styles.instalarApp} onClick={pedirInstalacao}
                    aria-label={`Instalar o app da ${barbearia.nome}`} title="Instalar o app">
              <Download size={18} strokeWidth={2} />
            </button>
          )}

          {links && (
            <span className={styles.anchors}>
              {barbearia.servicos?.length > 0 && <a href="#servicos">Serviços</a>}
              {barbearia.sobre && <a href="#sobre">Sobre</a>}
              <a href="#contato">Contato</a>
            </span>
          )}

          {usuario ? (
            <>
              <Link to={equipe ? `${base}/admin` : `${base}/minha-conta`}>{equipe ? "Painel" : "Minha conta"}</Link>
              <button type="button" onClick={handleSair}>Sair</button>
            </>
          ) : (
            <Link to={`${base}/login`}>Entrar</Link>
          )}

          <Link to={`${base}/agendar`} className={styles.cta}>Agendar</Link>
        </nav>
      </div>
    </header>
  );
}
