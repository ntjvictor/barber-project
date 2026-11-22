import { useState } from "react";
import { Link, useLocation, useNavigate } from "react-router-dom";
import api, { mensagemDeErro } from "../../services/api";
import { paginaInicial, salvarSessao } from "../../services/auth";
import { useBarbearia } from "../../components/BarbeariaLayout";
import styles from "./login.module.css";

import { FontAwesomeIcon } from "@fortawesome/react-fontawesome";
import {
  faUser,
  faEnvelope,
  faAddressCard,
  faPhone,
  faLock,
} from "@fortawesome/free-solid-svg-icons";

export default function Login() {
  // Barbearia vem do endereço (/:slug/login). O backend usa isso para achar a conta certa.
  const barbearia = useBarbearia();
  const navigate = useNavigate();
  const location = useLocation();

  // ===== Estados do Cadastro =====
  const [name, setName] = useState("");
  const [email, setEmail] = useState("");
  const [cpf, setCpf] = useState("");
  const [phone, setPhone] = useState("");
  const [password, setPassword] = useState("");

  // ===== Estados do Login =====
  const [loginInput, setLoginInput] = useState("");
  const [loginPassword, setLoginPassword] = useState("");

  // ===== Alterna entre login e cadastro =====
  const [isRegistering, setIsRegistering] = useState(false);

  // ===== Estados de Erro =====
  const [loginError, setLoginError] = useState("");
  const [registerError, setRegisterError] = useState("");

  // ===== Validações =====
  const isValidEmail = (email) =>
    /^[^\s@]+@[^\s@]+\.[^\s@]+$/.test(email);

  const isValidCPF = (cpf) => {
    cpf = cpf.replace(/\D/g, "");

    if (cpf.length !== 11 || /^(\d)\1+$/.test(cpf)) return false;

    let sum = 0;

    for (let i = 0; i < 9; i++) {
      sum += parseInt(cpf[i]) * (10 - i);
    }

    let rev = 11 - (sum % 11);

    if (rev === 10 || rev === 11) rev = 0;

    if (rev !== parseInt(cpf[9])) return false;

    sum = 0;

    for (let i = 0; i < 10; i++) {
      sum += parseInt(cpf[i]) * (11 - i);
    }

    rev = 11 - (sum % 11);

    if (rev === 10 || rev === 11) rev = 0;

    if (rev !== parseInt(cpf[10])) return false;

    return true;
  };

  const isValidName = (name) =>
    name.trim().split(" ").length >= 2;

  // ===== Cadastro =====
  const handleRegister = async () => {
    if (!isValidName(name)) {
      setRegisterError("Digite seu nome completo!");
      return;
    }

    if (!isValidEmail(email)) {
      setRegisterError("Email inválido!");
      return;
    }

    if (!isValidCPF(cpf)) {
      setRegisterError("CPF inválido!");
      return;
    }

    if (password.length < 8) {
      setRegisterError("A senha precisa ter pelo menos 8 caracteres.");
      return;
    }

    setRegisterError("");

    try {
      const res = await api.post(
        `/auth/${barbearia.slug}/register`,
        {
          name,
          email,
          cpf,
          phone,
          password,
        }
      );

      alert(res.data.message);

      setIsRegistering(false);

      setName("");
      setEmail("");
      setCpf("");
      setPhone("");
      setPassword("");
    } catch (err) {
      setRegisterError(mensagemDeErro(err, "Erro no cadastro!"));
    }
  };

  // ===== Login =====
  const handleLogin = async () => {
    if (!loginInput || !loginPassword) {
      setLoginError("Preencha todos os campos!");
      return;
    }

    try {
      const res = await api.post(
        `/auth/${barbearia.slug}/login`,
        {
          login: loginInput,
          password: loginPassword,
        }
      );

      salvarSessao(res.data);

      // Volta para a página que a pessoa tentou abrir, ou vai para a inicial do papel dela.
      const destino = location.state?.voltarPara || paginaInicial(res.data.user);
      navigate(destino, { replace: true });
    } catch (err) {
      setLoginError(mensagemDeErro(err, "Erro no login!"));
    }
  };

  return (
    <div
      className={`${styles.container} ${
        isRegistering
          ? styles["cadastrar-js"]
          : styles["entrar-js"]
      }`}
    >
      {/* ===== CADASTRO ===== */}
      <div
        className={`${styles.content} ${styles.cadastro}`}
      >
        <div className={styles["column-one"]}>
          <h2
            className={`${styles.title} ${styles["title-primary"]}`}
          >
            Bem-Vindo de Volta!
          </h2>

          <p
            className={`${styles.description} ${styles["description-primary"]}`}
          >
            Se já possui cadastro, clique abaixo
          </p>

          <button
            className={`${styles.btn} ${styles["btn-primary"]}`}
            onClick={() => setIsRegistering(false)}
          >
            Entrar
          </button>
        </div>

        <div className={styles["column-two"]}>
          <h2
            className={`${styles.title} ${styles["title-two"]}`}
          >
            Crie sua Conta
          </h2>

          <p
            className={`${styles.description} ${styles["description-two"]}`}
          >
            Cadastre suas informações pessoais:
          </p>

          <form
            className={styles.form}
            onSubmit={(e) => e.preventDefault()}
          >
            <label className={styles["label-input"]}>
              <FontAwesomeIcon
                icon={faUser}
                className={styles["icon-modify"]}
              />

              <input
                type="text"
                placeholder="Nome completo"
                value={name}
                onChange={(e) => setName(e.target.value)}
              />
            </label>

            <label className={styles["label-input"]}>
              <FontAwesomeIcon
                icon={faEnvelope}
                className={styles["icon-modify"]}
              />

              <input
                type="text"
                placeholder="Email"
                value={email}
                onChange={(e) => setEmail(e.target.value)}
              />
            </label>

            <label className={styles["label-input"]}>
              <FontAwesomeIcon
                icon={faAddressCard}
                className={styles["icon-modify"]}
              />

              <input
                type="text"
                placeholder="CPF"
                value={cpf}
                onChange={(e) => setCpf(e.target.value)}
              />
            </label>

            <label className={styles["label-input"]}>
              <FontAwesomeIcon
                icon={faPhone}
                className={styles["icon-modify"]}
              />

              <input
                type="tel"
                placeholder="Telefone"
                value={phone}
                onChange={(e) => setPhone(e.target.value)}
              />
            </label>

            <label className={styles["label-input"]}>
              <FontAwesomeIcon
                icon={faLock}
                className={styles["icon-modify"]}
              />

              <input
                type="password"
                placeholder="Senha"
                value={password}
                onChange={(e) =>
                  setPassword(e.target.value)
                }
              />
            </label>

            {registerError && (
              <p className={styles["error-text"]}>
                {registerError}
              </p>
            )}

            <button
              className={`${styles.btn} ${styles["btn-two"]}`}
              onClick={handleRegister}
            >
              Cadastrar
            </button>
          </form>
        </div>
      </div>

      {/* ===== LOGIN ===== */}
      <div
        className={`${styles.content} ${styles.login}`}
      >
        <div className={styles["column-one"]}>
          <h2
            className={`${styles.title} ${styles["title-primary"]}`}
          >
            Olá Amigo!
          </h2>

          <p
            className={`${styles.description} ${styles["description-primary"]}`}
          >
            Se não tiver login, faça cadastro
          </p>

          <button
            className={`${styles.btn} ${styles["btn-primary"]}`}
            onClick={() => setIsRegistering(true)}
          >
            Cadastrar
          </button>
        </div>

        <div className={styles["column-two"]}>
          <h2
            className={`${styles.title} ${styles["title-two"]}`}
          >
            Faça seu Login
          </h2>

          <p
            className={`${styles.description} ${styles["description-two"]}`}
          >
            Entre com suas informações pessoais:
          </p>

          <form
            className={styles.form}
            onSubmit={(e) => e.preventDefault()}
          >
            <label className={styles["label-input"]}>
              <FontAwesomeIcon
                icon={faEnvelope}
                className={styles["icon-modify"]}
              />

              <input
                placeholder="Email ou CPF"
                value={loginInput}
                onChange={(e) =>
                  setLoginInput(e.target.value)
                }
              />
            </label>

            <label className={styles["label-input"]}>
              <FontAwesomeIcon
                icon={faLock}
                className={styles["icon-modify"]}
              />

              <input
                type="password"
                placeholder="Senha"
                value={loginPassword}
                onChange={(e) =>
                  setLoginPassword(e.target.value)
                }
              />
            </label>

            {loginError && (
              <p className={styles["error-text"]}>
                {loginError}
              </p>
            )}

            <Link
              to={`/${barbearia.slug}/esqueci-senha`}
              className={styles["forgot-link"]}
            >
              Esqueci minha senha
            </Link>

            <button
              className={`${styles.btn} ${styles["btn-two"]}`}
              onClick={handleLogin}
            >
              Entrar
            </button>
          </form>
        </div>
      </div>
    </div>
  );
}