import { useState } from "react";
import { Button, Field } from "../../components/ui";
import api, { mensagemDeErro } from "../../services/api";
import ui from "../../components/admin/admin.module.css";
import styles from "./Barbearia.module.css";

/**
 * Painel > Barbearia > Pagamentos: conecta a conta Asaas da PRÓPRIA barbearia.
 * O dinheiro dos pagamentos online cai direto nela.
 * Segurança: conectar, trocar ou desconectar pede a senha do dono, e os donos recebem um e-mail de alerta.
 */
export default function ContaAsaas({ conta, onMudou }) {
  const [abrindo, setAbrindo] = useState(false); // formulário de conectar/trocar aberto
  const [desconectando, setDesconectando] = useState(false);
  const [apiKey, setApiKey] = useState("");
  const [senha, setSenha] = useState("");
  const [enviando, setEnviando] = useState(false);
  const [erro, setErro] = useState("");

  function fechar() {
    setAbrindo(false);
    setDesconectando(false);
    setApiKey("");
    setSenha("");
    setErro("");
  }

  async function conectar(e) {
    e.preventDefault();
    setErro("");
    setEnviando(true);
    try {
      const res = await api.put("/painel/asaas", { apiKey: apiKey.trim(), senha });
      fechar();
      onMudou(res.data);
    } catch (err) {
      setErro(mensagemDeErro(err, "Não foi possível conectar."));
    } finally {
      setEnviando(false);
    }
  }

  async function desconectar(e) {
    e.preventDefault();
    setErro("");
    setEnviando(true);
    try {
      const res = await api.post("/painel/asaas/desconectar", { senha });
      fechar();
      onMudou(res.data);
    } catch (err) {
      setErro(mensagemDeErro(err, "Não foi possível desconectar."));
    } finally {
      setEnviando(false);
    }
  }

  if (!conta) return null;

  return (
    <section id="pagamentos" className={ui.section}>
      <div>
        <h2 className={ui.sectionTitle}>Pagamentos</h2>
        <p className={ui.sectionHint}>
          Conta Asaas da barbearia. Os pagamentos online (Pix e cartão) caem direto nela.
        </p>
      </div>

      <div className={ui.sectionBody}>
        {conta.conectada ? (
          <div className={styles.conta}>
            <span className={styles.contaStatus}>● Conectada{conta.ambiente === "TESTE" ? " (ambiente de teste)" : ""}</span>
            <span className={styles.contaTitular}>{conta.titular || "Conta Asaas"}</span>
            {conta.email && <span className={ui.sectionHint}>{conta.email}</span>}
            {!conta.avisoConfigurado && (
              <p className={ui.error}>
                O aviso automático de pagamento não foi configurado. Os pagamentos não vão aparecer como pagos
                sozinhos. Fale com o suporte.
              </p>
            )}
          </div>
        ) : (
          <div className={styles.conta}>
            <span className={styles.contaStatus}>○ Nenhuma conta conectada</span>
            <p className={ui.sectionHint}>
              Sem conta conectada, o cliente só pode pagar na barbearia.
            </p>
          </div>
        )}

        {!abrindo && !desconectando && (
          <div className={ui.actions}>
            <Button type="button" variant={conta.conectada ? "outline" : "primary"} onClick={() => setAbrindo(true)}>
              {conta.conectada ? "Trocar conta" : "Conectar conta Asaas"}
            </Button>
            {conta.conectada && (
              <button type="button" className={`${ui.rowAction} ${ui.rowActionDanger}`} onClick={() => setDesconectando(true)}>
                Desconectar
              </button>
            )}
          </div>
        )}

        {abrindo && (
          <form onSubmit={conectar} className={styles.contaForm}>
            <ol className={styles.passos}>
              <li>Entre na sua conta em <a href="https://www.asaas.com" target="_blank" rel="noreferrer">asaas.com</a> (ou crie uma, no nome do dono da barbearia).</li>
              <li>Vá em <strong>Integrações → Chaves de API</strong> e gere uma chave.</li>
              <li>Copie a chave inteira (começa com <code>$aact_</code>) e cole aqui.</li>
            </ol>
            <Field
              label="Chave de API do Asaas"
              name="apiKey"
              type="password"
              autoComplete="off"
              value={apiKey}
              onChange={(e) => setApiKey(e.target.value)}
              required
            />
            <Field
              label="Sua senha (para confirmar)"
              name="senhaConfirmar"
              type="password"
              autoComplete="current-password"
              value={senha}
              onChange={(e) => setSenha(e.target.value)}
              hint="Por segurança, toda troca da conta que recebe o dinheiro pede a sua senha e avisa você por e-mail."
              required
            />
            {erro && <p className={ui.error}>{erro}</p>}
            <div className={ui.actions}>
              <Button type="submit" disabled={enviando}>{enviando ? "Conferindo…" : "Conectar"}</Button>
              <button type="button" className={ui.rowAction} onClick={fechar}>Cancelar</button>
            </div>
          </form>
        )}

        {desconectando && (
          <form onSubmit={desconectar} className={styles.contaForm}>
            <p className={ui.error}>
              Ao desconectar, o site para de aceitar pagamento online até uma conta ser conectada de novo.
            </p>
            <Field
              label="Sua senha (para confirmar)"
              name="senhaDesconectar"
              type="password"
              autoComplete="current-password"
              value={senha}
              onChange={(e) => setSenha(e.target.value)}
              required
            />
            {erro && <p className={ui.error}>{erro}</p>}
            <div className={ui.actions}>
              <Button type="submit" disabled={enviando}>{enviando ? "Desconectando…" : "Desconectar"}</Button>
              <button type="button" className={ui.rowAction} onClick={fechar}>Cancelar</button>
            </div>
          </form>
        )}
      </div>
    </section>
  );
}
