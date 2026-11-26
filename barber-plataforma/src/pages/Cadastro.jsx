import { useState } from "react";
import { Link } from "react-router-dom";
import { CalendarCheck, CheckCircle2, Globe, QrCode, BarChart3 } from "lucide-react";
import { Button, Field } from "../components/ui";
import api, { mensagemDeErro } from "../services/api";
import styles from "./Cadastro.module.css";

const VAZIO = {
  nome: "", whatsapp: "", endereco: "", dominioDesejado: "",
  donoNome: "", email: "", cpf: "", phone: "", password: "", confirmar: "",
  aceitaTermos: false,
};

const VANTAGENS = [
  { icone: Globe, titulo: "Site com domínio próprio", texto: "Ex.: suabarbearia.com.br, com fotos, serviços e contato. O domínio já vem incluso." },
  { icone: CalendarCheck, titulo: "Agenda online 24h", texto: "O cliente marca sozinho, sem ficar no WhatsApp." },
  { icone: QrCode, titulo: "Pix e cartão", texto: "Receba antes do corte, direto na sua conta." },
  { icone: BarChart3, titulo: "Financeiro", texto: "Faturamento, despesas e comissão de cada barbeiro." },
];

export default function Cadastro() {
  const [form, setForm] = useState(VAZIO);
  const [erros, setErros] = useState({});
  const [erroGeral, setErroGeral] = useState("");
  const [enviando, setEnviando] = useState(false);
  const [enviado, setEnviado] = useState(false);

  const mudar = (campo) => (e) => {
    const valor = e.target.type === "checkbox" ? e.target.checked : e.target.value;
    setForm((f) => ({ ...f, [campo]: valor }));
    setErros((x) => ({ ...x, [campo]: undefined }));
  };

  function validar() {
    const e = {};
    if (!form.nome.trim()) e.nome = "Informe o nome da barbearia.";
    if (form.whatsapp.replace(/\D/g, "").length < 10) e.whatsapp = "Informe o WhatsApp com DDD.";
    if (!form.donoNome.trim()) e.donoNome = "Informe o seu nome.";
    if (!/^\S+@\S+\.\S+$/.test(form.email)) e.email = "E-mail inválido.";
    if (form.cpf.replace(/\D/g, "").length !== 11) e.cpf = "CPF inválido.";
    if (form.phone.replace(/\D/g, "").length < 10) e.phone = "Informe o celular com DDD.";
    if (form.password.length < 8) e.password = "A senha precisa ter pelo menos 8 caracteres.";
    if (form.confirmar !== form.password) e.confirmar = "As senhas não são iguais.";
    if (!form.aceitaTermos) e.aceitaTermos = "Aceite os termos para continuar.";
    return e;
  }

  async function enviar(ev) {
    ev.preventDefault();
    setErroGeral("");
    const e = validar();
    setErros(e);
    if (Object.keys(e).length) return;

    setEnviando(true);
    try {
      await api.post("/public/plataforma/cadastro", {
        nome: form.nome.trim(),
        whatsapp: form.whatsapp,
        endereco: form.endereco.trim() || null,
        dominioDesejado: form.dominioDesejado.trim() || null,
        aceitaTermos: form.aceitaTermos,
        dono: {
          name: form.donoNome.trim(),
          email: form.email.trim(),
          cpf: form.cpf,
          phone: form.phone,
          password: form.password,
        },
      });
      setEnviado(true);
      window.scrollTo({ top: 0 });
    } catch (err) {
      setErroGeral(mensagemDeErro(err));
    } finally {
      setEnviando(false);
    }
  }

  if (enviado) {
    return (
      <div className={styles.pagina}>
        <div className={styles.sucesso}>
          <CheckCircle2 size={48} strokeWidth={1.25} />
          <h1 className="display">Cadastro recebido!</h1>
          <p>
            Vamos analisar os dados da <strong>{form.nome}</strong>. Assim que o site for liberado, você recebe
            um e-mail em <strong>{form.email}</strong> com o link para entrar no painel.
          </p>        </div>
      </div>
    );
  }

  return (
    <div className={styles.pagina}>
      <section className={styles.apresentacao}>
        <p className={styles.rotulo}>Para barbearias</p>
        <h1 className="display">
          Sua barbearia com <em>site próprio</em> e agenda online.
        </h1>
        <p className={styles.intro}>
          Cadastre-se em 2 minutos. A gente analisa e libera o seu site, pronto para receber agendamentos.
        </p>
        <ul className={styles.vantagens}>
          {VANTAGENS.map(({ icone: Icone, titulo, texto }) => (
            <li key={titulo}>
              <Icone size={22} strokeWidth={1.5} />
              <div>
                <strong>{titulo}</strong>
                <span>{texto}</span>
              </div>
            </li>
          ))}
        </ul>
      </section>

      <form className={styles.formulario} onSubmit={enviar} noValidate>
        <h2 className={styles.tituloForm}>Sua barbearia</h2>
        <Field label="Nome da barbearia" name="nome" value={form.nome} onChange={mudar("nome")} error={erros.nome}
               placeholder="Ex.: Barbearia do Zé" maxLength={120} />
        <div className={styles.dupla}>
          <Field label="WhatsApp" name="whatsapp" type="tel" value={form.whatsapp}
                 onChange={mudar("whatsapp")} error={erros.whatsapp} placeholder="(11) 99999-0000" />
          <Field label="Endereço (opcional)" name="endereco" value={form.endereco}
                 onChange={mudar("endereco")} placeholder="Rua, número, bairro" maxLength={200} />
        </div>

        <Field label="Link de preferência (opcional)" name="dominioDesejado" value={form.dominioDesejado}
               onChange={mudar("dominioDesejado")} placeholder="Ex.: barbeariadoze.com.br" maxLength={253}
               hint="Caso esteja disponível, este será o endereço do seu site." />

        <h2 className={styles.tituloForm}>Seus dados (dono)</h2>
        <Field label="Seu nome" name="donoNome" value={form.donoNome} onChange={mudar("donoNome")}
               error={erros.donoNome} autoComplete="name" />
        <div className={styles.dupla}>
          <Field label="E-mail" name="email" type="email" value={form.email} onChange={mudar("email")}
                 error={erros.email} autoComplete="email" hint="É com ele que você vai entrar no painel." />
          <Field label="Celular" name="phone" type="tel" value={form.phone} onChange={mudar("phone")}
                 error={erros.phone} autoComplete="tel" />
        </div>
        <Field label="CPF" name="cpf" inputMode="numeric" value={form.cpf} onChange={mudar("cpf")}
               error={erros.cpf} placeholder="000.000.000-00" />
        <div className={styles.dupla}>
          <Field label="Crie uma senha" name="password" type="password" value={form.password}
                 onChange={mudar("password")} error={erros.password} autoComplete="new-password" />
          <Field label="Repita a senha" name="confirmar" type="password" value={form.confirmar}
                 onChange={mudar("confirmar")} error={erros.confirmar} autoComplete="new-password" />
        </div>

        <label className={styles.termos}>
          <input type="checkbox" checked={form.aceitaTermos} onChange={mudar("aceitaTermos")} />
          <span>
            Li e aceito os <Link to="/termos" target="_blank">Termos de uso da plataforma</Link>.
          </span>
        </label>
        {erros.aceitaTermos && <p className={styles.erro}>{erros.aceitaTermos}</p>}
        {erroGeral && <p className={styles.erroGeral} role="alert">{erroGeral}</p>}

        <Button type="submit" size="lg" full disabled={enviando}>
          {enviando ? "Enviando..." : "Cadastrar minha barbearia"}
        </Button>
        <p className={styles.mudo}>Seu cadastro passa por uma análise rápida antes do site ir ao ar.</p>
      </form>
    </div>
  );
}
