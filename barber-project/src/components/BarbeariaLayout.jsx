import { createContext, useContext, useEffect, useState } from "react";
import { Outlet, useParams } from "react-router-dom";
import api from "../services/api";
import NaoEncontrada from "../pages/NaoEncontrada";

const BarbeariaContext = createContext(null);

/** Dados da barbearia atual ({ slug, nome }) em qualquer página dentro de /:slug */
export function useBarbearia() {
  return useContext(BarbeariaContext);
}

/**
 * Envolve todas as páginas de uma barbearia (/:slug/...).
 * Busca a barbearia pelo endereço; se não existir, mostra "não encontrada".
 */
export default function BarbeariaLayout() {
  const { slug } = useParams();
  const [estado, setEstado] = useState({ carregando: true, barbearia: null });

  useEffect(() => {
    let ativo = true;
    setEstado({ carregando: true, barbearia: null });
    api
      .get(`/public/barbearias/${encodeURIComponent(slug)}`)
      .then((res) => ativo && setEstado({ carregando: false, barbearia: res.data }))
      .catch(() => ativo && setEstado({ carregando: false, barbearia: null }));
    return () => {
      ativo = false;
    };
  }, [slug]);

  if (estado.carregando) return null;
  if (!estado.barbearia) return <NaoEncontrada />;

  return (
    <BarbeariaContext.Provider value={estado.barbearia}>
      <Outlet />
    </BarbeariaContext.Provider>
  );
}
