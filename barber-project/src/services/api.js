import axios from "axios";
import { getToken, sair } from "./auth";

// Cliente HTTP único do projeto.
// O endereço vem do arquivo .env (VITE_API_URL), nunca escrito direto no código.
/** Endereço da API (backend). Exportado para montar links diretos (ex.: o cartão do app instalável). */
export const API_URL = (import.meta.env.VITE_API_URL || "http://localhost:8080/api").replace(/\/+$/, "");

const api = axios.create({
  baseURL: API_URL,
});

// Envia o token JWT automaticamente em toda requisição, se o usuário estiver logado.
api.interceptors.request.use((config) => {
  const token = getToken();
  if (token) {
    config.headers.Authorization = `Bearer ${token}`;
  }
  return config;
});

// Se o backend disser que o token não vale mais (401), limpa a sessão.
api.interceptors.response.use(
  (response) => response,
  (error) => {
    const tinhaToken = !!error.config?.headers?.Authorization;
    if (error.response?.status === 401 && tinhaToken) {
      sair();
    }
    return Promise.reject(error);
  }
);

/** Pega a mensagem de erro que o backend mandou (sempre em { error: "..." }). */
export function mensagemDeErro(err, padrao = "Algo deu errado. Tente novamente.") {
  return err?.response?.data?.error || padrao;
}

export default api;
