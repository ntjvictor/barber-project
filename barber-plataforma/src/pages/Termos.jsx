import { Link } from "react-router-dom";
import styles from "./Cadastro.module.css";

/** Termos para as BARBEARIAS (clientes do SaaS). Versão provisória: revisar com advogado antes de vender. */
export default function Termos() {
  return (
    <div className={styles.paginaTexto}>
      <Link to="/" className={styles.voltar}>← Voltar ao cadastro</Link>
      <h1 className="display">Termos de uso da plataforma</h1>
      <p className={styles.aviso}>Versão provisória.</p>

      <h2>1. O que a plataforma oferece</h2>
      <p>Um site próprio para a barbearia, com agendamento online, painel de gestão e, se a barbearia quiser,
        pagamento online pela conta Asaas dela.</p>

      <h2>2. Cadastro e aprovação</h2>
      <p>Todo cadastro passa por análise. O site só vai ao ar depois de aprovado. Podemos recusar cadastros
        com dados falsos ou incompletos.</p>

      <h2>3. Mensalidade</h2>
      <p>O uso é cobrado por mês, conforme o plano combinado. Se a mensalidade não for paga, o site pode ser
        suspenso até a regularização. Os dados não são apagados durante a suspensão.</p>

      <h2>4. Pagamentos dos clientes</h2>
      <p>O dinheiro dos cortes e planos cai direto na conta Asaas da própria barbearia. A plataforma não
        recebe nem guarda esse dinheiro, e as taxas do Asaas são da barbearia.</p>

      <h2>5. Responsabilidades da barbearia</h2>
      <p>Manter os dados corretos, guardar a senha com segurança, atender os clientes e cumprir o que oferece
        no site (preços, horários, planos e promoções).</p>

      <h2>6. Dados pessoais (LGPD)</h2>
      <p>A barbearia é a responsável pelos dados dos clientes dela; a plataforma guarda esses dados em nome
        da barbearia, só para o sistema funcionar.</p>

      <h2>7. Cancelamento</h2>
      <p>A barbearia pode cancelar quando quiser. Mediante pedido, os dados podem ser exportados ou apagados.</p>
    </div>
  );
}
