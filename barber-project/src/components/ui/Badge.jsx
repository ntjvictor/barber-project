import styles from "./Badge.module.css";

/** Etiqueta de status. variant: "solid" | "outline" | "muted" */
export default function Badge({ variant = "outline", children }) {
  return <span className={`${styles.badge} ${styles[variant]}`}>{children}</span>;
}
