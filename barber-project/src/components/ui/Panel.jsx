import styles from "./Panel.module.css";

/** Bloco com borda fina, sem sombra. Use no lugar de "cards". */
export default function Panel({ title, action, children, className = "" }) {
  return (
    <section className={`${styles.panel} ${className}`}>
      {(title || action) && (
        <header className={styles.header}>
          {title && <h3 className={styles.title}>{title}</h3>}
          {action}
        </header>
      )}
      <div className={styles.body}>{children}</div>
    </section>
  );
}
