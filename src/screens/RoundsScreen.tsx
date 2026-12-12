import React, { useEffect, useMemo, useState } from 'react';
import {
  Calendar,
  CheckCircle2,
  ClipboardList,
  Crown,
  Lock,
  Pencil,
  Plus,
  Share2,
  Sparkles,
  Trash2,
  Unlock,
} from 'lucide-react';
import { useTournament } from '../context/TournamentContext';
import { MatchDetails, PlayoffSlotPreview, RoundWithMatches } from '../types/tournament';
import {
  ShareCaptions,
  renderBracketCanvas,
  renderRoundCanvas,
  shareCanvasCard,
} from '../lib/shareCanvas';
import { TeamCrest } from '../components/TeamCrest';
import { Modal } from '../components/Modal';
import { MatchSheetModal } from '../components/MatchSheetModal';

interface RoundsScreenProps {
  initialRoundId: string | null;
  initialMatchId: string | null;
  onClearInitialTarget: () => void;
}

type StageTab = 'TURN_1' | 'TURN_2' | 'PLAYOFF';

function isoToPtBr(iso: string): string {
  const parts = iso.split('-');
  if (parts.length !== 3) return iso;
  return `${parts[2]}/${parts[1]}/${parts[0]}`;
}

function ptBrToIso(label: string): string {
  const match = /^(\d{2})\/(\d{2})\/(\d{4})$/.exec(label.trim());
  if (!match) return '';
  return `${match[3]}-${match[2]}-${match[1]}`;
}

export const RoundsScreen: React.FC<RoundsScreenProps> = ({
  initialRoundId,
  initialMatchId,
  onClearInitialTarget,
}) => {
  const {
    snapshot,
    session,
    createRound,
    updateRoundDate,
    addMatch,
    deleteMatch,
    publishRound,
    reopenRound,
    generatePlayoffSemifinals,
    generatePlayoffFinal,
    showToast,
  } = useTournament();

  const isDirector = session.role === 'DIRECTOR';
  const [stageTab, setStageTab] = useState<StageTab>('TURN_1');
  const [selectedRoundId, setSelectedRoundId] = useState<string | null>(null);
  const [openMatchId, setOpenMatchId] = useState<string | null>(null);
  const [sharing, setSharing] = useState(false);

  // Modals
  const [editingDateRound, setEditingDateRound] = useState<{ id: string; title: string; dateLabel: string } | null>(
    null
  );
  const [showCreateRound, setShowCreateRound] = useState(false);
  const [showAddMatchRoundId, setShowAddMatchRoundId] = useState<string | null>(null);

  const turn1Rounds = useMemo(
    () => snapshot.rounds.filter((r) => r.round.stage !== 'PLAYOFF' && r.round.turnNumber !== 2),
    [snapshot.rounds]
  );
  const turn2Rounds = useMemo(
    () => snapshot.rounds.filter((r) => r.round.stage !== 'PLAYOFF' && r.round.turnNumber === 2),
    [snapshot.rounds]
  );
  const playoffRounds = useMemo(
    () => snapshot.rounds.filter((r) => r.round.stage === 'PLAYOFF'),
    [snapshot.rounds]
  );

  // Sync incoming navigation jump from HomeScreen
  useEffect(() => {
    if (!initialRoundId && !initialMatchId) return;
    if (initialRoundId) {
      const target = snapshot.rounds.find((r) => r.round.id === initialRoundId);
      if (target) {
        if (target.round.stage === 'PLAYOFF') {
          setStageTab('PLAYOFF');
        } else if (target.round.turnNumber === 2) {
          setStageTab('TURN_2');
        } else {
          setStageTab('TURN_1');
        }
        setSelectedRoundId(target.round.id);
      }
    }
    if (initialMatchId) {
      setOpenMatchId(initialMatchId);
    }
    onClearInitialTarget();
  }, [initialMatchId, initialRoundId, onClearInitialTarget, snapshot.rounds]);

  const currentTabRounds = stageTab === 'TURN_1' ? turn1Rounds : turn2Rounds;

  const activeRound: RoundWithMatches | null = useMemo(() => {
    if (stageTab === 'PLAYOFF') return null;
    if (currentTabRounds.length === 0) return null;
    return currentTabRounds.find((r) => r.round.id === selectedRoundId) ?? currentTabRounds[0];
  }, [currentTabRounds, selectedRoundId, stageTab]);

  const activeMatchDetails: MatchDetails | null = useMemo(() => {
    if (!openMatchId) return null;
    for (const rwm of snapshot.rounds) {
      const found = rwm.matches.find((m) => m.match.id === openMatchId);
      if (found) return found;
    }
    return null;
  }, [openMatchId, snapshot.rounds]);

  const handleShare = async () => {
    if (sharing) return;
    setSharing(true);
    try {
      if (stageTab === 'PLAYOFF') {
        const canvas = await renderBracketCanvas(snapshot);
        const caption = ShareCaptions.bracket(snapshot);
        const res = await shareCanvasCard(canvas, caption, 'kings_mata_mata');
        showToast(
          res === 'shared'
            ? 'Arte do Mata-Mata compartilhada! Legenda copiada.'
            : 'Card salvo em PNG e legenda copiada!',
          'success'
        );
      } else if (activeRound) {
        const canvas = await renderRoundCanvas(activeRound);
        const caption = ShareCaptions.round(activeRound);
        const res = await shareCanvasCard(canvas, caption, `kings_rodada_${activeRound.round.roundNumber}`);
        showToast(
          res === 'shared'
            ? 'Arte da rodada compartilhada! Legenda copiada.'
            : 'Card salvo em PNG e legenda copiada!',
          'success'
        );
      }
    } catch {
      showToast('Não foi possível gerar o card.', 'error');
    } finally {
      setSharing(false);
    }
  };

  const semiRound = useMemo(
    () =>
      playoffRounds.find((r) =>
        r.matches.some((m) => m.match.playoffSlot === 'SF1' || m.match.playoffSlot === 'SF2')
      ) ?? null,
    [playoffRounds]
  );

  const finalRound = useMemo(
    () => playoffRounds.find((r) => r.matches.some((m) => m.match.playoffSlot === 'FINAL')) ?? null,
    [playoffRounds]
  );

  const bracket = snapshot.playoffBracket;

  return (
    <div className="space-y-4">
      {/* Header */}
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h2 className="font-display text-2xl sm:text-3xl font-extrabold tracking-wide leading-none">
            RODADAS & MATA-MATA
          </h2>
          <p className="text-xs mt-1" style={{ color: 'var(--text-muted)' }}>
            1º Turno, 2º Turno e Chaveamento Eliminatório
          </p>
        </div>

        <div className="flex items-center gap-2">
          {(stageTab === 'PLAYOFF' || activeRound) && (
            <button
              type="button"
              onClick={() => void handleShare()}
              disabled={sharing}
              className="min-h-10 px-3.5 rounded-xl border text-xs font-heading font-bold inline-flex items-center gap-1.5 cursor-pointer"
              style={{ borderColor: 'var(--border)', backgroundColor: 'var(--surface)' }}
            >
              <Share2 className="h-3.5 w-3.5" style={{ color: 'var(--accent)' }} />
              {sharing ? 'Gerando...' : 'Compartilhar'}
            </button>
          )}
          {isDirector && stageTab !== 'PLAYOFF' && (
            <button
              type="button"
              onClick={() => setShowCreateRound(true)}
              className="min-h-10 px-3.5 rounded-xl text-xs font-heading font-bold inline-flex items-center gap-1.5 cursor-pointer"
              style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
            >
              <Plus className="h-4 w-4" />
              Nova Rodada
            </button>
          )}
        </div>
      </div>

      {/* Sub-Tabs: 1º Turno | 2º Turno | Mata-Mata */}
      <div
        className="grid grid-cols-3 p-1 rounded-xl border"
        style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
      >
        {(
          [
            { id: 'TURN_1', label: '1º Turno' },
            { id: 'TURN_2', label: '2º Turno' },
            { id: 'PLAYOFF', label: 'Mata-Mata' },
          ] as { id: StageTab; label: string }[]
        ).map((tab) => {
          const active = stageTab === tab.id;
          return (
            <button
              key={tab.id}
              type="button"
              onClick={() => setStageTab(tab.id)}
              className="min-h-10 rounded-lg font-heading text-xs sm:text-sm font-bold transition-colors cursor-pointer"
              style={
                active
                  ? { backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }
                  : { color: 'var(--text-muted)' }
              }
            >
              {tab.label}
            </button>
          );
        })}
      </div>

      {/* GROUP STAGE VIEW (1º Turno / 2º Turno) */}
      {stageTab !== 'PLAYOFF' ? (
        currentTabRounds.length === 0 ? (
          <div
            className="rounded-2xl border p-8 text-center space-y-2"
            style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
          >
            <p className="font-heading text-sm font-bold">
              Nenhuma rodada cadastrada no {stageTab === 'TURN_1' ? '1º Turno' : '2º Turno'}.
            </p>
            <p className="text-xs" style={{ color: 'var(--text-muted)' }}>
              {isDirector
                ? 'Clique em "Nova Rodada" para criar os confrontos.'
                : 'Aguarde a diretoria publicar o calendário.'}
            </p>
          </div>
        ) : (
          <div className="space-y-4">
            {/* Round Selector Chips */}
            <div className="flex gap-2 overflow-x-auto pb-1">
              {currentTabRounds.map((rwm) => {
                const selected = activeRound?.round.id === rwm.round.id;
                return (
                  <button
                    key={rwm.round.id}
                    type="button"
                    onClick={() => setSelectedRoundId(rwm.round.id)}
                    className="shrink-0 px-3.5 py-2 rounded-xl border text-xs font-heading font-bold inline-flex items-center gap-1.5 cursor-pointer transition-colors"
                    style={
                      selected
                        ? {
                            backgroundColor: 'var(--accent)',
                            color: 'var(--on-accent)',
                            borderColor: 'var(--accent)',
                          }
                        : {
                            backgroundColor: 'var(--surface)',
                            borderColor: 'var(--border)',
                            color: 'var(--text-primary)',
                          }
                    }
                  >
                    <span>{rwm.round.roundNumber}ª Rodada</span>
                    {rwm.round.published && <CheckCircle2 className="h-3.5 w-3.5" />}
                  </button>
                );
              })}
            </div>

            {/* Active Round Card */}
            {activeRound && (
              <div
                className="rounded-2xl border overflow-hidden"
                style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
              >
                {/* Round Header with Editable Date & Publish Lock */}
                <div
                  className="px-4 py-3.5 border-b flex flex-wrap items-center justify-between gap-3"
                  style={{ backgroundColor: 'var(--surface-elevated)', borderColor: 'var(--border)' }}
                >
                  <div className="min-w-0">
                    <div className="flex items-center gap-2 flex-wrap">
                      <h3 className="font-display text-xl font-extrabold tracking-wide">
                        {activeRound.round.title}
                      </h3>
                      <span
                        className="px-2 py-0.5 rounded-md text-[10px] font-heading font-bold uppercase"
                        style={
                          activeRound.round.published
                            ? { backgroundColor: 'rgba(22,163,74,0.18)', color: '#22C55E' }
                            : { backgroundColor: 'rgba(245,158,11,0.18)', color: '#FBBF24' }
                        }
                      >
                        {activeRound.round.published ? 'Publicada' : 'Rascunho'}
                      </span>
                    </div>

                    <div className="flex items-center gap-2 mt-1">
                      <Calendar className="h-3.5 w-3.5" style={{ color: 'var(--accent)' }} />
                      <span className="text-xs font-medium" style={{ color: 'var(--text-muted)' }}>
                        {activeRound.round.dateLabel}
                      </span>
                      {isDirector && (
                        <button
                          type="button"
                          onClick={() =>
                            setEditingDateRound({
                              id: activeRound.round.id,
                              title: activeRound.round.title,
                              dateLabel: activeRound.round.dateLabel,
                            })
                          }
                          className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md border text-[11px] font-heading font-bold hover:bg-white/5 cursor-pointer"
                          style={{ borderColor: 'var(--border)', color: 'var(--accent)' }}
                        >
                          <Pencil className="h-3 w-3" />
                          Editar Data
                        </button>
                      )}
                    </div>
                  </div>

                  {isDirector && (
                    <div className="flex flex-wrap items-center gap-2">
                      {!activeRound.round.published && (
                        <button
                          type="button"
                          onClick={() => setShowAddMatchRoundId(activeRound.round.id)}
                          className="min-h-9 px-3 rounded-xl border text-xs font-heading font-bold inline-flex items-center gap-1 cursor-pointer"
                          style={{ borderColor: 'var(--border)' }}
                        >
                          <Plus className="h-3.5 w-3.5" />
                          Confronto
                        </button>
                      )}

                      {activeRound.round.published ? (
                        <button
                          type="button"
                          onClick={() => void reopenRound(activeRound)}
                          className="min-h-9 px-3.5 rounded-xl border text-xs font-heading font-bold inline-flex items-center gap-1.5 cursor-pointer text-amber-300 border-amber-500/40 bg-amber-500/10"
                        >
                          <Unlock className="h-3.5 w-3.5" />
                          Reabrir Rodada
                        </button>
                      ) : (
                        <button
                          type="button"
                          onClick={() => void publishRound(activeRound)}
                          className="min-h-9 px-3.5 rounded-xl text-xs font-heading font-bold inline-flex items-center gap-1.5 cursor-pointer bg-emerald-600 text-white hover:bg-emerald-500"
                        >
                          <Lock className="h-3.5 w-3.5" />
                          Publicar Rodada
                        </button>
                      )}
                    </div>
                  )}
                </div>

                {/* Matches List */}
                <div className="p-3.5 space-y-2.5">
                  {activeRound.matches.length === 0 ? (
                    <p className="text-xs text-center py-6" style={{ color: 'var(--text-muted)' }}>
                      Nenhum confronto cadastrado nesta rodada.
                    </p>
                  ) : (
                    activeRound.matches.map((md) => (
                      <MatchRowCard
                        key={md.match.id}
                        md={md}
                        isDirector={isDirector}
                        canDelete={isDirector && !activeRound.round.published}
                        onOpen={() => setOpenMatchId(md.match.id)}
                        onDelete={() => void deleteMatch(md.match.id)}
                      />
                    ))
                  )}
                </div>
              </div>
            )}
          </div>
        )
      ) : (
        /* PLAYOFFS / MATA-MATA VIEW */
        <div className="space-y-4">
          {/* Champion Banner */}
          {bracket.championTeam && (
            <div
              className="rounded-2xl border p-5 flex flex-col sm:flex-row items-center gap-4 text-center sm:text-left"
              style={{
                borderColor: 'var(--accent)',
                background:
                  'linear-gradient(135deg, color-mix(in srgb, var(--accent) 22%, var(--surface)), var(--surface))',
              }}
            >
              <TeamCrest team={bracket.championTeam} size={64} />
              <div className="min-w-0">
                <div
                  className="inline-flex items-center gap-1.5 text-xs font-heading font-bold uppercase"
                  style={{ color: 'var(--accent)' }}
                >
                  <Crown className="h-4 w-4" />
                  Campeão Kings League Sabadou
                </div>
                <h3 className="font-display text-3xl font-extrabold tracking-wide mt-0.5">
                  {bracket.championTeam.name}
                </h3>
              </div>
            </div>
          )}

          {/* Phase progress info */}
          {!bracket.isUnlocked && (
            <div
              className="rounded-2xl border p-4 flex items-center justify-between gap-3 flex-wrap"
              style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
            >
              <div>
                <p className="font-heading text-xs font-bold uppercase" style={{ color: 'var(--accent)' }}>
                  Fase Classificatória em Andamento
                </p>
                <p className="text-xs mt-0.5" style={{ color: 'var(--text-muted)' }}>
                  {bracket.groupStagePublishedRounds} de {bracket.groupStageTotalRounds} rodadas da fase de grupos
                  publicadas. Os 2 melhores de cada grupo avançam às Semifinais.
                </p>
              </div>
            </div>
          )}

          {/* Semifinals Section */}
          <div
            className="rounded-2xl border overflow-hidden"
            style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
          >
            <div
              className="px-4 py-3 border-b flex flex-wrap items-center justify-between gap-2"
              style={{ backgroundColor: 'var(--surface-elevated)', borderColor: 'var(--border)' }}
            >
              <div>
                <h3 className="font-display text-xl font-extrabold tracking-wide">SEMIFINAIS</h3>
                {semiRound && (
                  <div className="flex items-center gap-2 mt-0.5">
                    <Calendar className="h-3.5 w-3.5" style={{ color: 'var(--accent)' }} />
                    <span className="text-xs" style={{ color: 'var(--text-muted)' }}>
                      {semiRound.round.dateLabel}
                    </span>
                    {isDirector && (
                      <button
                        type="button"
                        onClick={() =>
                          setEditingDateRound({
                            id: semiRound.round.id,
                            title: semiRound.round.title,
                            dateLabel: semiRound.round.dateLabel,
                          })
                        }
                        className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md border text-[11px] font-heading font-bold cursor-pointer"
                        style={{ borderColor: 'var(--border)', color: 'var(--accent)' }}
                      >
                        <Pencil className="h-3 w-3" />
                        Editar Data
                      </button>
                    )}
                  </div>
                )}
              </div>

              {isDirector && (
                <div className="flex items-center gap-2">
                  {!semiRound ? (
                    <button
                      type="button"
                      onClick={() => void generatePlayoffSemifinals()}
                      className="min-h-9 px-3.5 rounded-xl text-xs font-heading font-bold inline-flex items-center gap-1.5 cursor-pointer"
                      style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
                    >
                      <Sparkles className="h-3.5 w-3.5" />
                      Gerar Semifinais
                    </button>
                  ) : semiRound.round.published ? (
                    <button
                      type="button"
                      onClick={() => void reopenRound(semiRound)}
                      className="min-h-9 px-3 rounded-xl border text-xs font-heading font-bold inline-flex items-center gap-1.5 cursor-pointer text-amber-300 border-amber-500/40 bg-amber-500/10"
                    >
                      <Unlock className="h-3.5 w-3.5" />
                      Reabrir Semis
                    </button>
                  ) : (
                    <button
                      type="button"
                      onClick={() => void publishRound(semiRound)}
                      className="min-h-9 px-3 rounded-xl text-xs font-heading font-bold inline-flex items-center gap-1.5 cursor-pointer bg-emerald-600 text-white"
                    >
                      <Lock className="h-3.5 w-3.5" />
                      Publicar Semis
                    </button>
                  )}
                </div>
              )}
            </div>

            <div className="p-3.5 grid grid-cols-1 md:grid-cols-2 gap-3">
              <PlayoffSlotCard
                slot={bracket.semi1}
                isDirector={isDirector}
                onOpenMatch={(id) => setOpenMatchId(id)}
              />
              <PlayoffSlotCard
                slot={bracket.semi2}
                isDirector={isDirector}
                onOpenMatch={(id) => setOpenMatchId(id)}
              />
            </div>
          </div>

          {/* Grand Final Section */}
          <div
            className="rounded-2xl border overflow-hidden"
            style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--accent)' }}
          >
            <div
              className="px-4 py-3 border-b flex flex-wrap items-center justify-between gap-2"
              style={{ backgroundColor: 'var(--surface-elevated)', borderColor: 'var(--border)' }}
            >
              <div>
                <h3
                  className="font-display text-xl font-extrabold tracking-wide"
                  style={{ color: 'var(--accent)' }}
                >
                  GRANDE FINAL
                </h3>
                {finalRound && (
                  <div className="flex items-center gap-2 mt-0.5">
                    <Calendar className="h-3.5 w-3.5" style={{ color: 'var(--accent)' }} />
                    <span className="text-xs" style={{ color: 'var(--text-muted)' }}>
                      {finalRound.round.dateLabel}
                    </span>
                    {isDirector && (
                      <button
                        type="button"
                        onClick={() =>
                          setEditingDateRound({
                            id: finalRound.round.id,
                            title: finalRound.round.title,
                            dateLabel: finalRound.round.dateLabel,
                          })
                        }
                        className="inline-flex items-center gap-1 px-2 py-0.5 rounded-md border text-[11px] font-heading font-bold cursor-pointer"
                        style={{ borderColor: 'var(--border)', color: 'var(--accent)' }}
                      >
                        <Pencil className="h-3 w-3" />
                        Editar Data
                      </button>
                    )}
                  </div>
                )}
              </div>

              {isDirector && (
                <div className="flex items-center gap-2">
                  {!finalRound ? (
                    <button
                      type="button"
                      onClick={() => void generatePlayoffFinal()}
                      className="min-h-9 px-3.5 rounded-xl text-xs font-heading font-bold inline-flex items-center gap-1.5 cursor-pointer"
                      style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
                    >
                      <Crown className="h-3.5 w-3.5" />
                      Gerar Grande Final
                    </button>
                  ) : finalRound.round.published ? (
                    <button
                      type="button"
                      onClick={() => void reopenRound(finalRound)}
                      className="min-h-9 px-3 rounded-xl border text-xs font-heading font-bold inline-flex items-center gap-1.5 cursor-pointer text-amber-300 border-amber-500/40 bg-amber-500/10"
                    >
                      <Unlock className="h-3.5 w-3.5" />
                      Reabrir Final
                    </button>
                  ) : (
                    <button
                      type="button"
                      onClick={() => void publishRound(finalRound)}
                      className="min-h-9 px-3 rounded-xl text-xs font-heading font-bold inline-flex items-center gap-1.5 cursor-pointer bg-emerald-600 text-white"
                    >
                      <Lock className="h-3.5 w-3.5" />
                      Publicar Final
                    </button>
                  )}
                </div>
              )}
            </div>

            <div className="p-3.5">
              <PlayoffSlotCard
                slot={bracket.finalMatch}
                isFinal
                isDirector={isDirector}
                onOpenMatch={(id) => setOpenMatchId(id)}
              />
            </div>
          </div>
        </div>
      )}

      {/* Match Sheet Modal */}
      <MatchSheetModal matchDetails={activeMatchDetails} onClose={() => setOpenMatchId(null)} />

      {/* Edit Round Date Modal */}
      <EditRoundDateModal
        target={editingDateRound}
        onClose={() => setEditingDateRound(null)}
        onSave={async (id, newDate) => {
          await updateRoundDate(id, newDate);
          setEditingDateRound(null);
        }}
      />

      {/* Create New Round Modal */}
      <CreateRoundModal
        open={showCreateRound}
        defaultTurn={stageTab === 'TURN_2' ? 2 : 1}
        onClose={() => setShowCreateRound(false)}
        onCreate={async (title, dateLabel, turnNumber) => {
          const newId = await createRound(title, dateLabel, 'GROUP', turnNumber);
          setStageTab(turnNumber === 2 ? 'TURN_2' : 'TURN_1');
          setSelectedRoundId(newId);
          setShowCreateRound(false);
        }}
      />

      {/* Add Match Modal */}
      <AddMatchModal
        roundId={showAddMatchRoundId}
        onClose={() => setShowAddMatchRoundId(null)}
        onSave={async (roundId, homeId, awayId, time) => {
          await addMatch(roundId, homeId, awayId, time);
          setShowAddMatchRoundId(null);
        }}
      />
    </div>
  );
};

const MatchRowCard: React.FC<{
  md: MatchDetails;
  isDirector: boolean;
  canDelete: boolean;
  onOpen: () => void;
  onDelete: () => void;
}> = ({ md, isDirector, canDelete, onOpen, onDelete }) => (
  <div
    className="rounded-xl border p-3.5 flex items-center justify-between gap-2 transition-colors hover:border-amber-500/40"
    style={{ backgroundColor: 'var(--surface-elevated)', borderColor: 'var(--border)' }}
  >
    <button
      type="button"
      onClick={onOpen}
      className="flex-1 grid grid-cols-[1fr_auto_1fr] items-center gap-2 text-left cursor-pointer"
    >
      <div className="flex items-center justify-end gap-2 min-w-0">
        <span className="font-heading text-xs sm:text-sm font-bold truncate text-right">
          {md.homeTeam.shortName}
        </span>
        <TeamCrest team={md.homeTeam} size={32} />
      </div>

      <div className="text-center px-2">
        <p className="font-display text-2xl font-extrabold leading-none">
          {md.homeGoals} - {md.awayGoals}
        </p>
        {md.hasShootout && (
          <p className="text-[10px] font-heading font-bold text-blue-400 mt-0.5">
            SO {md.homeShootout}-{md.awayShootout}
          </p>
        )}
        <p className="text-[10px] mt-0.5" style={{ color: 'var(--text-muted)' }}>
          {md.match.scheduledTime}
        </p>
      </div>

      <div className="flex items-center justify-start gap-2 min-w-0">
        <TeamCrest team={md.awayTeam} size={32} />
        <span className="font-heading text-xs sm:text-sm font-bold truncate">
          {md.awayTeam.shortName}
        </span>
      </div>
    </button>

    <div className="flex items-center gap-1 shrink-0">
      <button
        type="button"
        onClick={onOpen}
        aria-label="Abrir súmula"
        className="h-9 px-2.5 rounded-lg border text-xs font-heading font-bold inline-flex items-center gap-1 cursor-pointer"
        style={{ borderColor: 'var(--border)', color: 'var(--accent)' }}
      >
        <ClipboardList className="h-3.5 w-3.5" />
        <span className="hidden sm:inline">{isDirector && !md.round.published ? 'Editar' : 'Súmula'}</span>
      </button>
      {canDelete && (
        <button
          type="button"
          onClick={onDelete}
          aria-label="Remover confronto"
          className="h-9 w-9 rounded-lg flex items-center justify-center text-red-400 hover:bg-red-500/15 cursor-pointer"
        >
          <Trash2 className="h-4 w-4" />
        </button>
      )}
    </div>
  </div>
);

const PlayoffSlotCard: React.FC<{
  slot: PlayoffSlotPreview;
  isFinal?: boolean;
  isDirector: boolean;
  onOpenMatch: (matchId: string) => void;
}> = ({ slot, isFinal = false, isDirector, onOpenMatch }) => {
  const md = slot.matchDetails;
  return (
    <div
      className="rounded-xl border p-4 space-y-3"
      style={{
        backgroundColor: 'var(--surface-elevated)',
        borderColor: isFinal ? 'var(--accent)' : 'var(--border)',
      }}
    >
      <div className="flex items-center justify-between gap-2">
        <span
          className="font-heading text-xs font-bold uppercase tracking-wider"
          style={{ color: 'var(--accent)' }}
        >
          {slot.label}
        </span>
        {md && (
          <button
            type="button"
            onClick={() => onOpenMatch(md.match.id)}
            className="px-2.5 py-1 rounded-lg border text-[11px] font-heading font-bold inline-flex items-center gap-1 cursor-pointer"
            style={{ borderColor: 'var(--border)', color: 'var(--accent)' }}
          >
            <ClipboardList className="h-3 w-3" />
            {isDirector && !md.round.published ? 'Editar Súmula' : 'Ver Súmula'}
          </button>
        )}
      </div>

      {md ? (
        <button
          type="button"
          onClick={() => onOpenMatch(md.match.id)}
          className="w-full grid grid-cols-[1fr_auto_1fr] items-center gap-2 cursor-pointer"
        >
          <div className="flex flex-col items-center text-center gap-1 min-w-0">
            <TeamCrest team={md.homeTeam} size={40} />
            <span className="font-heading text-xs font-bold truncate max-w-full">
              {md.homeTeam.name}
            </span>
          </div>

          <div className="text-center">
            <p className="font-display text-3xl font-extrabold leading-none">
              {md.homeGoals} - {md.awayGoals}
            </p>
            {md.hasShootout && (
              <p className="text-[11px] font-heading font-bold text-blue-400 mt-0.5">
                SO {md.homeShootout}-{md.awayShootout}
              </p>
            )}
          </div>

          <div className="flex flex-col items-center text-center gap-1 min-w-0">
            <TeamCrest team={md.awayTeam} size={40} />
            <span className="font-heading text-xs font-bold truncate max-w-full">
              {md.awayTeam.name}
            </span>
          </div>
        </button>
      ) : (
        <div className="grid grid-cols-[1fr_auto_1fr] items-center gap-2 py-2 text-center">
          <div className="flex flex-col items-center gap-1 min-w-0">
            <span className="text-xs font-heading font-semibold truncate max-w-full">
              {slot.homeLabel}
            </span>
          </div>
          <span className="font-display text-xl font-extrabold" style={{ color: 'var(--text-muted)' }}>
            VS
          </span>
          <div className="flex flex-col items-center gap-1 min-w-0">
            <span className="text-xs font-heading font-semibold truncate max-w-full">
              {slot.awayLabel}
            </span>
          </div>
        </div>
      )}

      {slot.winnerTeam && (
        <div className="pt-2 border-t text-center text-xs font-heading font-bold text-emerald-400" style={{ borderColor: 'var(--border)' }}>
          {isFinal ? `🏆 Campeão: ${slot.winnerTeam.name}` : `Classificado: ${slot.winnerTeam.name}`}
        </div>
      )}
    </div>
  );
};

const EditRoundDateModal: React.FC<{
  target: { id: string; title: string; dateLabel: string } | null;
  onClose: () => void;
  onSave: (id: string, dateLabel: string) => Promise<void>;
}> = ({ target, onClose, onSave }) => {
  const [dateText, setDateText] = useState('');
  const [pickerVal, setPickerVal] = useState('');

  useEffect(() => {
    if (target) {
      setDateText(target.dateLabel);
      setPickerVal(ptBrToIso(target.dateLabel));
    }
  }, [target]);

  return (
    <Modal
      open={Boolean(target)}
      title={target ? `Data · ${target.title}` : 'Editar Data'}
      onClose={onClose}
      maxWidthClass="max-w-sm"
    >
      {target && (
        <form
          onSubmit={(e) => {
            e.preventDefault();
            void onSave(target.id, dateText);
          }}
          className="space-y-4"
        >
          <div className="space-y-1.5">
            <label className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
              Escolher no Calendário
            </label>
            <input
              type="date"
              value={pickerVal}
              onChange={(e) => {
                setPickerVal(e.target.value);
                if (e.target.value) setDateText(isoToPtBr(e.target.value));
              }}
              className="w-full px-3 py-2.5 rounded-xl border bg-transparent text-sm"
              style={{ borderColor: 'var(--border)' }}
            />
          </div>

          <div className="space-y-1.5">
            <label className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
              Ou texto personalizado (ex: 28/03/2026)
            </label>
            <input
              type="text"
              value={dateText}
              onChange={(e) => setDateText(e.target.value)}
              placeholder="dd/MM/aaaa ou Data a definir"
              className="w-full px-3 py-2.5 rounded-xl border bg-transparent text-sm"
              style={{ borderColor: 'var(--border)' }}
            />
          </div>

          <button
            type="submit"
            className="w-full min-h-11 rounded-xl font-heading text-sm font-bold cursor-pointer"
            style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
          >
            Salvar Data
          </button>
        </form>
      )}
    </Modal>
  );
};

const CreateRoundModal: React.FC<{
  open: boolean;
  defaultTurn: number;
  onClose: () => void;
  onCreate: (title: string, dateLabel: string, turnNumber: number) => Promise<void>;
}> = ({ open, defaultTurn, onClose, onCreate }) => {
  const [title, setTitle] = useState('');
  const [dateLabel, setDateLabel] = useState('');
  const [turnNumber, setTurnNumber] = useState(defaultTurn);

  useEffect(() => {
    if (open) {
      setTitle('');
      setDateLabel('');
      setTurnNumber(defaultTurn);
    }
  }, [defaultTurn, open]);

  return (
    <Modal open={open} title="Nova Rodada" onClose={onClose} maxWidthClass="max-w-sm">
      <form
        onSubmit={(e) => {
          e.preventDefault();
          void onCreate(title, dateLabel, turnNumber);
        }}
        className="space-y-4"
      >
        <div className="grid grid-cols-2 gap-2">
          {[1, 2].map((turn) => (
            <button
              key={turn}
              type="button"
              onClick={() => setTurnNumber(turn)}
              className="py-2.5 rounded-xl border text-xs font-heading font-bold cursor-pointer"
              style={
                turnNumber === turn
                  ? {
                      backgroundColor: 'var(--accent)',
                      color: 'var(--on-accent)',
                      borderColor: 'var(--accent)',
                    }
                  : { borderColor: 'var(--border)' }
              }
            >
              {turn}º Turno
            </button>
          ))}
        </div>

        <input
          type="text"
          placeholder="Título (opcional, ex: 11ª Rodada)"
          value={title}
          onChange={(e) => setTitle(e.target.value)}
          className="w-full px-3 py-2.5 rounded-xl border bg-transparent text-sm"
          style={{ borderColor: 'var(--border)' }}
        />

        <div className="space-y-1">
          <label className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
            Data da Rodada
          </label>
          <input
            type="date"
            onChange={(e) => {
              if (e.target.value) setDateLabel(isoToPtBr(e.target.value));
            }}
            className="w-full px-3 py-2.5 rounded-xl border bg-transparent text-sm"
            style={{ borderColor: 'var(--border)' }}
          />
          <input
            type="text"
            placeholder="Ou digite a data (ex: 18/04/2026)"
            value={dateLabel}
            onChange={(e) => setDateLabel(e.target.value)}
            className="w-full px-3 py-2.5 rounded-xl border bg-transparent text-sm"
            style={{ borderColor: 'var(--border)' }}
          />
        </div>

        <button
          type="submit"
          className="w-full min-h-11 rounded-xl font-heading text-sm font-bold cursor-pointer"
          style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
        >
          Criar Rodada
        </button>
      </form>
    </Modal>
  );
};

const AddMatchModal: React.FC<{
  roundId: string | null;
  onClose: () => void;
  onSave: (roundId: string, homeId: string, awayId: string, time: string) => Promise<void>;
}> = ({ roundId, onClose, onSave }) => {
  const { snapshot } = useTournament();
  const [homeId, setHomeId] = useState('');
  const [awayId, setAwayId] = useState('');
  const [time, setTime] = useState('17:00');

  useEffect(() => {
    if (roundId && snapshot.teams.length >= 2) {
      setHomeId(snapshot.teams[0].id);
      setAwayId(snapshot.teams[1].id);
      setTime('17:00');
    }
  }, [roundId, snapshot.teams]);

  return (
    <Modal open={Boolean(roundId)} title="Adicionar Confronto" onClose={onClose} maxWidthClass="max-w-sm">
      {roundId && (
        <form
          onSubmit={(e) => {
            e.preventDefault();
            if (!homeId || !awayId) return;
            void onSave(roundId, homeId, awayId, time);
          }}
          className="space-y-3.5"
        >
          <div className="space-y-1">
            <label className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
              Mandante
            </label>
            <select
              value={homeId}
              onChange={(e) => setHomeId(e.target.value)}
              className="w-full px-3 py-2.5 rounded-xl border text-sm"
              style={{ backgroundColor: 'var(--surface-elevated)', borderColor: 'var(--border)' }}
            >
              {snapshot.teams.map((t) => (
                <option key={t.id} value={t.id}>
                  {t.name}
                </option>
              ))}
            </select>
          </div>

          <div className="space-y-1">
            <label className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
              Visitante
            </label>
            <select
              value={awayId}
              onChange={(e) => setAwayId(e.target.value)}
              className="w-full px-3 py-2.5 rounded-xl border text-sm"
              style={{ backgroundColor: 'var(--surface-elevated)', borderColor: 'var(--border)' }}
            >
              {snapshot.teams.map((t) => (
                <option key={t.id} value={t.id}>
                  {t.name}
                </option>
              ))}
            </select>
          </div>

          <div className="space-y-1">
            <label className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
              Horário
            </label>
            <input
              type="text"
              value={time}
              onChange={(e) => setTime(e.target.value)}
              placeholder="17:00"
              className="w-full px-3 py-2.5 rounded-xl border bg-transparent text-sm"
              style={{ borderColor: 'var(--border)' }}
            />
          </div>

          <button
            type="submit"
            disabled={!homeId || !awayId || homeId === awayId}
            className="w-full min-h-11 rounded-xl font-heading text-sm font-bold cursor-pointer disabled:opacity-40"
            style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
          >
            Salvar Confronto
          </button>
        </form>
      )}
    </Modal>
  );
};
