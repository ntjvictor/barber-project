import { useState } from "react";
import { Link, useSearchParams } from "react-router-dom";
import api, { mensagemDeErro } from "../../services/api";
import { useBarbearia } from "../../components/BarbeariaLayout";
import { Button, Field } from "../../components/ui";
import styles from "./Senha.module.css";
import { rota } from "../../services/site";

export default function RedefinirSenha() {
  const barbearia = useBarbearia();
  const [params] = useSearchParams();
  const token = params.get("token") || "";

  const [senha, setSenha] = useState("");
  const [confirmacao, setConfirmacao] = useState("");
  const [enviando, setEnviando] = useState(false);
  const [mensagem, setMensagem] = useState("");
  const [erro, setErro] = useState("");

  async function enviar(e) {
    e.preventDefault();
    setErro("");
    if (senha.length < 8) return setErro("A senha precisa ter pelo menos 8 caracteres.");
    if (senha !== confirmacao) return setErro("As senhas não são iguais.");

    setEnviando(true);
    try {
      const res = await api.post(`/auth/${barbearia.slug}/reset-password`, { token, password: senha });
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
        <h1 className={styles.title}>Criar nova senha</h1>

        {!token ? (
          <p className={styles.error}>Link inválido. Peça um novo em “Esqueci minha senha”.</p>
        ) : mensagem ? (
          <p className={styles.success}>{mensagem}</p>
        ) : (
          <form className={styles.form} onSubmit={enviar}>
            <Field
              label="Nova senha"
              name="senha"
              type="password"
              autoComplete="new-password"
              hint="Mínimo de 8 caracteres."
              required
              value={senha}
              onChange={(e) => setSenha(e.target.value)}
            />
            <Field
              label="Repita a nova senha"
              name="confirmacao"
              type="password"
              autoComplete="new-password"
              required
              value={confirmacao}
              onChange={(e) => setConfirmacao(e.target.value)}
            />
            {erro && <p className={styles.error}>{erro}</p>}
            <Button type="submit" full disabled={enviando}>
              {enviando ? "Salvando..." : "Salvar nova senha"}
            </Button>
          </form>
        )}

        <Link className={styles.link} to={rota(barbearia.slug, "login")}>
          Ir para o login
        </Link>
      </div>
    </main>
  );
}
