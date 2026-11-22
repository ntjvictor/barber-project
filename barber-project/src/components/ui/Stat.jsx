import styles from "./Stat.module.css";

/** Número de destaque para o dashboard (ex.: faturamento do mês). */
export default function Stat({ label, value, detail }) {
  return (
    <div className={styles.stat}>
      <span className={styles.label}>{label}</span>
      <span className={styles.value}>{value}</span>
      {detail && <span className={styles.detail}>{detail}</span>}
    </div>
  );
}
