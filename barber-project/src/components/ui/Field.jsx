import styles from "./Field.module.css";

/**
 * Campo de formulário com rótulo e mensagem de erro.
 * as: "input" (padrão) | "select" | "textarea"
 */
export default function Field({ label, error, hint, as: Control = "input", id, children, ...props }) {
  const fieldId = id || props.name;

  return (
    <div className={styles.field}>
      {label && (
        <label htmlFor={fieldId} className={styles.label}>
          {label}
        </label>
      )}
      <Control
        id={fieldId}
        className={`${styles.control} ${error ? styles.invalid : ""}`}
        aria-invalid={!!error}
        {...props}
      >
        {children}
      </Control>
      {error ? (
        <span className={styles.error}>{error}</span>
      ) : (
        hint && <span className={styles.hint}>{hint}</span>
      )}
    </div>
  );
}
