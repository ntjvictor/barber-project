import { defineConfig } from 'vite'
import react from '@vitejs/plugin-react'

// App da PLATAFORMA (cadastro das barbearias + painel do dono do SaaS).
// Roda na porta 5174 para não brigar com o site das barbearias (5173).
export default defineConfig({
  plugins: [react()],
  server: { port: 5174, strictPort: true },
})
