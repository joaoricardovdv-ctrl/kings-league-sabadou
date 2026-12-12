import React, { useState } from 'react';
import { Award, Flame, Share2, Trophy } from 'lucide-react';
import { useTournament } from '../context/TournamentContext';
import { PlayerWithStats } from '../types/tournament';
import { ShareCaptions, renderRankingCanvas, shareCanvasCard } from '../lib/shareCanvas';
import { TeamCrest } from '../components/TeamCrest';

interface RankingsScreenProps {
  isTopScorers: boolean;
  onSelectPlayer: (playerId: string) => void;
}

export const RankingsScreen: React.FC<RankingsScreenProps> = ({ isTopScorers, onSelectPlayer }) => {
  const { snapshot, showToast } = useTournament();
  const [sharing, setSharing] = useState(false);

  const list = isTopScorers ? snapshot.topScorers : snapshot.topAssists;
  const podium = list.slice(0, 3);

  const handleShare = async () => {
    if (sharing) return;
    setSharing(true);
    try {
      const canvas = await renderRankingCanvas(isTopScorers, list);
      const caption = ShareCaptions.ranking(isTopScorers, list);
      const res = await shareCanvasCard(
        canvas,
        caption,
        isTopScorers ? 'kings_artilharia' : 'kings_assistencias'
      );
      showToast(
        res === 'shared'
          ? 'Arte do ranking compartilhada! Legenda copiada.'
          : 'Card salvo em PNG e legenda copiada!',
        'success'
      );
    } catch {
      showToast('Não foi possível gerar o card.', 'error');
    } finally {
      setSharing(false);
    }
  };

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h2 className="font-display text-2xl sm:text-3xl font-extrabold tracking-wide leading-none flex items-center gap-2">
            {isTopScorers ? (
              <Flame className="h-6 w-6" style={{ color: 'var(--accent)' }} />
            ) : (
              <Award className="h-6 w-6" style={{ color: 'var(--accent)' }} />
            )}
            {isTopScorers ? 'ARTILHARIA' : 'ASSISTÊNCIAS'}
          </h2>
          <p className="text-xs mt-1" style={{ color: 'var(--text-muted)' }}>
            {isTopScorers
              ? 'Gols no tempo normal e pênaltis (shootout não soma na artilharia)'
              : 'Passes decisivos para gol registrados em rodadas publicadas'}
          </p>
        </div>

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
      </div>

      {/* Top 3 Podium */}
      {podium.length > 0 && (
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
          {podium.map((pws, idx) => (
            <PodiumCard
              key={pws.player.id}
              pws={pws}
              rank={idx + 1}
              isTopScorers={isTopScorers}
              onClick={() => onSelectPlayer(pws.player.id)}
            />
          ))}
        </div>
      )}

      {/* Full Leaderboard */}
      <div
        className="rounded-2xl border overflow-hidden"
        style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
      >
        <div
          className="px-4 py-3 border-b flex items-center justify-between"
          style={{ backgroundColor: 'var(--surface-elevated)', borderColor: 'var(--border)' }}
        >
          <span className="font-heading text-xs font-bold uppercase tracking-wider" style={{ color: 'var(--text-muted)' }}>
            Classificação Completa
          </span>
          <span className="font-heading text-xs font-bold" style={{ color: 'var(--accent)' }}>
            {isTopScorers ? 'GOLS' : 'ASSIST.'}
          </span>
        </div>

        <div className="divide-y" style={{ borderColor: 'var(--border)' }}>
          {list.slice(0, 30).map((pws, idx) => {
            const metric = isTopScorers ? pws.goals : pws.assists;
            return (
              <button
                key={pws.player.id}
                type="button"
                onClick={() => onSelectPlayer(pws.player.id)}
                className="w-full px-4 py-3 flex items-center justify-between gap-3 text-left hover:bg-white/[0.03] transition-colors cursor-pointer"
              >
                <div className="flex items-center gap-3 min-w-0">
                  <span
                    className="w-6 text-center font-heading text-sm font-bold shrink-0"
                    style={{ color: idx === 0 ? 'var(--accent)' : 'var(--text-muted)' }}
                  >
                    {idx + 1}
                  </span>
                  {pws.team ? (
                    <TeamCrest team={pws.team} size={30} />
                  ) : (
                    <div
                      className="h-[30px] w-[30px] rounded-full border flex items-center justify-center text-[10px] font-bold shrink-0"
                      style={{ borderColor: 'var(--border)' }}
                    >
                      #{pws.player.jerseyNumber}
                    </div>
                  )}
                  <div className="min-w-0">
                    <p className="text-sm font-semibold truncate">{pws.player.name}</p>
                    <p className="text-[11px] truncate" style={{ color: 'var(--text-muted)' }}>
                      {pws.team?.name ?? 'Sem Clube'} · #{pws.player.jerseyNumber}
                    </p>
                  </div>
                </div>

                <div className="text-right shrink-0">
                  <p
                    className="font-display text-2xl font-extrabold leading-none"
                    style={{ color: idx === 0 ? 'var(--accent)' : 'var(--text-primary)' }}
                  >
                    {metric}
                  </p>
                  <p className="text-[10px]" style={{ color: 'var(--text-muted)' }}>
                    {isTopScorers ? `${pws.assists} A` : `${pws.goals} G`}
                  </p>
                </div>
              </button>
            );
          })}
        </div>
      </div>
    </div>
  );
};

const PodiumCard: React.FC<{
  pws: PlayerWithStats;
  rank: number;
  isTopScorers: boolean;
  onClick: () => void;
}> = ({ pws, rank, isTopScorers, onClick }) => {
  const isFirst = rank === 1;
  const value = isTopScorers ? pws.goals : pws.assists;
  return (
    <button
      type="button"
      onClick={onClick}
      className="rounded-2xl border p-4 text-left flex flex-col justify-between gap-3 transition-transform hover:-translate-y-0.5 cursor-pointer"
      style={{
        backgroundColor: 'var(--surface)',
        borderColor: isFirst ? 'var(--accent)' : 'var(--border)',
      }}
    >
      <div className="flex items-center justify-between">
        <span
          className="inline-flex items-center gap-1 font-display text-2xl font-extrabold"
          style={{ color: isFirst ? 'var(--accent)' : 'var(--text-muted)' }}
        >
          {isFirst && <Trophy className="h-4 w-4" />}
          {rank}º
        </span>
        {pws.team && <TeamCrest team={pws.team} size={34} />}
      </div>

      <div className="min-w-0">
        <p className="font-heading text-base font-bold truncate">{pws.player.name}</p>
        <p className="text-xs truncate" style={{ color: 'var(--text-muted)' }}>
          {pws.team?.name ?? 'Sem Clube'}
        </p>
      </div>

      <div className="flex items-baseline justify-between pt-2 border-t" style={{ borderColor: 'var(--border)' }}>
        <span className="text-[11px] font-heading uppercase" style={{ color: 'var(--text-muted)' }}>
          {isTopScorers ? 'Gols' : 'Assistências'}
        </span>
        <span
          className="font-display text-3xl font-extrabold leading-none"
          style={{ color: isFirst ? 'var(--accent)' : 'var(--text-primary)' }}
        >
          {value}
        </span>
      </div>
    </button>
  );
};
