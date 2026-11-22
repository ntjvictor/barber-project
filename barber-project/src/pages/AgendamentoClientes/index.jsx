import { useEffect, useMemo, useState } from "react";
import styles from "./AgendamentoClientes.module.css";

// ============================================================
// API mock — quando integrar com Spring Boot + H2, troque o
// corpo das funções por chamadas fetch(API_BASE + "/...").
// ============================================================
const MOCK_SERVICES = [
  { id: 1, name: "Corte masculino", description: "Corte clássico ou moderno na tesoura e máquina.", price: 45, durationMin: 40 },
  { id: 2, name: "Barba", description: "Modelagem completa com toalha quente e navalha.", price: 35, durationMin: 30 },
  { id: 3, name: "Corte + Barba", description: "Combo completo: visual renovado dos pés à cabeça.", price: 70, durationMin: 60 },
  { id: 4, name: "Pezinho", description: "Acabamento rápido na nuca e contornos.", price: 15, durationMin: 15 },
  { id: 5, name: "Sobrancelha", description: "Design masculino na navalha.", price: 20, durationMin: 15 },
];

const MOCK_BARBERS = [
  { id: 1, name: "Barbeiro 1", role: "BARBEIRO", avatarInitials: "B1" },
  { id: 2, name: "Barbeiro 2", role: "BARBEIRO", avatarInitials: "B2" },
  { id: 3, name: "Barbeiro 2", role: "BARBEIRO", avatarInitials: "B3" },
];

const ALL_SLOTS = [
  "09:00", "09:30", "10:00", "10:30", "11:00", "11:30",
  "13:00", "13:30", "14:00", "14:30", "15:00", "15:30",
  "16:00", "16:30", "17:00", "17:30", "18:00", "18:30",
];

const delay = (value, ms = 250) => new Promise((res) => setTimeout(() => res(value), ms));

async function fetchServices() {
  // return fetch(`${API_BASE}/services`).then(r => r.json());
  return delay(MOCK_SERVICES);
}
async function fetchBarbers() {
  // return fetch(`${API_BASE}/barbers`).then(r => r.json());
  return delay(MOCK_BARBERS);
}
async function fetchAvailableSlots({ barberId, date }) {
  // return fetch(`${API_BASE}/slots?barberId=${barberId}&date=${date}`).then(r => r.json());
  const seed = (barberId * 7 + Number(date.replaceAll("-", ""))) % ALL_SLOTS.length;
  return delay(ALL_SLOTS.filter((_, i) => (i + seed) % 4 !== 0));
}
async function createAppointment(payload) {
  // return fetch(`${API_BASE}/appointments`, { method: "POST", headers: {"Content-Type":"application/json"}, body: JSON.stringify(payload) }).then(r => r.json());
  return delay({ id: Math.floor(Math.random() * 100000), ...payload }, 500);
}

const formatBRL = (v) => v.toLocaleString("pt-BR", { style: "currency", currency: "BRL" });

// ============================================================
// Helpers de data
// ============================================================
const WEEKDAYS = ["Seg", "Ter", "Qua", "Qui", "Sex", "Sáb", "Dom" ];
const MONTHS = [
  "Janeiro", "Fevereiro", "Março", "Abril", "Maio", "Junho",
  "Julho", "Agosto", "Setembro", "Outubro", "Novembro", "Dezembro",
];

function toISODate(d) {
  const y = d.getFullYear();
  const m = String(d.getMonth() + 1).padStart(2, "0");
  const day = String(d.getDate()).padStart(2, "0");
  return `${y}-${m}-${day}`;
}

function sameDay(a, b) {
  return a.getFullYear() === b.getFullYear() && a.getMonth() === b.getMonth() && a.getDate() === b.getDate();
}

function formatLongDate(iso) {
  return new Date(iso + "T00:00:00").toLocaleDateString("pt-BR", {
    weekday: "long", day: "2-digit", month: "long",
  });
}

// ============================================================
// Calendário customizado (sem shadcn)
// ============================================================
function MonthCalendar({ selected, onSelect, minDate, maxDate }) {
  const today = useMemo(() => { const d = new Date(); d.setHours(0,0,0,0); return d; }, []);
  const initial = selected ? new Date(selected + "T00:00:00") : today;
  const [view, setView] = useState(new Date(initial.getFullYear(), initial.getMonth(), 1));

  const year = view.getFullYear();
  const month = view.getMonth();
  const firstWeekday = (new Date(year, month, 1).getDay() + 6) % 7;;
  const daysInMonth = new Date(year, month + 1, 0).getDate();

  const prevDisabled = new Date(year, month, 1) <= new Date(minDate.getFullYear(), minDate.getMonth(), 1);
  const nextDisabled = new Date(year, month, 1) >= new Date(maxDate.getFullYear(), maxDate.getMonth(), 1);

  const cells = [];
  for (let i = 0; i < firstWeekday; i++) cells.push(null);
  for (let d = 1; d <= daysInMonth; d++) cells.push(new Date(year, month, d));
  while (cells.length % 7 !== 0) cells.push(null);

  return (
    <div className={styles.calendar}>
      <div className={styles.calendarHeader}>
        <button type="button" className={styles.calNav} onClick={() => setView(new Date(year, month - 1, 1))} disabled={prevDisabled} aria-label="Mês anterior">‹</button>
        <div className={styles.calTitle}>{MONTHS[month]} {year}</div>
        <button type="button" className={styles.calNav} onClick={() => setView(new Date(year, month + 1, 1))} disabled={nextDisabled} aria-label="Próximo mês">›</button>
      </div>
      <div className={styles.calWeekdays}>
        {WEEKDAYS.map((w) => <div key={w} className={styles.calWeekday}>{w}</div>)}
      </div>
      <div className={styles.calGrid}>
        {cells.map((d, i) => {
          if (!d) return <div key={i} />;
          const diasFechados = [0, 1]; // domingo e segunda
          const disabled =
            d < minDate ||
            d > maxDate ||
            diasFechados.includes(d.getDay());
          const isSelected = selected && sameDay(d, new Date(selected + "T00:00:00"));
          const isToday = sameDay(d, today);
          const cls = [
            styles.calDay,
            isSelected ? styles.calDaySelected : "",
            isToday && !isSelected ? styles.calDayToday : "",
          ].join(" ");
          return (
            <button key={i} type="button" className={cls} disabled={disabled} onClick={() => onSelect(toISODate(d))}>
              {d.getDate()}
            </button>
          );
        })}
      </div>
    </div>
  );
}

// ============================================================
// Fluxo de agendamento
// ============================================================
const STEP_LABELS = ["Serviço", "Data", "Barbeiro", "Horário", "Confirmação"];

export default function BookingFlow() {
  const [step, setStep] = useState(0);

  const [services, setServices] = useState([]);
  const [barbers, setBarbers] = useState([]);
  const [slots, setSlots] = useState([]);
  const [loadingSlots, setLoadingSlots] = useState(false);

  const [serviceId, setServiceId] = useState(null);
  const [date, setDate] = useState(null);
  const [barberId, setBarberId] = useState(null);
  const [time, setTime] = useState(null);
  const [name, setName] = useState("");
  const [phone, setPhone] = useState("");

  const [submitting, setSubmitting] = useState(false);
  const [confirmedId, setConfirmedId] = useState(null);

  const today = useMemo(() => { const d = new Date(); d.setHours(0,0,0,0); return d; }, []);
  const maxDate = useMemo(() => { const d = new Date(today); d.setDate(d.getDate() + 60); return d; }, [today]);

  useEffect(() => {
    fetchServices().then(setServices);
    fetchBarbers().then(setBarbers);
  }, []);

  useEffect(() => {
    if (step === 3 && barberId && date) {
      setLoadingSlots(true);
      setSlots([]);
      fetchAvailableSlots({ barberId, date })
        .then(setSlots)
        .finally(() => setLoadingSlots(false));
    }
  }, [step, barberId, date]);

  const selectedService = services.find((s) => s.id === serviceId) ?? null;
  const selectedBarber = barbers.find((b) => b.id === barberId) ?? null;

  const canNext =
    (step === 0 && !!serviceId) ||
    (step === 1 && !!date) ||
    (step === 2 && !!barberId) ||
    (step === 3 && !!time) ||
    step === 4;

  const goNext = () => setStep((s) => (s < 4 ? s + 1 : s));
  const goBack = () => setStep((s) => (s > 0 ? s - 1 : s));

  const handleConfirm = async () => {
    if (!serviceId || !barberId || !date || !time) return;
    setSubmitting(true);
    try {
      const res = await createAppointment({
        serviceId, barberId, date, time,
        customerName: name || undefined,
        customerPhone: phone || undefined,
      });
      setConfirmedId(res.id);
      setStep(5);
    } finally {
      setSubmitting(false);
    }
  };

  const reset = () => {
    setStep(0); setServiceId(null); setDate(null); setBarberId(null);
    setTime(null); setName(""); setPhone(""); setConfirmedId(null);
  };

  return (
    <div className={styles.page}>
      <header className={styles.header}>
        <div className={styles.brand}>BARBER<span> CLUBE</span></div>
      </header>

      <main className={styles.container}>
        <section className={styles.hero}>
          <div className={styles.eyebrow}>Agendamento online</div>
          <h1 className={styles.title}>Reserve seu <em>horário</em> em poucos cliques</h1>
          <p className={styles.subtitle}>Escolha o serviço, a data, o barbeiro e confirme. Rápido, simples e do seu jeito.</p>
        </section>

        {step < 5 && (
          <div className={styles.stepper}>
            {STEP_LABELS.map((label, i) => {
              const cls = [styles.step, i === step ? styles.stepActive : "", i < step ? styles.stepDone : ""].join(" ");
              return (
                <div key={label} className={cls}>
                  <span className={styles.stepNum}>{i + 1}</span>
                  <span>{label}</span>
                </div>
              );
            })}
          </div>
        )}

        <div className={styles.card}>
          {step === 0 && (
            <>
              <h2 className={styles.sectionTitle}>Escolha o serviço</h2>
              <div className={styles.grid}>
                {services.map((s) => (
                  <button key={s.id} type="button" onClick={() => setServiceId(s.id)} className={`${styles.tile} ${serviceId === s.id ? styles.tileSelected : ""}`}>
                    <div className={styles.tileTitle}>{s.name}</div>
                    <div className={styles.tileMeta}>{s.description}</div>
                    <div className={styles.tileRow}>
                      <span className={styles.price}>{formatBRL(s.price)}</span>
                      <span className={styles.duration}>{s.durationMin} min</span>
                    </div>
                  </button>
                ))}
              </div>
            </>
          )}

          {step === 1 && (
            <>
              <h2 className={styles.sectionTitle}>Escolha a data</h2>
              <div className={styles.calendarWrap}>
                <MonthCalendar selected={date} onSelect={setDate} minDate={today} maxDate={maxDate} />
                {date && (
                  <p className={styles.dateHint}>Selecionado: <strong>{formatLongDate(date)}</strong></p>
                )}
              </div>
            </>
          )}

          {step === 2 && (
            <>
              <h2 className={styles.sectionTitle}>Escolha o barbeiro</h2>
              <div className={styles.grid}>
                {barbers.map((b) => (
                  <button key={b.id} type="button" onClick={() => setBarberId(b.id)} className={`${styles.tile} ${barberId === b.id ? styles.tileSelected : ""}`}>
                    <div className={styles.avatar}>{b.avatarInitials}</div>
                    <div className={styles.tileTitle}>{b.name}</div>
                    <div className={styles.tileMeta}>{b.role}</div>
                  </button>
                ))}
              </div>
            </>
          )}

          {step === 3 && (
            <>
              <h2 className={styles.sectionTitle}>Horários disponíveis</h2>
              {loadingSlots && <div className={styles.loading}>Carregando horários…</div>}
              {!loadingSlots && slots.length === 0 && (
                <div className={styles.loading}>Nenhum horário disponível nessa data.</div>
              )}
              <div className={styles.slotGrid}>
                {slots.map((t) => (
                  <button key={t} type="button" onClick={() => setTime(t)} className={`${styles.slot} ${time === t ? styles.slotSelected : ""}`}>
                    {t}
                  </button>
                ))}
              </div>
            </>
          )}

          {step === 4 && selectedService && selectedBarber && date && time && (
            <>
              <h2 className={styles.sectionTitle}>Confirme seu agendamento</h2>
              <div className={styles.summary}>
                <div className={styles.summaryRow}><span className={styles.summaryLabel}>Serviço</span><span className={styles.summaryValue}>{selectedService.name}</span></div>
                <div className={styles.summaryRow}><span className={styles.summaryLabel}>Data</span><span className={styles.summaryValue}>{formatLongDate(date)}</span></div>
                <div className={styles.summaryRow}><span className={styles.summaryLabel}>Barbeiro</span><span className={styles.summaryValue}>{selectedBarber.name}</span></div>
                <div className={styles.summaryRow}><span className={styles.summaryLabel}>Horário</span><span className={styles.summaryValue}>{time}</span></div>
                <div className={`${styles.summaryRow} ${styles.totalRow}`}><span className={styles.summaryLabel}>Total</span><span className={styles.summaryValue}>{formatBRL(selectedService.price)}</span></div>

    
              </div>
            </>
          )}

          {step === 5 && (
            <div className={styles.success}>
              <div className={styles.successCircle}>✓</div>
              <h2 className={styles.sectionTitle} style={{ marginBottom: 8 }}>Agendamento confirmado!</h2>
              <p className={styles.subtitle} style={{ margin: "0 auto" }}>
                Reserva #{confirmedId}. Em breve enviaremos a confirmação no WhatsApp.
              </p>
              <div style={{ marginTop: "1.5rem" }}>
                <button className={`${styles.btn} ${styles.btnPrimary}`} onClick={reset}>Fazer novo agendamento</button>
              </div>
            </div>
          )}

          {step < 5 && (
            <div className={styles.actions}>
              <button type="button" className={`${styles.btn} ${styles.btnGhost}`} onClick={goBack} disabled={step === 0} style={step === 0 ? { visibility: "hidden" } : undefined}>
                Voltar
              </button>
              {step < 4 ? (
                <button type="button" className={`${styles.btn} ${styles.btnPrimary}`} onClick={goNext} disabled={!canNext}>
                  Continuar
                </button>
              ) : (
                <button type="button" className={`${styles.btn} ${styles.btnPrimary}`} onClick={handleConfirm} disabled={submitting}>
                  {submitting ? "Confirmando…" : "Confirmar agendamento"}
                </button>
              )}
            </div>
          )}
        </div>
      </main>
    </div>
  );
}
