import { rota } from "./site";

// Guarda e lê a sessão (quem está logado) no navegador.
// Lembrete: isto só controla o que a TELA mostra. Quem garante a segurança
// de verdade é o backend, que confere o token em toda requisição.

const TOKEN = "token";
const USUARIO = "user";

// O navegador guarda UM login para todas as abas do site. Se ele mudar em outra aba
// (entrou com outra conta, ou saiu), esta aba recarrega: assim nunca fica mostrando
// o painel/nome da pessoa anterior com o login de outra.
window.addEventListener("storage", (e) => {
  if (e.key === TOKEN || e.key === USUARIO || e.key === null) {
    window.location.reload();
  }
});

export function salvarSessao({ token, user }) {
  localStorage.setItem(TOKEN, token);
  localStorage.setItem(USUARIO, JSON.stringify(user));
}

export function getToken() {
  return localStorage.getItem(TOKEN);
}

export function getUsuario() {
  try {
    return JSON.parse(localStorage.getItem(USUARIO));
  } catch {
    return null;
  }
}

export function sair() {
  localStorage.removeItem(TOKEN);
  localStorage.removeItem(USUARIO);
}

/** Para onde mandar a pessoa depois do login, de acordo com o papel dela. */
export function paginaInicial(usuario) {
  const slug = usuario?.barbearia?.slug;
  if (!slug) return "/";
  if (usuario.papel === "DONO") return rota(slug, "admin/inicio");
  if (usuario.papel === "BARBEIRO") return rota(slug, "admin/agenda");
  return rota(slug);
}
