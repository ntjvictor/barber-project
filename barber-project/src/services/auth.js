// Guarda e lê a sessão (quem está logado) no navegador.
// Lembrete: isto só controla o que a TELA mostra. Quem garante a segurança
// de verdade é o backend, que confere o token em toda requisição.

const TOKEN = "token";
const USUARIO = "user";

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
  if (usuario.papel === "DONO") return `/${slug}/admin/inicio`;
  if (usuario.papel === "BARBEIRO") return `/${slug}/admin/agenda`;
  return `/${slug}`;
}
