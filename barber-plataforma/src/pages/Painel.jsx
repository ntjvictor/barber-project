import { useCallback, useEffect, useMemo, useRef, useState } from "react";
import { useNavigate } from "react-router-dom";
import { Check, Copy, ExternalLink, LogOut, Mail, MessageCircle, Pause, Play, RefreshCw, Search, Trash2, Undo2, X } from "lucide-react";
import { Badge, Button } from "../components/ui";
import api, { mensagemDeErro, sair, SITE_URL } from "../services/api";
import { data, linkWhatsapp, reais } from "../services/formatar";
import styles from "./Painel.module.css";

const ROTULO = { PENDENTE: "Pendente", ATIVA: "Ativa", SUSPENSA: "Suspensa" };
const VARIANTE = { PENDENTE: "solid", ATIVA: "outline", SUSPENSA: "muted" };
const FILTROS = [
  ["TODAS", "Todas"],
  ["PENDENTE", "Pendentes"],
  ["ATIVA", "Ativas"],
  ["SUSPENSA", "Suspensas"],
];

export default function Painel() {
  const navigate = useNavigate();
  const [resumo, setResumo] = useState(null);
  const [erro, setErro] = useState("");
  const [filtro, setFiltro] = useState("TODAS");
  const [busca, setBusca] = useState("");
  const [ocupado, setOcupado] = useState(null); // id da barbearia sendo alterada
  const [copiado, setCopiado] = useState(false);
  const [planos, setPlanos] = useState([]);

  // Preços vêm do backend (um lugar só para mudar).
  useEffect(() => {
    api.get("/public/plataforma/planos").then((r) => setPlanos(r.data)).catch(() => {});
  }, []);

  const carregar = useCallback(() => {
    setErro("");
    api.get("/admin/plataforma")
      .then((r) => setResumo(r.data))
      .catch((err) => setErro(mensagemDeErro(err, "Não foi possível carregar as barbearias.")));
  }, []);

  useEffect(carregar, [carregar]);

  const lista = useMemo(() => {
    if (!resumo) return [];
    const q = busca.trim().toLowerCase();
    return resumo.barbearias
      .filter((b) => filtro === "TODAS" || b.situacao === filtro)
      .filter((b) => !q || [b.nome, b.slug, b.dono?.nome, b.dono?.email].some((t) => t?.toLowerCase().includes(q)));
  }, [resumo, filtro, busca]);

  // Pergunta "tem certeza?" dentro da própria página (a janelinha do navegador, window.confirm,
  // é bloqueada em alguns navegadores e o clique "some" sem fazer nada).
  const [pergunta, setPergunta] = useState(null); // { id, texto, botao, fazer, digitar? }
  const [digitado, setDigitado] = useState("");
  const digitadoRef = useRef("");
  digitadoRef.current = digitado;
  const [aviso, setAviso] = useState("");

  async function acao(b, fazer, confirmar) {
    if (confirmar) {
      setDigitado("");
      setPergunta({ id: b.id, ...confirmar, fazer });
      return;
    }
    await executar(b, fazer);
  }

  async function executar(b, fazer) {
    setPergunta(null);
    setAviso("");
    setOcupado(b.id);
    setErro("");
    try {
      await fazer();
      carregar();
    } catch (err) {
      setErro(mensagemDeErro(err));
    } finally {
      setOcupado(null);
    }
  }

  const mudarSituacao = (b, situacao, confirmar) =>
    acao(b, () => api.put(`/admin/barbearias/${b.id}/situacao`, { situacao }), confirmar);
  const mudarPlano = (b, plano) =>
    acao(b, () => api.put(`/admin/barbearias/${b.id}/plano`, { plano: plano || null }));
  // Excluir: só suspensa. Sem domínio próprio (teste) apaga na hora; com domínio, agenda para 7 dias.
  const excluir = (b) =>
    acao(b, async () => {
      const { data: r } = await api.post(`/admin/barbearias/${b.id}/excluir`, { confirmacao: digitadoRef.current });
      setAviso(r.excluida
        ? `"${b.nome}" foi excluída.`
        : `"${b.nome}" será excluída em ${data(r.agendadaPara)}. Até lá, dá para cancelar ou reativar.`);
    }, {
      texto: b.dominio
        ? `Excluir "${b.nome}"? Como ela tem domínio próprio, os dados ficam guardados por 7 dias e depois são apagados PARA SEMPRE (agendamentos, clientes, financeiro, fotos). Até lá você pode cancelar.`
        : `Excluir "${b.nome}" agora? Tudo dela é apagado PARA SEMPRE (agendamentos, clientes, financeiro, fotos). Não dá para desfazer.`,
      botao: b.dominio ? "Agendar exclusão" : "Excluir para sempre",
      digitar: b.slug,
    });
  const cancelarExclusao = (b) =>
    acao(b, () => api.post(`/admin/barbearias/${b.id}/cancelar-exclusao`));

  const recusar = (b) =>
    acao(b, () => api.delete(`/admin/barbearias/${b.id}`), {
      texto: `Recusar o cadastro da "${b.nome}"? Ele será apagado e o dono recebe um e-mail avisando.`,
      botao: "Sim, recusar",
    });

  function copiarLink() {
    navigator.clipboard?.writeText(window.location.origin + "/").then(() => {
      setCopiado(true);
      setTimeout(() => setCopiado(false), 2000);
    });
  }

  function deslogar() {
    sair();
    navigate("/admin/login", { replace: true });
  }

  return (
    <div className={styles.painel}>
      <header className={styles.topo}>
        <div>
          <p className={styles.rotulo}>Plataforma</p>
          <h1 className="display">Barbearias</h1>
        </div>
        <div className={styles.topoAcoes}>
          <Button variant="outline" onClick={copiarLink} title="Mande este link para a barbearia se cadastrar">
            {copiado ? <Check size={16} /> : <Copy size={16} />} {copiado ? "Link copiado!" : "Copiar link de cadastro"}
          </Button>
          <Button variant="ghost" onClick={deslogar}><LogOut size={16} /> Sair</Button>
        </div>
      </header>

      {resumo && (
        <section className={styles.numeros}>
          <Numero valor={resumo.pendentes} rotulo="Esperando aprovação" destaque={resumo.pendentes > 0} />
          <Numero valor={resumo.ativas} rotulo="Ativas" />
          <Numero valor={resumo.suspensas} rotulo="Suspensas" />
          <Numero valor={reais(resumo.receitaMensal)} rotulo="Receita mensal (planos das ativas)"
                  nota={resumo.ativasSemPlano ? `${resumo.ativasSemPlano} ativa(s) sem plano definido` : null} />
        </section>
      )}

      <div className={styles.barraFiltro}>
        <div className={styles.filtros} role="tablist">
          {FILTROS.map(([valor, rotulo]) => (
            <button key={valor} type="button" role="tab" aria-selected={filtro === valor}
                    className={filtro === valor ? styles.filtroAtivo : styles.filtro} onClick={() => setFiltro(valor)}>
              {rotulo}
            </button>
          ))}
        </div>
        <label className={styles.busca}>
          <Search size={16} />
          <input placeholder="Buscar por nome, endereço ou dono" value={busca} onChange={(e) => setBusca(e.target.value)} />
        </label>
        <Button variant="ghost" onClick={carregar} title="Atualizar"><RefreshCw size={16} /></Button>
      </div>

      {erro && <p className={styles.erroGeral} role="alert">{erro}</p>}
      {aviso && <p className={styles.aviso} role="status">{aviso}</p>}
      {!resumo && !erro && <p className={styles.mudo}>Carregando...</p>}
      {resumo && lista.length === 0 && <p className={styles.mudo}>Nenhuma barbearia aqui.</p>}

      <ul className={styles.lista}>
        {lista.map((b) => (
          <li key={b.id} className={`${styles.cartao} ${b.situacao === "PENDENTE" ? styles.cartaoPendente : ""}`}>
            <div className={styles.cabecalho}>
              <div>
                <h2>{b.nome}</h2>
                <a className={styles.endereco} href={b.siteUrl || `${SITE_URL}/${b.slug}`} target="_blank" rel="noreferrer">
                  {b.dominio || `/${b.slug}`} <ExternalLink size={12} />
                </a>
              </div>
              <Badge variant={VARIANTE[b.situacao]}>{ROTULO[b.situacao]}</Badge>
            </div>

            <div className={styles.colunas}>
              <div>
                <p className={styles.miniRotulo}>Dono</p>
                <p className={styles.forte}>{b.dono?.nome || "—"}</p>
                <div className={styles.contatos}>
                  {b.dono?.email && <a href={`mailto:${b.dono.email}`}><Mail size={14} /> {b.dono.email}</a>}
                  {linkWhatsapp(b.whatsapp || b.dono?.telefone) && (
                    <a href={linkWhatsapp(b.whatsapp || b.dono?.telefone)} target="_blank" rel="noreferrer">
                      <MessageCircle size={14} /> WhatsApp
                    </a>
                  )}
                </div>
                {b.endereco && <p className={styles.mudoPeq}>{b.endereco}</p>}
              </div>

              <div>
                <p className={styles.miniRotulo}>Uso</p>
                <p className={styles.uso}>
                  <span><strong>{b.barbeiros}</strong> barbeiros</span>
                  <span><strong>{b.clientes}</strong> clientes</span>
                  <span><strong>{b.agendamentos}</strong> agendamentos</span>
                </p>
                <p className={styles.mudoPeq}>
                  Cadastro em {data(b.criadaEm)}{b.pagamentoOnline ? " · pagamento online ligado" : ""}
                </p>
              </div>

              <div className={styles.colunaConfig}>
                <Dominio barbearia={b} ocupado={ocupado === b.id}
                         onSalvar={(dominio) => acao(b, () => api.put(`/admin/barbearias/${b.id}/dominio`, { dominio }))} />
                <label className={styles.miniRotulo} htmlFor={`plano-${b.id}`}>Plano</label>
                <select id={`plano-${b.id}`} className={styles.select} value={b.plano || ""}
                        disabled={ocupado === b.id} onChange={(e) => mudarPlano(b, e.target.value)}>
                  <option value="">Sem plano</option>
                  {planos.map((p) => (
                    <option key={p.codigo} value={p.codigo}>{p.nome} · {reais(p.precoMensal)}</option>
                  ))}
                </select>
              </div>
            </div>

            {pergunta?.id === b.id ? (
              <div className={styles.pergunta} role="alertdialog" aria-label="Confirmar">
                <p>{pergunta.texto}</p>
                {pergunta.digitar && (
                  <label className={styles.digitar}>
                    Para confirmar, digite <strong>{pergunta.digitar}</strong>
                    <input value={digitado} onChange={(e) => setDigitado(e.target.value)} autoComplete="off"
                           spellCheck={false} placeholder={pergunta.digitar} />
                  </label>
                )}
                <div className={styles.perguntaBotoes}>
                  <Button onClick={() => executar(b, pergunta.fazer)}
                          disabled={ocupado === b.id || (pergunta.digitar && digitado.trim().toLowerCase() !== pergunta.digitar)}>
                    {pergunta.botao}
                  </Button>
                  <Button variant="outline" onClick={() => setPergunta(null)}>Cancelar</Button>
                </div>
              </div>
            ) : (
            <div className={styles.acoes}>
              {b.situacao === "PENDENTE" && (
                <>
                  <Button onClick={() => mudarSituacao(b, "ATIVA")} disabled={ocupado === b.id}>
                    <Check size={16} /> Aprovar e pôr no ar
                  </Button>
                  <Button variant="outline" onClick={() => recusar(b)} disabled={ocupado === b.id}>
                    <X size={16} /> Recusar
                  </Button>
                </>
              )}
              {b.situacao === "ATIVA" && (
                <Button variant="outline" disabled={ocupado === b.id}
                        onClick={() => mudarSituacao(b, "SUSPENSA", {
                          texto: `Suspender a "${b.nome}"? O site sai do ar e ninguém consegue entrar no painel até você reativar. Nenhum dado é apagado.`,
                          botao: "Sim, suspender",
                        })}>
                  <Pause size={16} /> Suspender
                </Button>
              )}
              {b.situacao === "SUSPENSA" && (
                <Button onClick={() => mudarSituacao(b, "ATIVA")} disabled={ocupado === b.id}>
                  <Play size={16} /> Reativar
                </Button>
              )}
              {b.situacao === "SUSPENSA" && !b.exclusaoAgendadaPara && (
                <Button variant="outline" className={styles.perigo} onClick={() => excluir(b)} disabled={ocupado === b.id}>
                  <Trash2 size={16} /> Excluir
                </Button>
              )}
              {b.exclusaoAgendadaPara && (
                <>
                  <span className={styles.agendada}>Será excluída em {data(b.exclusaoAgendadaPara)}</span>
                  <Button variant="outline" onClick={() => cancelarExclusao(b)} disabled={ocupado === b.id}>
                    <Undo2 size={16} /> Cancelar exclusão
                  </Button>
                </>
              )}
            </div>
            )}
          </li>
        ))}
      </ul>
    </div>
  );
}

/** Campo do domínio próprio: você compra o domínio e coloca aqui. */
function Dominio({ barbearia: b, ocupado, onSalvar }) {
  const [valor, setValor] = useState(b.dominio || "");
  useEffect(() => setValor(b.dominio || ""), [b.dominio]);
  const mudou = valor.trim() !== (b.dominio || "");

  return (
    <form className={styles.dominio} onSubmit={(e) => { e.preventDefault(); onSalvar(valor.trim() || null); }}>
      <label className={styles.miniRotulo} htmlFor={`dominio-${b.id}`}>Domínio próprio</label>
      <div className={styles.dominioLinha}>
        <input id={`dominio-${b.id}`} className={styles.select} value={valor} placeholder="bardoze.com.br"
               onChange={(e) => setValor(e.target.value)} disabled={ocupado} />
        {mudou && <Button type="submit" disabled={ocupado}>Salvar</Button>}
      </div>
      {!b.dominio && b.dominioDesejado && (
        <button type="button" className={styles.sugestao} onClick={() => setValor(b.dominioDesejado)}>
          Pediu: <strong>{b.dominioDesejado}</strong> (usar)
        </button>
      )}
      {!b.dominio && !b.dominioDesejado && <span className={styles.mudoPeq}>Ainda sem domínio: abre em /{b.slug}</span>}
    </form>
  );
}

function Numero({ valor, rotulo, nota, destaque }) {
  return (
    <div className={`${styles.numero} ${destaque ? styles.numeroDestaque : ""}`}>
      <span className={styles.numeroValor}>{valor}</span>
      <span className={styles.numeroRotulo}>{rotulo}</span>
      {nota && <span className={styles.numeroNota}>{nota}</span>}
    </div>
  );
}
