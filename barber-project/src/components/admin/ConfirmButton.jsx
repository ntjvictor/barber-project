import { useEffect, useState } from "react";
import styles from "./admin.module.css";

/**
 * Botão de ação perigosa em dois cliques (sem a caixinha do navegador):
 * 1º clique: "Remover" vira "Confirmar remoção?"; 2º clique: executa.
 * Volta ao normal sozinho depois de 4 segundos.
 */
export default function ConfirmButton({ label = "Remover", confirmLabel = "Confirmar remoção?", onConfirm }) {
  const [armado, setArmado] = useState(false);

  useEffect(() => {
    if (!armado) return;
    const t = setTimeout(() => setArmado(false), 4000);
    return () => clearTimeout(t);
  }, [armado]);

  return (
    <button
      type="button"
      className={`${styles.rowAction} ${styles.rowActionDanger}`}
      onClick={() => (armado ? onConfirm() : setArmado(true))}
    >
      {armado ? confirmLabel : label}
    </button>
  );
}
