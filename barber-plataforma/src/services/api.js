import axios from "axios";

// Sessão do SUPER ADMIN. Nome de chave próprio: não se mistura com o login do site das barbearias.
const TOKEN = "plataforma_token";

export const getToken = () => localStorage.getItem(TOKEN);
export const salvarToken = (t) => localStorage.setItem(TOKEN, t);
export const sair = () => localStorage.removeItem(TOKEN);

/** Endereço do site das barbearias (para os links "ver site"). */
export const SITE_URL = (import.meta.env.VITE_SITE_URL || "http://localhost:5173").replace(/\/+$/, "");

const api = axios.create({
  baseURL: import.meta.env.VITE_API_URL || "http://localhost:8080/api",
});

api.interceptors.request.use((config) => {
  const token = getToken();
  if (token) config.headers.Authorization = `Bearer ${token}`;
  return config;
});

// Token vencido ou bloqueado: limpa e volta para o login.
api.interceptors.response.use(
  (r) => r,
  (error) => {
    if (error.response?.status === 401 && error.config?.headers?.Authorization) {
      sair();
      if (!window.location.pathname.endsWith("/login")) window.location.assign("/admin/login");
    }
    return Promise.reject(error);
  }
);

/** Mensagem de erro do backend ({ error: "..." }). */
export function mensagemDeErro(err, padrao = "Algo deu errado. Tente novamente.") {
  return err?.response?.data?.error || padrao;
}

export default api;
