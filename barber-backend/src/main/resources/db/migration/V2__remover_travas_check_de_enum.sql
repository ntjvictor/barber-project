-- =====================================================================
-- V2 — Remove as travas CHECK de enum que o Hibernate criava sozinho
-- (antes do Flyway, quando o banco se ajustava com ddl-auto=update).
--
-- Bancos criados antes do Flyway ainda têm essas travas; o V1 não tem.
-- Aqui deixamos todos iguais. Em banco novo, nada acontece (IF EXISTS).
-- Por que tirar: a lista de valores válidos já é garantida pelo código
-- (enums do Java); a trava no banco quebrava o cadastro a cada valor novo.
-- =====================================================================

ALTER TABLE public.agendamentos DROP CONSTRAINT IF EXISTS agendamentos_status_check;
ALTER TABLE public.agendamentos DROP CONSTRAINT IF EXISTS agendamentos_forma_pagamento_check;
ALTER TABLE public.assinaturas DROP CONSTRAINT IF EXISTS assinaturas_status_check;
ALTER TABLE public.barbearias DROP CONSTRAINT IF EXISTS barbearias_paleta_check;
ALTER TABLE public.barbearias DROP CONSTRAINT IF EXISTS barbearias_plano_saas_check;
ALTER TABLE public.barbearias DROP CONSTRAINT IF EXISTS barbearias_politica_cancelamento_pago_check;
ALTER TABLE public.barbearias DROP CONSTRAINT IF EXISTS barbearias_situacao_check;
ALTER TABLE public.bloqueios DROP CONSTRAINT IF EXISTS bloqueios_tipo_check;
ALTER TABLE public.despesas DROP CONSTRAINT IF EXISTS despesas_categoria_check;
ALTER TABLE public.horarios_funcionamento DROP CONSTRAINT IF EXISTS horarios_funcionamento_dia_semana_check;
ALTER TABLE public.promocao_dias DROP CONSTRAINT IF EXISTS promocao_dias_dia_semana_check;
ALTER TABLE public.users DROP CONSTRAINT IF EXISTS users_papel_check;
