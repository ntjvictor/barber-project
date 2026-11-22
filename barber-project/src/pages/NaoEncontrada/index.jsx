import styles from "../Senha/Senha.module.css";

export default function NaoEncontrada() {
  return (
    <main className={styles.page}>
      <div className={styles.box}>
        <span className="eyebrow">Erro 404</span>
        <h1 className={styles.title}>Página não encontrada</h1>
        <p className={styles.text}>Confira se o endereço está certo.</p>
      </div>
    </main>
  );
}
