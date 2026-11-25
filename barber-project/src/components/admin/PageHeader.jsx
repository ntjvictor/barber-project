import styles from "./admin.module.css";

/** Título de cada tela do painel. */
export default function PageHeader({ eyebrow, title, description, action }) {
  return (
    <header className={styles.header}>
      <div className={styles.headerText}>
        {eyebrow && <span className="eyebrow">{eyebrow}</span>}
        <h1 className={styles.title}>{title}</h1>
        {description && <p className={styles.description}>{description}</p>}
      </div>
      {action}
    </header>
  );
}
