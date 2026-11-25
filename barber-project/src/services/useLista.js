import { useCallback, useEffect, useState } from "react";
import api, { mensagemDeErro } from "./api";

/** Carrega uma lista (ou objeto) da API. Uso: const { dados, carregando, erro, recarregar } = useLista("/painel/servicos") */
export default function useLista(url, inicial = []) {
  const [dados, setDados] = useState(inicial);
  const [carregando, setCarregando] = useState(true);
  const [erro, setErro] = useState("");

  const recarregar = useCallback(async () => {
    try {
      const res = await api.get(url);
      setDados(res.data);
      setErro("");
    } catch (err) {
      setErro(mensagemDeErro(err, "Não foi possível carregar."));
    } finally {
      setCarregando(false);
    }
  }, [url]);

  useEffect(() => {
    recarregar();
  }, [recarregar]);

  return { dados, setDados, carregando, erro, recarregar };
}
