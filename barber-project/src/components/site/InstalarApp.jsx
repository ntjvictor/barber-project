import { useEffect, useState } from "react";
import { useLocation } from "react-router-dom";
import { Download, ExternalLink, Share, SquarePlus, X } from "lucide-react";
import { abertoComoApp, aoMudarInstalacao, ehIphone, instalar, podeInstalarDireto } from "../../services/appInstalavel";
import styles from "./InstalarApp.module.css";


/**
 * Aberto pelo app instalado, mas a barbearia saiu do plano Mensal + App:
 * o app não funciona mais (o site continua normal no navegador).
 * Nenhum site consegue desinstalar um app sozinho, então bloqueamos por dentro.
 */
export function AppDesativado({ barbearia, enderecoSite }) {
  return (
    <main className={styles.desativado}>
      <div className={styles.desativadoCaixa}>
        <p className={styles.desativadoNome}>{barbearia.nome}</p>
        <h1>Este app não está mais disponível</h1>
        <p>Você continua agendando normalmente pelo site da barbearia.</p>
        <a className={styles.instalar} href={enderecoSite} target="_blank" rel="noreferrer">
          <ExternalLink size={16} /> Abrir o site
        </a>
        <p className={styles.desativadoDica}>
          Se quiser, pode remover este app do seu celular.
        </p>
      </div>
    </main>
  );
}

/**
 * Faixa "Instale o app da barbearia" no rodapé (plano Mensal + App).
 * Só abre quando a pessoa toca na setinha da barra do topo (nunca sozinha, para não tapar o site).
 * Android/Chrome com instalação liberada: a setinha já instala direto, sem faixa.
 * iPhone ou instalação não liberada: a faixa mostra o passo a passo.
 */
export default function InstalarApp({ barbearia }) {
  const location = useLocation();
  const [, forcar] = useState(0);
  const [passoIphone, setPassoIphone] = useState(false);
  const [aberta, setAberta] = useState(false);

  useEffect(() => aoMudarInstalacao(() => forcar((n) => n + 1)), []);

  // A setinha da barra do topo pede para abrir a faixa com o passo a passo.
  useEffect(() => {
    const mostrar = () => {
      setAberta(true);
      setPassoIphone(true);
    };
    window.addEventListener("barber:mostrar-instalar", mostrar);
    return () => window.removeEventListener("barber:mostrar-instalar", mostrar);
  }, []);

  const noPainel = /\/admin(\/|$)/.test(location.pathname);
  const iphone = ehIphone();
  if (!aberta || !barbearia.appInstalavel || noPainel || abertoComoApp()) return null;
  const direto = podeInstalarDireto();

  function fechar() {
    setAberta(false);
  }

  async function aoTocar() {
    if (!direto) {
      setPassoIphone((v) => !v);
      return;
    }
    if (await instalar()) setAberta(false);
  }

  return (
    <aside className={styles.faixa} aria-label={`Instalar o app da ${barbearia.nome}`}>
      <div className={styles.linha}>
        <div className={styles.texto}>
          <strong>Instale o app da {barbearia.nome}</strong>
          <span>Agende mais rápido, direto da tela do seu celular.</span>
        </div>
        <button type="button" className={styles.instalar} onClick={aoTocar}>
          <Download size={16} strokeWidth={2} /> Instalar
        </button>
        <button type="button" className={styles.fechar} onClick={fechar} aria-label="Agora não">
          <X size={18} />
        </button>
      </div>

      {passoIphone && !iphone && !direto && (
        <ol className={styles.passos}>
          <li>No Chrome, toque no menu <b>⋮</b> (ou no ícone de instalar na barra de endereço).</li>
          <li>Escolha <b>Instalar app</b> (ou <b>Adicionar à tela inicial</b>).</li>
          <li>Já instalou? Procure o ícone da {barbearia.nome} junto com os seus apps.</li>
        </ol>
      )}

      {passoIphone && iphone && (
        <ol className={styles.passos}>
          <li>Toque em <Share size={16} aria-label="Compartilhar" className={styles.icone} /> <b>Compartilhar</b>, na barra do Safari.</li>
          <li>Escolha <SquarePlus size={16} aria-hidden="true" className={styles.icone} /> <b>Adicionar à Tela de Início</b>.</li>
          <li>Toque em <b>Adicionar</b>. Pronto: o app aparece junto com os outros.</li>
        </ol>
      )}
    </aside>
  );
}
