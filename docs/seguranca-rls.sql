-- =====================================================================================================
-- Segurança: bloqueia o acesso às tabelas pela API REST pública do Supabase (PostgREST / chaves anon e
-- authenticated). Rode no SQL Editor do Supabase. É idempotente.
--
-- POR QUE
--   Todo projeto Supabase expõe o schema public em https://<ref>.supabase.co/rest/v1. Sem RLS, quem tiver
--   a chave anon (ela é pública por definição) lê e altera as tabelas, inclusive login.password (hash BCrypt)
--   e os dados dos pacientes. Este sistema NÃO usa essa API: o backend Spring conecta direto no Postgres
--   como o dono das tabelas (usuário postgres), e o dono não é afetado por RLS (não usamos FORCE).
--
-- O QUE FAZ
--   1. Ativa RLS em todas as tabelas do sistema, SEM policies: anon e authenticated ficam sem acesso.
--   2. Revoga os privilégios de anon/authenticated nessas tabelas e nas sequências (defesa em profundidade).
--   3. Faz o mesmo para tabelas que o Hibernate (ddl-auto=update) criar no futuro.
-- =====================================================================================================

-- 0. Diagnóstico (rode antes e depois): rowsecurity deve ficar true em todas
SELECT tablename, rowsecurity
FROM pg_tables
WHERE schemaname = 'public'
ORDER BY tablename;

BEGIN;

-- 1. RLS ligado, sem nenhuma policy (nega tudo a quem não é dono)
ALTER TABLE IF EXISTS public.login       ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.patient     ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.dentist     ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.consultorio ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.consulta    ENABLE ROW LEVEL SECURITY;
ALTER TABLE IF EXISTS public.convite     ENABLE ROW LEVEL SECURITY;

-- 2. Sem privilégios para os papéis da API pública
REVOKE ALL ON ALL TABLES    IN SCHEMA public FROM anon, authenticated;
REVOKE ALL ON ALL SEQUENCES IN SCHEMA public FROM anon, authenticated;

-- 3. Tabelas e sequências criadas depois pelo backend (usuário postgres) também nascem sem acesso público
ALTER DEFAULT PRIVILEGES FOR ROLE postgres IN SCHEMA public REVOKE ALL ON TABLES    FROM anon, authenticated;
ALTER DEFAULT PRIVILEGES FOR ROLE postgres IN SCHEMA public REVOKE ALL ON SEQUENCES FROM anon, authenticated;

COMMIT;

-- Se surgir uma tabela nova, ative o RLS nela também (o Security Advisor do Supabase aponta as que faltam):
--   ALTER TABLE public.<tabela> ENABLE ROW LEVEL SECURITY;
