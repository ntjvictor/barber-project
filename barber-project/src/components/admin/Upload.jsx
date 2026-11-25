import { useRef, useState } from "react";
import { Button } from "../ui";
import api, { mensagemDeErro } from "../../services/api";
import { arquivoUrl } from "../../services/formatar";
import Avatar from "../site/Avatar";
import ui from "./admin.module.css";

/** Envia uma imagem para o servidor e devolve o caminho dela (ex.: /uploads/1/abc.jpg). */
export async function enviarImagem(arquivo) {
  const dados = new FormData();
  dados.append("arquivo", arquivo);
  const res = await api.post("/painel/uploads", dados);
  return res.data.url;
}

/** Botão que abre o seletor de arquivos do computador/celular. */
export function UploadButton({ label, multiple, disabled, onFiles, variant = "outline" }) {
  const input = useRef(null);
  return (
    <>
      <Button type="button" variant={variant} disabled={disabled} onClick={() => input.current?.click()}>
        {label}
      </Button>
      <input
        ref={input}
        type="file"
        accept="image/jpeg,image/png,image/webp"
        multiple={multiple}
        hidden
        onChange={(e) => {
          if (e.target.files?.length) onFiles(e.target.files);
          e.target.value = "";
        }}
      />
    </>
  );
}

/**
 * Foto de perfil (barbeiro/dono): mostra a foto atual, envia uma nova e permite remover.
 * onChange recebe o novo caminho (ou null ao remover).
 */
export function FotoPerfil({ nome, fotoUrl, onChange }) {
  const [enviando, setEnviando] = useState(false);
  const [erro, setErro] = useState("");

  async function enviar(arquivos) {
    setErro("");
    setEnviando(true);
    try {
      onChange(await enviarImagem(arquivos[0]));
    } catch (err) {
      setErro(mensagemDeErro(err, "Não foi possível enviar a foto."));
    } finally {
      setEnviando(false);
    }
  }

  return (
    <div className={ui.fotoPerfil}>
      <Avatar nome={nome} fotoUrl={fotoUrl ? arquivoUrl(fotoUrl) : null} tamanho={88} />
      <div className={ui.fotoAcoes}>
        <UploadButton label={enviando ? "Enviando…" : fotoUrl ? "Trocar foto" : "Enviar foto"} disabled={enviando} onFiles={enviar} />
        {fotoUrl && (
          <button type="button" className={ui.rowAction} onClick={() => onChange(null)}>
            Remover foto
          </button>
        )}
        <span className={ui.secondary}>Aparece para o cliente na hora de escolher o barbeiro. JPG, PNG ou WEBP, até 5 MB.</span>
        {erro && <span className={ui.error}>{erro}</span>}
      </div>
    </div>
  );
}
