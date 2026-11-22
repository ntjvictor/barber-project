import { Button, Field, Badge, Panel, Stat } from "../../components/ui";
import styles from "./DesignSystem.module.css";

// Página de vitrine do design system: /design-system
// Serve para ver todos os componentes juntos e manter o padrão visual.
export default function DesignSystem() {
  return (
    <main className={styles.page}>
      {/* Prévia de um "hero" no estilo da futura Home */}
      <section className={styles.hero}>
        <div className="container">
          <span className={`eyebrow ${styles.heroEyebrow}`}>Barbearia · Desde 2025</span>
          <h1 className={`display ${styles.heroTitle}`}>
            Corte preciso.
            <br />
            <em>Atendimento sem pressa.</em>
          </h1>
          <div className={styles.heroActions}>
            <Button size="lg" className={styles.invert}>Agendar horário</Button>
            <Button size="lg" variant="ghost" className={styles.ghostLight}>Ver serviços</Button>
          </div>
        </div>
      </section>

      <div className={`container ${styles.content}`}>
        <Section number="01" title="Tipografia">
          <p className="eyebrow">Rótulo · Inter 12px espaçada</p>
          <h1 className="display" style={{ fontSize: "var(--text-4xl)" }}>Título principal</h1>
          <h2 className="display" style={{ fontSize: "var(--text-2xl)" }}>Título de seção</h2>
          <p style={{ maxWidth: 560 }}>
            Texto corrido em Inter. Frases curtas e diretas, com bastante espaço ao redor.
            O contraste entre a serifa dos títulos e a fonte limpa do texto é o que dá elegância.
          </p>
          <p className="muted">Texto secundário, para informações de apoio.</p>
        </Section>

        <Section number="02" title="Cores">
          <div className={styles.swatches}>
            {[
              ["Preto", "--color-black"],
              ["Cinza 700", "--color-gray-700"],
              ["Cinza 500", "--color-gray-500"],
              ["Cinza 300", "--color-gray-300"],
              ["Papel", "--color-paper"],
              ["Branco", "--color-white"],
            ].map(([name, v]) => (
              <div key={v} className={styles.swatch}>
                <div className={styles.swatchColor} style={{ background: `var(${v})` }} />
                <span className="eyebrow">{name}</span>
              </div>
            ))}
          </div>
        </Section>

        <Section number="03" title="Botões">
          <div className={styles.row}>
            <Button>Confirmar</Button>
            <Button variant="outline">Reagendar</Button>
            <Button variant="ghost">Cancelar agendamento</Button>
            <Button disabled>Indisponível</Button>
          </div>
        </Section>

        <Section number="04" title="Formulários">
          <div className={styles.form}>
            <Field label="Nome" name="nome" placeholder="Seu nome completo" />
            <Field label="E-mail" name="email" type="email" placeholder="voce@email.com" error="Informe um e-mail válido" />
            <Field label="Serviço" name="servico" as="select" defaultValue="">
              <option value="" disabled>Selecione</option>
              <option>Corte</option>
              <option>Barba</option>
              <option>Corte + Barba</option>
            </Field>
            <Field label="Observação" name="obs" as="textarea" hint="Opcional" />
          </div>
        </Section>

        <Section number="05" title="Status">
          <div className={styles.row}>
            <Badge variant="solid">Pago</Badge>
            <Badge>Confirmado</Badge>
            <Badge>Plano ativo</Badge>
            <Badge variant="muted">Pagar na barbearia</Badge>
            <Badge variant="muted">Cancelado</Badge>
          </div>
        </Section>

        <Section number="06" title="Dashboard">
          <div className={styles.stats}>
            <Stat label="Faturamento · Novembro" value="R$ 18.450" detail="+12% sobre outubro" />
            <Stat label="Cortes realizados" value="312" detail="58 por plano" />
            <Stat label="Planos ativos" value="47" detail="3 novos esta semana" />
          </div>

          <Panel title="Próximos agendamentos" action={<Button variant="ghost">Ver agenda</Button>}>
            <table className={styles.table}>
              <thead>
                <tr>
                  <th>Horário</th>
                  <th>Cliente</th>
                  <th>Serviço</th>
                  <th>Barbeiro</th>
                  <th>Pagamento</th>
                </tr>
              </thead>
              <tbody>
                <tr>
                  <td>09:00</td><td>Rafael M.</td><td>Corte + Barba</td><td>Barbeiro 1</td>
                  <td><Badge variant="solid">Pago</Badge></td>
                </tr>
                <tr>
                  <td>09:40</td><td>Lucas A.</td><td>Corte</td><td>Barbeiro 2</td>
                  <td><Badge>Plano</Badge></td>
                </tr>
                <tr>
                  <td>10:30</td><td>Pedro S.</td><td>Barba</td><td>Barbeiro 1</td>
                  <td><Badge variant="muted">Na barbearia</Badge></td>
                </tr>
              </tbody>
            </table>
          </Panel>
        </Section>
      </div>
    </main>
  );
}

function Section({ number, title, children }) {
  return (
    <section className={styles.section}>
      <header className={styles.sectionHeader}>
        <span className="eyebrow">{number}</span>
        <h2 className="display">{title}</h2>
      </header>
      <div className={styles.sectionBody}>{children}</div>
    </section>
  );
}
