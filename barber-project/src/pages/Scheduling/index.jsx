import styles from "./admin.module.css";
import { useState } from "react";
import { Line } from "react-chartjs-2";
import { Link } from "react-router-dom";
import {
  LayoutDashboard,
  UserRound,
  Users,
  Package,
  Settings
} from "lucide-react";

import {
  Chart as ChartJS,
  CategoryScale,
  LinearScale,
  PointElement,
  LineElement,
  Title,
  Tooltip,
  Legend,
  Filler,
} from "chart.js";

ChartJS.register(
  CategoryScale,
  LinearScale,
  PointElement,
  LineElement,
  Title,
  Tooltip,
  Legend,
  Filler
);

const App = () => {
  const [periodoAtual, setPeriodoAtual] = useState("mes");

  const dados = {
    semana: {
      labels: ["Ter", "Qua", "Qui", "Sex", "Sab"],
      faturamento: [],
      despesas: [],
      planos: 0,
      cadastros: 0,
    },

    mes: {
      labels: ["Sem 1", "Sem 2", "Sem 3", "Sem 4"],
      faturamento: [],
      despesas: [],
      planos: 0,
      cadastros: 0,
    },

    ano: {
      labels: [
        "Jan",
        "Fev",
        "Mar",
        "Abr",
        "Mai",
        "Jun",
        "Jul",
        "Ago",
        "Set",
        "Out",
        "Nov",
        "Dez",
      ],

      faturamento: [

      ],

      despesas: [

      ],

      planos: 0,
      cadastros: 0,
    },
  };

  const agendamentos = {
    semana: {
      labels: ["Ter", "Qua", "Qui", "Sex", "Sab"],
      total: [],
    },

    mes: {
      labels: ["Sem 1", "Sem 2", "Sem 3", "Sem 4"],
      total: [],
    },

    ano: {
      labels: [
        "Jan",
        "Fev",
        "Mar",
        "Abr",
        "Mai",
        "Jun",
        "Jul",
        "Ago",
        "Set",
        "Out",
        "Nov",
        "Dez",
      ],

      total: [
],
    },
  };

  const info = dados[periodoAtual];

  const lucro = info.faturamento.map(
    (valor, index) => valor - info.despesas[index]
  );

  const totalFaturado = info.faturamento.reduce((a, b) => a + b, 0);

  const totalDespesas = info.despesas.reduce((a, b) => a + b, 0);

  const totalLucro = lucro.reduce((a, b) => a + b, 0);

  const financeChartData = {
    labels: info.labels,

    datasets: [
      {
        label: "Faturamento",
        data: info.faturamento,
        borderColor: "#22c55e",
        backgroundColor: "rgba(34,197,94,0.25)",
        fill: true,
        tension: 0.45,
        borderWidth: 3,
        pointRadius: 0,
        pointHoverRadius: 6,
      },

      {
        label: "Despesas",
        data: info.despesas,
        borderColor: "#ef4444",
        backgroundColor: "rgba(239,68,68,0.20)",
        fill: true,
        tension: 0.45,
        borderWidth: 3,
        pointRadius: 0,
        pointHoverRadius: 6,
      },

      {
        label: "Lucro",
        data: lucro,
        borderColor: "#38bdf8",
        backgroundColor: "rgba(56,189,248,0.25)",
        fill: true,
        tension: 0.45,
        borderWidth: 4,
        pointRadius: 0,
        pointHoverRadius: 7,
      },
    ],
  };

  const appointmentsChartData = {
    labels: agendamentos[periodoAtual].labels,

    datasets: [
      {
        label: "Agendamentos",
        data: agendamentos[periodoAtual].total,
        borderColor: "#8b5cf6",
        backgroundColor: "rgba(139,92,246,0.20)",
        fill: true,
        tension: 0.45,
        borderWidth: 3,
        pointRadius: 0,
        pointHoverRadius: 6,
      },
    ],
  };

  const chartOptions = {
    responsive: true,
    maintainAspectRatio: false,

    interaction: {
      intersect: false,
      mode: "index",
    },

    plugins: {
      legend: {
        position: "top",

        labels: {
          color: "#94a3b8",

          font: {
            size: 13,
            weight: "600",
          },

          usePointStyle: true,
          pointStyle: "circle",
          padding: 25,
        },
      },

      tooltip: {
        backgroundColor: "#0f172a",

        titleColor: "#fff",
        bodyColor: "#cbd5e1",

        padding: 14,
        cornerRadius: 14,

        borderColor: "#334155",
        borderWidth: 1,
      },
    },

    scales: {
      x: {
        grid: {
          display: false,
        },

        ticks: {
          color: "#94a3b8",
        },
      },

      y: {
        grid: {
          color: "rgba(148,163,184,0.08)",
        },

        border: {
          display: false,
        },

        ticks: {
          color: "#94a3b8",
        },
      },
    },

    animation: {
      duration: 1800,
      easing: "easeOutQuart",
    },
  };

  return (
    <div className={styles.app}>
      {/* SIDEBAR */}
      <aside className={styles.sidebar}>
        <h1>
          Painel
          <br />
          Administrador
        </h1>

        <nav>
          <a href="#" className={styles.active}>
            <LayoutDashboard size={18} />
            Dashboard
          </a>

          <Link to="/FuncionariosAdmin"> 
            <UserRound size={18} />
            Funcionários
          </Link>

          <Link to="/ClientesAdmin">
            <Users size={18} />
            Clientes
          </Link>

          <Link to="/ProdutosAdmin">
            <Package size={18} /> 
            Produtos
          </Link>

          <Link to="/ConfigAdmin">
            <Settings size={18} />
            Configurações
          </Link>
        </nav>
      </aside>

      {/* CONTENT */}
      <main className={styles.content}>
        {/* TOPO */}
        <div className={styles.top}>
          <div className={styles.filtros}>
            <button
              className={
                periodoAtual === "semana"
                  ? styles.active
                  : ""
              }
              onClick={() => setPeriodoAtual("semana")}
            >
              Semanal
            </button>

            <button
              className={
                periodoAtual === "mes"
                  ? styles.active
                  : ""
              }
              onClick={() => setPeriodoAtual("mes")}
            >
              Mensal
            </button>

            <button
              className={
                periodoAtual === "ano"
                  ? styles.active
                  : ""
              }
              onClick={() => setPeriodoAtual("ano")}
            >
              Anual
            </button>
          </div>
        </div>

        {/* CARDS */}
        <div className={styles.cards}>
          <div className={`${styles.card} ${styles.faturado}`}>
            <span>FATURAMENTO</span>

            <strong>
              R$ {totalFaturado.toLocaleString("pt-BR")}
            </strong>
          </div>

          <div className={`${styles.card} ${styles.despesas}`}>
            <span>DESPESAS</span>

            <strong>
              R$ {totalDespesas.toLocaleString("pt-BR")}
            </strong>
          </div>

          <div className={`${styles.card} ${styles.lucro}`}>
            <span>LUCRO</span>

            <strong>
              R$ {totalLucro.toLocaleString("pt-BR")}
            </strong>
          </div>
        </div>

        {/* GRÁFICO PRINCIPAL */}
        <div className={styles.grafico}>
          <Line
            data={financeChartData}
            options={chartOptions}
          />
        </div>

        {/* INFO */}
        <div className={styles.info}>
          <div className={styles.box}>
            PLANOS

            <strong>
              {info.planos}
            </strong>
          </div>

          <div className={styles.box}>
            CADASTROS

            <strong>
              {info.cadastros}
            </strong>
          </div>
        </div>

        {/* GRÁFICO AGENDAMENTOS */}
        <div className={styles.grafico}>
          <Line
            data={appointmentsChartData}
            options={chartOptions}
          />
        </div>

        {/* FUNCIONÁRIOS */}
        
      </main>
    </div>
  );
};

export default App;