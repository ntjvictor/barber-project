import { StrictMode } from 'react'
import { createRoot } from 'react-dom/client'
import { BrowserRouter, Routes, Route } from 'react-router-dom'

import Home from './pages/Home'
import Login from './pages/Login'
import Scheduling from './pages/Scheduling'
import ClientesPage from './pages/Clientes/ClientesPage'
import FuncionariosPage from './pages/Funcionarios/FuncionariosPage'
import ProdutosPage from './pages/Produtos'
import ConfiguracoesPage from './pages/ConfigAdmin'
import AgendamentosPage from './pages/AgendamentoClientes'

createRoot(document.getElementById('root')).render(
  <StrictMode>
    <BrowserRouter>
      <Routes>
        <Route path="/" element={<Home />} />
        <Route path="/login" element={<Login />} />
        <Route path="/schedulingadmin" element={<Scheduling />} />
        <Route path="/clientesadmin" element={<ClientesPage />} />
        <Route path="/funcionariosadmin" element={<FuncionariosPage />} />
        <Route path="/produtosadmin" element={<ProdutosPage />} />
        <Route path="/configadmin" element={<ConfiguracoesPage />} />
        <Route path="/agendamentos" element={<AgendamentosPage />} />
      </Routes>
    </BrowserRouter>
  </StrictMode>
)