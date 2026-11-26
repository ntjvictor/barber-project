import { Link } from "react-router-dom";
import { useBarbearia } from "../../components/BarbeariaLayout";
import Avatar from "../../components/site/Avatar";
import { getUsuario } from "../../services/auth";
import SiteHeader from "../../components/site/SiteHeader";
import { arquivoUrl, DIAS_SEMANA, duracao, hora, preco } from "../../services/formatar";
import styles from "./Home.module.css";
import { rota } from "../../services/site";

const ORDEM_JS = ["SUNDAY", "MONDAY", "TUESDAY", "WEDNESDAY", "THURSDAY", "FRIDAY", "SATURDAY"];

/**
 * Página inicial — a mesma estrutura para todas as barbearias.
 * Tudo vem do banco (Painel > Barbearia). Seções sem conteúdo simplesmente não aparecem.
 */
export default function Home() {
  const b = useBarbearia();
  const base = rota(b.slug).replace(/\/$/, ""); // "" no domínio próprio
  // No máximo 4 fotos, mostradas do jeito que foram enviadas (coloridas ou P&B)
  const fotos = (b.fotos || []).slice(0, 4).map(arquivoUrl);
  // A 1ª foto só vai para o topo quando não há logo nem apresentação; senão, todas ficam na galeria
  const fotoNoTopo = !b.logoUrl && !b.apresentacao && fotos.length > 0;
  const galeria = fotoNoTopo ? fotos.slice(1) : fotos;
  const hoje = b.horarios?.find((h) => h.diaSemana === ORDEM_JS[new Date().getDay()]);

  // Numeração das seções (01, 02...) conforme as que aparecem.
  const temServicos = b.servicos?.length > 0;
  const temSobre = !!b.sobre || galeria.length > 0;
  const numero = (n) => String(n).padStart(2, "0");
  const nSobre = temServicos ? 2 : 1;
  const nVisite = nSobre + (temSobre ? 1 : 0);

  const ehDono = getUsuario()?.papel === "DONO" && getUsuario()?.barbearia?.slug === b.slug;

  const temLadoDireito = !!(b.logoUrl || b.apresentacao || fotos[0]);

  const contatos = [
    b.whatsapp && { label: "WhatsApp", valor: formatarTelefone(b.whatsapp), href: `https://wa.me/55${b.whatsapp}` },
    b.instagram && { label: "Instagram", valor: `@${b.instagram}`, href: `https://instagram.com/${b.instagram}` },
    b.telefone && { label: "Telefone", valor: b.telefone, href: `tel:${b.telefone.replace(/\D/g, "")}` },
    b.email && { label: "E-mail", valor: b.email, href: `mailto:${b.email}` },
  ].filter(Boolean);

  return (
    <div className={styles.home}>
      {/* Topo + abertura preta ocupam juntos exatamente a tela inteira; o resto vem rolando */}
      <div className={styles.primeiraTela}>
      <SiteHeader tema="escuro" links />

      {/* ---------- Abertura ---------- */}
      <section className={`${styles.hero} ${temLadoDireito ? styles.heroComFoto : ""}`}>
        {/* Foto de fundo discreta: preto e branco, quase apagada no preto */}
        {/* Fundo do topo: a imagem escolhida no painel. Sem imagem, fica só a cor sólida da paleta. */}
        {b.imagemTopoUrl && <img className={styles.heroBg} src={arquivoUrl(b.imagemTopoUrl)} alt="" aria-hidden="true" />}
        <div className={styles.heroText}>
          {b.endereco && (
            <a
              className={styles.heroEyebrow}
              href={`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(b.endereco)}`}
              target="_blank"
              rel="noreferrer"
              title="Ver no mapa"
            >
              {b.endereco} ↗
            </a>
          )}
          <h1 className={styles.heroTitle}>{b.nome}</h1>
          <p className={styles.heroStatus}>
            {hoje?.aberto ? `Aberto hoje · ${hora(hoje.abre)} às ${hora(hoje.fecha)}` : "Fechado hoje"}
          </p>
          <div className={styles.heroActions}>
            <Link to={`${base}/agendar`} className={styles.btnLight}>Agendar horário</Link>
            {b.servicos?.length > 0 && <a href="#servicos" className={styles.linkLight}>Ver serviços</a>}
          </div>
        </div>
        {/* Lado direito: logo redonda + apresentação (ou, sem elas, a foto principal) */}
        {b.logoUrl || b.apresentacao ? (
          <div className={styles.heroAside}>
            {b.logoUrl && (
              <span className={styles.heroLogo}>
                <img src={arquivoUrl(b.logoUrl)} alt={`Logo ${b.nome}`} />
              </span>
            )}
            {b.apresentacao && <p className={styles.heroIntro}>{b.apresentacao}</p>}
          </div>
        ) : (
          fotos[0] && (
            <div className={styles.heroPhoto}>
              <img src={fotos[0]} alt={b.nome} />
            </div>
          )
        )}
      </section>
      </div>

      {/* ---------- Serviços ---------- */}
      {temServicos && (
        <section id="servicos" className={styles.section}>
          <div className={styles.sectionHead}>
            <span className="eyebrow">01</span>
            <h2 className={styles.sectionTitle}>Serviços</h2>
          </div>
          {b.promocoes?.length > 0 && (
            <ul className={styles.promos}>
              {b.promocoes.map((p) => (
                <li key={p.id}>
                  <strong>{p.percentual}% off</strong>
                  <span>
                    {p.nome} · {p.servicoNome || "todos os serviços"}
                    {p.diasSemana.length > 0 && ` · ${p.diasSemana.map((d) => DIAS_SEMANA[d].toLowerCase()).join(", ")}`}
                    {` · até ${new Date(`${p.fim}T12:00:00`).toLocaleDateString("pt-BR")}`}
                  </span>
                </li>
              ))}
            </ul>
          )}
          <ul className={styles.menu}>
            {b.servicos.map((s) => (
              <li key={s.id}>
                <Link to={`${base}/agendar?servico=${s.id}`} className={styles.menuItem}>
                  <span className={styles.menuName}>
                    {s.nome}
                    {s.descricao && <small>{s.descricao}</small>}
                  </span>
                  <span className={styles.menuDots} aria-hidden="true" />
                  <span className={styles.menuMeta}>{duracao(s.duracaoMinutos)}</span>
                  <span className={styles.menuPrice}>{preco(s.preco)}</span>
                </Link>
              </li>
            ))}
          </ul>
        </section>
      )}

      {/* ---------- Planos ---------- */}
      {b.pagamentoOnline && b.planos?.length > 0 && (
        <section id="planos" className={styles.section}>
          <div className={styles.sectionHead}>
            <span className="eyebrow">Assinatura</span>
            <h2 className={styles.sectionTitle}>Planos</h2>
          </div>
          <div className={styles.plans}>
            {b.planos.map((p) => (
              <div key={p.id} className={styles.plan}>
                <span className={styles.planName}>{p.nome}</span>
                <span className={styles.planPrice}>{preco(p.preco)}<small>/mês</small></span>
                <span className={styles.planMeta}>
                  {p.usosPorMes ? `${p.usosPorMes} atendimentos por mês` : "Atendimentos ilimitados"}
                </span>
                <span className={styles.planMeta}>{p.servicoNomes.join(" · ")}</span>
                {p.descricao && <p className={styles.planText}>{p.descricao}</p>}
                <Link to={`${base}/minha-conta#planos`} className={styles.textLink}>Assinar →</Link>
              </div>
            ))}
          </div>
        </section>
      )}

      {/* ---------- Sobre ---------- */}
      {temSobre && (
        <section id="sobre" className={styles.section}>
          <div className={styles.sectionHead}>
            <span className="eyebrow">{numero(nSobre)}</span>
            <h2 className={styles.sectionTitle}>Sobre</h2>
          </div>
          <div className={styles.about}>
            {b.sobre && <p className={styles.aboutText}>{b.sobre}</p>}
            {b.profissionais?.length > 0 && (
              <div className={styles.team}>
                <span className="eyebrow">Equipe</span>
                <ul>
                  {b.profissionais.map((p) => (
                    <li key={p.id} className={styles.member}>
                      <Avatar nome={p.nome} fotoUrl={p.fotoUrl ? arquivoUrl(p.fotoUrl) : null} tamanho={48} />
                      {p.nome}
                    </li>
                  ))}
                </ul>
              </div>
            )}
          </div>
          {galeria.length > 0 && (
            <div className={styles.gallery}>
              {galeria.map((f, i) => (
                <img key={f} src={f} alt={`${b.nome}, foto ${i + 1}`} loading="lazy" />
              ))}
            </div>
          )}
        </section>
      )}

      {/* ---------- Horários e contato ---------- */}
      <section id="contato" className={styles.section}>
        <div className={styles.sectionHead}>
          <span className="eyebrow">{numero(nVisite)}</span>
          <h2 className={styles.sectionTitle}>Visite</h2>
        </div>
        <div className={styles.visit}>
          <div>
            <h3 className={styles.subTitle}>Horários</h3>
            <dl className={styles.hours}>
              {b.horarios?.map((h) => (
                <div key={h.diaSemana} className={h === hoje ? styles.today : ""}>
                  <dt>{DIAS_SEMANA[h.diaSemana]}</dt>
                  <dd>
                    {h.aberto ? `${hora(h.abre)} – ${hora(h.fecha)}` : "Fechado"}
                    {h.aberto && h.pausaInicio && <small>pausa {hora(h.pausaInicio)}–{hora(h.pausaFim)}</small>}
                  </dd>
                </div>
              ))}
            </dl>
          </div>
          <div>
            <h3 className={styles.subTitle}>Contato</h3>
            {contatos.length > 0 ? (
              <ul className={styles.contacts}>
                {contatos.map((c) => (
                  <li key={c.label}>
                    <span>{c.label}</span>
                    <a href={c.href} target="_blank" rel="noreferrer">{c.valor}</a>
                  </li>
                ))}
              </ul>
            ) : (
              ehDono && (
                <p className={styles.hint}>
                  WhatsApp, Instagram e endereço aparecem aqui. Preencha em{" "}
                  <Link to={`${base}/admin/barbearia`}>Painel → Barbearia</Link>.
                </p>
              )
            )}
            {b.endereco && (
              <div className={styles.addressBlock}>
                <h3 className={styles.subTitle}>Endereço</h3>
                <p className={styles.address}>{b.endereco}</p>
                <a
                  className={styles.textLink}
                  href={`https://www.google.com/maps/search/?api=1&query=${encodeURIComponent(b.endereco)}`}
                  target="_blank"
                  rel="noreferrer"
                >
                  Como chegar ↗
                </a>
              </div>
            )}
          </div>
        </div>
      </section>

      {/* ---------- Chamada final ---------- */}
      <section className={styles.closing}>
        <p className={styles.closingText}>Escolha o serviço, o barbeiro e o horário.</p>
        <Link to={`${base}/agendar`} className={styles.btnLight}>Agendar horário</Link>
      </section>

      <footer className={styles.footer}>
        <span>{b.nome} · © {new Date().getFullYear()}</span>
        <span className={styles.footerLinks}>
          <Link to={`${base}/termos`}>Termos de uso</Link>
          <Link to={`${base}/privacidade`}>Privacidade</Link>
        </span>
      </footer>
    </div>
  );
}

function formatarTelefone(numeros) {
  const n = String(numeros);
  if (n.length === 11) return `(${n.slice(0, 2)}) ${n.slice(2, 7)}-${n.slice(7)}`;
  if (n.length === 10) return `(${n.slice(0, 2)}) ${n.slice(2, 6)}-${n.slice(6)}`;
  return n;
}
