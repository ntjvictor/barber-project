import { createContext, useCallback, useContext, useEffect, useState } from "react";
import { Outlet, useLocation, useParams } from "react-router-dom";
import api from "../services/api";
import NaoEncontrada from "../pages/NaoEncontrada";
import { getSlugDoDominio, noDominioProprio } from "../services/site";
import { aplicarPaleta, paletaPorCodigo } from "../services/paletas";
import { configurarApp } from "../services/appInstalavel";
import InstalarApp, { AppDesativado } from "./site/InstalarApp";
import { abertoComoApp } from "../services/appInstalavel";

const BarbeariaContext = createContext(null);

/**
 * Dados públicos da barbearia atual em qualquer página dentro de /:slug
 * ({ slug, nome, sobre, endereco, whatsapp, instagram, logoUrl, fotos, horarios, servicos, recarregar }).
 */
export function useBarbearia() {
  return useContext(BarbeariaContext);
}

/**
 * Envolve todas as páginas de uma barbearia (/:slug/...).
 * Busca a barbearia pelo endereço; se não existir, mostra "não encontrada".
 */
export default function BarbeariaLayout() {
  const params = useParams();
  const location = useLocation();
  // No domínio próprio (bardoze.com) o slug não está no caminho: vem do domínio.
  const slug = getSlugDoDominio() || params.slug;
  const [estado, setEstado] = useState({ carregando: true, barbearia: null });

  const carregar = useCallback(async () => {
    try {
      const res = await api.get(`/public/barbearias/${encodeURIComponent(slug)}`);
      setEstado({ carregando: false, barbearia: res.data });
      document.title = res.data.nome;
    } catch {
      setEstado({ carregando: false, barbearia: null });
    }
  }, [slug]);

  useEffect(() => {
    setEstado({ carregando: true, barbearia: null });
    carregar();
  }, [carregar]);

  // Cores do site: a paleta escolhida pelo dono (Painel → Barbearia). Ao sair, volta ao padrão.
  const paleta = estado.barbearia?.paleta;
  useEffect(() => {
    aplicarPaleta(paleta);
    return () => aplicarPaleta(null);
  }, [paleta]);

  // App instalável (plano Mensal + App): coloca o cartão do app e os ícones na página, ou tira tudo.
  const appInstalavel = estado.barbearia?.appInstalavel;
  const nomeApp = estado.barbearia?.nome;
  useEffect(() => {
    if (!estado.barbearia) return;
    configurarApp(estado.barbearia, paletaPorCodigo(paleta).cores["--color-dark"] || "#0a0a0a");
    // eslint-disable-next-line react-hooks/exhaustive-deps
  }, [appInstalavel, slug, paleta, nomeApp]);

  if (estado.carregando) return null;
  if (!estado.barbearia) return <NaoEncontrada />;

  // Site publicado e a barbearia já tem domínio próprio: o endereço da plataforma
  // (seusite.com/bardoze/agendar) leva para o domínio (bardoze.com/agendar).
  // Só no site publicado: no seu PC continua tudo em localhost.
  const dominio = estado.barbearia.dominio;
  if (import.meta.env.PROD && dominio && !noDominioProprio()) {
    const resto = location.pathname.replace(new RegExp(`^/${slug}`), "") || "/";
    window.location.replace(`https://${dominio}${resto}${location.search}${location.hash}`);
    return null;
  }

  // Aberto pelo app instalado, mas a barbearia não tem mais o plano com app: bloqueia.
  if (abertoComoApp() && !estado.barbearia.appInstalavel) {
    const enderecoSite = noDominioProprio() ? window.location.origin : `${window.location.origin}/${slug}`;
    return <AppDesativado barbearia={estado.barbearia} enderecoSite={enderecoSite} />;
  }

  return (
    <BarbeariaContext.Provider value={{ ...estado.barbearia, recarregar: carregar }}>
      <Outlet />
      <InstalarApp barbearia={estado.barbearia} />
    </BarbeariaContext.Provider>
  );
}
