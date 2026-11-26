import { useState } from "react";
import { useNavigate } from "react-router-dom";
import { Button, Field } from "../components/ui";
import api, { mensagemDeErro, salvarToken } from "../services/api";
import styles from "./Painel.module.css";

export default function Login() {
  const navigate = useNavigate();
  const [login, setLogin] = useState("");
  const [senha, setSenha] = useState("");
  const [erro, setErro] = useState("");
  const [entrando, setEntrando] = useState(false);

  async function entrar(e) {
    e.preventDefault();
    setErro("");
    setEntrando(true);
    try {
      const { data } = await api.post("/admin/auth/login", { login: login.trim(), password: senha });
      salvarToken(data.token);
      navigate("/admin", { replace: true });
    } catch (err) {
      setErro(mensagemDeErro(err, "Não foi possível entrar."));
    } finally {
      setEntrando(false);
    }
  }

  return (
    <div className={styles.telaLogin}>
      <form className={styles.caixaLogin} onSubmit={entrar}>
        <p className={styles.rotulo}>Plataforma</p>
        <h1 className="display">Área do administrador</h1>
        <Field label="E-mail" name="login" type="email" value={login} onChange={(e) => setLogin(e.target.value)}
               autoComplete="username" required />
        <Field label="Senha" name="password" type="password" value={senha} onChange={(e) => setSenha(e.target.value)}
               autoComplete="current-password" required />
        {erro && <p className={styles.erroGeral} role="alert">{erro}</p>}
        <Button type="submit" size="lg" full disabled={entrando}>{entrando ? "Entrando..." : "Entrar"}</Button>
      </form>
    </div>
  );
}
