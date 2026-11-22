import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Routes, Route, Navigate } from 'react-router-dom'

import './styles/global.css'

import BarbeariaLayout from './components/BarbeariaLayout'
import RequireAuth from './components/RequireAuth'

import Home from './pages/Home'
import Login from './pages/Login'
import EsqueciSenha from './pages/Senha/EsqueciSenha'
import RedefinirSenha from './pages/Senha/RedefinirSenha'
import Scheduling from './pages/Scheduling'
import ClientesPage from './pages/Clientes/ClientesPage'
import FuncionariosPage from './pages/Funcionarios/FuncionariosPage'
import ProdutosPage from './pages/Produtos'
import ConfiguracoesPage from './pages/ConfigAdmin'
import AgendamentosPage from './pages/AgendamentoClientes'
import DesignSystem from './pages/DesignSystem'
import NaoEncontrada from './pages/NaoEncontrada'

// Barbearia aberta ao acessar só "/" (útil no desenvolvimento). Ver .env.example
const SLUG_PADRAO = import.meta.env.VITE_DEFAULT_SLUG

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <BrowserRouter>
      <Routes>
        <Route path="/" element={SLUG_PADRAO ? <Navigate to={`/${SLUG_PADRAO}`} replace /> : <NaoEncontrada />} />
        <Route path="/design-system" element={<DesignSystem />} />

        {/* Tudo de uma barbearia fica em /:slug — ex.: /barberclube, /barberclube/login */}
        <Route path="/:slug" element={<BarbeariaLayout />}>
          <Route index element={<Home />} />
          <Route path="login" element={<Login />} />
          <Route path="esqueci-senha" element={<EsqueciSenha />} />
          <Route path="redefinir-senha" element={<RedefinirSenha />} />
          <Route path="agendamentos" element={<AgendamentosPage />} />

          {/* Painel: só dono e barbeiro */}
          <Route path="admin" element={<RequireAuth papeis={['DONO', 'BARBEIRO']} />}>
            <Route index element={<Navigate to="agenda" replace />} />
            <Route path="agenda" element={<Scheduling />} />

            {/* Só o dono */}
            <Route element={<RequireAuth papeis={['DONO']} />}>
              <Route path="clientes" element={<ClientesPage />} />
              <Route path="funcionarios" element={<FuncionariosPage />} />
              <Route path="produtos" element={<ProdutosPage />} />
              <Route path="configuracoes" element={<ConfiguracoesPage />} />
            </Route>
          </Route>
        </Route>

        <Route path="*" element={<NaoEncontrada />} />
      </Routes>
    </BrowserRouter>
  </StrictMode>
)
