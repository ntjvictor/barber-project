import { useState } from "react";
import { Link } from "react-router-dom";
import api, { mensagemDeErro } from "../../services/api";
import { useBarbearia } from "../../components/BarbeariaLayout";
import { Button, Field } from "../../components/ui";
import styles from "./Senha.module.css";
import { rota } from "../../services/site";

export default function EsqueciSenha() {
  const barbearia = useBarbearia();
  const [email, setEmail] = useState("");
  const [enviando, setEnviando] = useState(false);
  const [mensagem, setMensagem] = useState("");
  const [erro, setErro] = useState("");

  async function enviar(e) {
    e.preventDefault();
    setErro("");
    setEnviando(true);
    try {
      const res = await api.post(`/auth/${barbearia.slug}/forgot-password`, { email });
      setMensagem(res.data.message);
    } catch (err) {
      setErro(mensagemDeErro(err));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <main className={styles.page}>
      <div className={styles.box}>
        <span className="eyebrow">{barbearia.nome}</span>
        <h1 className={styles.title}>Esqueci minha senha</h1>

        {mensagem ? (
          <p className={styles.success}>{mensagem}</p>
        ) : (
          <>
            <p className={styles.text}>
              Informe o e-mail da sua conta. Vamos enviar um link para você criar uma nova senha.
            </p>
            <form className={styles.form} onSubmit={enviar}>
              <Field
                label="E-mail"
                name="email"
                type="email"
                autoComplete="email"
                required
                value={email}
                onChange={(e) => setEmail(e.target.value)}
              />
              {erro && <p className={styles.error}>{erro}</p>}
              <Button type="submit" full disabled={enviando}>
                {enviando ? "Enviando..." : "Enviar link"}
              </Button>
            </form>
          </>
        )}

        <Link className={styles.link} to={rota(barbearia.slug, "login")}>
          Voltar para o login
        </Link>
      </div>
    </main>
  );
}
