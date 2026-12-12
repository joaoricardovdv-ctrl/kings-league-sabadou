import React, { useMemo, useState } from 'react';
import {
  ChevronLeft,
  ChevronRight,
  Clock,
  Share2,
  Trophy,
} from 'lucide-react';
import { useTournament } from '../context/TournamentContext';
import { TeamStanding } from '../types/tournament';
import { formatGoalDifference } from '../lib/calculator';
import {
  ShareCaptions,
  renderGeneralCanvas,
  renderGroupsCanvas,
  shareCanvasCard,
} from '../lib/shareCanvas';
import { TeamCrest } from '../components/TeamCrest';

interface HomeScreenProps {
  onOpenMatch: (roundId: string, matchId: string) => void;
  onOpenTeam: (teamId: string) => void;
}

export const HomeScreen: React.FC<HomeScreenProps> = ({ onOpenMatch, onOpenTeam }) => {
  const { snapshot, session, showToast } = useTournament();
  const [viewMode, setViewMode] = useState<'GROUPS' | 'GENERAL'>('GROUPS');
  const [sharing, setSharing] = useState(false);

  const playerTeamId = useMemo(() => {
    if (session.role !== 'PLAYER' || !session.playerId) return null;
    return snapshot.players.find((p) => p.player.id === session.playerId)?.player.teamId ?? null;
  }, [session.playerId, session.role, snapshot.players]);

  const rounds = snapshot.rounds;
  const defaultRoundIdx = useMemo(() => {
    let lastPub = -1;
    rounds.forEach((r, idx) => {
      if (r.round.published) lastPub = idx;
    });
    return lastPub >= 0 ? lastPub : 0;
  }, [rounds]);

  const [roundIdx, setRoundIdx] = useState<number>(defaultRoundIdx);
  const safeRoundIdx = Math.min(Math.max(0, roundIdx), Math.max(0, rounds.length - 1));
  const activeRound = rounds[safeRoundIdx] ?? null;

  const handleShare = async () => {
    if (sharing) return;
    setSharing(true);
    try {
      const canvas =
        viewMode === 'GROUPS'
          ? await renderGroupsCanvas(snapshot)
          : await renderGeneralCanvas(snapshot);
      const caption =
        viewMode === 'GROUPS'
          ? ShareCaptions.groups(snapshot)
          : ShareCaptions.general(snapshot);
      const res = await shareCanvasCard(
        canvas,
        caption,
        viewMode === 'GROUPS' ? 'kings_grupos' : 'kings_classificacao'
      );
      showToast(
        res === 'shared'
          ? 'Card compartilhado e legenda copiada!'
          : 'Card PNG baixado e legenda copiada para colar no WhatsApp!',
        'success'
      );
    } catch {
      showToast('Não foi possível gerar o card agora.', 'error');
    } finally {
      setSharing(false);
    }
  };

  return (
    <div className="space-y-6">
      {/* Header + Share */}
      <section className="space-y-3">
        <div className="flex items-center justify-between gap-3">
          <div className="flex items-center gap-2">
            <Trophy className="h-5 w-5" style={{ color: 'var(--accent)' }} />
            <h2 className="font-heading text-xl font-bold tracking-tight">CLASSIFICAÇÃO</h2>
          </div>

          <button
            type="button"
            onClick={() => void handleShare()}
            disabled={sharing}
            className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl border text-xs font-heading font-bold hover:bg-white/5 transition-colors cursor-pointer disabled:opacity-50"
            style={{ borderColor: 'var(--border)', color: 'var(--text-primary)' }}
          >
            <Share2 className="h-3.5 w-3.5" style={{ color: 'var(--accent)' }} />
            {sharing ? 'Gerando...' : 'Compartilhar'}
          </button>
        </div>

        {/* View Toggle: Grupos (A e B) vs Classificação Geral */}
        <div className="grid grid-cols-2 gap-2">
          <button
            type="button"
            onClick={() => setViewMode('GROUPS')}
            className="min-h-11 rounded-xl font-heading text-xs sm:text-sm font-bold border transition-all cursor-pointer"
            style={
              viewMode === 'GROUPS'
                ? {
                    backgroundColor: 'var(--accent)',
                    color: 'var(--on-accent)',
                    borderColor: 'var(--accent)',
                  }
                : {
                    backgroundColor: 'var(--surface)',
                    color: 'var(--text-muted)',
                    borderColor: 'var(--border)',
                  }
            }
          >
            Grupos (A e B)
          </button>
          <button
            type="button"
            onClick={() => setViewMode('GENERAL')}
            className="min-h-11 rounded-xl font-heading text-xs sm:text-sm font-bold border transition-all cursor-pointer"
            style={
              viewMode === 'GENERAL'
                ? {
                    backgroundColor: 'var(--accent)',
                    color: 'var(--on-accent)',
                    borderColor: 'var(--accent)',
                  }
                : {
                    backgroundColor: 'var(--surface)',
                    color: 'var(--text-muted)',
                    borderColor: 'var(--border)',
                  }
            }
          >
            Classificação Geral
          </button>
        </div>

        {/* Tables */}
        {viewMode === 'GROUPS' ? (
          <div className="grid grid-cols-1 lg:grid-cols-2 gap-3.5">
            <StandingsTable
              title="GRUPO A"
              standings={snapshot.groupAStandings}
              highlightTeamId={playerTeamId}
              isGroupTable
              onTeamClick={onOpenTeam}
            />
            <StandingsTable
              title="GRUPO B"
              standings={snapshot.groupBStandings}
              highlightTeamId={playerTeamId}
              isGroupTable
              onTeamClick={onOpenTeam}
            />
          </div>
        ) : (
          <StandingsTable
            title="TABELA GERAL"
            standings={snapshot.standings}
            highlightTeamId={playerTeamId}
            isGroupTable={false}
            onTeamClick={onOpenTeam}
          />
        )}
      </section>

      {/* Central de Rodadas */}
      <section className="space-y-3">
        <h2 className="font-heading text-xl font-bold tracking-tight">CENTRAL DE RODADAS</h2>

        {!activeRound ? (
          <div
            className="rounded-2xl border p-8 text-center space-y-2"
            style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
          >
            <Clock className="h-8 w-8 mx-auto" style={{ color: 'var(--text-muted)' }} />
            <p className="text-sm" style={{ color: 'var(--text-muted)' }}>
              Nenhuma rodada cadastrada nesta temporada.
            </p>
          </div>
        ) : (
          <div
            className="rounded-2xl border overflow-hidden"
            style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
          >
            <div
              className="flex items-center justify-between px-2 py-2.5 border-b"
              style={{ backgroundColor: 'var(--surface-elevated)', borderColor: 'var(--border)' }}
            >
              <button
                type="button"
                disabled={safeRoundIdx <= 0}
                onClick={() => setRoundIdx((i) => Math.max(0, i - 1))}
                aria-label="Rodada anterior"
                className="h-10 w-10 rounded-xl flex items-center justify-center hover:bg-white/10 disabled:opacity-30 cursor-pointer"
              >
                <ChevronLeft className="h-5 w-5" />
              </button>

              <div className="text-center min-w-0 px-2">
                <p className="font-heading text-sm sm:text-base font-bold truncate">
                  {activeRound.round.title}
                </p>
                <div className="flex items-center justify-center gap-2 mt-0.5 flex-wrap">
                  <span className="text-xs" style={{ color: 'var(--text-muted)' }}>
                    {activeRound.round.dateLabel}
                  </span>
                  <span
                    className="text-[10px] font-heading font-bold px-2 py-0.5 rounded-md"
                    style={
                      activeRound.round.published
                        ? { backgroundColor: 'rgba(22, 163, 74, 0.18)', color: '#22C55E' }
                        : { backgroundColor: 'rgba(212, 175, 55, 0.16)', color: '#D4AF37' }
                    }
                  >
                    {activeRound.round.published ? 'PUBLICADA' : 'AGENDADA'}
                  </span>
                </div>
              </div>

              <button
                type="button"
                disabled={safeRoundIdx >= rounds.length - 1}
                onClick={() => setRoundIdx((i) => Math.min(rounds.length - 1, i + 1))}
                aria-label="Próxima rodada"
                className="h-10 w-10 rounded-xl flex items-center justify-center hover:bg-white/10 disabled:opacity-30 cursor-pointer"
              >
                <ChevronRight className="h-5 w-5" />
              </button>
            </div>

            <div className="p-3 space-y-2.5">
              {activeRound.matches.length === 0 ? (
                <p className="text-center text-sm py-4" style={{ color: 'var(--text-muted)' }}>
                  Confrontos ainda não definidos para esta rodada.
                </p>
              ) : (
                activeRound.matches.map((md) => {
                  const showScores =
                    activeRound.round.published ||
                    md.match.completed ||
                    md.normalEvents.length > 0;
                  return (
                    <button
                      key={md.match.id}
                      type="button"
                      onClick={() => onOpenMatch(activeRound.round.id, md.match.id)}
                      className="w-full rounded-xl border px-3 py-3 hover:border-[var(--accent)] transition-colors cursor-pointer"
                      style={{
                        backgroundColor: 'var(--surface-elevated)',
                        borderColor: 'var(--border)',
                      }}
                    >
                      <div className="grid grid-cols-[1fr_auto_1fr] items-center gap-2">
                        <div className="flex items-center justify-end gap-2 min-w-0">
                          <span className="text-xs sm:text-sm font-semibold truncate text-right">
                            {md.homeTeam.name}
                          </span>
                          <TeamCrest team={md.homeTeam} size={28} />
                        </div>

                        <div className="px-2 text-center">
                          {showScores ? (
                            <span className="font-display text-2xl sm:text-3xl font-extrabold tracking-tight">
                              {md.homeGoals} - {md.awayGoals}
                            </span>
                          ) : (
                            <span
                              className="font-heading text-xs font-bold px-2.5 py-1 rounded-lg"
                              style={{
                                backgroundColor: 'color-mix(in srgb, var(--accent) 16%, transparent)',
                                color: 'var(--accent)',
                              }}
                            >
                              {md.match.scheduledTime}
                            </span>
                          )}
                        </div>

                        <div className="flex items-center justify-start gap-2 min-w-0">
                          <TeamCrest team={md.awayTeam} size={28} />
                          <span className="text-xs sm:text-sm font-semibold truncate text-left">
                            {md.awayTeam.name}
                          </span>
                        </div>
                      </div>

                      {md.hasShootout && (
                        <div className="mt-2 flex justify-center">
                          <span className="text-[11px] font-heading font-semibold px-2.5 py-0.5 rounded-full bg-blue-500/15 text-blue-400">
                            Shootout: {md.homeShootout} - {md.awayShootout}
                          </span>
                        </div>
                      )}
                    </button>
                  );
                })
              )}
            </div>
          </div>
        )}
      </section>
    </div>
  );
};

interface StandingsTableProps {
  title: string;
  standings: TeamStanding[];
  highlightTeamId: string | null;
  isGroupTable: boolean;
  onTeamClick: (teamId: string) => void;
}

const StandingsTable: React.FC<StandingsTableProps> = ({
  title,
  standings,
  highlightTeamId,
  isGroupTable,
  onTeamClick,
}) => {
  return (
    <div
      className="rounded-2xl border overflow-hidden"
      style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
    >
      <div className="overflow-x-auto">
        <table className="w-full border-collapse text-left">
          <thead>
            <tr
              className="text-[11px] font-heading uppercase border-b"
              style={{
                backgroundColor: 'var(--surface-elevated)',
                borderColor: 'var(--border)',
                color: 'var(--text-muted)',
              }}
            >
              <th className="py-2.5 pl-3 pr-1 w-9 text-center">#</th>
              <th
                className="py-2.5 px-1 font-extrabold"
                style={{ color: isGroupTable ? 'var(--accent)' : 'var(--text-muted)' }}
              >
                {title}
              </th>
              <th className="py-2.5 px-1.5 text-center">P</th>
              <th className="py-2.5 px-1.5 text-center">J</th>
              <th className="py-2.5 px-1.5 text-center">V</th>
              <th className="py-2.5 px-1.5 text-center">E</th>
              <th className="py-2.5 px-1.5 text-center">D</th>
              {!isGroupTable && (
                <>
                  <th className="py-2.5 px-1.5 text-center">GP</th>
                  <th className="py-2.5 px-1.5 text-center">GC</th>
                </>
              )}
              <th className="py-2.5 pl-1.5 pr-3 text-center">SG</th>
            </tr>
          </thead>
          <tbody>
            {standings.length === 0 ? (
              <tr>
                <td
                  colSpan={isGroupTable ? 8 : 10}
                  className="py-6 text-center text-sm"
                  style={{ color: 'var(--text-muted)' }}
                >
                  Nenhum time neste grupo ainda.
                </td>
              </tr>
            ) : (
              standings.map((row, idx) => {
                const isUserClub = row.team.id === highlightTeamId;
                const isQualifier = isGroupTable && row.position <= 2;
                const isRelegated = isGroupTable && row.position >= 3 && standings.length >= 3;
                const barColor = isQualifier
                  ? '#16A34A'
                  : isRelegated
                    ? '#EF4444'
                    : 'transparent';

                const sgColor =
                  row.goalDifference > 0
                    ? '#16A34A'
                    : row.goalDifference < 0
                      ? '#EF4444'
                      : 'var(--text-muted)';

                return (
                  <tr
                    key={row.team.id}
                    onClick={() => onTeamClick(row.team.id)}
                    className="cursor-pointer transition-colors hover:bg-white/[0.03]"
                    style={{
                      backgroundColor: isUserClub
                        ? 'color-mix(in srgb, var(--accent) 12%, transparent)'
                        : undefined,
                      borderBottom:
                        idx < standings.length - 1 ? '1px solid var(--border)' : undefined,
                    }}
                  >
                    <td className="py-2.5 pl-2.5 pr-1">
                      <div className="flex items-center justify-center gap-1.5">
                        {barColor !== 'transparent' && (
                          <span
                            className="w-1 h-5 rounded-full shrink-0"
                            style={{ backgroundColor: barColor }}
                          />
                        )}
                        <span
                          className="font-heading text-xs font-bold"
                          style={{
                            color: isGroupTable
                              ? 'var(--text-muted)'
                              : row.position === 1
                                ? '#D4AF37'
                                : 'var(--text-muted)',
                          }}
                        >
                          {row.position}
                        </span>
                      </div>
                    </td>
                    <td className="py-2.5 px-1">
                      <div className="flex items-center gap-2 min-w-0">
                        <TeamCrest team={row.team} size={24} />
                        <span className="text-xs sm:text-sm font-semibold truncate">
                          {isGroupTable ? row.team.name : `${row.team.name} (${row.team.groupCode})`}
                        </span>
                      </div>
                    </td>
                    <td
                      className="py-2.5 px-1.5 text-center text-xs sm:text-sm font-extrabold"
                      style={{ color: 'var(--accent)' }}
                    >
                      {row.points}
                    </td>
                    <td className="py-2.5 px-1.5 text-center text-xs sm:text-sm">{row.played}</td>
                    <td className="py-2.5 px-1.5 text-center text-xs sm:text-sm">{row.wins}</td>
                    <td className="py-2.5 px-1.5 text-center text-xs sm:text-sm">{row.draws}</td>
                    <td className="py-2.5 px-1.5 text-center text-xs sm:text-sm">{row.losses}</td>
                    {!isGroupTable && (
                      <>
                        <td className="py-2.5 px-1.5 text-center text-xs sm:text-sm">
                          {row.goalsFor}
                        </td>
                        <td className="py-2.5 px-1.5 text-center text-xs sm:text-sm">
                          {row.goalsAgainst}
                        </td>
                      </>
                    )}
                    <td
                      className="py-2.5 pl-1.5 pr-3 text-center text-xs sm:text-sm font-bold"
                      style={{ color: sgColor }}
                    >
                      {formatGoalDifference(row.goalDifference)}
                    </td>
                  </tr>
                );
              })
            )}
          </tbody>
        </table>
      </div>
    </div>
  );
};
