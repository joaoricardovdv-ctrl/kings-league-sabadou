import React, { useMemo } from 'react';
import { CalendarDays, LogOut, Shield, Trophy, Users } from 'lucide-react';
import { useTournament } from '../context/TournamentContext';
import { TeamCrest } from '../components/TeamCrest';
import { formatGoalDifference } from '../lib/calculator';

interface ProfileScreenProps {
  onOpenSettings: () => void;
}

export const ProfileScreen: React.FC<ProfileScreenProps> = ({ onOpenSettings }) => {
  const { raw, snapshot, session, logout } = useTournament();
  const isDirector = session.role === 'DIRECTOR';

  const currentPlayer = useMemo(
    () =>
      session.playerId
        ? snapshot.players.find((p) => p.player.id === session.playerId) ?? null
        : null,
    [session.playerId, snapshot.players]
  );

  const clubGroupStanding = useMemo(() => {
    if (!currentPlayer?.team) return null;
    const list =
      currentPlayer.team.groupCode === 'B'
        ? snapshot.groupBStandings
        : snapshot.groupAStandings;
    return list.find((s) => s.team.id === currentPlayer.team?.id) ?? null;
  }, [currentPlayer?.team, snapshot.groupAStandings, snapshot.groupBStandings]);

  const clubGeneralStanding = useMemo(() => {
    if (!currentPlayer?.team) return null;
    return snapshot.standings.find((s) => s.team.id === currentPlayer.team?.id) ?? null;
  }, [currentPlayer?.team, snapshot.standings]);

  if (isDirector) {
    const publishedCount = snapshot.rounds.filter((r) => r.round.published).length;
    const totalMatches = snapshot.rounds.reduce((acc, r) => acc + r.matches.length, 0);

    return (
      <div className="space-y-4">
        <div
          className="rounded-2xl border p-5 flex flex-col sm:flex-row items-center gap-4"
          style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--accent)' }}
        >
          <img
            src="/icons/icon-192.png"
            alt="Diretoria"
            className="h-18 w-18 rounded-2xl border object-cover"
            style={{ borderColor: 'var(--accent)' }}
          />
          <div className="flex-1 text-center sm:text-left">
            <span
              className="inline-block px-2.5 py-0.5 rounded-full text-[11px] font-heading font-bold uppercase mb-1"
              style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
            >
              Acesso Administrativo
            </span>
            <h2 className="font-display text-3xl font-extrabold tracking-wide leading-tight">
              DIRETORIA KINGS SABADOU
            </h2>
            <p className="text-xs mt-0.5" style={{ color: 'var(--text-muted)' }}>
              Temporada {raw.config.seasonNumber} · Controle total de clubes, elenco, súmulas e datas
            </p>
          </div>
        </div>

        <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
          <StatTile icon={Shield} label="Clubes" value={snapshot.teams.length} />
          <StatTile icon={Users} label="Atletas" value={snapshot.players.length} />
          <StatTile
            icon={CalendarDays}
            label="Rodadas Publ."
            value={`${publishedCount}/${snapshot.rounds.length}`}
          />
          <StatTile icon={Trophy} label="Partidas" value={totalMatches} />
        </div>

        <div className="flex flex-wrap gap-2">
          <button
            type="button"
            onClick={onOpenSettings}
            className="min-h-11 px-4 rounded-xl text-xs font-heading font-bold cursor-pointer"
            style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
          >
            Abrir Configurações & Reinício Anual
          </button>
          <button
            type="button"
            onClick={logout}
            className="min-h-11 px-4 rounded-xl border text-xs font-heading font-bold inline-flex items-center gap-1.5 cursor-pointer"
            style={{ borderColor: 'var(--border)' }}
          >
            <LogOut className="h-4 w-4" />
            Trocar Perfil / Sair
          </button>
        </div>
      </div>
    );
  }

  if (!currentPlayer) {
    return (
      <div
        className="rounded-2xl border p-8 text-center space-y-3"
        style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
      >
        <p className="font-heading text-sm font-bold">Perfil de atleta não encontrado.</p>
        <button
          type="button"
          onClick={logout}
          className="min-h-10 px-4 rounded-xl text-xs font-heading font-bold cursor-pointer"
          style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
        >
          Escolher Atleta Novamente
        </button>
      </div>
    );
  }

  return (
    <div className="space-y-4">
      {/* Athlete Identity Card */}
      <div
        className="rounded-2xl border p-5 flex flex-col sm:flex-row items-center gap-4"
        style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--accent)' }}
      >
        {currentPlayer.player.photoUri ? (
          <img
            src={currentPlayer.player.photoUri}
            alt={currentPlayer.player.name}
            className="h-20 w-20 rounded-full object-cover border-2 shrink-0"
            style={{ borderColor: 'var(--accent)' }}
          />
        ) : currentPlayer.team ? (
          <TeamCrest team={currentPlayer.team} size={76} />
        ) : (
          <div
            className="h-20 w-20 rounded-full border-2 flex items-center justify-center font-display text-2xl font-extrabold"
            style={{ borderColor: 'var(--accent)' }}
          >
            #{currentPlayer.player.jerseyNumber}
          </div>
        )}

        <div className="flex-1 text-center sm:text-left min-w-0">
          <div className="flex items-center justify-center sm:justify-start gap-2 flex-wrap">
            <span
              className="px-2.5 py-0.5 rounded-full text-[11px] font-heading font-bold"
              style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
            >
              #{currentPlayer.player.jerseyNumber}
            </span>
            <span
              className="px-2.5 py-0.5 rounded-full text-[11px] font-heading font-semibold border"
              style={{ borderColor: 'var(--border)', color: 'var(--text-muted)' }}
            >
              {currentPlayer.player.category}
            </span>
          </div>
          <h2 className="font-display text-3xl font-extrabold tracking-wide mt-1 truncate">
            {currentPlayer.player.name}
          </h2>
          <p className="text-xs mt-0.5" style={{ color: 'var(--text-muted)' }}>
            {currentPlayer.team
              ? `${currentPlayer.team.name} · Grupo ${currentPlayer.team.groupCode}`
              : 'Sem clube vinculado'}
          </p>
        </div>
      </div>

      {/* Season Stats */}
      <div className="grid grid-cols-2 sm:grid-cols-4 gap-3">
        <NumericCard label="Gols" value={currentPlayer.goals} accent />
        <NumericCard label="Assistências" value={currentPlayer.assists} />
        <NumericCard label="Amarelos" value={currentPlayer.yellowCards} />
        <NumericCard label="Vermelhos" value={currentPlayer.redCards} />
      </div>

      {/* Club Standing Summary */}
      {currentPlayer.team && clubGroupStanding && clubGeneralStanding && (
        <div
          className="rounded-2xl border p-4 space-y-3"
          style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
        >
          <div className="flex items-center gap-3">
            <TeamCrest team={currentPlayer.team} size={38} />
            <div>
              <h3 className="font-heading text-sm font-bold">{currentPlayer.team.name}</h3>
              <p className="text-xs" style={{ color: 'var(--text-muted)' }}>
                Desempenho do seu clube na temporada
              </p>
            </div>
          </div>

          <div className="grid grid-cols-2 sm:grid-cols-4 gap-2.5">
            <MiniStat
              label={`Grupo ${currentPlayer.team.groupCode}`}
              value={`${clubGroupStanding.position}º lugar`}
            />
            <MiniStat label="Geral" value={`${clubGeneralStanding.position}º lugar`} />
            <MiniStat label="Pontos" value={`${clubGroupStanding.points} pts`} />
            <MiniStat label="Saldo" value={formatGoalDifference(clubGroupStanding.goalDifference)} />
          </div>
        </div>
      )}

      {/* Actions */}
      <div className="flex flex-wrap gap-2">
        <button
          type="button"
          onClick={onOpenSettings}
          className="min-h-11 px-4 rounded-xl border text-xs font-heading font-bold cursor-pointer"
          style={{ borderColor: 'var(--border)', backgroundColor: 'var(--surface)' }}
        >
          Personalizar Tema Camaleão
        </button>
        <button
          type="button"
          onClick={logout}
          className="min-h-11 px-4 rounded-xl border text-xs font-heading font-bold inline-flex items-center gap-1.5 cursor-pointer text-red-400 border-red-500/30"
        >
          <LogOut className="h-4 w-4" />
          Trocar Perfil / Sair
        </button>
      </div>
    </div>
  );
};

const StatTile: React.FC<{
  icon: React.FC<{ className?: string }>;
  label: string;
  value: string | number;
}> = ({ icon: Icon, label, value }) => (
  <div
    className="rounded-2xl border p-4 space-y-1.5"
    style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
  >
    <Icon className="h-4 w-4 text-amber-400" />
    <p className="font-display text-3xl font-extrabold leading-none">{value}</p>
    <p className="text-xs" style={{ color: 'var(--text-muted)' }}>
      {label}
    </p>
  </div>
);

const NumericCard: React.FC<{ label: string; value: number; accent?: boolean }> = ({
  label,
  value,
  accent,
}) => (
  <div
    className="rounded-2xl border p-4 text-center"
    style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
  >
    <p
      className="font-display text-4xl font-extrabold leading-none"
      style={{ color: accent ? 'var(--accent)' : 'var(--text-primary)' }}
    >
      {value}
    </p>
    <p className="text-xs font-heading font-semibold mt-1" style={{ color: 'var(--text-muted)' }}>
      {label}
    </p>
  </div>
);

const MiniStat: React.FC<{ label: string; value: string }> = ({ label, value }) => (
  <div
    className="rounded-xl border px-3 py-2.5"
    style={{ backgroundColor: 'var(--surface-elevated)', borderColor: 'var(--border)' }}
  >
    <p className="text-[11px]" style={{ color: 'var(--text-muted)' }}>
      {label}
    </p>
    <p className="font-heading text-sm font-bold mt-0.5">{value}</p>
  </div>
);
