export const LEAGUE_ID = 'kings_sabadou';

export type GroupCode = 'A' | 'B';
export type PlayerCategory = 'Mensalista' | 'Convidado';
export type RoundStage = 'GROUP' | 'PLAYOFF';
export type PlayoffSlot = 'SF1' | 'SF2' | 'FINAL';
export type MatchEventType =
  | 'GOAL'
  | 'PENALTY_GOAL'
  | 'SHOOTOUT'
  | 'YELLOW_CARD'
  | 'RED_CARD';

export type ThemePreference =
  | 'CLASSIC_KINGS'
  | 'CLUB_CHAMELEON'
  | 'DARK'
  | 'LIGHT';

export type UserRole = 'PLAYER' | 'DIRECTOR';

export type TabId =
  | 'home'
  | 'teams'
  | 'players'
  | 'rounds'
  | 'scorers'
  | 'assists'
  | 'profile'
  | 'settings';

export type SupabaseSyncStatus =
  | 'SYNCING'
  | 'CONNECTED'
  | 'TABLES_MISSING'
  | 'OFFLINE_FALLBACK';

export interface LeagueConfig {
  id: string;
  leagueName: string;
  seasonNumber: number;
  masterCode: string;
  customPosterUrl: string | null;
}

export interface Team {
  id: string;
  leagueId: string;
  name: string;
  shortName: string;
  primaryColorHex: string;
  secondaryColorHex: string;
  crestImageKey: string;
  groupCode: GroupCode;
}

export interface Player {
  id: string;
  leagueId: string;
  name: string;
  teamId: string | null;
  isStarter: boolean;
  category: PlayerCategory;
  jerseyNumber: number;
  photoUri: string | null;
  claimedByUid: string | null;
}

export interface Round {
  id: string;
  leagueId: string;
  roundNumber: number;
  title: string;
  dateLabel: string;
  published: boolean;
  stage: RoundStage;
  turnNumber: number; // 1 = 1º Turno, 2 = 2º Turno, 0 = Mata-Mata
}

export interface Match {
  id: string;
  leagueId: string;
  roundId: string;
  homeTeamId: string;
  awayTeamId: string;
  scheduledTime: string;
  completed: boolean;
  playoffSlot: PlayoffSlot | null;
}

export interface MatchEvent {
  id: string;
  leagueId: string;
  matchId: string;
  teamId: string;
  playerId: string | null;
  playerNameSnapshot: string;
  assistPlayerId: string | null;
  assistNameSnapshot: string | null;
  eventType: MatchEventType;
  converted: boolean;
  minuteLabel: string;
}

export interface TournamentRawState {
  config: LeagueConfig;
  teams: Team[];
  players: Player[];
  rounds: Round[];
  matches: Match[];
  events: MatchEvent[];
}

export interface TeamStanding {
  position: number;
  team: Team;
  points: number;
  played: number;
  wins: number;
  draws: number;
  losses: number;
  goalsFor: number;
  goalsAgainst: number;
  goalDifference: number;
  redCards: number;
  yellowCards: number;
  shootoutWins: number;
}

export interface PlayerWithStats {
  player: Player;
  team: Team | null;
  goals: number;
  assists: number;
  yellowCards: number;
  redCards: number;
}

export interface MatchDetails {
  match: Match;
  round: Round;
  homeTeam: Team;
  awayTeam: Team;
  homeGoals: number;
  awayGoals: number;
  homeShootout: number;
  awayShootout: number;
  hasShootout: boolean;
  normalEvents: MatchEvent[];
  shootoutEvents: MatchEvent[];
}

export interface RoundWithMatches {
  round: Round;
  matches: MatchDetails[];
}

export interface PlayoffSlotPreview {
  slot: PlayoffSlot;
  label: string;
  homeLabel: string;
  awayLabel: string;
  matchDetails: MatchDetails | null;
  winnerTeam: Team | null;
}

export interface PlayoffBracket {
  isUnlocked: boolean;
  groupStageTotalRounds: number;
  groupStagePublishedRounds: number;
  semi1: PlayoffSlotPreview;
  semi2: PlayoffSlotPreview;
  finalMatch: PlayoffSlotPreview;
  championTeam: Team | null;
}

export interface TournamentSnapshot {
  teams: Team[];
  players: PlayerWithStats[];
  standings: TeamStanding[];
  groupAStandings: TeamStanding[];
  groupBStandings: TeamStanding[];
  rounds: RoundWithMatches[];
  groupRounds: RoundWithMatches[];
  turn1Rounds: RoundWithMatches[];
  turn2Rounds: RoundWithMatches[];
  playoffRounds: RoundWithMatches[];
  playoffBracket: PlayoffBracket;
  topScorers: PlayerWithStats[];
  topAssists: PlayerWithStats[];
}

export interface SessionState {
  role: UserRole | null;
  playerId: string | null;
  themePreference: ThemePreference;
}
