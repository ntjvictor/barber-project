import { useEffect } from "react";
import { useLocation } from "react-router-dom";

/**
 * Ao trocar de página, volta para o topo (o React Router mantém a rolagem da página anterior).
 * Se o endereço tiver âncora (ex.: /barberclube#servicos), rola até ela.
 */
export default function ScrollToTop() {
  const { pathname, hash } = useLocation();

  useEffect(() => {
    if (hash) {
      // espera a página nova desenhar antes de procurar a âncora
      const id = setTimeout(() => document.getElementById(hash.slice(1))?.scrollIntoView(), 50);
      return () => clearTimeout(id);
    }
    window.scrollTo(0, 0);
  }, [pathname, hash]);

  return null;
}
