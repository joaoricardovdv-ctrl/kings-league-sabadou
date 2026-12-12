import React, { useMemo, useState } from 'react';
import { Pencil, Plus, RefreshCw, Search, Trash2, Upload } from 'lucide-react';
import { useTournament } from '../context/TournamentContext';
import { Player, PlayerCategory, PlayerWithStats } from '../types/tournament';
import { TeamCrest } from '../components/TeamCrest';
import { Modal } from '../components/Modal';

interface PlayersScreenProps {
  initialPlayerId: string | null;
  onClearInitialPlayer: () => void;
}

export const PlayersScreen: React.FC<PlayersScreenProps> = ({
  initialPlayerId,
  onClearInitialPlayer,
}) => {
  const {
    snapshot,
    session,
    savePlayer,
    deletePlayer,
    replacePlayerInSlot,
    uploadMedia,
    showToast,
  } = useTournament();

  const isDirector = session.role === 'DIRECTOR';
  const [search, setSearch] = useState('');
  const [teamFilter, setTeamFilter] = useState<string>('ALL');
  const [scoutPlayerId, setScoutPlayerId] = useState<string | null>(initialPlayerId);
  const [editingPlayer, setEditingPlayer] = useState<Player | null | 'NEW'>(null);
  const [replacingPlayer, setReplacingPlayer] = useState<Player | null>(null);

  React.useEffect(() => {
    if (initialPlayerId) {
      setScoutPlayerId(initialPlayerId);
      onClearInitialPlayer();
    }
  }, [initialPlayerId, onClearInitialPlayer]);

  const filtered = useMemo(() => {
    const q = search.trim().toLowerCase();
    return snapshot.players.filter((pws) => {
      if (teamFilter !== 'ALL') {
        if (teamFilter === 'NONE' && pws.player.teamId !== null) return false;
        if (teamFilter !== 'NONE' && pws.player.teamId !== teamFilter) return false;
      }
      if (!q) return true;
      return (
        pws.player.name.toLowerCase().includes(q) ||
        (pws.team?.name.toLowerCase().includes(q) ?? false)
      );
    });
  }, [search, snapshot.players, teamFilter]);

  const scoutTarget: PlayerWithStats | null = scoutPlayerId
    ? snapshot.players.find((p) => p.player.id === scoutPlayerId) ?? null
    : null;

  return (
    <div className="space-y-4">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h2 className="font-heading text-xl font-bold tracking-tight">DIRETÓRIO DE ATLETAS</h2>
          <p className="text-xs" style={{ color: 'var(--text-muted)' }}>
            {snapshot.players.length} atletas cadastrados · Toque para abrir a Ficha Scout
          </p>
        </div>

        {isDirector && (
          <button
            type="button"
            onClick={() => setEditingPlayer('NEW')}
            className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl text-xs font-heading font-bold cursor-pointer"
            style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
          >
            <Plus className="h-4 w-4" />
            Novo Atleta
          </button>
        )}
      </div>

      {/* Search & Team Filter */}
      <div className="grid grid-cols-1 sm:grid-cols-3 gap-2.5">
        <div className="sm:col-span-2 relative">
          <Search
            className="h-4 w-4 absolute left-3.5 top-1/2 -translate-y-1/2"
            style={{ color: 'var(--text-muted)' }}
          />
          <input
            type="text"
            value={search}
            onChange={(e) => setSearch(e.target.value)}
            placeholder="Buscar jogador por nome ou clube..."
            className="w-full pl-10 pr-4 py-2.5 rounded-xl border text-sm focus:outline-none focus:border-[var(--accent)]"
            style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
          />
        </div>
        <select
          value={teamFilter}
          onChange={(e) => setTeamFilter(e.target.value)}
          className="px-3 py-2.5 rounded-xl border text-sm"
          style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
        >
          <option value="ALL">Todos os clubes</option>
          {snapshot.teams.map((t) => (
            <option key={t.id} value={t.id}>
              {t.name}
            </option>
          ))}
          <option value="NONE">Sem clube</option>
        </select>
      </div>

      {/* Players List */}
      <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
        {filtered.map((pws) => (
          <button
            key={pws.player.id}
            type="button"
            onClick={() => setScoutPlayerId(pws.player.id)}
            className="flex items-center justify-between gap-3 p-3 rounded-2xl border hover:border-[var(--accent)] transition-colors text-left cursor-pointer"
            style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
          >
            <div className="flex items-center gap-3 min-w-0">
              {pws.player.photoUri ? (
                <img
                  src={pws.player.photoUri}
                  alt={pws.player.name}
                  className="h-10 w-10 rounded-full object-cover border-2 shrink-0"
                  style={{ borderColor: 'var(--accent)' }}
                />
              ) : (
                <TeamCrest team={pws.team} size={40} />
              )}
              <div className="min-w-0">
                <p className="text-sm font-bold truncate">{pws.player.name}</p>
                <p className="text-xs truncate" style={{ color: 'var(--text-muted)' }}>
                  {pws.team ? pws.team.name : 'Sem clube'} · #{pws.player.jerseyNumber} ·{' '}
                  {pws.player.category}
                </p>
              </div>
            </div>

            <div className="flex items-center gap-2.5 text-xs font-heading font-bold shrink-0">
              <span title="Gols">⚽ {pws.goals}</span>
              <span title="Assistências">🎯 {pws.assists}</span>
            </div>
          </button>
        ))}
        {filtered.length === 0 && (
          <p className="col-span-full text-center text-sm py-8" style={{ color: 'var(--text-muted)' }}>
            Nenhum jogador encontrado.
          </p>
        )}
      </div>

      {/* Scout Modal */}
      <Modal
        open={Boolean(scoutTarget)}
        title="Ficha Scout do Atleta"
        onClose={() => setScoutPlayerId(null)}
      >
        {scoutTarget && (
          <div className="space-y-4">
            <div className="flex items-center gap-4">
              {scoutTarget.player.photoUri ? (
                <img
                  src={scoutTarget.player.photoUri}
                  alt={scoutTarget.player.name}
                  className="h-16 w-16 rounded-2xl object-cover border-2"
                  style={{ borderColor: 'var(--accent)' }}
                />
              ) : (
                <TeamCrest team={scoutTarget.team} size={64} />
              )}
              <div className="min-w-0">
                <h4 className="font-display text-2xl font-extrabold leading-tight">
                  {scoutTarget.player.name}
                </h4>
                <p className="text-xs" style={{ color: 'var(--text-muted)' }}>
                  {scoutTarget.team ? scoutTarget.team.name : 'Sem clube'} · Camisa #
                  {scoutTarget.player.jerseyNumber} · {scoutTarget.player.category}
                </p>
              </div>
            </div>

            <div className="grid grid-cols-4 gap-2">
              {[
                { label: 'Gols', value: scoutTarget.goals, color: 'var(--accent)' },
                { label: 'Assist.', value: scoutTarget.assists, color: '#22C55E' },
                { label: 'Amarelos', value: scoutTarget.yellowCards, color: '#FACC15' },
                { label: 'Vermelhos', value: scoutTarget.redCards, color: '#EF4444' },
              ].map((stat) => (
                <div
                  key={stat.label}
                  className="rounded-xl border p-3 text-center"
                  style={{
                    backgroundColor: 'var(--surface-elevated)',
                    borderColor: 'var(--border)',
                  }}
                >
                  <p className="font-display text-3xl font-extrabold" style={{ color: stat.color }}>
                    {stat.value}
                  </p>
                  <p className="text-[11px] font-heading" style={{ color: 'var(--text-muted)' }}>
                    {stat.label}
                  </p>
                </div>
              ))}
            </div>

            {isDirector && (
              <div className="flex flex-wrap gap-2 pt-2 border-t" style={{ borderColor: 'var(--border)' }}>
                <button
                  type="button"
                  onClick={() => {
                    setEditingPlayer(scoutTarget.player);
                    setScoutPlayerId(null);
                  }}
                  className="flex-1 min-h-10 inline-flex items-center justify-center gap-1.5 px-3 rounded-xl border text-xs font-heading font-bold hover:bg-white/5 cursor-pointer"
                  style={{ borderColor: 'var(--border)' }}
                >
                  <Pencil className="h-3.5 w-3.5" />
                  Editar
                </button>
                <button
                  type="button"
                  onClick={() => {
                    setReplacingPlayer(scoutTarget.player);
                    setScoutPlayerId(null);
                  }}
                  className="flex-1 min-h-10 inline-flex items-center justify-center gap-1.5 px-3 rounded-xl text-xs font-heading font-bold cursor-pointer"
                  style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
                >
                  <RefreshCw className="h-3.5 w-3.5" />
                  Substituir na Vaga
                </button>
                <button
                  type="button"
                  onClick={() => {
                    if (window.confirm(`Remover ${scoutTarget.player.name}?`)) {
                      void deletePlayer(scoutTarget.player.id);
                      setScoutPlayerId(null);
                    }
                  }}
                  className="min-h-10 px-3 rounded-xl border border-red-500/40 text-red-400 hover:bg-red-500/10 cursor-pointer"
                  aria-label="Excluir atleta"
                >
                  <Trash2 className="h-4 w-4" />
                </button>
              </div>
            )}
          </div>
        )}
      </Modal>

      {/* Edit / Create Player Modal */}
      {editingPlayer !== null && (
        <PlayerEditorModal
          player={editingPlayer === 'NEW' ? null : editingPlayer}
          teams={snapshot.teams}
          onClose={() => setEditingPlayer(null)}
          onUploadPhoto={(file) => uploadMedia('players', file)}
          onSave={async (payload) => {
            try {
              await savePlayer(payload);
              setEditingPlayer(null);
            } catch (err) {
              showToast((err as Error).message, 'error');
            }
          }}
        />
      )}

      {/* Replace Player in Slot Modal */}
      {replacingPlayer && (
        <ReplacePlayerModal
          oldPlayer={replacingPlayer}
          onClose={() => setReplacingPlayer(null)}
          onUploadPhoto={(file) => uploadMedia('players', file)}
          onConfirm={async (payload) => {
            try {
              await replacePlayerInSlot({ oldPlayer: replacingPlayer, ...payload });
              setReplacingPlayer(null);
            } catch (err) {
              showToast((err as Error).message, 'error');
            }
          }}
        />
      )}
    </div>
  );
};

interface PlayerEditorModalProps {
  player: Player | null;
  teams: { id: string; name: string }[];
  onClose: () => void;
  onUploadPhoto: (file: File) => Promise<string>;
  onSave: (payload: {
    existingId: string | null;
    name: string;
    teamId: string | null;
    isStarter: boolean;
    category: PlayerCategory;
    jerseyNumber: number;
    photoUri: string | null;
  }) => Promise<void>;
}

const PlayerEditorModal: React.FC<PlayerEditorModalProps> = ({
  player,
  teams,
  onClose,
  onUploadPhoto,
  onSave,
}) => {
  const [name, setName] = useState(player?.name ?? '');
  const [teamId, setTeamId] = useState(player?.teamId ?? '');
  const [category, setCategory] = useState<PlayerCategory>(player?.category ?? 'Mensalista');
  const [jerseyNumber, setJerseyNumber] = useState(String(player?.jerseyNumber ?? 10));
  const [photoUri, setPhotoUri] = useState<string | null>(player?.photoUri ?? null);
  const [uploading, setUploading] = useState(false);

  const handleFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setUploading(true);
    try {
      const url = await onUploadPhoto(file);
      setPhotoUri(url);
    } finally {
      setUploading(false);
    }
  };

  return (
    <Modal open title={player ? 'Editar Atleta' : 'Novo Atleta'} onClose={onClose}>
      <form
        className="space-y-4"
        onSubmit={(e) => {
          e.preventDefault();
          void onSave({
            existingId: player?.id ?? null,
            name,
            teamId: teamId || null,
            isStarter: player?.isStarter ?? true,
            category,
            jerseyNumber: Number(jerseyNumber) || 10,
            photoUri,
          });
        }}
      >
        <label className="block space-y-1">
          <span className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
            Nome do Atleta
          </span>
          <input
            type="text"
            required
            value={name}
            onChange={(e) => setName(e.target.value)}
            className="w-full px-3 py-2.5 rounded-xl border bg-transparent text-sm"
            style={{ borderColor: 'var(--border)' }}
          />
        </label>

        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
          <label className="sm:col-span-2 block space-y-1">
            <span className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
              Clube
            </span>
            <select
              value={teamId}
              onChange={(e) => setTeamId(e.target.value)}
              className="w-full px-3 py-2.5 rounded-xl border text-sm"
              style={{ backgroundColor: 'var(--surface-elevated)', borderColor: 'var(--border)' }}
            >
              <option value="">Sem clube</option>
              {teams.map((t) => (
                <option key={t.id} value={t.id}>
                  {t.name}
                </option>
              ))}
            </select>
          </label>
          <label className="block space-y-1">
            <span className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
              Camisa
            </span>
            <input
              type="number"
              min={0}
              max={99}
              value={jerseyNumber}
              onChange={(e) => setJerseyNumber(e.target.value)}
              className="w-full px-3 py-2.5 rounded-xl border bg-transparent text-sm"
              style={{ borderColor: 'var(--border)' }}
            />
          </label>
        </div>

        <label className="block space-y-1">
          <span className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
            Categoria
          </span>
          <select
            value={category}
            onChange={(e) => setCategory(e.target.value as PlayerCategory)}
            className="w-full px-3 py-2.5 rounded-xl border text-sm"
            style={{ backgroundColor: 'var(--surface-elevated)', borderColor: 'var(--border)' }}
          >
            <option value="Mensalista">Mensalista</option>
            <option value="Convidado">Convidado</option>
          </select>
        </label>

        <div className="flex items-center gap-3">
          {photoUri && (
            <img src={photoUri} alt="Foto" className="h-12 w-12 rounded-full object-cover border" />
          )}
          <label
            className="inline-flex items-center gap-2 px-3 py-2 rounded-xl border text-xs font-heading font-semibold cursor-pointer hover:bg-white/5"
            style={{ borderColor: 'var(--border)' }}
          >
            <Upload className="h-4 w-4" style={{ color: 'var(--accent)' }} />
            {uploading ? 'Enviando foto...' : 'Enviar foto do atleta'}
            <input type="file" accept="image/*" className="hidden" onChange={(e) => void handleFile(e)} />
          </label>
        </div>

        <button
          type="submit"
          className="w-full min-h-11 rounded-xl font-heading font-bold text-sm cursor-pointer"
          style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
        >
          Salvar Atleta
        </button>
      </form>
    </Modal>
  );
};

interface ReplacePlayerModalProps {
  oldPlayer: Player;
  onClose: () => void;
  onUploadPhoto: (file: File) => Promise<string>;
  onConfirm: (payload: {
    newName: string;
    newCategory: PlayerCategory;
    newPhotoUri: string | null;
    newJerseyNumber: number;
  }) => Promise<void>;
}

const ReplacePlayerModal: React.FC<ReplacePlayerModalProps> = ({
  oldPlayer,
  onClose,
  onUploadPhoto,
  onConfirm,
}) => {
  const [newName, setNewName] = useState('');
  const [newCategory, setNewCategory] = useState<PlayerCategory>(oldPlayer.category);
  const [newJerseyNumber, setNewJerseyNumber] = useState(String(oldPlayer.jerseyNumber));
  const [newPhotoUri, setNewPhotoUri] = useState<string | null>(null);
  const [uploading, setUploading] = useState(false);

  const handleFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setUploading(true);
    try {
      setNewPhotoUri(await onUploadPhoto(file));
    } finally {
      setUploading(false);
    }
  };

  return (
    <Modal open title={`Substituir ${oldPlayer.name}`} onClose={onClose}>
      <form
        className="space-y-4"
        onSubmit={(e) => {
          e.preventDefault();
          void onConfirm({
            newName,
            newCategory,
            newPhotoUri,
            newJerseyNumber: Number(newJerseyNumber) || oldPlayer.jerseyNumber,
          });
        }}
      >
        <p className="text-xs leading-relaxed" style={{ color: 'var(--text-muted)' }}>
          Os gols históricos do time na classificação continuam intactos, enquanto o novo atleta entra na vaga com estatísticas zeradas.
        </p>
        <label className="block space-y-1">
          <span className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
            Nome do Novo Atleta
          </span>
          <input
            type="text"
            required
            value={newName}
            onChange={(e) => setNewName(e.target.value)}
            className="w-full px-3 py-2.5 rounded-xl border bg-transparent text-sm"
            style={{ borderColor: 'var(--border)' }}
          />
        </label>
        <div className="grid grid-cols-2 gap-3">
          <label className="block space-y-1">
            <span className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
              Categoria
            </span>
            <select
              value={newCategory}
              onChange={(e) => setNewCategory(e.target.value as PlayerCategory)}
              className="w-full px-3 py-2.5 rounded-xl border text-sm"
              style={{ backgroundColor: 'var(--surface-elevated)', borderColor: 'var(--border)' }}
            >
              <option value="Mensalista">Mensalista</option>
              <option value="Convidado">Convidado</option>
            </select>
          </label>
          <label className="block space-y-1">
            <span className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
              Camisa
            </span>
            <input
              type="number"
              min={0}
              max={99}
              value={newJerseyNumber}
              onChange={(e) => setNewJerseyNumber(e.target.value)}
              className="w-full px-3 py-2.5 rounded-xl border bg-transparent text-sm"
              style={{ borderColor: 'var(--border)' }}
            />
          </label>
        </div>
        <label
          className="inline-flex items-center gap-2 px-3 py-2 rounded-xl border text-xs font-heading font-semibold cursor-pointer hover:bg-white/5"
          style={{ borderColor: 'var(--border)' }}
        >
          <Upload className="h-4 w-4" style={{ color: 'var(--accent)' }} />
          {uploading ? 'Enviando...' : 'Foto do novo atleta (opcional)'}
          <input type="file" accept="image/*" className="hidden" onChange={(e) => void handleFile(e)} />
        </label>
        <button
          type="submit"
          className="w-full min-h-11 rounded-xl font-heading font-bold text-sm cursor-pointer"
          style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
        >
          Confirmar Substituição
        </button>
      </form>
    </Modal>
  );
};
