import { useLayoutEffect, useRef, useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import api, { mensagemDeErro } from "../../services/api";
import { paginaInicial, salvarSessao } from "../../services/auth";
import { useBarbearia } from "../../components/BarbeariaLayout";
import { Button, Field } from "../../components/ui";
import { arquivoUrl } from "../../services/formatar";
import styles from "./Login.module.css";
import { rota } from "../../services/site";

/** Entrar e criar conta, na mesma tela (abas). A barbearia vem do endereço (/:slug/login). */
export default function Login() {
  const barbearia = useBarbearia();
  const navigate = useNavigate();
  const location = useLocation();
  const voltarPara = location.state?.voltarPara;

  const [aba, setAba] = useState("entrar");
  const [sucesso, setSucesso] = useState("");
  const [loginInicial, setLoginInicial] = useState("");

  // Barrinha embaixo da aba escolhida: mede a aba e desliza até ela (animação no CSS).
  const abasRef = useRef(null);
  const [barra, setBarra] = useState(null); // { left, width }
  useLayoutEffect(() => {
    const medir = () => {
      const botao = abasRef.current?.querySelector('[aria-selected="true"]');
      if (botao) setBarra({ left: botao.offsetLeft, width: botao.offsetWidth });
    };
    medir();
    window.addEventListener("resize", medir);
    return () => window.removeEventListener("resize", medir);
  }, [aba]);

  // Fundo do lado escuro: a imagem escolhida no painel. Sem imagem, fica só a cor sólida da paleta.
  const foto = barbearia.imagemLoginUrl ? arquivoUrl(barbearia.imagemLoginUrl) : null;

  return (
    <main className={styles.page}>
      <aside className={styles.side}>
        {/* Só a foto fica em P&B; a camada por cima leva a cor da paleta */}
        {foto && <div className={styles.sideFoto} style={{ backgroundImage: `url(${foto})` }} aria-hidden="true" />}
        <div className={styles.sideShade} />
        <Link to={rota(barbearia.slug)} className={styles.sideBrand}>{barbearia.nome}</Link>
        {barbearia.logoUrl && (
          <img className={styles.sideLogo} src={arquivoUrl(barbearia.logoUrl)} alt={`Logo ${barbearia.nome}`} />
        )}
        <p className={styles.sideText}>
          {voltarPara?.includes("agendar")
            ? "Entre ou crie sua conta para concluir o agendamento."
            : "Entre para agendar e acompanhar seus horários."}
        </p>
      </aside>

      <section className={styles.main}>
        {/* Só no celular: nome pequeno no topo (o bloco escuro some) */}
        <Link to={rota(barbearia.slug)} className={styles.mobileBrand}>{barbearia.nome}</Link>

        <div className={styles.box}>
          <div className={styles.tabs} role="tablist" ref={abasRef}>
            <button role="tab" aria-selected={aba === "entrar"} className={aba === "entrar" ? styles.tabOn : ""} onClick={() => setAba("entrar")}>
              Entrar
            </button>
            <button role="tab" aria-selected={aba === "criar"} className={aba === "criar" ? styles.tabOn : ""} onClick={() => setAba("criar")}>
              Criar conta
            </button>
            {barra && (
              <span className={styles.tabBarra} aria-hidden="true"
                    style={{ width: barra.width, transform: `translateX(${barra.left}px)` }} />
            )}
          </div>

          {aba === "entrar" ? (
            <FormEntrar
              key={loginInicial}
              loginInicial={loginInicial}
              sucesso={sucesso}
              onEntrou={(user) => navigate(voltarPara || paginaInicial(user), { replace: true })}
            />
          ) : (
            <FormCriar
              onCriou={(email, mensagem) => {
                setSucesso(mensagem);
                setLoginInicial(email);
                setAba("entrar");
              }}
            />
          )}
        </div>

        {/* Só no celular: logo centralizada embaixo de tudo */}
        {barbearia.logoUrl && (
          <img className={styles.mobileLogo} src={arquivoUrl(barbearia.logoUrl)} alt={`Logo ${barbearia.nome}`} />
        )}
      </section>
    </main>
  );
}

function FormEntrar({ loginInicial, sucesso, onEntrou }) {
  const barbearia = useBarbearia();
  const [login, setLogin] = useState(loginInicial);
  const [senha, setSenha] = useState("");
  const [erro, setErro] = useState("");
  const [enviando, setEnviando] = useState(false);

  async function entrar(e) {
    e.preventDefault();
    setErro("");
    setEnviando(true);
    try {
      const res = await api.post(`/auth/${barbearia.slug}/login`, { login, password: senha });
      salvarSessao(res.data);
      onEntrou(res.data.user);
    } catch (err) {
      setErro(mensagemDeErro(err, "Não foi possível entrar."));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <form className={styles.form} onSubmit={entrar}>
      {sucesso && <p className={styles.success} role="status">{sucesso}</p>}
      <Field label="E-mail ou CPF" name="login" autoComplete="username" required value={login} onChange={(e) => setLogin(e.target.value)} />
      <Field label="Senha" name="senha" type="password" autoComplete="current-password" required value={senha} onChange={(e) => setSenha(e.target.value)} />
      {erro && <p className={styles.error}>{erro}</p>}
      <Button type="submit" size="lg" full disabled={enviando}>{enviando ? "Entrando…" : "Entrar"}</Button>
      <Link to={rota(barbearia.slug, "esqueci-senha")} className={styles.link}>Esqueci minha senha</Link>
    </form>
  );
}

function FormCriar({ onCriou }) {
  const barbearia = useBarbearia();
  const [form, setForm] = useState({ name: "", email: "", cpf: "", phone: "", password: "", aceitaTermos: false });
  const [erro, setErro] = useState("");
  const [enviando, setEnviando] = useState(false);
  const set = (campo) => (e) => setForm((f) => ({ ...f, [campo]: e.target.value }));

  async function criar(e) {
    e.preventDefault();
    setErro("");
    if (form.name.trim().split(/\s+/).length < 2) return setErro("Digite seu nome completo.");
    if (form.password.length < 8) return setErro("A senha precisa ter pelo menos 8 caracteres.");
    if (!form.aceitaTermos) return setErro("Para criar a conta, aceite os Termos de Uso e a Política de Privacidade.");

    setEnviando(true);
    try {
      const res = await api.post(`/auth/${barbearia.slug}/register`, form);
      onCriou(form.email, res.data.message);
    } catch (err) {
      setErro(mensagemDeErro(err, "Não foi possível criar a conta."));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <form className={styles.form} onSubmit={criar}>
      <Field label="Nome completo" name="name" autoComplete="name" required value={form.name} onChange={set("name")} />
      <Field label="E-mail" name="email" type="email" autoComplete="email" required value={form.email} onChange={set("email")} />
      <div className={styles.row}>
        <Field label="CPF" name="cpf" inputMode="numeric" required value={form.cpf} onChange={set("cpf")} />
        <Field label="Telefone" name="phone" type="tel" autoComplete="tel" value={form.phone} onChange={set("phone")} />
      </div>
      <Field label="Senha" name="password" type="password" autoComplete="new-password" required hint="Mínimo de 8 caracteres." value={form.password} onChange={set("password")} />
      <label className={styles.termos}>
        <input
          type="checkbox"
          checked={form.aceitaTermos}
          onChange={(e) => setForm((f) => ({ ...f, aceitaTermos: e.target.checked }))}
        />
        <span>
          Li e aceito os{" "}
          <Link to={rota(barbearia.slug, "termos")} target="_blank">Termos de Uso</Link> e a{" "}
          <Link to={rota(barbearia.slug, "privacidade")} target="_blank">Política de Privacidade</Link>.
        </span>
      </label>
      {erro && <p className={styles.error}>{erro}</p>}
      <Button type="submit" size="lg" full disabled={enviando}>{enviando ? "Criando…" : "Criar conta"}</Button>
    </form>
  );
}
