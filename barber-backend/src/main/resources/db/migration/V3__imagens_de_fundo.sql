-- =====================================================================
-- V3 — Imagens de fundo escolhidas pelo dono (Painel → Barbearia):
--   imagem_topo_url : fundo do topo da Home
--   imagem_login_url: fundo do lado escuro da tela de login
-- Vazias = o site usa as imagens padrão.
-- =====================================================================

ALTER TABLE public.barbearias ADD COLUMN imagem_topo_url character varying(300);
ALTER TABLE public.barbearias ADD COLUMN imagem_login_url character varying(300);
