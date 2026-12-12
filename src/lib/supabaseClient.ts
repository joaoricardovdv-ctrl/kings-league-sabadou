import {
  GroupCode,
  LEAGUE_ID,
  LeagueConfig,
  Match,
  MatchEvent,
  MatchEventType,
  Player,
  PlayerCategory,
  PlayoffSlot,
  Round,
  RoundStage,
  Team,
  TournamentRawState,
} from '../types/tournament';
import { createSeedState } from '../data/seedData';

const DEFAULT_SUPABASE_URL = 'https://ucphycdgulafgytapssh.supabase.co';
const DEFAULT_SUPABASE_KEY = 'sb_publishable_wIj0pNxyQWXKVTa-nFg9EQ_shI_HTaj';

const SUPABASE_URL = (
  import.meta.env.VITE_SUPABASE_URL?.trim() || DEFAULT_SUPABASE_URL
).replace(/\/+$/, '');

const SUPABASE_KEY = (
  import.meta.env.VITE_SUPABASE_PUBLISHABLE_KEY?.trim() || DEFAULT_SUPABASE_KEY
);

export const KINGS_TABLES = {
  CONFIG: 'kings_config',
  TEAMS: 'kings_times',
  PLAYERS: 'kings_jogadores',
  ROUNDS: 'kings_rodadas',
  MATCHES: 'kings_partidas',
  EVENTS: 'kings_eventos',
} as const;

export const STORAGE_BUCKET = 'kings-imagens';

const ALLOWED_TABLES = new Set<string>(Object.values(KINGS_TABLES));

export class SupabaseTablesMissingError extends Error {
  constructor() {
    super('Tabelas kings_* não encontradas no Supabase.');
  }
}

function buildRestUrl(
  table: string,
  eqFilters?: Record<string, string>,
  orderBy?: string,
  includeSelect = false
): string {
  if (!ALLOWED_TABLES.has(table)) {
    throw new Error(`Tabela bloqueada fora do escopo kings_*: ${table}`);
  }
  const url = new URL(`${SUPABASE_URL}/rest/v1/${table}`);
  if (includeSelect) {
    url.searchParams.set('select', '*');
  }
  if (eqFilters) {
    for (const [col, val] of Object.entries(eqFilters)) {
      url.searchParams.set(col, `eq.${val}`);
    }
  }
  if (orderBy) {
    url.searchParams.set('order', orderBy);
  }
  return url.toString();
}

function baseHeaders(extra?: Record<string, string>): HeadersInit {
  return {
    apikey: SUPABASE_KEY,
    Authorization: `Bearer ${SUPABASE_KEY}`,
    Accept: 'application/json',
    ...extra,
  };
}

async function checkResponse(res: Response): Promise<string> {
  const text = await res.text();
  if (res.ok) return text;
  const isMissing =
    res.status === 404 ||
    /42P01|PGRST205|Could not find the table|does not exist/i.test(text);
  if (isMissing) {
    throw new SupabaseTablesMissingError();
  }
  throw new Error(`Erro Supabase HTTP ${res.status}: ${text.slice(0, 180)}`);
}

async function selectTable<T>(
  table: string,
  eqFilters?: Record<string, string>,
  orderBy?: string
): Promise<T[]> {
  const res = await fetch(buildRestUrl(table, eqFilters, orderBy, true), {
    method: 'GET',
    headers: baseHeaders(),
  });
  const raw = await checkResponse(res);
  return raw ? (JSON.parse(raw) as T[]) : [];
}

export async function upsertRows(table: string, rows: Record<string, unknown>[]): Promise<void> {
  if (rows.length === 0) return;
  const res = await fetch(buildRestUrl(table), {
    method: 'POST',
    headers: baseHeaders({
      'Content-Type': 'application/json',
      Prefer: 'resolution=merge-duplicates,return=minimal',
    }),
    body: JSON.stringify(rows),
  });
  await checkResponse(res);
}

export async function upsertRow(table: string, row: Record<string, unknown>): Promise<void> {
  const res = await fetch(buildRestUrl(table), {
    method: 'POST',
    headers: baseHeaders({
      'Content-Type': 'application/json',
      Prefer: 'resolution=merge-duplicates,return=minimal',
    }),
    body: JSON.stringify(row),
  });
  await checkResponse(res);
}

export async function patchRows(
  table: string,
  eqFilters: Record<string, string>,
  payload: Record<string, unknown>
): Promise<void> {
  if (Object.keys(eqFilters).length === 0) {
    throw new Error('Filtros obrigatórios para atualização segura.');
  }
  const res = await fetch(buildRestUrl(table, eqFilters), {
    method: 'PATCH',
    headers: baseHeaders({
      'Content-Type': 'application/json',
      Prefer: 'return=minimal',
    }),
    body: JSON.stringify(payload),
  });
  await checkResponse(res);
}

export async function deleteRows(
  table: string,
  eqFilters: Record<string, string>
): Promise<void> {
  if (Object.keys(eqFilters).length === 0) {
    throw new Error('Filtros obrigatórios para exclusão segura.');
  }
  const res = await fetch(buildRestUrl(table, eqFilters), {
    method: 'DELETE',
    headers: baseHeaders({
      Prefer: 'return=minimal',
    }),
  });
  await checkResponse(res);
}

export async function uploadImageToKingsBucket(
  folder: 'crests' | 'players' | 'poster',
  file: File
): Promise<string> {
  if (file.size <= 0 || file.size > 8 * 1024 * 1024) {
    throw new Error('Imagem inválida ou maior que 8 MB.');
  }
  const ext = (file.name.split('.').pop() || 'jpg').toLowerCase().replace(/[^a-z0-9]/g, '') || 'jpg';
  const safePath = `${folder}/${Date.now()}_${Math.random().toString(36).slice(2, 8)}.${ext}`;
  const uploadUrl = `${SUPABASE_URL}/storage/v1/object/${STORAGE_BUCKET}/${safePath}`;

  const res = await fetch(uploadUrl, {
    method: 'POST',
    headers: baseHeaders({
      'Content-Type': file.type || 'image/jpeg',
      'x-upsert': 'true',
    }),
    body: file,
  });
  await checkResponse(res);
  return `${SUPABASE_URL}/storage/v1/object/public/${STORAGE_BUCKET}/${safePath}`;
}

// --- Row mappers (1:1 with kings_* SQL schema) ---

interface DbConfigRow {
  id: string;
  league_name?: string;
  season_number?: number;
  master_code?: string;
  custom_poster_url?: string | null;
}

interface DbTeamRow {
  id: string;
  league_id?: string;
  name: string;
  short_name?: string;
  primary_color_hex?: string;
  secondary_color_hex?: string;
  crest_image_key?: string;
  group_code?: string;
}

interface DbPlayerRow {
  id: string;
  league_id?: string;
  name: string;
  team_id?: string | null;
  is_starter?: boolean;
  category?: string;
  jersey_number?: number;
  photo_uri?: string | null;
  claimed_by_uid?: string | null;
}

interface DbRoundRow {
  id: string;
  league_id?: string;
  round_number?: number;
  title?: string;
  date_label?: string;
  published?: boolean;
  stage?: string;
  turn_number?: number;
}

interface DbMatchRow {
  id: string;
  league_id?: string;
  round_id: string;
  home_team_id: string;
  away_team_id: string;
  scheduled_time?: string;
  completed?: boolean;
  playoff_slot?: string | null;
}

interface DbEventRow {
  id: string;
  league_id?: string;
  match_id: string;
  team_id: string;
  player_id?: string | null;
  player_name_snapshot?: string;
  assist_player_id?: string | null;
  assist_name_snapshot?: string | null;
  event_type?: string;
  converted?: boolean;
  minute_label?: string;
}

export function teamToDb(t: Team): Record<string, unknown> {
  return {
    id: t.id,
    league_id: t.leagueId,
    name: t.name,
    short_name: t.shortName,
    primary_color_hex: t.primaryColorHex,
    secondary_color_hex: t.secondaryColorHex,
    crest_image_key: t.crestImageKey,
    group_code: t.groupCode,
  };
}

export function playerToDb(p: Player): Record<string, unknown> {
  return {
    id: p.id,
    league_id: p.leagueId,
    name: p.name,
    team_id: p.teamId,
    is_starter: p.isStarter,
    category: p.category,
    jersey_number: p.jerseyNumber,
    photo_uri: p.photoUri,
    claimed_by_uid: p.claimedByUid,
  };
}

export function roundToDb(r: Round): Record<string, unknown> {
  return {
    id: r.id,
    league_id: r.leagueId,
    round_number: r.roundNumber,
    title: r.title,
    date_label: r.dateLabel,
    published: r.published,
    stage: r.stage,
    turn_number: r.turnNumber,
  };
}

export function matchToDb(m: Match): Record<string, unknown> {
  return {
    id: m.id,
    league_id: m.leagueId,
    round_id: m.roundId,
    home_team_id: m.homeTeamId,
    away_team_id: m.awayTeamId,
    scheduled_time: m.scheduledTime,
    completed: m.completed,
    playoff_slot: m.playoffSlot,
  };
}

export function eventToDb(e: MatchEvent): Record<string, unknown> {
  return {
    id: e.id,
    league_id: e.leagueId,
    match_id: e.matchId,
    team_id: e.teamId,
    player_id: e.playerId,
    player_name_snapshot: e.playerNameSnapshot,
    assist_player_id: e.assistPlayerId,
    assist_name_snapshot: e.assistNameSnapshot,
    event_type: e.eventType,
    converted: e.converted,
    minute_label: e.minuteLabel,
  };
}

function cleanRoundTitle(raw: string): string {
  return raw.replace(/\s*\(Ida\)/gi, '').replace(/\s*\(Volta\)/gi, '').trim();
}

export async function fetchTournamentFromSupabase(): Promise<TournamentRawState> {
  const [configRows, teamRows, playerRows, roundRows, matchRows, eventRows] = await Promise.all([
    selectTable<DbConfigRow>(KINGS_TABLES.CONFIG, { id: LEAGUE_ID }),
    selectTable<DbTeamRow>(KINGS_TABLES.TEAMS, { league_id: LEAGUE_ID }),
    selectTable<DbPlayerRow>(KINGS_TABLES.PLAYERS, { league_id: LEAGUE_ID }),
    selectTable<DbRoundRow>(KINGS_TABLES.ROUNDS, { league_id: LEAGUE_ID }, 'round_number.asc'),
    selectTable<DbMatchRow>(KINGS_TABLES.MATCHES, { league_id: LEAGUE_ID }),
    selectTable<DbEventRow>(KINGS_TABLES.EVENTS, { league_id: LEAGUE_ID }),
  ]);

  if (teamRows.length === 0) {
    const seed = createSeedState();
    await upsertRow(KINGS_TABLES.CONFIG, {
      id: seed.config.id,
      league_name: seed.config.leagueName,
      season_number: seed.config.seasonNumber,
      master_code: seed.config.masterCode,
      custom_poster_url: seed.config.customPosterUrl,
    });
    await upsertRows(KINGS_TABLES.TEAMS, seed.teams.map(teamToDb));
    await upsertRows(KINGS_TABLES.PLAYERS, seed.players.map(playerToDb));
    await upsertRows(KINGS_TABLES.ROUNDS, seed.rounds.map(roundToDb));
    await upsertRows(KINGS_TABLES.MATCHES, seed.matches.map(matchToDb));
    return seed;
  }

  const cfg = configRows[0];
  const config: LeagueConfig = {
    id: cfg?.id || LEAGUE_ID,
    leagueName: cfg?.league_name || 'Kings League Sabadou',
    seasonNumber: Math.max(1, Number(cfg?.season_number ?? 1)),
    masterCode: cfg?.master_code?.trim() || '123456',
    customPosterUrl: cfg?.custom_poster_url ?? null,
  };

  const teams: Team[] = teamRows.map((r) => ({
    id: r.id,
    leagueId: r.league_id || LEAGUE_ID,
    name: r.name,
    shortName: r.short_name || r.name.slice(0, 3).toUpperCase(),
    primaryColorHex: r.primary_color_hex || '#132054',
    secondaryColorHex: r.secondary_color_hex || '#E11D2E',
    crestImageKey: r.crest_image_key || 'drawable:crest_sabadou',
    groupCode: (r.group_code?.toUpperCase() === 'B' ? 'B' : 'A') as GroupCode,
  }));

  const players: Player[] = playerRows.map((r) => ({
    id: r.id,
    leagueId: r.league_id || LEAGUE_ID,
    name: r.name,
    teamId: r.team_id ?? null,
    isStarter: r.is_starter ?? true,
    category: (r.category === 'Convidado' ? 'Convidado' : 'Mensalista') as PlayerCategory,
    jerseyNumber: Number(r.jersey_number ?? 10),
    photoUri: r.photo_uri ?? null,
    claimedByUid: r.claimed_by_uid ?? null,
  }));

  const rounds: Round[] = roundRows.map((r, idx) => ({
    id: r.id,
    leagueId: r.league_id || LEAGUE_ID,
    roundNumber: Number(r.round_number ?? idx + 1),
    title: cleanRoundTitle(r.title || `${idx + 1}ª Rodada`),
    dateLabel: r.date_label || 'Data a definir',
    published: Boolean(r.published),
    stage: (r.stage === 'PLAYOFF' ? 'PLAYOFF' : 'GROUP') as RoundStage,
    turnNumber: Number(r.turn_number ?? 1),
  }));

  const matches: Match[] = matchRows.map((r) => ({
    id: r.id,
    leagueId: r.league_id || LEAGUE_ID,
    roundId: r.round_id,
    homeTeamId: r.home_team_id,
    awayTeamId: r.away_team_id,
    scheduledTime: r.scheduled_time || '17:00',
    completed: Boolean(r.completed),
    playoffSlot:
      r.playoff_slot === 'SF1' || r.playoff_slot === 'SF2' || r.playoff_slot === 'FINAL'
        ? (r.playoff_slot as PlayoffSlot)
        : null,
  }));

  const validTypes = new Set<MatchEventType>([
    'GOAL',
    'PENALTY_GOAL',
    'SHOOTOUT',
    'YELLOW_CARD',
    'RED_CARD',
  ]);
  const events: MatchEvent[] = eventRows.map((r) => ({
    id: r.id,
    leagueId: r.league_id || LEAGUE_ID,
    matchId: r.match_id,
    teamId: r.team_id,
    playerId: r.player_id ?? null,
    playerNameSnapshot: r.player_name_snapshot || 'Atleta',
    assistPlayerId: r.assist_player_id ?? null,
    assistNameSnapshot: r.assist_name_snapshot ?? null,
    eventType: validTypes.has(r.event_type as MatchEventType)
      ? (r.event_type as MatchEventType)
      : 'GOAL',
    converted: r.converted ?? true,
    minuteLabel: r.minute_label || '',
  }));

  return { config, teams, players, rounds, matches, events };
}
