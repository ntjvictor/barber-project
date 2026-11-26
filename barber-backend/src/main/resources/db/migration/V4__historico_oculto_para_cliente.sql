-- =====================================================================
-- V4 — O cliente pode limpar o histórico de agendamentos da "Minha conta".
-- Nada é apagado: só marca como escondido PARA O CLIENTE.
-- O dono e o barbeiro continuam vendo tudo (agenda, financeiro, comissões).
-- =====================================================================

ALTER TABLE public.agendamentos ADD COLUMN oculto_para_cliente boolean NOT NULL DEFAULT false;
