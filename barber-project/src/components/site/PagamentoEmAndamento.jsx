import { useCallback, useEffect, useRef, useState } from "react";
import { CheckCircle2, ExternalLink, Loader2 } from "lucide-react";
import styles from "./PagamentoEmAndamento.module.css";

const INTERVALO_MS = 4000;

/**
 * Tela "Aguardando pagamento" → "Pagamento confirmado!".
 * O cliente abre o pagamento (Pix ou cartão, no Asaas) numa aba nova; enquanto isso, esta tela
 * pergunta ao nosso backend (que pergunta ao Asaas) se já foi pago, a cada 4 s e quando ele volta para a aba.
 *
 * props:
 *  - titulo: ex. "Corte masculino · R$ 45,00"
 *  - link: endereço do pagamento no Asaas
 *  - verificar: async () => true se já está pago
 *  - onConfirmado: chamado ao tocar em "Continuar" depois de pago
 *  - onFechar: "Pagar depois" (fecha sem pagar)
 */
export default function PagamentoEmAndamento({ titulo, link, verificar, onConfirmado, onFechar, textoContinuar = "Continuar" }) {
  const [pago, setPago] = useState(false);
  const [abriu, setAbriu] = useState(false);
  const conferindo = useRef(false);

  const conferir = useCallback(async () => {
    if (conferindo.current || pago) return;
    conferindo.current = true;
    try {
      if (await verificar()) setPago(true);
    } catch {
      // sem internet ou Asaas fora do ar: tenta de novo na próxima volta
    } finally {
      conferindo.current = false;
    }
  }, [verificar, pago]);

  useEffect(() => {
    if (pago) return undefined;
    conferir();
    const t = setInterval(conferir, INTERVALO_MS);
    const aoVoltar = () => document.visibilityState === "visible" && conferir();
    document.addEventListener("visibilitychange", aoVoltar);
    window.addEventListener("focus", aoVoltar);
    return () => {
      clearInterval(t);
      document.removeEventListener("visibilitychange", aoVoltar);
      window.removeEventListener("focus", aoVoltar);
    };
  }, [conferir, pago]);

  return (
    <div className={styles.fundo} role="dialog" aria-modal="true" aria-labelledby="titulo-pagamento">
      <div className={styles.caixa}>
        {pago ? (
          <>
            <CheckCircle2 className={styles.ok} size={56} strokeWidth={1.5} aria-hidden="true" />
            <h2 id="titulo-pagamento" className={styles.titulo}>Pagamento confirmado!</h2>
            <p className={styles.texto}>{titulo}</p>
            <button type="button" className={styles.principal} onClick={onConfirmado}>{textoContinuar}</button>
          </>
        ) : (
          <>
            <span className="eyebrow">Falta só pagar</span>
            <h2 id="titulo-pagamento" className={styles.titulo}>{titulo}</h2>
            <p className={styles.texto}>
              O pagamento abre numa nova aba (Pix ou cartão). Pague por lá e volte aqui:
              a confirmação aparece sozinha.
            </p>
            <a className={styles.principal} href={link} target="_blank" rel="noreferrer" onClick={() => setAbriu(true)}>
              <ExternalLink size={16} aria-hidden="true" /> {abriu ? "Abrir o pagamento de novo" : "Abrir pagamento"}
            </a>
            <p className={styles.esperando} aria-live="polite">
              <Loader2 size={16} className={styles.girando} aria-hidden="true" /> Esperando a confirmação…
            </p>
            <button type="button" className={styles.secundario} onClick={onFechar}>
              Pagar depois (fica em Minha conta)
            </button>
          </>
        )}
      </div>
    </div>
  );
}
