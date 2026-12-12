import React, { useMemo, useState } from 'react';
import { Lock, Plus, Trash2 } from 'lucide-react';
import { useTournament } from '../context/TournamentContext';
import { MatchDetails, MatchEventType } from '../types/tournament';
import { Modal } from './Modal';
import { TeamCrest } from './TeamCrest';

interface MatchSheetModalProps {
  matchDetails: MatchDetails | null;
  onClose: () => void;
}

const EVENT_LABELS: Record<MatchEventType, string> = {
  GOAL: 'Gol',
  PENALTY_GOAL: 'Gol de Pênalti',
  SHOOTOUT: 'Shootout',
  YELLOW_CARD: 'Cartão Amarelo',
  RED_CARD: 'Cartão Vermelho',
};

export const MatchSheetModal: React.FC<MatchSheetModalProps> = ({ matchDetails, onClose }) => {
  const { snapshot, session, registerMatchEvent, deleteMatchEvent } = useTournament();
  const isDirector = session.role === 'DIRECTOR';
  const canEdit = isDirector && matchDetails !== null && !matchDetails.round.published;

  const [selectedTeamId, setSelectedTeamId] = useState<string>('');
  const [eventType, setEventType] = useState<MatchEventType>('GOAL');
  const [playerId, setPlayerId] = useState<string>('');
  const [assistId, setAssistId] = useState<string>('');
  const [minuteLabel, setMinuteLabel] = useState<string>('');
  const [converted, setConverted] = useState<boolean>(true);

  React.useEffect(() => {
    if (matchDetails) {
      setSelectedTeamId(matchDetails.homeTeam.id);
      setPlayerId('');
      setAssistId('');
      setMinuteLabel('');
      setEventType('GOAL');
      setConverted(true);
    }
  }, [matchDetails?.match.id]);

  const teamRoster = useMemo(() => {
    if (!selectedTeamId) return [];
    return snapshot.players.filter((p) => p.player.teamId === selectedTeamId);
  }, [selectedTeamId, snapshot.players]);

  const effectivePlayerId = playerId || teamRoster[0]?.player.id || '';

  const handleAddEvent = async (e: React.FormEvent) => {
    e.preventDefault();
    if (!matchDetails || !canEdit) return;
    const targetPlayer = teamRoster.find((p) => p.player.id === effectivePlayerId)?.player;
    if (!targetPlayer) return;
    const assistPlayer =
      (eventType === 'GOAL' || eventType === 'PENALTY_GOAL') && assistId && assistId !== targetPlayer.id
        ? teamRoster.find((p) => p.player.id === assistId)?.player ?? null
        : null;

    await registerMatchEvent({
      match: matchDetails.match,
      teamId: selectedTeamId,
      player: targetPlayer,
      assistPlayer,
      eventType,
      converted: eventType === 'SHOOTOUT' ? converted : true,
      minuteLabel: eventType === 'SHOOTOUT' ? '' : minuteLabel,
    });
    setMinuteLabel('');
    setAssistId('');
  };

  return (
    <Modal
      open={Boolean(matchDetails)}
      title={matchDetails ? `Súmula · ${matchDetails.round.title}` : 'Súmula'}
      onClose={onClose}
      maxWidthClass="max-w-xl"
    >
      {matchDetails && (
        <div className="space-y-4">
          {/* Scoreboard */}
          <div
            className="rounded-2xl border p-4"
            style={{ backgroundColor: 'var(--surface-elevated)', borderColor: 'var(--border)' }}
          >
            <div className="grid grid-cols-[1fr_auto_1fr] items-center gap-3">
              <div className="flex flex-col items-center text-center gap-1.5">
                <TeamCrest team={matchDetails.homeTeam} size={46} />
                <span className="font-heading text-xs sm:text-sm font-bold">
                  {matchDetails.homeTeam.name}
                </span>
              </div>

              <div className="text-center">
                <p className="font-display text-4xl font-extrabold leading-none">
                  {matchDetails.homeGoals} - {matchDetails.awayGoals}
                </p>
                {matchDetails.hasShootout && (
                  <p className="text-xs font-heading font-bold text-blue-400 mt-1">
                    SO {matchDetails.homeShootout} - {matchDetails.awayShootout}
                  </p>
                )}
                <p className="text-[11px] mt-1" style={{ color: 'var(--text-muted)' }}>
                  {matchDetails.match.scheduledTime}
                </p>
              </div>

              <div className="flex flex-col items-center text-center gap-1.5">
                <TeamCrest team={matchDetails.awayTeam} size={46} />
                <span className="font-heading text-xs sm:text-sm font-bold">
                  {matchDetails.awayTeam.name}
                </span>
              </div>
            </div>
          </div>

          {/* Published Lock Notice */}
          {isDirector && matchDetails.round.published && (
            <div className="flex items-center gap-2 text-xs px-3 py-2.5 rounded-xl bg-amber-500/10 border border-amber-500/30 text-amber-300">
              <Lock className="h-4 w-4 shrink-0" />
              <span>
                Rodada publicada e travada. Reabra a rodada na tela anterior para editar a súmula.
              </span>
            </div>
          )}

          {/* Director Event Entry Form */}
          {canEdit && (
            <form
              onSubmit={(e) => void handleAddEvent(e)}
              className="rounded-2xl border p-3.5 space-y-3"
              style={{ borderColor: 'var(--border)', backgroundColor: 'var(--surface-elevated)' }}
            >
              <p className="font-heading text-xs font-bold uppercase" style={{ color: 'var(--accent)' }}>
                Registrar Lance na Súmula
              </p>

              <div className="grid grid-cols-2 gap-2">
                {[matchDetails.homeTeam, matchDetails.awayTeam].map((team) => (
                  <button
                    key={team.id}
                    type="button"
                    onClick={() => {
                      setSelectedTeamId(team.id);
                      setPlayerId('');
                      setAssistId('');
                    }}
                    className="px-3 py-2 rounded-xl border text-xs font-heading font-bold truncate cursor-pointer"
                    style={
                      selectedTeamId === team.id
                        ? {
                            backgroundColor: 'var(--accent)',
                            color: 'var(--on-accent)',
                            borderColor: 'var(--accent)',
                          }
                        : { borderColor: 'var(--border)' }
                    }
                  >
                    {team.name}
                  </button>
                ))}
              </div>

              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                <select
                  value={eventType}
                  onChange={(e) => setEventType(e.target.value as MatchEventType)}
                  className="px-3 py-2 rounded-xl border text-xs"
                  style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
                >
                  {(Object.keys(EVENT_LABELS) as MatchEventType[]).map((t) => (
                    <option key={t} value={t}>
                      {EVENT_LABELS[t]}
                    </option>
                  ))}
                </select>

                <select
                  value={effectivePlayerId}
                  onChange={(e) => setPlayerId(e.target.value)}
                  className="px-3 py-2 rounded-xl border text-xs"
                  style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
                >
                  {teamRoster.map((p) => (
                    <option key={p.player.id} value={p.player.id}>
                      #{p.player.jerseyNumber} {p.player.name}
                    </option>
                  ))}
                </select>
              </div>

              {(eventType === 'GOAL' || eventType === 'PENALTY_GOAL') && (
                <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                  <select
                    value={assistId}
                    onChange={(e) => setAssistId(e.target.value)}
                    className="px-3 py-2 rounded-xl border text-xs"
                    style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
                  >
                    <option value="">Sem assistência</option>
                    {teamRoster
                      .filter((p) => p.player.id !== effectivePlayerId)
                      .map((p) => (
                        <option key={p.player.id} value={p.player.id}>
                          Assist.: {p.player.name}
                        </option>
                      ))}
                  </select>
                  <input
                    type="text"
                    placeholder="Minuto (ex: 12')"
                    value={minuteLabel}
                    onChange={(e) => setMinuteLabel(e.target.value)}
                    className="px-3 py-2 rounded-xl border bg-transparent text-xs"
                    style={{ borderColor: 'var(--border)' }}
                  />
                </div>
              )}

              {(eventType === 'YELLOW_CARD' || eventType === 'RED_CARD') && (
                <input
                  type="text"
                  placeholder="Minuto (ex: 24')"
                  value={minuteLabel}
                  onChange={(e) => setMinuteLabel(e.target.value)}
                  className="w-full px-3 py-2 rounded-xl border bg-transparent text-xs"
                  style={{ borderColor: 'var(--border)' }}
                />
              )}

              {eventType === 'SHOOTOUT' && (
                <div className="grid grid-cols-2 gap-2">
                  <button
                    type="button"
                    onClick={() => setConverted(true)}
                    className="py-2 rounded-xl border text-xs font-heading font-bold cursor-pointer"
                    style={
                      converted
                        ? { backgroundColor: '#16A34A', color: '#fff', borderColor: '#16A34A' }
                        : { borderColor: 'var(--border)' }
                    }
                  >
                    ✅ Convertido
                  </button>
                  <button
                    type="button"
                    onClick={() => setConverted(false)}
                    className="py-2 rounded-xl border text-xs font-heading font-bold cursor-pointer"
                    style={
                      !converted
                        ? { backgroundColor: '#EF4444', color: '#fff', borderColor: '#EF4444' }
                        : { borderColor: 'var(--border)' }
                    }
                  >
                    ❌ Perdido
                  </button>
                </div>
              )}

              <button
                type="submit"
                disabled={teamRoster.length === 0}
                className="w-full min-h-10 inline-flex items-center justify-center gap-1.5 rounded-xl font-heading text-xs font-bold cursor-pointer disabled:opacity-40"
                style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
              >
                <Plus className="h-4 w-4" />
                Adicionar Lance
              </button>
            </form>
          )}

          {/* Events Timeline */}
          <div className="space-y-2">
            <h4 className="font-heading text-xs font-bold uppercase" style={{ color: 'var(--text-muted)' }}>
              Lances da Partida ({matchDetails.normalEvents.length + matchDetails.shootoutEvents.length})
            </h4>

            {matchDetails.normalEvents.length === 0 && matchDetails.shootoutEvents.length === 0 ? (
              <p className="text-xs text-center py-4" style={{ color: 'var(--text-muted)' }}>
                Nenhum lance registrado ainda.
              </p>
            ) : (
              <div className="space-y-1.5">
                {[...matchDetails.normalEvents, ...matchDetails.shootoutEvents].map((ev) => {
                  const isHome = ev.teamId === matchDetails.homeTeam.id;
                  const teamShort = isHome
                    ? matchDetails.homeTeam.shortName
                    : matchDetails.awayTeam.shortName;
                  const badge =
                    ev.eventType === 'GOAL'
                      ? '⚽'
                      : ev.eventType === 'PENALTY_GOAL'
                        ? '⚽ (P)'
                        : ev.eventType === 'YELLOW_CARD'
                          ? '🟨'
                          : ev.eventType === 'RED_CARD'
                            ? '🟥'
                            : ev.converted
                              ? '🎯 SO ✅'
                              : '🎯 SO ❌';

                  return (
                    <div
                      key={ev.id}
                      className="flex items-center justify-between gap-2 px-3 py-2 rounded-xl border text-xs"
                      style={{
                        backgroundColor: 'var(--surface-elevated)',
                        borderColor: 'var(--border)',
                      }}
                    >
                      <div className="min-w-0">
                        <span className="font-bold mr-1.5">{badge}</span>
                        <span className="font-semibold">{ev.playerNameSnapshot}</span>
                        <span className="ml-1.5" style={{ color: 'var(--text-muted)' }}>
                          ({teamShort})
                        </span>
                        {ev.assistNameSnapshot && (
                          <span className="ml-1.5 text-emerald-400">
                            · Assist: {ev.assistNameSnapshot}
                          </span>
                        )}
                        {ev.minuteLabel && (
                          <span className="ml-1.5" style={{ color: 'var(--text-muted)' }}>
                            {ev.minuteLabel}
                          </span>
                        )}
                      </div>

                      {canEdit && (
                        <button
                          type="button"
                          onClick={() => void deleteMatchEvent(ev.id)}
                          aria-label="Excluir lance"
                          className="p-1.5 rounded-lg text-red-400 hover:bg-red-500/15 cursor-pointer shrink-0"
                        >
                          <Trash2 className="h-3.5 w-3.5" />
                        </button>
                      )}
                    </div>
                  );
                })}
              </div>
            )}
          </div>
        </div>
      )}
    </Modal>
  );
};
