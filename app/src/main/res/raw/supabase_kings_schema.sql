-- ============================================================================
-- Kings League Sabadou — Schema Oficial Supabase (Isolado com prefixo kings_)
-- 100% independente das tabelas pelada_* existentes no mesmo projeto.
-- Inclui:
--   • 6 tabelas prefixadas: kings_config, kings_times, kings_jogadores,
--     kings_rodadas, kings_partidas, kings_eventos
--   • Políticas RLS liberadas para leitura/escrita apenas nas tabelas kings_*
--   • Bucket público 'kings-imagens' no Supabase Storage + políticas isoladas
--   • Views oficiais de placar e classificação (Grupos A/B + Geral + SG + Zonas)
--   • Base oficial inicial zerada: 6 times (3 Grupo A + 3 Grupo B),
--     28 mensalistas oficiais + 14 vagas/convidados complementares (42 vagas),
--     10 rodadas (1º e 2º Turno) e 30 partidas prontas para o início do torneio
-- ============================================================================

-- 1. TABELAS PRINCIPAIS (PREFIXO kings_)
-- ----------------------------------------------------------------------------

CREATE TABLE IF NOT EXISTS public.kings_config (
    id                TEXT PRIMARY KEY,
    league_name       TEXT NOT NULL DEFAULT 'Kings League Sabadou',
    season_number     INTEGER NOT NULL DEFAULT 1,
    master_code       TEXT NOT NULL DEFAULT '123456',
    custom_poster_url TEXT,
    updated_at        TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.kings_times (
    id                  TEXT PRIMARY KEY,
    league_id           TEXT NOT NULL DEFAULT 'kings_sabadou',
    name                TEXT NOT NULL,
    short_name          VARCHAR(5) NOT NULL,
    primary_color_hex   VARCHAR(9) NOT NULL DEFAULT '#132054',
    secondary_color_hex VARCHAR(9) NOT NULL DEFAULT '#E11D2E',
    crest_image_key     TEXT NOT NULL,
    group_code          CHAR(1) NOT NULL DEFAULT 'A' CHECK (group_code IN ('A', 'B')),
    created_at          TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at          TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.kings_jogadores (
    id              TEXT PRIMARY KEY,
    league_id       TEXT NOT NULL DEFAULT 'kings_sabadou',
    name            TEXT NOT NULL,
    team_id         TEXT REFERENCES public.kings_times(id) ON DELETE SET NULL,
    is_starter      BOOLEAN NOT NULL DEFAULT TRUE,
    category        TEXT NOT NULL DEFAULT 'Mensalista' CHECK (category IN ('Mensalista', 'Convidado')),
    jersey_number   INTEGER NOT NULL DEFAULT 10 CHECK (jersey_number BETWEEN 0 AND 99),
    photo_uri       TEXT,
    claimed_by_uid  TEXT,
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.kings_rodadas (
    id              TEXT PRIMARY KEY,
    league_id       TEXT NOT NULL DEFAULT 'kings_sabadou',
    round_number    INTEGER NOT NULL CHECK (round_number >= 1),
    title           TEXT NOT NULL,
    date_label      TEXT NOT NULL,
    published       BOOLEAN NOT NULL DEFAULT FALSE,
    stage           TEXT NOT NULL DEFAULT 'GROUP' CHECK (stage IN ('GROUP', 'PLAYOFF')),
    turn_number     INTEGER NOT NULL DEFAULT 1 CHECK (turn_number IN (0, 1, 2)),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE TABLE IF NOT EXISTS public.kings_partidas (
    id              TEXT PRIMARY KEY,
    league_id       TEXT NOT NULL DEFAULT 'kings_sabadou',
    round_id        TEXT NOT NULL REFERENCES public.kings_rodadas(id) ON DELETE CASCADE,
    home_team_id    TEXT NOT NULL REFERENCES public.kings_times(id) ON DELETE RESTRICT,
    away_team_id    TEXT NOT NULL REFERENCES public.kings_times(id) ON DELETE RESTRICT,
    scheduled_time  TEXT NOT NULL DEFAULT '17:00',
    completed       BOOLEAN NOT NULL DEFAULT FALSE,
    playoff_slot    TEXT CHECK (playoff_slot IN ('SF1', 'SF2', 'FINAL')),
    created_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    updated_at      TIMESTAMPTZ NOT NULL DEFAULT NOW(),
    CHECK (home_team_id <> away_team_id)
);

CREATE TABLE IF NOT EXISTS public.kings_eventos (
    id                   TEXT PRIMARY KEY,
    league_id            TEXT NOT NULL DEFAULT 'kings_sabadou',
    match_id             TEXT NOT NULL REFERENCES public.kings_partidas(id) ON DELETE CASCADE,
    team_id              TEXT NOT NULL REFERENCES public.kings_times(id) ON DELETE CASCADE,
    player_id            TEXT REFERENCES public.kings_jogadores(id) ON DELETE SET NULL,
    player_name_snapshot TEXT NOT NULL,
    assist_player_id     TEXT REFERENCES public.kings_jogadores(id) ON DELETE SET NULL,
    assist_name_snapshot TEXT,
    event_type           TEXT NOT NULL CHECK (event_type IN ('GOAL', 'PENALTY_GOAL', 'SHOOTOUT', 'YELLOW_CARD', 'RED_CARD')),
    converted            BOOLEAN NOT NULL DEFAULT TRUE,
    minute_label         TEXT NOT NULL DEFAULT '',
    created_at           TIMESTAMPTZ NOT NULL DEFAULT NOW()
);

CREATE INDEX IF NOT EXISTS idx_kings_times_group ON public.kings_times (league_id, group_code);
CREATE INDEX IF NOT EXISTS idx_kings_jogadores_team ON public.kings_jogadores (league_id, team_id);
CREATE INDEX IF NOT EXISTS idx_kings_rodadas_stage_turn ON public.kings_rodadas (league_id, stage, turn_number, round_number);
CREATE INDEX IF NOT EXISTS idx_kings_partidas_round ON public.kings_partidas (league_id, round_id);
CREATE INDEX IF NOT EXISTS idx_kings_eventos_match ON public.kings_eventos (league_id, match_id);

-- 2. POLÍTICAS RLS (ABERTAS PARA LEITURA/ESCRITA SOMENTE NAS TABELAS kings_*)
-- ----------------------------------------------------------------------------

ALTER TABLE public.kings_config    ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.kings_times     ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.kings_jogadores ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.kings_rodadas   ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.kings_partidas  ENABLE ROW LEVEL SECURITY;
ALTER TABLE public.kings_eventos   ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "kings_config_all" ON public.kings_config;
CREATE POLICY "kings_config_all" ON public.kings_config
    FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

DROP POLICY IF EXISTS "kings_times_all" ON public.kings_times;
CREATE POLICY "kings_times_all" ON public.kings_times
    FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

DROP POLICY IF EXISTS "kings_jogadores_all" ON public.kings_jogadores;
CREATE POLICY "kings_jogadores_all" ON public.kings_jogadores
    FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

DROP POLICY IF EXISTS "kings_rodadas_all" ON public.kings_rodadas;
CREATE POLICY "kings_rodadas_all" ON public.kings_rodadas
    FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

DROP POLICY IF EXISTS "kings_partidas_all" ON public.kings_partidas;
CREATE POLICY "kings_partidas_all" ON public.kings_partidas
    FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

DROP POLICY IF EXISTS "kings_eventos_all" ON public.kings_eventos;
CREATE POLICY "kings_eventos_all" ON public.kings_eventos
    FOR ALL TO anon, authenticated USING (true) WITH CHECK (true);

-- 3. BUCKET DE IMAGENS ISOLADO ('kings-imagens')
-- ----------------------------------------------------------------------------

INSERT INTO storage.buckets (id, name, public)
VALUES ('kings-imagens', 'kings-imagens', TRUE)
ON CONFLICT (id) DO UPDATE SET public = TRUE;

DROP POLICY IF EXISTS "kings_imagens_read" ON storage.objects;
CREATE POLICY "kings_imagens_read" ON storage.objects
    FOR SELECT TO anon, authenticated
    USING (bucket_id = 'kings-imagens');

DROP POLICY IF EXISTS "kings_imagens_insert" ON storage.objects;
CREATE POLICY "kings_imagens_insert" ON storage.objects
    FOR INSERT TO anon, authenticated
    WITH CHECK (bucket_id = 'kings-imagens');

DROP POLICY IF EXISTS "kings_imagens_update" ON storage.objects;
CREATE POLICY "kings_imagens_update" ON storage.objects
    FOR UPDATE TO anon, authenticated
    USING (bucket_id = 'kings-imagens')
    WITH CHECK (bucket_id = 'kings-imagens');

DROP POLICY IF EXISTS "kings_imagens_delete" ON storage.objects;
CREATE POLICY "kings_imagens_delete" ON storage.objects
    FOR DELETE TO anon, authenticated
    USING (bucket_id = 'kings-imagens');

-- 4. VIEWS OFICIAIS DE CLASSIFICAÇÃO (GRUPOS A/B + GERAL + SG + ZONAS)
-- ----------------------------------------------------------------------------

CREATE OR REPLACE VIEW public.v_kings_match_scores AS
SELECT
    m.id AS match_id,
    m.league_id,
    m.round_id,
    r.stage,
    r.turn_number,
    r.published,
    m.playoff_slot,
    m.home_team_id,
    m.away_team_id,
    COALESCE(SUM(CASE WHEN e.team_id = m.home_team_id AND e.event_type IN ('GOAL', 'PENALTY_GOAL') THEN 1 ELSE 0 END), 0) AS home_goals,
    COALESCE(SUM(CASE WHEN e.team_id = m.away_team_id AND e.event_type IN ('GOAL', 'PENALTY_GOAL') THEN 1 ELSE 0 END), 0) AS away_goals,
    COALESCE(SUM(CASE WHEN e.team_id = m.home_team_id AND e.event_type = 'SHOOTOUT' AND e.converted THEN 1 ELSE 0 END), 0) AS home_shootout,
    COALESCE(SUM(CASE WHEN e.team_id = m.away_team_id AND e.event_type = 'SHOOTOUT' AND e.converted THEN 1 ELSE 0 END), 0) AS away_shootout,
    COALESCE(SUM(CASE WHEN e.team_id = m.home_team_id AND e.event_type = 'RED_CARD' THEN 1 ELSE 0 END), 0) AS home_reds,
    COALESCE(SUM(CASE WHEN e.team_id = m.away_team_id AND e.event_type = 'RED_CARD' THEN 1 ELSE 0 END), 0) AS away_reds,
    COALESCE(SUM(CASE WHEN e.team_id = m.home_team_id AND e.event_type = 'YELLOW_CARD' THEN 1 ELSE 0 END), 0) AS home_yellows,
    COALESCE(SUM(CASE WHEN e.team_id = m.away_team_id AND e.event_type = 'YELLOW_CARD' THEN 1 ELSE 0 END), 0) AS away_yellows,
    BOOL_OR(e.event_type = 'SHOOTOUT') AS has_shootout
FROM public.kings_partidas m
JOIN public.kings_rodadas r ON r.id = m.round_id
LEFT JOIN public.kings_eventos e ON e.match_id = m.id
GROUP BY m.id, m.league_id, m.round_id, r.stage, r.turn_number, r.published, m.playoff_slot, m.home_team_id, m.away_team_id;

CREATE OR REPLACE VIEW public.v_kings_group_standings AS
WITH published_group_matches AS (
    SELECT * FROM public.v_kings_match_scores WHERE stage = 'GROUP' AND published = TRUE
),
team_match_rows AS (
    SELECT
        home_team_id AS team_id,
        home_goals AS gf,
        away_goals AS ga,
        home_reds AS reds,
        home_yellows AS yellows,
        CASE WHEN home_goals > away_goals THEN 1 ELSE 0 END AS w,
        CASE WHEN home_goals = away_goals THEN 1 ELSE 0 END AS d,
        CASE WHEN home_goals < away_goals THEN 1 ELSE 0 END AS l,
        CASE
            WHEN home_goals > away_goals THEN 3
            WHEN home_goals = away_goals AND COALESCE(has_shootout, FALSE) AND home_shootout > away_shootout THEN 2
            WHEN home_goals = away_goals THEN 1
            ELSE 0
        END AS pts
    FROM published_group_matches
    UNION ALL
    SELECT
        away_team_id AS team_id,
        away_goals AS gf,
        home_goals AS ga,
        away_reds AS reds,
        away_yellows AS yellows,
        CASE WHEN away_goals > home_goals THEN 1 ELSE 0 END AS w,
        CASE WHEN away_goals = home_goals THEN 1 ELSE 0 END AS d,
        CASE WHEN away_goals < home_goals THEN 1 ELSE 0 END AS l,
        CASE
            WHEN away_goals > home_goals THEN 3
            WHEN away_goals = home_goals AND COALESCE(has_shootout, FALSE) AND away_shootout > home_shootout THEN 2
            WHEN away_goals = home_goals THEN 1
            ELSE 0
        END AS pts
    FROM published_group_matches
),
agg AS (
    SELECT
        t.id AS team_id,
        t.name,
        t.short_name,
        t.group_code,
        COALESCE(SUM(tm.pts), 0) AS points,
        COUNT(tm.team_id) AS played,
        COALESCE(SUM(tm.w), 0) AS wins,
        COALESCE(SUM(tm.d), 0) AS draws,
        COALESCE(SUM(tm.l), 0) AS losses,
        COALESCE(SUM(tm.gf), 0) AS goals_for,
        COALESCE(SUM(tm.ga), 0) AS goals_against,
        COALESCE(SUM(tm.gf), 0) - COALESCE(SUM(tm.ga), 0) AS goal_difference,
        COALESCE(SUM(tm.reds), 0) AS red_cards,
        COALESCE(SUM(tm.yellows), 0) AS yellow_cards
    FROM public.kings_times t
    LEFT JOIN team_match_rows tm ON tm.team_id = t.id
    WHERE t.league_id = 'kings_sabadou'
    GROUP BY t.id, t.name, t.short_name, t.group_code
),
ranked AS (
    SELECT
        ROW_NUMBER() OVER (
            PARTITION BY group_code
            ORDER BY points DESC, wins DESC, goal_difference DESC, goals_for DESC, red_cards ASC, yellow_cards ASC, name ASC
        ) AS group_position,
        ROW_NUMBER() OVER (
            ORDER BY points DESC, wins DESC, goal_difference DESC, goals_for DESC, red_cards ASC, yellow_cards ASC, name ASC
        ) AS general_position,
        *
    FROM agg
)
SELECT
    *,
    CASE
        WHEN group_position <= 2 THEN 'MATA_MATA'
        ELSE 'REBAIXAMENTO'
    END AS zone_status
FROM ranked;

-- 5. BASE OFICIAL INICIAL (6 TIMES, 28 MENSALISTAS + 14 CONVIDADOS, ESTATÍSTICAS ZERADAS)
-- ----------------------------------------------------------------------------

INSERT INTO public.kings_config (id, league_name, season_number, master_code)
VALUES ('kings_sabadou', 'Kings League Sabadou', 1, '123456')
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.kings_times (id, league_id, name, short_name, primary_color_hex, secondary_color_hex, crest_image_key, group_code) VALUES
('team_sabadou',   'kings_sabadou', 'Sabadou FC',      'SAB', '#132054', '#E11D2E', 'drawable:crest_sabadou',   'A'),
('team_imperio',   'kings_sabadou', 'Império Ouro',    'IMP', '#18181B', '#D4AF37', 'drawable:crest_imperio',   'A'),
('team_esmeralda', 'kings_sabadou', 'Esmeralda Utd',   'ESM', '#065F46', '#10B981', 'drawable:crest_esmeralda', 'A'),
('team_cyber',     'kings_sabadou', 'Cyber Atlântico', 'CYB', '#4C1D95', '#06B6D4', 'drawable:crest_cyber',     'B'),
('team_furia',     'kings_sabadou', 'Fúria Leões',     'FUR', '#991B1B', '#D4AF37', 'drawable:crest_furia',     'B'),
('team_aguia',     'kings_sabadou', 'Águia Laranja',   'AGU', '#1F2937', '#F97316', 'drawable:crest_atletico',  'B')
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.kings_jogadores (id, league_id, name, team_id, is_starter, category, jersey_number) VALUES
-- Sabadou FC (5 mensalistas + 2 convidados)
('p_sab_1', 'kings_sabadou', 'Sostinho',       'team_sabadou',   TRUE,  'Mensalista', 10),
('p_sab_2', 'kings_sabadou', 'Arthur',         'team_sabadou',   TRUE,  'Mensalista', 7),
('p_sab_3', 'kings_sabadou', 'Bruno Barbosa',  'team_sabadou',   TRUE,  'Mensalista', 9),
('p_sab_4', 'kings_sabadou', 'Bruno Henrique', 'team_sabadou',   TRUE,  'Mensalista', 5),
('p_sab_5', 'kings_sabadou', 'Kadu',           'team_sabadou',   TRUE,  'Mensalista', 1),
('p_sab_6', 'kings_sabadou', 'Convidado 01',   'team_sabadou',   FALSE, 'Convidado',  11),
('p_sab_7', 'kings_sabadou', 'Convidado 02',   'team_sabadou',   FALSE, 'Convidado',  14),
-- Império Ouro (5 mensalistas + 2 convidados)
('p_imp_1', 'kings_sabadou', 'Heytor',         'team_imperio',   TRUE,  'Mensalista', 9),
('p_imp_2', 'kings_sabadou', 'Ricardo',        'team_imperio',   TRUE,  'Mensalista', 10),
('p_imp_3', 'kings_sabadou', 'Marconi',        'team_imperio',   TRUE,  'Mensalista', 8),
('p_imp_4', 'kings_sabadou', 'Marinho',        'team_imperio',   TRUE,  'Mensalista', 4),
('p_imp_5', 'kings_sabadou', 'Murilo',         'team_imperio',   TRUE,  'Mensalista', 12),
('p_imp_6', 'kings_sabadou', 'Convidado 03',   'team_imperio',   FALSE, 'Convidado',  17),
('p_imp_7', 'kings_sabadou', 'Convidado 04',   'team_imperio',   FALSE, 'Convidado',  21),
-- Esmeralda Utd (5 mensalistas + 2 convidados)
('p_esm_1', 'kings_sabadou', 'Gabriel',        'team_esmeralda', TRUE,  'Mensalista', 11),
('p_esm_2', 'kings_sabadou', 'Socó',           'team_esmeralda', TRUE,  'Mensalista', 10),
('p_esm_3', 'kings_sabadou', 'Sostenes Pai',   'team_esmeralda', TRUE,  'Mensalista', 6),
('p_esm_4', 'kings_sabadou', 'Wellington',     'team_esmeralda', TRUE,  'Mensalista', 3),
('p_esm_5', 'kings_sabadou', 'Andrezinho',     'team_esmeralda', TRUE,  'Mensalista', 1),
('p_esm_6', 'kings_sabadou', 'Convidado 05',   'team_esmeralda', FALSE, 'Convidado',  19),
('p_esm_7', 'kings_sabadou', 'Convidado 06',   'team_esmeralda', FALSE, 'Convidado',  23),
-- Cyber Atlântico (5 mensalistas + 2 convidados)
('p_cyb_1', 'kings_sabadou', 'Brito',          'team_cyber',     TRUE,  'Mensalista', 7),
('p_cyb_2', 'kings_sabadou', 'Sorriso',        'team_cyber',     TRUE,  'Mensalista', 10),
('p_cyb_3', 'kings_sabadou', 'Henryque',       'team_cyber',     TRUE,  'Mensalista', 9),
('p_cyb_4', 'kings_sabadou', 'Otavio',         'team_cyber',     TRUE,  'Mensalista', 5),
('p_cyb_5', 'kings_sabadou', 'Raul',           'team_cyber',     TRUE,  'Mensalista', 1),
('p_cyb_6', 'kings_sabadou', 'Convidado 07',   'team_cyber',     FALSE, 'Convidado',  15),
('p_cyb_7', 'kings_sabadou', 'Convidado 08',   'team_cyber',     FALSE, 'Convidado',  20),
-- Fúria Leões (4 mensalistas + 3 convidados)
('p_fur_1', 'kings_sabadou', 'Macaxeira',      'team_furia',     TRUE,  'Mensalista', 9),
('p_fur_2', 'kings_sabadou', 'Pedrinho',       'team_furia',     TRUE,  'Mensalista', 10),
('p_fur_3', 'kings_sabadou', 'Poli',           'team_furia',     TRUE,  'Mensalista', 8),
('p_fur_4', 'kings_sabadou', 'Rafael',         'team_furia',     TRUE,  'Mensalista', 4),
('p_fur_5', 'kings_sabadou', 'Convidado 09',   'team_furia',     TRUE,  'Convidado',  1),
('p_fur_6', 'kings_sabadou', 'Convidado 10',   'team_furia',     FALSE, 'Convidado',  18),
('p_fur_7', 'kings_sabadou', 'Convidado 11',   'team_furia',     FALSE, 'Convidado',  22),
-- Águia Laranja (4 mensalistas + 3 convidados)
('p_agu_1', 'kings_sabadou', 'Sanderson',      'team_aguia',     TRUE,  'Mensalista', 10),
('p_agu_2', 'kings_sabadou', 'Tarcisio',       'team_aguia',     TRUE,  'Mensalista', 7),
('p_agu_3', 'kings_sabadou', 'Tony',           'team_aguia',     TRUE,  'Mensalista', 11),
('p_agu_4', 'kings_sabadou', 'Will',           'team_aguia',     TRUE,  'Mensalista', 3),
('p_agu_5', 'kings_sabadou', 'Convidado 12',   'team_aguia',     TRUE,  'Convidado',  1),
('p_agu_6', 'kings_sabadou', 'Convidado 13',   'team_aguia',     FALSE, 'Convidado',  16),
('p_agu_7', 'kings_sabadou', 'Convidado 14',   'team_aguia',     FALSE, 'Convidado',  25)
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.kings_rodadas (id, league_id, round_number, title, date_label, published, stage, turn_number) VALUES
('round_1',  'kings_sabadou', 1,  '1ª Rodada · 1º Turno',  'Data a definir', FALSE, 'GROUP', 1),
('round_2',  'kings_sabadou', 2,  '2ª Rodada · 1º Turno',  'Data a definir', FALSE, 'GROUP', 1),
('round_3',  'kings_sabadou', 3,  '3ª Rodada · 1º Turno',  'Data a definir', FALSE, 'GROUP', 1),
('round_4',  'kings_sabadou', 4,  '4ª Rodada · 1º Turno',  'Data a definir', FALSE, 'GROUP', 1),
('round_5',  'kings_sabadou', 5,  '5ª Rodada · 1º Turno',  'Data a definir', FALSE, 'GROUP', 1),
('round_6',  'kings_sabadou', 6,  '6ª Rodada · 2º Turno',  'Data a definir', FALSE, 'GROUP', 2),
('round_7',  'kings_sabadou', 7,  '7ª Rodada · 2º Turno',  'Data a definir', FALSE, 'GROUP', 2),
('round_8',  'kings_sabadou', 8,  '8ª Rodada · 2º Turno',  'Data a definir', FALSE, 'GROUP', 2),
('round_9',  'kings_sabadou', 9,  '9ª Rodada · 2º Turno',  'Data a definir', FALSE, 'GROUP', 2),
('round_10', 'kings_sabadou', 10, '10ª Rodada · 2º Turno', 'Data a definir', FALSE, 'GROUP', 2)
ON CONFLICT (id) DO NOTHING;

INSERT INTO public.kings_partidas (id, league_id, round_id, home_team_id, away_team_id, scheduled_time, completed, playoff_slot) VALUES
-- 1º Turno
('match_1',  'kings_sabadou', 'round_1',  'team_sabadou',   'team_aguia',     '16:00', FALSE, NULL),
('match_2',  'kings_sabadou', 'round_1',  'team_furia',     'team_imperio',   '17:10', FALSE, NULL),
('match_3',  'kings_sabadou', 'round_1',  'team_esmeralda', 'team_cyber',     '18:20', FALSE, NULL),
('match_4',  'kings_sabadou', 'round_2',  'team_furia',     'team_sabadou',   '16:00', FALSE, NULL),
('match_5',  'kings_sabadou', 'round_2',  'team_aguia',     'team_cyber',     '17:10', FALSE, NULL),
('match_6',  'kings_sabadou', 'round_2',  'team_esmeralda', 'team_imperio',   '18:20', FALSE, NULL),
('match_7',  'kings_sabadou', 'round_3',  'team_sabadou',   'team_cyber',     '16:00', FALSE, NULL),
('match_8',  'kings_sabadou', 'round_3',  'team_esmeralda', 'team_furia',     '17:10', FALSE, NULL),
('match_9',  'kings_sabadou', 'round_3',  'team_aguia',     'team_imperio',   '18:20', FALSE, NULL),
('match_10', 'kings_sabadou', 'round_4',  'team_esmeralda', 'team_sabadou',   '16:00', FALSE, NULL),
('match_11', 'kings_sabadou', 'round_4',  'team_cyber',     'team_imperio',   '17:10', FALSE, NULL),
('match_12', 'kings_sabadou', 'round_4',  'team_aguia',     'team_furia',     '18:20', FALSE, NULL),
('match_13', 'kings_sabadou', 'round_5',  'team_sabadou',   'team_imperio',   '16:00', FALSE, NULL),
('match_14', 'kings_sabadou', 'round_5',  'team_aguia',     'team_esmeralda', '17:10', FALSE, NULL),
('match_15', 'kings_sabadou', 'round_5',  'team_cyber',     'team_furia',     '18:20', FALSE, NULL),
-- 2º Turno (mandos invertidos)
('match_16', 'kings_sabadou', 'round_6',  'team_aguia',     'team_sabadou',   '16:00', FALSE, NULL),
('match_17', 'kings_sabadou', 'round_6',  'team_imperio',   'team_furia',     '17:10', FALSE, NULL),
('match_18', 'kings_sabadou', 'round_6',  'team_cyber',     'team_esmeralda', '18:20', FALSE, NULL),
('match_19', 'kings_sabadou', 'round_7',  'team_sabadou',   'team_furia',     '16:00', FALSE, NULL),
('match_20', 'kings_sabadou', 'round_7',  'team_cyber',     'team_aguia',     '17:10', FALSE, NULL),
('match_21', 'kings_sabadou', 'round_7',  'team_imperio',   'team_esmeralda', '18:20', FALSE, NULL),
('match_22', 'kings_sabadou', 'round_8',  'team_cyber',     'team_sabadou',   '16:00', FALSE, NULL),
('match_23', 'kings_sabadou', 'round_8',  'team_furia',     'team_esmeralda', '17:10', FALSE, NULL),
('match_24', 'kings_sabadou', 'round_8',  'team_imperio',   'team_aguia',     '18:20', FALSE, NULL),
('match_25', 'kings_sabadou', 'round_9',  'team_sabadou',   'team_esmeralda', '16:00', FALSE, NULL),
('match_26', 'kings_sabadou', 'round_9',  'team_imperio',   'team_cyber',     '17:10', FALSE, NULL),
('match_27', 'kings_sabadou', 'round_9',  'team_furia',     'team_aguia',     '18:20', FALSE, NULL),
('match_28', 'kings_sabadou', 'round_10', 'team_imperio',   'team_sabadou',   '16:00', FALSE, NULL),
('match_29', 'kings_sabadou', 'round_10', 'team_esmeralda', 'team_aguia',     '17:10', FALSE, NULL),
('match_30', 'kings_sabadou', 'round_10', 'team_furia',     'team_cyber',     '18:20', FALSE, NULL)
ON CONFLICT (id) DO NOTHING;
