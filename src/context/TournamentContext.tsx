import React, { createContext, useCallback, useContext, useEffect, useMemo, useRef, useState } from 'react';
import {
  GroupCode,
  LEAGUE_ID,
  Match,
  MatchEvent,
  MatchEventType,
  Player,
  PlayerCategory,
  Round,
  RoundStage,
  RoundWithMatches,
  SessionState,
  SupabaseSyncStatus,
  Team,
  ThemePreference,
  TournamentRawState,
  TournamentSnapshot,
} from '../types/tournament';
import { buildTournamentSnapshot } from '../lib/calculator';
import {
  KINGS_TABLES,
  SupabaseTablesMissingError,
  deleteRows,
  eventToDb,
  fetchTournamentFromSupabase,
  matchToDb,
  patchRows,
  playerToDb,
  roundToDb,
  teamToDb,
  uploadImageToKingsBucket,
  upsertRow,
  upsertRows,
} from '../lib/supabaseClient';
import {
  loadCachedTournament,
  loadDirectorLockout,
  loadSession,
  saveCachedTournament,
  saveDirectorLockout,
  saveSession,
} from '../lib/storage';
import { ThemeTokens, applyThemeCssVars, resolveThemeTokens } from '../lib/theme';

export interface ToastMessage {
  id: number;
  text: string;
  tone: 'info' | 'success' | 'error';
}

interface TournamentContextValue {
  raw: TournamentRawState;
  snapshot: TournamentSnapshot;
  session: SessionState;
  themeTokens: ThemeTokens;
  syncStatus: SupabaseSyncStatus;
  syncNote: string;
  lockoutRemainingSeconds: number;
  toast: ToastMessage | null;
  dismissToast: () => void;
  showToast: (text: string, tone?: ToastMessage['tone']) => void;
  refreshFromSupabase: () => Promise<void>;
  loginAsPlayer: (playerId: string) => void;
  attemptDirectorLogin: (password: string) => { ok: boolean; error?: string };
  logout: () => void;
  setThemePreference: (pref: ThemePreference) => void;
  // Team mutations
  saveTeam: (params: {
    existingId: string | null;
    name: string;
    shortName: string;
    primaryColorHex: string;
    secondaryColorHex: string;
    crestImageKey: string;
    groupCode: GroupCode;
  }) => Promise<void>;
  deleteTeam: (teamId: string) => Promise<void>;
  assignTeamGroup: (teamId: string, groupCode: GroupCode) => Promise<void>;
  randomizeTeamGroups: () => Promise<void>;
  // Player mutations
  savePlayer: (params: {
    existingId: string | null;
    name: string;
    teamId: string | null;
    isStarter: boolean;
    category: PlayerCategory;
    jerseyNumber: number;
    photoUri: string | null;
  }) => Promise<void>;
  deletePlayer: (playerId: string) => Promise<void>;
  replacePlayerInSlot: (params: {
    oldPlayer: Player;
    newName: string;
    newCategory: PlayerCategory;
    newPhotoUri: string | null;
    newJerseyNumber: number;
  }) => Promise<void>;
  // Round & Match mutations
  createRound: (title: string, dateLabel: string, stage: RoundStage, turnNumber: number) => Promise<string>;
  updateRoundDate: (roundId: string, dateLabel: string) => Promise<void>;
  addMatch: (roundId: string, homeTeamId: string, awayTeamId: string, scheduledTime: string) => Promise<void>;
  deleteMatch: (matchId: string) => Promise<void>;
  registerMatchEvent: (params: {
    match: Match;
    teamId: string;
    player: Player;
    assistPlayer: Player | null;
    eventType: MatchEventType;
    converted: boolean;
    minuteLabel: string;
  }) => Promise<void>;
  deleteMatchEvent: (eventId: string) => Promise<void>;
  publishRound: (rwm: RoundWithMatches) => Promise<void>;
  reopenRound: (rwm: RoundWithMatches) => Promise<void>;
  generatePlayoffSemifinals: () => Promise<void>;
  generatePlayoffFinal: () => Promise<void>;
  // Config & Media
  uploadMedia: (folder: 'crests' | 'players' | 'poster', file: File) => Promise<string>;
  updateCustomPoster: (url: string | null) => Promise<void>;
  changeMasterPassword: (currentPwd: string, newPwd: string) => Promise<{ ok: boolean; message: string }>;
  resetFullSeason: (password: string, confirmWord: string) => Promise<{ ok: boolean; message: string }>;
}

const TournamentContext = createContext<TournamentContextValue | null>(null);

function makeId(prefix: string): string {
  return `${prefix}_${Math.random().toString(36).slice(2, 10)}`;
}

export const TournamentProvider: React.FC<{ children: React.ReactNode }> = ({ children }) => {
  const [raw, setRaw] = useState<TournamentRawState>(() => loadCachedTournament());
  const [session, setSession] = useState<SessionState>(() => loadSession());
  const [syncStatus, setSyncStatus] = useState<SupabaseSyncStatus>('SYNCING');
  const [syncNote, setSyncNote] = useState('Sincronizando com Supabase...');
  const [toast, setToast] = useState<ToastMessage | null>(null);
  const [lockoutRemainingSeconds, setLockoutRemainingSeconds] = useState<number>(() => {
    const lock = loadDirectorLockout();
    const diff = Math.ceil((lock.lockedUntilMs - Date.now()) / 1000);
    return diff > 0 ? diff : 0;
  });

  const rawRef = useRef(raw);
  rawRef.current = raw;

  const toastTimerRef = useRef<number | null>(null);
  const showToast = useCallback((text: string, tone: ToastMessage['tone'] = 'info') => {
    if (toastTimerRef.current) window.clearTimeout(toastTimerRef.current);
    setToast({ id: Date.now(), text, tone });
    toastTimerRef.current = window.setTimeout(() => setToast(null), 3400);
  }, []);

  const dismissToast = useCallback(() => setToast(null), []);

  const updateRaw = useCallback((updater: (prev: TournamentRawState) => TournamentRawState) => {
    setRaw((prev) => {
      const next = updater(prev);
      saveCachedTournament(next);
      return next;
    });
  }, []);

  // Countdown lockout timer
  useEffect(() => {
    if (lockoutRemainingSeconds <= 0) return;
    const id = window.setInterval(() => {
      const lock = loadDirectorLockout();
      const diff = Math.ceil((lock.lockedUntilMs - Date.now()) / 1000);
      setLockoutRemainingSeconds(diff > 0 ? diff : 0);
    }, 1000);
    return () => window.clearInterval(id);
  }, [lockoutRemainingSeconds]);

  const refreshFromSupabase = useCallback(async () => {
    setSyncStatus('SYNCING');
    try {
      const remote = await fetchTournamentFromSupabase();
      setRaw(remote);
      saveCachedTournament(remote);
      setSyncStatus('CONNECTED');
      setSyncNote('Conectado ao Supabase (tabelas kings_*)');
    } catch (err) {
      if (err instanceof SupabaseTablesMissingError) {
        setSyncStatus('TABLES_MISSING');
        setSyncNote('Tabelas kings_* não encontradas no Supabase. Modo local ativo.');
      } else {
        setSyncStatus('OFFLINE_FALLBACK');
        setSyncNote('Modo offline ativo. Dados em cache disponíveis.');
      }
    }
  }, []);

  useEffect(() => {
    void refreshFromSupabase();
  }, [refreshFromSupabase]);

  const snapshot = useMemo(
    () => buildTournamentSnapshot(raw.teams, raw.players, raw.rounds, raw.matches, raw.events),
    [raw.teams, raw.players, raw.rounds, raw.matches, raw.events]
  );

  const loggedPlayer = useMemo(
    () => (session.playerId ? raw.players.find((p) => p.id === session.playerId) ?? null : null),
    [raw.players, session.playerId]
  );

  const playerTeam = useMemo(
    () => (loggedPlayer?.teamId ? raw.teams.find((t) => t.id === loggedPlayer.teamId) ?? null : null),
    [raw.teams, loggedPlayer]
  );

  const themeTokens = useMemo(
    () => resolveThemeTokens(session.themePreference, playerTeam, session.role === 'PLAYER'),
    [session.themePreference, playerTeam, session.role]
  );

  useEffect(() => {
    applyThemeCssVars(themeTokens);
  }, [themeTokens]);

  const loginAsPlayer = useCallback(
    (playerId: string) => {
      const target = rawRef.current.players.find((p) => p.id === playerId);
      if (!target) {
        showToast('Atleta não encontrado.', 'error');
        return;
      }
      const next: SessionState = {
        role: 'PLAYER',
        playerId: target.id,
        themePreference:
          session.themePreference === 'CLASSIC_KINGS' && target.teamId
            ? 'CLUB_CHAMELEON'
            : session.themePreference,
      };
      setSession(next);
      saveSession(next);
      showToast(`Bem-vindo, ${target.name}!`, 'success');
    },
    [session.themePreference, showToast]
  );

  const attemptDirectorLogin = useCallback(
    (password: string): { ok: boolean; error?: string } => {
      const lock = loadDirectorLockout();
      const now = Date.now();
      if (lock.lockedUntilMs > now) {
        const secs = Math.ceil((lock.lockedUntilMs - now) / 1000);
        setLockoutRemainingSeconds(secs);
        return { ok: false, error: `Acesso bloqueado. Aguarde ${secs}s para tentar novamente.` };
      }

      const expected = rawRef.current.config.masterCode.trim() || '123456';
      if (password.trim() === expected) {
        saveDirectorLockout({ failedAttempts: 0, lockedUntilMs: 0 });
        setLockoutRemainingSeconds(0);
        const next: SessionState = {
          role: 'DIRECTOR',
          playerId: null,
          themePreference:
            session.themePreference === 'CLUB_CHAMELEON'
              ? 'CLASSIC_KINGS'
              : session.themePreference,
        };
        setSession(next);
        saveSession(next);
        showToast('Modo Diretoria ativado.', 'success');
        return { ok: true };
      }

      const nextFails = lock.failedAttempts + 1;
      if (nextFails >= 5) {
        const until = now + 60_000;
        saveDirectorLockout({ failedAttempts: 0, lockedUntilMs: until });
        setLockoutRemainingSeconds(60);
        return { ok: false, error: '5 tentativas incorretas. Bloqueado por 60 segundos.' };
      }
      saveDirectorLockout({ failedAttempts: nextFails, lockedUntilMs: 0 });
      return { ok: false, error: `Senha incorreta. Restam ${5 - nextFails} tentativas.` };
    },
    [session.themePreference, showToast]
  );

  const logout = useCallback(() => {
    const next: SessionState = {
      role: null,
      playerId: null,
      themePreference:
        session.themePreference === 'CLUB_CHAMELEON' ? 'CLASSIC_KINGS' : session.themePreference,
    };
    setSession(next);
    saveSession(next);
  }, [session.themePreference]);

  const setThemePreference = useCallback((pref: ThemePreference) => {
    setSession((prev) => {
      const next = { ...prev, themePreference: pref };
      saveSession(next);
      return next;
    });
  }, []);

  const syncOrWarn = useCallback(
    async (task: () => Promise<void>, successMsg?: string) => {
      try {
        await task();
        setSyncStatus('CONNECTED');
        if (successMsg) showToast(successMsg, 'success');
      } catch (err) {
        const msg = err instanceof Error ? err.message : 'Erro ao sincronizar com Supabase.';
        showToast(`Salvo localmente (nuvem indisponível: ${msg})`, 'error');
      }
    },
    [showToast]
  );

  const saveTeam: TournamentContextValue['saveTeam'] = useCallback(
    async ({ existingId, name, shortName, primaryColorHex, secondaryColorHex, crestImageKey, groupCode }) => {
      const cleanName = name.trim().slice(0, 60);
      if (!cleanName) throw new Error('Nome do clube obrigatório.');
      const cleanShort = (shortName.trim().toUpperCase().slice(0, 5) || cleanName.slice(0, 3).toUpperCase());
      const team: Team = {
        id: existingId || makeId('team'),
        leagueId: LEAGUE_ID,
        name: cleanName,
        shortName: cleanShort,
        primaryColorHex: primaryColorHex || '#132054',
        secondaryColorHex: secondaryColorHex || '#D4AF37',
        crestImageKey: crestImageKey || 'drawable:crest_sabadou',
        groupCode: groupCode === 'B' ? 'B' : 'A',
      };
      updateRaw((prev) => ({
        ...prev,
        teams: existingId
          ? prev.teams.map((t) => (t.id === existingId ? team : t))
          : [...prev.teams, team],
      }));
      await syncOrWarn(() => upsertRow(KINGS_TABLES.TEAMS, teamToDb(team)), 'Clube salvo!');
    },
    [syncOrWarn, updateRaw]
  );

  const deleteTeam = useCallback(
    async (teamId: string) => {
      updateRaw((prev) => {
        const removedMatchIds = new Set(
          prev.matches.filter((m) => m.homeTeamId === teamId || m.awayTeamId === teamId).map((m) => m.id)
        );
        return {
          ...prev,
          teams: prev.teams.filter((t) => t.id !== teamId),
          players: prev.players.map((p) => (p.teamId === teamId ? { ...p, teamId: null } : p)),
          matches: prev.matches.filter((m) => !removedMatchIds.has(m.id)),
          events: prev.events.filter((e) => !removedMatchIds.has(e.matchId)),
        };
      });
      await syncOrWarn(async () => {
        await patchRows(KINGS_TABLES.PLAYERS, { team_id: teamId }, { team_id: null });
        await deleteRows(KINGS_TABLES.TEAMS, { id: teamId });
      }, 'Clube removido.');
    },
    [syncOrWarn, updateRaw]
  );

  const assignTeamGroup = useCallback(
    async (teamId: string, groupCode: GroupCode) => {
      updateRaw((prev) => ({
        ...prev,
        teams: prev.teams.map((t) => (t.id === teamId ? { ...t, groupCode } : t)),
      }));
      await syncOrWarn(
        () => patchRows(KINGS_TABLES.TEAMS, { id: teamId }, { group_code: groupCode }),
        `Clube movido para o Grupo ${groupCode}.`
      );
    },
    [syncOrWarn, updateRaw]
  );

  const randomizeTeamGroups = useCallback(async () => {
    const shuffled = [...rawRef.current.teams].sort(() => Math.random() - 0.5);
    const half = Math.ceil(shuffled.length / 2);
    const updated: Team[] = shuffled.map((t, idx) => ({
      ...t,
      groupCode: idx < half ? 'A' : 'B',
    }));
    updateRaw((prev) => ({ ...prev, teams: updated }));
    await syncOrWarn(
      () => upsertRows(KINGS_TABLES.TEAMS, updated.map(teamToDb)),
      'Grupos A e B sorteados!'
    );
  }, [syncOrWarn, updateRaw]);

  const savePlayer: TournamentContextValue['savePlayer'] = useCallback(
    async ({ existingId, name, teamId, isStarter, category, jerseyNumber, photoUri }) => {
      const cleanName = name.trim().slice(0, 60);
      if (!cleanName) throw new Error('Nome do atleta obrigatório.');
      const existing = existingId ? rawRef.current.players.find((p) => p.id === existingId) : null;
      const player: Player = {
        id: existingId || makeId('player'),
        leagueId: LEAGUE_ID,
        name: cleanName,
        teamId: teamId || null,
        isStarter,
        category,
        jerseyNumber: Math.max(0, Math.min(99, Math.round(jerseyNumber))),
        photoUri: photoUri || null,
        claimedByUid: existing?.claimedByUid ?? null,
      };
      updateRaw((prev) => ({
        ...prev,
        players: existingId
          ? prev.players.map((p) => (p.id === existingId ? player : p))
          : [...prev.players, player],
      }));
      await syncOrWarn(() => upsertRow(KINGS_TABLES.PLAYERS, playerToDb(player)), 'Atleta salvo!');
    },
    [syncOrWarn, updateRaw]
  );

  const deletePlayer = useCallback(
    async (playerId: string) => {
      updateRaw((prev) => ({
        ...prev,
        players: prev.players.filter((p) => p.id !== playerId),
      }));
      await syncOrWarn(() => deleteRows(KINGS_TABLES.PLAYERS, { id: playerId }), 'Atleta removido.');
    },
    [syncOrWarn, updateRaw]
  );

  const replacePlayerInSlot: TournamentContextValue['replacePlayerInSlot'] = useCallback(
    async ({ oldPlayer, newName, newCategory, newPhotoUri, newJerseyNumber }) => {
      const cleanName = newName.trim().slice(0, 60);
      if (!cleanName) throw new Error('Informe o nome do novo atleta.');
      const updatedPlayer: Player = {
        ...oldPlayer,
        name: cleanName,
        category: newCategory,
        photoUri: newPhotoUri || null,
        jerseyNumber: Math.max(0, Math.min(99, Math.round(newJerseyNumber))),
        claimedByUid: null,
      };
      updateRaw((prev) => ({
        ...prev,
        players: prev.players.map((p) => (p.id === oldPlayer.id ? updatedPlayer : p)),
        // Detach old player IDs on historical events so team goals remain intact while new athlete starts at 0
        events: prev.events.map((e) => ({
          ...e,
          playerId: e.playerId === oldPlayer.id ? null : e.playerId,
          assistPlayerId: e.assistPlayerId === oldPlayer.id ? null : e.assistPlayerId,
        })),
      }));
      await syncOrWarn(async () => {
        await patchRows(KINGS_TABLES.EVENTS, { player_id: oldPlayer.id }, { player_id: null });
        await patchRows(KINGS_TABLES.EVENTS, { assist_player_id: oldPlayer.id }, { assist_player_id: null });
        await upsertRow(KINGS_TABLES.PLAYERS, playerToDb(updatedPlayer));
      }, `${cleanName} assumiu a vaga com estatísticas zeradas!`);
    },
    [syncOrWarn, updateRaw]
  );

  const createRound = useCallback(
    async (title: string, dateLabel: string, stage: RoundStage, turnNumber: number): Promise<string> => {
      const maxNum = rawRef.current.rounds.reduce((acc, r) => Math.max(acc, r.roundNumber), 0);
      const nextNum = maxNum + 1;
      const cleanTurn = stage === 'PLAYOFF' ? 0 : turnNumber === 2 ? 2 : 1;
      const cleanTitle =
        title.trim() ||
        (stage === 'PLAYOFF' ? 'Mata-Mata' : `${nextNum}ª Rodada · ${cleanTurn}º Turno`);
      const cleanDate = dateLabel.trim() || 'Data a definir';
      const round: Round = {
        id: makeId('round'),
        leagueId: LEAGUE_ID,
        roundNumber: nextNum,
        title: cleanTitle,
        dateLabel: cleanDate,
        published: false,
        stage,
        turnNumber: cleanTurn,
      };
      updateRaw((prev) => ({ ...prev, rounds: [...prev.rounds, round] }));
      await syncOrWarn(() => upsertRow(KINGS_TABLES.ROUNDS, roundToDb(round)), 'Rodada criada!');
      return round.id;
    },
    [syncOrWarn, updateRaw]
  );

  const updateRoundDate = useCallback(
    async (roundId: string, dateLabel: string) => {
      const cleanDate = dateLabel.trim().slice(0, 40) || 'Data a definir';
      updateRaw((prev) => ({
        ...prev,
        rounds: prev.rounds.map((r) => (r.id === roundId ? { ...r, dateLabel: cleanDate } : r)),
      }));
      await syncOrWarn(
        () => patchRows(KINGS_TABLES.ROUNDS, { id: roundId }, { date_label: cleanDate }),
        'Data da rodada atualizada!'
      );
    },
    [syncOrWarn, updateRaw]
  );

  const addMatch = useCallback(
    async (roundId: string, homeTeamId: string, awayTeamId: string, scheduledTime: string) => {
      if (homeTeamId === awayTeamId) {
        showToast('Selecione dois clubes diferentes.', 'error');
        return;
      }
      const match: Match = {
        id: makeId('match'),
        leagueId: LEAGUE_ID,
        roundId,
        homeTeamId,
        awayTeamId,
        scheduledTime: scheduledTime.trim() || '17:00',
        completed: false,
        playoffSlot: null,
      };
      updateRaw((prev) => ({ ...prev, matches: [...prev.matches, match] }));
      await syncOrWarn(() => upsertRow(KINGS_TABLES.MATCHES, matchToDb(match)), 'Confronto adicionado!');
    },
    [showToast, syncOrWarn, updateRaw]
  );

  const deleteMatch = useCallback(
    async (matchId: string) => {
      updateRaw((prev) => ({
        ...prev,
        matches: prev.matches.filter((m) => m.id !== matchId),
        events: prev.events.filter((e) => e.matchId !== matchId),
      }));
      await syncOrWarn(() => deleteRows(KINGS_TABLES.MATCHES, { id: matchId }), 'Confronto removido.');
    },
    [syncOrWarn, updateRaw]
  );

  const registerMatchEvent: TournamentContextValue['registerMatchEvent'] = useCallback(
    async ({ match, teamId, player, assistPlayer, eventType, converted, minuteLabel }) => {
      const event: MatchEvent = {
        id: makeId('ev'),
        leagueId: LEAGUE_ID,
        matchId: match.id,
        teamId,
        playerId: player.id,
        playerNameSnapshot: player.name,
        assistPlayerId: assistPlayer?.id ?? null,
        assistNameSnapshot: assistPlayer?.name ?? null,
        eventType,
        converted,
        minuteLabel: minuteLabel.trim(),
      };
      updateRaw((prev) => ({ ...prev, events: [...prev.events, event] }));
      await syncOrWarn(() => upsertRow(KINGS_TABLES.EVENTS, eventToDb(event)));
    },
    [syncOrWarn, updateRaw]
  );

  const deleteMatchEvent = useCallback(
    async (eventId: string) => {
      updateRaw((prev) => ({ ...prev, events: prev.events.filter((e) => e.id !== eventId) }));
      await syncOrWarn(() => deleteRows(KINGS_TABLES.EVENTS, { id: eventId }));
    },
    [syncOrWarn, updateRaw]
  );

  const publishRound = useCallback(
    async (rwm: RoundWithMatches) => {
      const matchIds = new Set(rwm.matches.map((m) => m.match.id));
      updateRaw((prev) => ({
        ...prev,
        rounds: prev.rounds.map((r) => (r.id === rwm.round.id ? { ...r, published: true } : r)),
        matches: prev.matches.map((m) => (matchIds.has(m.id) ? { ...m, completed: true } : m)),
      }));
      await syncOrWarn(async () => {
        await patchRows(KINGS_TABLES.ROUNDS, { id: rwm.round.id }, { published: true });
        await patchRows(KINGS_TABLES.MATCHES, { round_id: rwm.round.id }, { completed: true });
      }, `${rwm.round.title} publicada na tabela oficial!`);
    },
    [syncOrWarn, updateRaw]
  );

  const reopenRound = useCallback(
    async (rwm: RoundWithMatches) => {
      const matchIds = new Set(rwm.matches.map((m) => m.match.id));
      updateRaw((prev) => ({
        ...prev,
        rounds: prev.rounds.map((r) => (r.id === rwm.round.id ? { ...r, published: false } : r)),
        matches: prev.matches.map((m) => (matchIds.has(m.id) ? { ...m, completed: false } : m)),
      }));
      await syncOrWarn(async () => {
        await patchRows(KINGS_TABLES.ROUNDS, { id: rwm.round.id }, { published: false });
        await patchRows(KINGS_TABLES.MATCHES, { round_id: rwm.round.id }, { completed: false });
      }, `${rwm.round.title} reaberta para edição.`);
    },
    [syncOrWarn, updateRaw]
  );

  const generatePlayoffSemifinals = useCallback(async () => {
    const snap = buildTournamentSnapshot(
      rawRef.current.teams,
      rawRef.current.players,
      rawRef.current.rounds,
      rawRef.current.matches,
      rawRef.current.events
    );
    if (snap.playoffBracket.semi1.matchDetails || snap.playoffBracket.semi2.matchDetails) {
      showToast('As Semifinais já foram geradas.', 'error');
      return;
    }
    const a1 = snap.groupAStandings[0]?.team;
    const a2 = snap.groupAStandings[1]?.team;
    const b1 = snap.groupBStandings[0]?.team;
    const b2 = snap.groupBStandings[1]?.team;
    if (!a1 || !a2 || !b1 || !b2) {
      showToast('São necessários ao menos 2 times em cada grupo.', 'error');
      return;
    }
    const maxNum = rawRef.current.rounds.reduce((acc, r) => Math.max(acc, r.roundNumber), 0);
    const sfRound: Round = {
      id: makeId('round_sf'),
      leagueId: LEAGUE_ID,
      roundNumber: maxNum + 1,
      title: 'Semifinais · Mata-Mata',
      dateLabel: 'Data a definir',
      published: false,
      stage: 'PLAYOFF',
      turnNumber: 0,
    };
    const sf1: Match = {
      id: makeId('match_sf1'),
      leagueId: LEAGUE_ID,
      roundId: sfRound.id,
      homeTeamId: a1.id,
      awayTeamId: b2.id,
      scheduledTime: '16:30',
      completed: false,
      playoffSlot: 'SF1',
    };
    const sf2: Match = {
      id: makeId('match_sf2'),
      leagueId: LEAGUE_ID,
      roundId: sfRound.id,
      homeTeamId: b1.id,
      awayTeamId: a2.id,
      scheduledTime: '17:45',
      completed: false,
      playoffSlot: 'SF2',
    };
    updateRaw((prev) => ({
      ...prev,
      rounds: [...prev.rounds, sfRound],
      matches: [...prev.matches, sf1, sf2],
    }));
    await syncOrWarn(async () => {
      await upsertRow(KINGS_TABLES.ROUNDS, roundToDb(sfRound));
      await upsertRows(KINGS_TABLES.MATCHES, [matchToDb(sf1), matchToDb(sf2)]);
    }, 'Semifinais geradas!');
  }, [showToast, syncOrWarn, updateRaw]);

  const generatePlayoffFinal = useCallback(async () => {
    const snap = buildTournamentSnapshot(
      rawRef.current.teams,
      rawRef.current.players,
      rawRef.current.rounds,
      rawRef.current.matches,
      rawRef.current.events
    );
    if (snap.playoffBracket.finalMatch.matchDetails) {
      showToast('A Grande Final já foi gerada.', 'error');
      return;
    }
    const w1 = snap.playoffBracket.semi1.winnerTeam;
    const w2 = snap.playoffBracket.semi2.winnerTeam;
    if (!w1 || !w2) {
      showToast('Publique as duas Semifinais com vencedor definido primeiro.', 'error');
      return;
    }
    const maxNum = rawRef.current.rounds.reduce((acc, r) => Math.max(acc, r.roundNumber), 0);
    const finalRound: Round = {
      id: makeId('round_final'),
      leagueId: LEAGUE_ID,
      roundNumber: maxNum + 1,
      title: 'Grande Final · Mata-Mata',
      dateLabel: 'Data a definir',
      published: false,
      stage: 'PLAYOFF',
      turnNumber: 0,
    };
    const finalMatch: Match = {
      id: makeId('match_final'),
      leagueId: LEAGUE_ID,
      roundId: finalRound.id,
      homeTeamId: w1.id,
      awayTeamId: w2.id,
      scheduledTime: '19:00',
      completed: false,
      playoffSlot: 'FINAL',
    };
    updateRaw((prev) => ({
      ...prev,
      rounds: [...prev.rounds, finalRound],
      matches: [...prev.matches, finalMatch],
    }));
    await syncOrWarn(async () => {
      await upsertRow(KINGS_TABLES.ROUNDS, roundToDb(finalRound));
      await upsertRow(KINGS_TABLES.MATCHES, matchToDb(finalMatch));
    }, 'Grande Final gerada!');
  }, [showToast, syncOrWarn, updateRaw]);

  const uploadMedia = useCallback(async (folder: 'crests' | 'players' | 'poster', file: File) => {
    const url = await uploadImageToKingsBucket(folder, file);
    showToast('Imagem enviada ao Supabase!', 'success');
    return url;
  }, [showToast]);

  const updateCustomPoster = useCallback(
    async (url: string | null) => {
      updateRaw((prev) => ({ ...prev, config: { ...prev.config, customPosterUrl: url } }));
      await syncOrWarn(
        () => patchRows(KINGS_TABLES.CONFIG, { id: LEAGUE_ID }, { custom_poster_url: url }),
        url ? 'Arte oficial atualizada!' : 'Arte padrão restaurada.'
      );
    },
    [syncOrWarn, updateRaw]
  );

  const changeMasterPassword = useCallback(
    async (currentPwd: string, newPwd: string): Promise<{ ok: boolean; message: string }> => {
      const expected = rawRef.current.config.masterCode.trim() || '123456';
      if (currentPwd.trim() !== expected) {
        return { ok: false, message: 'Senha atual incorreta.' };
      }
      const cleanNew = newPwd.trim();
      if (!/^\d{4,12}$/.test(cleanNew)) {
        return { ok: false, message: 'A nova senha deve ter entre 4 e 12 dígitos numéricos.' };
      }
      updateRaw((prev) => ({ ...prev, config: { ...prev.config, masterCode: cleanNew } }));
      await syncOrWarn(
        () => patchRows(KINGS_TABLES.CONFIG, { id: LEAGUE_ID }, { master_code: cleanNew }),
        'Senha da diretoria alterada!'
      );
      return { ok: true, message: 'Senha alterada com sucesso.' };
    },
    [syncOrWarn, updateRaw]
  );

  const resetFullSeason = useCallback(
    async (password: string, confirmWord: string): Promise<{ ok: boolean; message: string }> => {
      const expected = rawRef.current.config.masterCode.trim() || '123456';
      if (password.trim() !== expected) {
        return { ok: false, message: 'Senha da diretoria incorreta.' };
      }
      if (confirmWord.trim().toUpperCase() !== 'REINICIAR') {
        return { ok: false, message: 'Digite exatamente a palavra REINICIAR para confirmar.' };
      }
      const nextSeason = rawRef.current.config.seasonNumber + 1;
      updateRaw((prev) => ({
        ...prev,
        config: { ...prev.config, seasonNumber: nextSeason },
        players: prev.players.map((p) => ({ ...p, teamId: null, claimedByUid: null })),
        rounds: [],
        matches: [],
        events: [],
      }));
      await syncOrWarn(async () => {
        await deleteRows(KINGS_TABLES.EVENTS, { league_id: LEAGUE_ID });
        await deleteRows(KINGS_TABLES.MATCHES, { league_id: LEAGUE_ID });
        await deleteRows(KINGS_TABLES.ROUNDS, { league_id: LEAGUE_ID });
        await patchRows(KINGS_TABLES.PLAYERS, { league_id: LEAGUE_ID }, { team_id: null, claimed_by_uid: null });
        await patchRows(KINGS_TABLES.CONFIG, { id: LEAGUE_ID }, { season_number: nextSeason });
      }, `Temporada ${nextSeason} iniciada com tudo zerado!`);
      return { ok: true, message: `Temporada ${nextSeason} iniciada!` };
    },
    [syncOrWarn, updateRaw]
  );

  const value: TournamentContextValue = {
    raw,
    snapshot,
    session,
    themeTokens,
    syncStatus,
    syncNote,
    lockoutRemainingSeconds,
    toast,
    dismissToast,
    showToast,
    refreshFromSupabase,
    loginAsPlayer,
    attemptDirectorLogin,
    logout,
    setThemePreference,
    saveTeam,
    deleteTeam,
    assignTeamGroup,
    randomizeTeamGroups,
    savePlayer,
    deletePlayer,
    replacePlayerInSlot,
    createRound,
    updateRoundDate,
    addMatch,
    deleteMatch,
    registerMatchEvent,
    deleteMatchEvent,
    publishRound,
    reopenRound,
    generatePlayoffSemifinals,
    generatePlayoffFinal,
    uploadMedia,
    updateCustomPoster,
    changeMasterPassword,
    resetFullSeason,
  };

  return <TournamentContext.Provider value={value}>{children}</TournamentContext.Provider>;
};

export function useTournament(): TournamentContextValue {
  const ctx = useContext(TournamentContext);
  if (!ctx) throw new Error('useTournament must be used inside TournamentProvider');
  return ctx;
}
