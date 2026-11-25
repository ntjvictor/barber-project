import { useState } from "react";
import { Eye, EyeOff } from "lucide-react";
import styles from "./Field.module.css";

/**
 * Campo de formulário com rótulo e mensagem de erro.
 * as: "input" (padrão) | "select" | "textarea"
 * Campos de senha (type="password") ganham um "olhinho" para mostrar/esconder o que foi digitado.
 */
export default function Field({ label, error, hint, as: Control = "input", id, children, ...props }) {
  const fieldId = id || props.name;
  const ehSenha = Control === "input" && props.type === "password";
  const [mostrar, setMostrar] = useState(false);

  const controle = (
    <Control
      id={fieldId}
      className={`${styles.control} ${error ? styles.invalid : ""} ${ehSenha ? styles.comOlho : ""}`}
      aria-invalid={!!error}
      {...props}
      type={ehSenha && mostrar ? "text" : props.type}
    >
      {children}
    </Control>
  );

  return (
    <div className={styles.field}>
      {label && (
        <label htmlFor={fieldId} className={styles.label}>
          {label}
        </label>
      )}
      {ehSenha ? (
        <div className={styles.senha}>
          {controle}
          <button
            type="button"
            className={styles.olho}
            onClick={() => setMostrar((m) => !m)}
            aria-label={mostrar ? "Esconder senha" : "Mostrar senha"}
            aria-pressed={mostrar}
            title={mostrar ? "Esconder senha" : "Mostrar senha"}
          >
            {mostrar ? <EyeOff size={18} strokeWidth={1.75} /> : <Eye size={18} strokeWidth={1.75} />}
          </button>
        </div>
      ) : (
        controle
      )}
      {error ? (
        <span className={styles.error}>{error}</span>
      ) : (
        hint && <span className={styles.hint}>{hint}</span>
      )}
    </div>
  );
}
