import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom'
import ScrollToTop from './components/ScrollToTop'
import { Privacidade, Termos } from './pages/Legal'

// Fontes instaladas no próprio projeto (sem depender do Google Fonts).
// Títulos: Bodoni Moda (serifada clássica, alto contraste). Texto: Manrope.
import '@fontsource/bodoni-moda/400.css'
import '@fontsource/bodoni-moda/500.css'
import '@fontsource/bodoni-moda/600.css'
import '@fontsource/bodoni-moda/400-italic.css'
import '@fontsource/bodoni-moda/500-italic.css'
import '@fontsource-variable/manrope'
// Apresentação da Home: Montserrat fina, em maiúsculas e espaçada
import '@fontsource/montserrat/300.css'

import './styles/global.css'

import BarbeariaLayout from './components/BarbeariaLayout'
import RequireAuth from './components/RequireAuth'
import { getUsuario } from './services/auth'
import api from './services/api'
import { definirSlugDoDominio, ehHostDaPlataforma, noDominioProprio } from './services/site'
import AdminLayout from './components/admin/AdminLayout'

import Home from './pages/Home'
import Login from './pages/Login'
import EsqueciSenha from './pages/Senha/EsqueciSenha'
import RedefinirSenha from './pages/Senha/RedefinirSenha'
import Agendar from './pages/Agendar'
import MinhaConta from './pages/MinhaConta'
import DesignSystem from './pages/DesignSystem'
import NaoEncontrada from './pages/NaoEncontrada'

import Inicio from './pages/Painel/Inicio'
import Agenda from './pages/Painel/Agenda'
import Servicos from './pages/Painel/Servicos'
import Barbeiros from './pages/Painel/Barbeiros'
import Horarios from './pages/Painel/Horarios'
import Produtos from './pages/Painel/Produtos'
import Promocoes from './pages/Painel/Promocoes'
import Planos from './pages/Painel/Planos'
import Financeiro from './pages/Painel/Financeiro'
import Controle from './pages/Painel/Controle'
import MeuDesempenho from './pages/Painel/MeuDesempenho'
import Clientes from './pages/Painel/Clientes'
import Barbearia from './pages/Painel/Barbearia'

// /admin: o dono cai na visão geral; o barbeiro, direto na agenda.
function PainelInicial() {
  return <Navigate to={getUsuario()?.papel === 'DONO' ? 'inicio' : 'agenda'} replace />
}

// Barbearia aberta ao acessar só "/" (útil no desenvolvimento). Ver .env.example
const SLUG_PADRAO = import.meta.env.VITE_DEFAULT_SLUG

// Todas as páginas de uma barbearia. Usadas em /:slug/... (endereço da plataforma)
// ou direto na raiz / (quando o site abre no domínio próprio, ex.: bardoze.com).
const paginasDaBarbearia = (
  <>
    <Route index element={<Home />} />
    <Route path="login" element={<Login />} />
    <Route path="esqueci-senha" element={<EsqueciSenha />} />
    <Route path="termos" element={<Termos />} />
    <Route path="privacidade" element={<Privacidade />} />
    <Route path="redefinir-senha" element={<RedefinirSenha />} />

    {/* Agendar e "minha conta" exigem login (qualquer papel) */}
    <Route element={<RequireAuth />}>
      <Route path="agendar" element={<Agendar />} />
      <Route path="minha-conta" element={<MinhaConta />} />
    </Route>

    {/* Painel: dono e barbeiro */}
    <Route path="admin" element={<RequireAuth papeis={['DONO', 'BARBEIRO']} />}>
      <Route element={<AdminLayout />}>
        <Route index element={<PainelInicial />} />
        <Route path="agenda" element={<Agenda />} />
        <Route path="desempenho" element={<MeuDesempenho />} />

        {/* Só o dono */}
        <Route element={<RequireAuth papeis={['DONO']} />}>
          <Route path="inicio" element={<Inicio />} />
          <Route path="servicos" element={<Servicos />} />
          <Route path="barbeiros" element={<Barbeiros />} />
          <Route path="horarios" element={<Horarios />} />
          <Route path="produtos" element={<Produtos />} />
          <Route path="promocoes" element={<Promocoes />} />
          <Route path="planos" element={<Planos />} />
          <Route path="financeiro" element={<Financeiro />} />
          <Route path="controle" element={<Controle />} />
          <Route path="clientes" element={<Clientes />} />
          <Route path="barbearia" element={<Barbearia />} />
        </Route>
      </Route>
    </Route>
  </>
)

function App() {
  return (
    <BrowserRouter>
      <ScrollToTop />
      {noDominioProprio() ? (
        // Domínio próprio: bardoze.com, bardoze.com/agendar...
        <Routes>
          <Route path="/" element={<BarbeariaLayout />}>{paginasDaBarbearia}</Route>
          <Route path="*" element={<NaoEncontrada />} />
        </Routes>
      ) : (
        // Endereço da plataforma: seusite.com/bardoze, seusite.com/bardoze/agendar...
        <Routes>
          <Route path="/" element={SLUG_PADRAO ? <Navigate to={`/${SLUG_PADRAO}`} replace /> : <NaoEncontrada />} />
          <Route path="/design-system" element={<DesignSystem />} />
          <Route path="/:slug" element={<BarbeariaLayout />}>{paginasDaBarbearia}</Route>
          <Route path="*" element={<NaoEncontrada />} />
        </Routes>
      )}
    </BrowserRouter>
  )
}

const raiz = createRoot(document.getElementById('root'))

// Aberto num domínio que não é da plataforma? Pergunta ao backend de qual barbearia ele é.
async function iniciar() {
  const host = window.location.hostname
  if (!ehHostDaPlataforma(host)) {
    try {
      const res = await api.get(`/public/plataforma/dominios/${encodeURIComponent(host)}`)
      definirSlugDoDominio(res.data.slug)
    } catch {
      raiz.render(<BrowserRouter><NaoEncontrada /></BrowserRouter>)
      return
    }
  }
  raiz.render(<StrictMode><App /></StrictMode>)
}

iniciar()
