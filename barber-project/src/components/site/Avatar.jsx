import styles from "./Avatar.module.css";

/** Foto quadrada (colorida, como foi enviada); sem foto, mostra as iniciais do nome. */
export default function Avatar({ nome = "", fotoUrl, tamanho = 56 }) {
  const iniciais = nome
    .trim()
    .split(/\s+/)
    .filter(Boolean)
    .slice(0, 2)
    .map((p) => p[0].toUpperCase())
    .join("");

  return (
    <span className={styles.avatar} style={{ width: tamanho, height: tamanho, fontSize: tamanho * 0.36 }} aria-hidden="true">
      {fotoUrl ? <img src={fotoUrl} alt="" /> : iniciais}
    </span>
  );
}
