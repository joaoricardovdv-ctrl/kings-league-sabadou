-- ============================================================================
-- Kings League Sabadou — Substituição dos Atletas de Teste pela Lista Oficial
-- Execute este script no SQL Editor do Supabase para substituir os jogadores
-- fictícios da tabela public.kings_jogadores pelos 28 mensalistas oficiais +
-- 14 convidados complementares (42 vagas) e zerar as estatísticas iniciais.
-- Não altera nenhuma tabela pelada_*.
-- ============================================================================

BEGIN;

-- 1. Zera eventos de teste e prepara as rodadas/partidas para o início do torneio
DELETE FROM public.kings_eventos
WHERE league_id = 'kings_sabadou';

UPDATE public.kings_rodadas
SET published = FALSE,
    updated_at = NOW()
WHERE league_id = 'kings_sabadou';

UPDATE public.kings_partidas
SET completed = FALSE,
    updated_at = NOW()
WHERE league_id = 'kings_sabadou';

-- 2. Substitui todos os jogadores de teste na tabela kings_jogadores
DELETE FROM public.kings_jogadores
WHERE league_id = 'kings_sabadou';

INSERT INTO public.kings_jogadores (id, league_id, name, team_id, is_starter, category, jersey_number, photo_uri, claimed_by_uid) VALUES
-- Sabadou FC (5 mensalistas + 2 convidados)
('p_sab_1', 'kings_sabadou', 'Sostinho',       'team_sabadou',   TRUE,  'Mensalista', 10, NULL, NULL),
('p_sab_2', 'kings_sabadou', 'Arthur',         'team_sabadou',   TRUE,  'Mensalista', 7,  NULL, NULL),
('p_sab_3', 'kings_sabadou', 'Bruno Barbosa',  'team_sabadou',   TRUE,  'Mensalista', 9,  NULL, NULL),
('p_sab_4', 'kings_sabadou', 'Bruno Henrique', 'team_sabadou',   TRUE,  'Mensalista', 5,  NULL, NULL),
('p_sab_5', 'kings_sabadou', 'Kadu',           'team_sabadou',   TRUE,  'Mensalista', 1,  NULL, NULL),
('p_sab_6', 'kings_sabadou', 'Convidado 01',   'team_sabadou',   FALSE, 'Convidado',  11, NULL, NULL),
('p_sab_7', 'kings_sabadou', 'Convidado 02',   'team_sabadou',   FALSE, 'Convidado',  14, NULL, NULL),
-- Império Ouro (5 mensalistas + 2 convidados)
('p_imp_1', 'kings_sabadou', 'Heytor',         'team_imperio',   TRUE,  'Mensalista', 9,  NULL, NULL),
('p_imp_2', 'kings_sabadou', 'Ricardo',        'team_imperio',   TRUE,  'Mensalista', 10, NULL, NULL),
('p_imp_3', 'kings_sabadou', 'Marconi',        'team_imperio',   TRUE,  'Mensalista', 8,  NULL, NULL),
('p_imp_4', 'kings_sabadou', 'Marinho',        'team_imperio',   TRUE,  'Mensalista', 4,  NULL, NULL),
('p_imp_5', 'kings_sabadou', 'Murilo',         'team_imperio',   TRUE,  'Mensalista', 12, NULL, NULL),
('p_imp_6', 'kings_sabadou', 'Convidado 03',   'team_imperio',   FALSE, 'Convidado',  17, NULL, NULL),
('p_imp_7', 'kings_sabadou', 'Convidado 04',   'team_imperio',   FALSE, 'Convidado',  21, NULL, NULL),
-- Esmeralda Utd (5 mensalistas + 2 convidados)
('p_esm_1', 'kings_sabadou', 'Gabriel',        'team_esmeralda', TRUE,  'Mensalista', 11, NULL, NULL),
('p_esm_2', 'kings_sabadou', 'Socó',           'team_esmeralda', TRUE,  'Mensalista', 10, NULL, NULL),
('p_esm_3', 'kings_sabadou', 'Sostenes Pai',   'team_esmeralda', TRUE,  'Mensalista', 6,  NULL, NULL),
('p_esm_4', 'kings_sabadou', 'Wellington',     'team_esmeralda', TRUE,  'Mensalista', 3,  NULL, NULL),
('p_esm_5', 'kings_sabadou', 'Andrezinho',     'team_esmeralda', TRUE,  'Mensalista', 1,  NULL, NULL),
('p_esm_6', 'kings_sabadou', 'Convidado 05',   'team_esmeralda', FALSE, 'Convidado',  19, NULL, NULL),
('p_esm_7', 'kings_sabadou', 'Convidado 06',   'team_esmeralda', FALSE, 'Convidado',  23, NULL, NULL),
-- Cyber Atlântico (5 mensalistas + 2 convidados)
('p_cyb_1', 'kings_sabadou', 'Brito',          'team_cyber',     TRUE,  'Mensalista', 7,  NULL, NULL),
('p_cyb_2', 'kings_sabadou', 'Sorriso',        'team_cyber',     TRUE,  'Mensalista', 10, NULL, NULL),
('p_cyb_3', 'kings_sabadou', 'Henryque',       'team_cyber',     TRUE,  'Mensalista', 9,  NULL, NULL),
('p_cyb_4', 'kings_sabadou', 'Otavio',         'team_cyber',     TRUE,  'Mensalista', 5,  NULL, NULL),
('p_cyb_5', 'kings_sabadou', 'Raul',           'team_cyber',     TRUE,  'Mensalista', 1,  NULL, NULL),
('p_cyb_6', 'kings_sabadou', 'Convidado 07',   'team_cyber',     FALSE, 'Convidado',  15, NULL, NULL),
('p_cyb_7', 'kings_sabadou', 'Convidado 08',   'team_cyber',     FALSE, 'Convidado',  20, NULL, NULL),
-- Fúria Leões (4 mensalistas + 3 convidados)
('p_fur_1', 'kings_sabadou', 'Macaxeira',      'team_furia',     TRUE,  'Mensalista', 9,  NULL, NULL),
('p_fur_2', 'kings_sabadou', 'Pedrinho',       'team_furia',     TRUE,  'Mensalista', 10, NULL, NULL),
('p_fur_3', 'kings_sabadou', 'Poli',           'team_furia',     TRUE,  'Mensalista', 8,  NULL, NULL),
('p_fur_4', 'kings_sabadou', 'Rafael',         'team_furia',     TRUE,  'Mensalista', 4,  NULL, NULL),
('p_fur_5', 'kings_sabadou', 'Convidado 09',   'team_furia',     TRUE,  'Convidado',  1,  NULL, NULL),
('p_fur_6', 'kings_sabadou', 'Convidado 10',   'team_furia',     FALSE, 'Convidado',  18, NULL, NULL),
('p_fur_7', 'kings_sabadou', 'Convidado 11',   'team_furia',     FALSE, 'Convidado',  22, NULL, NULL),
-- Águia Laranja (4 mensalistas + 3 convidados)
('p_agu_1', 'kings_sabadou', 'Sanderson',      'team_aguia',     TRUE,  'Mensalista', 10, NULL, NULL),
('p_agu_2', 'kings_sabadou', 'Tarcisio',       'team_aguia',     TRUE,  'Mensalista', 7,  NULL, NULL),
('p_agu_3', 'kings_sabadou', 'Tony',           'team_aguia',     TRUE,  'Mensalista', 11, NULL, NULL),
('p_agu_4', 'kings_sabadou', 'Will',           'team_aguia',     TRUE,  'Mensalista', 3,  NULL, NULL),
('p_agu_5', 'kings_sabadou', 'Convidado 12',   'team_aguia',     TRUE,  'Convidado',  1,  NULL, NULL),
('p_agu_6', 'kings_sabadou', 'Convidado 13',   'team_aguia',     FALSE, 'Convidado',  16, NULL, NULL),
('p_agu_7', 'kings_sabadou', 'Convidado 14',   'team_aguia',     FALSE, 'Convidado',  25, NULL, NULL);

COMMIT;
