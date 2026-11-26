import { Link } from "react-router-dom";
import { useBarbearia } from "../../components/BarbeariaLayout";
import SiteHeader from "../../components/site/SiteHeader";
import site from "../../components/site/Site.module.css";
import styles from "./Legal.module.css";
import { rota } from "../../services/site";

/*
 * Termos de Uso e Política de Privacidade (LGPD).
 *
 * ATENÇÃO: este é um MODELO escrito para o funcionamento real do sistema.
 * Antes de ir ao ar com clientes de verdade, peça para um advogado revisar e completar
 * (ex.: CNPJ/razão social da plataforma, foro, prazos de guarda exigidos pela contabilidade).
 */

const ATUALIZADO_EM = "23 de novembro de 2026";

function Contato({ b }) {
  const meios = [
    b.email && <a key="e" href={`mailto:${b.email}`}>{b.email}</a>,
    b.whatsapp && <a key="w" href={`https://wa.me/55${b.whatsapp}`} target="_blank" rel="noreferrer">WhatsApp</a>,
  ].filter(Boolean);
  if (meios.length === 0) return <>pelos canais de atendimento da barbearia</>;
  return <>pelo {meios.reduce((acc, el, i) => (i === 0 ? [el] : [...acc, " ou ", el]), [])}</>;
}

function Pagina({ titulo, children }) {
  return (
    <div className={site.page}>
      <SiteHeader tema="escuro" />
      <div className={site.pageInner}>
        <span className="eyebrow">Atualizado em {ATUALIZADO_EM}</span>
        <h1 className={site.pageTitle}>{titulo}</h1>
        <article className={styles.texto}>{children}</article>
      </div>
    </div>
  );
}

export function Privacidade() {
  const b = useBarbearia();
  return (
    <Pagina titulo="Política de Privacidade">
      <p>
        Esta política explica quais dados pessoais a <strong>{b.nome}</strong> guarda quando você usa este site para
        agendar horários, como eles são usados e quais são os seus direitos, de acordo com a Lei Geral de Proteção
        de Dados (Lei nº 13.709/2018, a "LGPD").
      </p>

      <h2>1. Quem cuida dos seus dados</h2>
      <p>
        A <strong>{b.nome}</strong> é a <em>controladora</em> dos seus dados: é ela quem decide como eles são usados
        para atender você. A plataforma que faz este site funcionar é a <em>operadora</em>: guarda e processa os dados
        apenas para prestar o serviço à barbearia.
      </p>

      <h2>2. Quais dados guardamos</h2>
      <ul>
        <li><strong>Cadastro:</strong> nome, e-mail, CPF, telefone e senha (a senha é guardada embaralhada, ninguém consegue lê-la).</li>
        <li><strong>Atendimentos:</strong> serviços agendados, datas, horários, barbeiro, valores e situação (marcado, concluído, cancelado).</li>
        <li><strong>Pagamentos:</strong> se você paga pelo site, o pagamento é feito na página do Asaas (instituição de pagamento). Nós <strong>não vemos nem guardamos</strong> o número do seu cartão: só a confirmação de que o pagamento foi feito.</li>
        <li><strong>Planos e créditos:</strong> o plano que você assinou, mensalidades pagas e o saldo de crédito na barbearia.</li>
        <li><strong>Segurança:</strong> tentativas de login erradas, para proteger sua conta contra invasões.</li>
      </ul>

      <h2>3. Para que usamos</h2>
      <ul>
        <li>Criar e manter sua conta e permitir o login (com e-mail ou CPF).</li>
        <li>Agendar, remarcar e cancelar seus horários, e a barbearia poder falar com você sobre eles (por exemplo, pelo WhatsApp).</li>
        <li>Cobrar pelo site quando você escolhe pagar online, e registrar créditos e planos.</li>
        <li>Mandar e-mails necessários: recuperação de senha e alertas de segurança da conta.</li>
        <li>Cumprir obrigações legais e contábeis da barbearia.</li>
      </ul>
      <p>
        O CPF é pedido para identificar você com segurança (evitar contas duplicadas e permitir o login por CPF) e
        porque a instituição de pagamento exige o CPF de quem paga online.
      </p>
      <p><strong>Não vendemos seus dados</strong> e não usamos para propaganda de terceiros.</p>

      <h2>4. Base legal</h2>
      <p>
        Usamos seus dados para executar o serviço que você pediu (agendamento e pagamento — art. 7º, V, da LGPD),
        para cumprir obrigações legais (art. 7º, II) e, no caso da segurança da conta, no legítimo interesse de
        proteger você e a barbearia contra fraudes (art. 7º, IX).
      </p>

      <h2>5. Com quem compartilhamos</h2>
      <ul>
        <li><strong>Asaas</strong> (instituição de pagamento): nome, CPF, e-mail e telefone, só quando você paga pelo site.</li>
        <li><strong>Serviço de envio de e-mail</strong>: seu e-mail, só para mandar os e-mails da conta.</li>
        <li><strong>Hospedagem</strong>: os servidores onde o sistema roda.</li>
        <li>Autoridades, quando a lei obrigar.</li>
      </ul>

      <h2>6. Por quanto tempo guardamos</h2>
      <p>
        Enquanto sua conta existir. Se você excluir a conta, seus dados pessoais (nome, e-mail, CPF e telefone) são
        apagados na hora. O registro dos atendimentos e pagamentos continua, <strong>sem nada que identifique você</strong>,
        porque a barbearia precisa dele para a contabilidade.
      </p>

      <h2>7. Seus direitos</h2>
      <p>Pela LGPD, você pode a qualquer momento:</p>
      <ul>
        <li><strong>Ver e baixar seus dados</strong>: em <Link to={rota(b.slug, "minha-conta")}>Minha conta</Link> → "Baixar meus dados".</li>
        <li><strong>Corrigir</strong> dados errados: fale com a barbearia.</li>
        <li><strong>Excluir sua conta</strong>: em <Link to={rota(b.slug, "minha-conta")}>Minha conta</Link> → "Excluir minha conta".</li>
        <li>Saber com quem seus dados foram compartilhados, revogar consentimentos e fazer reclamações à ANPD (Autoridade Nacional de Proteção de Dados).</li>
      </ul>

      <h2>8. Segurança</h2>
      <p>
        O site usa conexão criptografada, as senhas são guardadas embaralhadas, a conta é bloqueada após 5 senhas
        erradas seguidas (com aviso por e-mail) e cada barbearia só enxerga os próprios clientes.
      </p>

      <h2>9. Fale com a barbearia</h2>
      <p>Dúvidas ou pedidos sobre seus dados: fale com a {b.nome} <Contato b={b} />.</p>

      <p className={styles.rodape}>
        Veja também os <Link to={rota(b.slug, "termos")}>Termos de Uso</Link>.
      </p>
    </Pagina>
  );
}

export function Termos() {
  const b = useBarbearia();
  return (
    <Pagina titulo="Termos de Uso">
      <p>
        Estes termos valem para quem usa o site da <strong>{b.nome}</strong> para criar uma conta, agendar horários,
        pagar online ou assinar planos. Ao criar sua conta, você concorda com eles e com a{" "}
        <Link to={rota(b.slug, "privacidade")}>Política de Privacidade</Link>.
      </p>

      <h2>1. Sua conta</h2>
      <ul>
        <li>Use seus dados verdadeiros. O CPF é pessoal: uma conta por pessoa.</li>
        <li>Guarde sua senha. Depois de 5 senhas erradas seguidas, a conta é bloqueada por segurança até você criar uma senha nova pelo link enviado por e-mail.</li>
        <li>Você pode excluir sua conta quando quiser, em Minha conta (veja as regras no item 5).</li>
      </ul>

      <h2>2. Agendamentos</h2>
      <ul>
        <li>O horário fica reservado para você assim que o agendamento é confirmado.</li>
        <li>Você pode cancelar ou remarcar pelo site dentro do prazo que a barbearia definiu (aparece na tela de agendamento).</li>
        <li>Se escolher pagar online, o horário fica reservado por um tempo limitado até o pagamento ser confirmado; sem pagamento, ele é liberado.</li>
      </ul>

      <h2>3. Pagamentos</h2>
      <ul>
        <li>Pagamentos online são feitos por Pix ou cartão na página do Asaas, e o valor vai para a conta da barbearia.</li>
        <li>Corte pago e cancelado dentro do prazo: a devolução segue a regra da barbearia (dinheiro de volta e/ou crédito para usar depois), mostrada no momento do cancelamento.</li>
        <li>Crédito na barbearia só pode ser usado nesta barbearia.</li>
      </ul>

      <h2>4. Planos mensais</h2>
      <ul>
        <li>O plano é cobrado todo mês (no cartão, automaticamente; no Pix, você paga a mensalidade em Minha conta).</li>
        <li>Você pode cancelar quando quiser: o plano continua valendo até o fim do mês já pago.</li>
        <li>Se a mensalidade não for paga, o plano fica suspenso até o pagamento.</li>
      </ul>

      <h2>5. Exclusão da conta</h2>
      <ul>
        <li>Antes de excluir, cancele os horários marcados e o plano, se tiver.</li>
        <li>Saldo de crédito que ainda não foi usado é perdido ao excluir a conta.</li>
        <li>A exclusão apaga seus dados pessoais e não pode ser desfeita.</li>
      </ul>

      <h2>6. Responsabilidades</h2>
      <p>
        Os serviços (cortes, barba etc.), preços, horários e o atendimento são de responsabilidade da {b.nome}.
        O site é a ferramenta de agendamento e pagamento. Podemos atualizar estes termos; mudanças importantes serão
        avisadas no site.
      </p>

      <h2>7. Contato</h2>
      <p>Fale com a {b.nome} <Contato b={b} />.</p>
    </Pagina>
  );
}
