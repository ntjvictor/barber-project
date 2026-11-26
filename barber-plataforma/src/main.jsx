import { StrictMode } from "react";
import { createRoot } from "react-dom/client";
import { BrowserRouter, Routes, Route, Navigate } from "react-router-dom";

import "@fontsource/bodoni-moda/400.css";
import "@fontsource/bodoni-moda/500.css";
import "@fontsource/bodoni-moda/500-italic.css";
import "@fontsource-variable/manrope";
import "./styles/global.css";

import Cadastro from "./pages/Cadastro";
import Termos from "./pages/Termos";
import Login from "./pages/Login";
import Painel from "./pages/Painel";
import { getToken } from "./services/api";

/** Só deixa entrar no painel quem tem sessão de super admin (o backend confere de verdade). */
function SoAdmin({ children }) {
  return getToken() ? children : <Navigate to="/admin/login" replace />;
}

createRoot(document.getElementById("root")).render(
  <StrictMode>
    <BrowserRouter>
      <Routes>
        {/* Público: a barbearia se cadastra aqui */}
        <Route path="/" element={<Cadastro />} />
        <Route path="/termos" element={<Termos />} />

        {/* Você (dono do SaaS) */}
        <Route path="/admin/login" element={<Login />} />
        <Route path="/admin" element={<SoAdmin><Painel /></SoAdmin>} />

        <Route path="*" element={<Navigate to="/" replace />} />
      </Routes>
    </BrowserRouter>
  </StrictMode>
);
