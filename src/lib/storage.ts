import { SessionState, ThemePreference, TournamentRawState } from '../types/tournament';
import { createSeedState } from '../data/seedData';

const SESSION_KEY = 'kings_sabadou_session_v1';
const CACHE_KEY = 'kings_sabadou_cache_v3';
const LOCKOUT_KEY = 'kings_sabadou_director_lock_v1';

export interface DirectorLockoutState {
  failedAttempts: number;
  lockedUntilMs: number;
}

export function loadSession(): SessionState {
  try {
    const raw = localStorage.getItem(SESSION_KEY);
    if (!raw) {
      return { role: null, playerId: null, themePreference: 'CLASSIC_KINGS' };
    }
    const parsed = JSON.parse(raw) as Partial<SessionState>;
    const validThemes: ThemePreference[] = ['CLASSIC_KINGS', 'CLUB_CHAMELEON', 'DARK', 'LIGHT'];
    return {
      role: parsed.role === 'PLAYER' || parsed.role === 'DIRECTOR' ? parsed.role : null,
      playerId: typeof parsed.playerId === 'string' ? parsed.playerId : null,
      themePreference: validThemes.includes(parsed.themePreference as ThemePreference)
        ? (parsed.themePreference as ThemePreference)
        : 'CLASSIC_KINGS',
    };
  } catch {
    return { role: null, playerId: null, themePreference: 'CLASSIC_KINGS' };
  }
}

export function saveSession(session: SessionState): void {
  try {
    localStorage.setItem(SESSION_KEY, JSON.stringify(session));
  } catch {
    // ignore quota errors
  }
}

export function loadCachedTournament(): TournamentRawState {
  try {
    const raw = localStorage.getItem(CACHE_KEY);
    if (!raw) return createSeedState();
    const parsed = JSON.parse(raw) as TournamentRawState;
    if (!Array.isArray(parsed.teams) || parsed.teams.length === 0) {
      return createSeedState();
    }
    return parsed;
  } catch {
    return createSeedState();
  }
}

export function saveCachedTournament(state: TournamentRawState): void {
  try {
    localStorage.setItem(CACHE_KEY, JSON.stringify(state));
  } catch {
    // ignore quota errors
  }
}

export function loadDirectorLockout(): DirectorLockoutState {
  try {
    const raw = localStorage.getItem(LOCKOUT_KEY);
    if (!raw) return { failedAttempts: 0, lockedUntilMs: 0 };
    const parsed = JSON.parse(raw) as Partial<DirectorLockoutState>;
    return {
      failedAttempts: Number(parsed.failedAttempts ?? 0),
      lockedUntilMs: Number(parsed.lockedUntilMs ?? 0),
    };
  } catch {
    return { failedAttempts: 0, lockedUntilMs: 0 };
  }
}

export function saveDirectorLockout(lock: DirectorLockoutState): void {
  try {
    localStorage.setItem(LOCKOUT_KEY, JSON.stringify(lock));
  } catch {
    // ignore
  }
}
