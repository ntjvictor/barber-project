import { createContext, useCallback, useContext, useEffect, useState } from "react";
import { Outlet, useParams } from "react-router-dom";
import api from "../services/api";
import NaoEncontrada from "../pages/NaoEncontrada";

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
  const { slug } = useParams();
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

  if (estado.carregando) return null;
  if (!estado.barbearia) return <NaoEncontrada />;

  return (
    <BarbeariaContext.Provider value={{ ...estado.barbearia, recarregar: carregar }}>
      <Outlet />
    </BarbeariaContext.Provider>
  );
}
