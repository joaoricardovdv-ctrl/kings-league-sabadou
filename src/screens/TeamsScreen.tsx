import React, { useMemo, useState } from 'react';
import { Pencil, Plus, Shuffle, Trash2, Upload, Users } from 'lucide-react';
import { useTournament } from '../context/TournamentContext';
import { GroupCode, Team } from '../types/tournament';
import { BUNDLED_CREST_OPTIONS } from '../lib/assets';
import { TeamCrest } from '../components/TeamCrest';
import { Modal } from '../components/Modal';

interface TeamsScreenProps {
  initialSelectedTeamId: string | null;
  onClearInitialTeam: () => void;
  onSelectPlayer: (playerId: string) => void;
}

export const TeamsScreen: React.FC<TeamsScreenProps> = ({
  initialSelectedTeamId,
  onClearInitialTeam,
  onSelectPlayer,
}) => {
  const {
    snapshot,
    session,
    saveTeam,
    deleteTeam,
    assignTeamGroup,
    randomizeTeamGroups,
    uploadMedia,
    showToast,
  } = useTournament();

  const isDirector = session.role === 'DIRECTOR';
  const [selectedTeamId, setSelectedTeamId] = useState<string | null>(initialSelectedTeamId);
  const [editingTeam, setEditingTeam] = useState<Team | null | 'NEW'>(null);

  // Sync incoming navigation jump from HomeScreen
  React.useEffect(() => {
    if (initialSelectedTeamId) {
      setSelectedTeamId(initialSelectedTeamId);
      onClearInitialTeam();
    }
  }, [initialSelectedTeamId, onClearInitialTeam]);

  const groupATeams = useMemo(
    () => snapshot.teams.filter((t) => t.groupCode !== 'B'),
    [snapshot.teams]
  );
  const groupBTeams = useMemo(
    () => snapshot.teams.filter((t) => t.groupCode === 'B'),
    [snapshot.teams]
  );

  const inspectedTeam = selectedTeamId
    ? snapshot.teams.find((t) => t.id === selectedTeamId) ?? null
    : null;
  const inspectedRoster = useMemo(
    () =>
      inspectedTeam
        ? snapshot.players
            .filter((p) => p.player.teamId === inspectedTeam.id)
            .sort((a, b) => a.player.name.localeCompare(b.player.name, 'pt-BR'))
        : [],
    [inspectedTeam, snapshot.players]
  );

  return (
    <div className="space-y-5">
      <div className="flex flex-wrap items-center justify-between gap-2">
        <div>
          <h2 className="font-heading text-xl font-bold tracking-tight">TIMES & GRUPOS</h2>
          <p className="text-xs" style={{ color: 'var(--text-muted)' }}>
            {snapshot.teams.length} clubes · Toque em um clube para ver o elenco
          </p>
        </div>

        {isDirector && (
          <div className="flex items-center gap-2">
            <button
              type="button"
              onClick={() => void randomizeTeamGroups()}
              className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl border text-xs font-heading font-bold hover:bg-white/5 cursor-pointer"
              style={{ borderColor: 'var(--border)' }}
            >
              <Shuffle className="h-3.5 w-3.5" style={{ color: 'var(--accent)' }} />
              Sortear Grupos
            </button>
            <button
              type="button"
              onClick={() => setEditingTeam('NEW')}
              className="inline-flex items-center gap-1.5 px-3 py-2 rounded-xl text-xs font-heading font-bold cursor-pointer"
              style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
            >
              <Plus className="h-4 w-4" />
              Novo Clube
            </button>
          </div>
        )}
      </div>

      {/* Group A & B sections */}
      {[
        { label: 'GRUPO A', teams: groupATeams },
        { label: 'GRUPO B', teams: groupBTeams },
      ].map((section) => (
        <div key={section.label} className="space-y-2.5">
          <h3
            className="font-heading text-xs font-extrabold tracking-widest uppercase"
            style={{ color: 'var(--accent)' }}
          >
            {section.label} ({section.teams.length})
          </h3>
          <div className="grid grid-cols-1 sm:grid-cols-2 lg:grid-cols-3 gap-3">
            {section.teams.map((team) => {
              const count = snapshot.players.filter((p) => p.player.teamId === team.id).length;
              return (
                <div
                  key={team.id}
                  onClick={() => setSelectedTeamId(team.id)}
                  className="rounded-2xl border p-4 space-y-3 hover:border-[var(--accent)] transition-colors cursor-pointer"
                  style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
                >
                  <div className="flex items-center justify-between gap-2">
                    <div className="flex items-center gap-3 min-w-0">
                      <TeamCrest team={team} size={44} />
                      <div className="min-w-0">
                        <p className="font-heading font-bold text-sm truncate">{team.name}</p>
                        <p className="text-xs" style={{ color: 'var(--text-muted)' }}>
                          {team.shortName} · {count} atletas
                        </p>
                      </div>
                    </div>

                    <div className="flex items-center gap-1 shrink-0">
                      <span
                        className="h-3.5 w-3.5 rounded-full border border-white/20"
                        style={{ backgroundColor: team.primaryColorHex }}
                      />
                      <span
                        className="h-3.5 w-3.5 rounded-full border border-white/20"
                        style={{ backgroundColor: team.secondaryColorHex }}
                      />
                    </div>
                  </div>

                  {isDirector && (
                    <div
                      className="flex items-center justify-between gap-2 pt-2.5 border-t"
                      style={{ borderColor: 'var(--border)' }}
                      onClick={(e) => e.stopPropagation()}
                    >
                      <div className="flex items-center gap-1">
                        {(['A', 'B'] as GroupCode[]).map((g) => (
                          <button
                            key={g}
                            type="button"
                            onClick={() => void assignTeamGroup(team.id, g)}
                            className="px-2.5 py-1 rounded-lg text-[11px] font-heading font-bold border cursor-pointer"
                            style={
                              team.groupCode === g
                                ? {
                                    backgroundColor: 'var(--accent)',
                                    color: 'var(--on-accent)',
                                    borderColor: 'var(--accent)',
                                  }
                                : { borderColor: 'var(--border)', color: 'var(--text-muted)' }
                            }
                          >
                            Grupo {g}
                          </button>
                        ))}
                      </div>

                      <div className="flex items-center gap-1">
                        <button
                          type="button"
                          onClick={() => setEditingTeam(team)}
                          aria-label="Editar clube"
                          className="h-8 w-8 rounded-lg flex items-center justify-center hover:bg-white/10 cursor-pointer"
                        >
                          <Pencil className="h-4 w-4" />
                        </button>
                        <button
                          type="button"
                          onClick={() => {
                            if (window.confirm(`Remover ${team.name}?`)) {
                              void deleteTeam(team.id);
                            }
                          }}
                          aria-label="Remover clube"
                          className="h-8 w-8 rounded-lg flex items-center justify-center text-red-400 hover:bg-red-500/15 cursor-pointer"
                        >
                          <Trash2 className="h-4 w-4" />
                        </button>
                      </div>
                    </div>
                  )}
                </div>
              );
            })}
          </div>
        </div>
      ))}

      {/* Unified Squad Modal (No Starter/Reserve Labels) */}
      <Modal
        open={Boolean(inspectedTeam)}
        title={inspectedTeam ? `${inspectedTeam.name} · Elenco` : 'Elenco'}
        onClose={() => setSelectedTeamId(null)}
      >
        {inspectedTeam && (
          <div className="space-y-3">
            <div className="flex items-center gap-3">
              <TeamCrest team={inspectedTeam} size={48} />
              <div>
                <p className="font-heading font-bold text-base">{inspectedTeam.name}</p>
                <p className="text-xs" style={{ color: 'var(--text-muted)' }}>
                  Grupo {inspectedTeam.groupCode} · {inspectedRoster.length} jogadores
                </p>
              </div>
            </div>

            {inspectedRoster.length === 0 ? (
              <div className="py-6 text-center text-sm" style={{ color: 'var(--text-muted)' }}>
                <Users className="h-7 w-7 mx-auto mb-2 opacity-50" />
                Nenhum atleta vinculado a este clube.
              </div>
            ) : (
              <div className="space-y-2">
                {inspectedRoster.map((pws) => (
                  <button
                    key={pws.player.id}
                    type="button"
                    onClick={() => {
                      setSelectedTeamId(null);
                      onSelectPlayer(pws.player.id);
                    }}
                    className="w-full flex items-center justify-between gap-3 px-3 py-2.5 rounded-xl border hover:border-[var(--accent)] transition-colors text-left cursor-pointer"
                    style={{
                      backgroundColor: 'var(--surface-elevated)',
                      borderColor: 'var(--border)',
                    }}
                  >
                    <div className="flex items-center gap-3 min-w-0">
                      <span
                        className="h-8 w-8 rounded-lg flex items-center justify-center font-heading text-xs font-extrabold shrink-0"
                        style={{
                          backgroundColor: 'color-mix(in srgb, var(--accent) 18%, transparent)',
                          color: 'var(--accent)',
                        }}
                      >
                        #{pws.player.jerseyNumber}
                      </span>
                      <div className="min-w-0">
                        <p className="text-sm font-semibold truncate">{pws.player.name}</p>
                        <p className="text-[11px]" style={{ color: 'var(--text-muted)' }}>
                          {pws.player.category}
                        </p>
                      </div>
                    </div>

                    <div className="flex items-center gap-3 text-xs font-heading shrink-0">
                      <span>⚽ {pws.goals}</span>
                      <span>🎯 {pws.assists}</span>
                    </div>
                  </button>
                ))}
              </div>
            )}
          </div>
        )}
      </Modal>

      {/* Create / Edit Team Modal */}
      {editingTeam !== null && (
        <TeamEditorModal
          team={editingTeam === 'NEW' ? null : editingTeam}
          onClose={() => setEditingTeam(null)}
          onUploadCrest={(file) => uploadMedia('crests', file)}
          onSave={async (payload) => {
            try {
              await saveTeam(payload);
              setEditingTeam(null);
            } catch (err) {
              showToast((err as Error).message, 'error');
            }
          }}
        />
      )}
    </div>
  );
};

interface TeamEditorModalProps {
  team: Team | null;
  onClose: () => void;
  onUploadCrest: (file: File) => Promise<string>;
  onSave: (payload: {
    existingId: string | null;
    name: string;
    shortName: string;
    primaryColorHex: string;
    secondaryColorHex: string;
    crestImageKey: string;
    groupCode: GroupCode;
  }) => Promise<void>;
}

const TeamEditorModal: React.FC<TeamEditorModalProps> = ({
  team,
  onClose,
  onUploadCrest,
  onSave,
}) => {
  const [name, setName] = useState(team?.name ?? '');
  const [shortName, setShortName] = useState(team?.shortName ?? '');
  const [primaryColorHex, setPrimaryColorHex] = useState(team?.primaryColorHex ?? '#132054');
  const [secondaryColorHex, setSecondaryColorHex] = useState(team?.secondaryColorHex ?? '#D4AF37');
  const [crestImageKey, setCrestImageKey] = useState(
    team?.crestImageKey ?? 'drawable:crest_sabadou'
  );
  const [groupCode, setGroupCode] = useState<GroupCode>(team?.groupCode ?? 'A');
  const [uploading, setUploading] = useState(false);

  const handleFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setUploading(true);
    try {
      const url = await onUploadCrest(file);
      setCrestImageKey(url);
    } finally {
      setUploading(false);
    }
  };

  return (
    <Modal open title={team ? 'Editar Clube' : 'Novo Clube'} onClose={onClose}>
      <form
        className="space-y-4"
        onSubmit={(e) => {
          e.preventDefault();
          void onSave({
            existingId: team?.id ?? null,
            name,
            shortName,
            primaryColorHex,
            secondaryColorHex,
            crestImageKey,
            groupCode,
          });
        }}
      >
        <div className="grid grid-cols-1 sm:grid-cols-3 gap-3">
          <label className="sm:col-span-2 block space-y-1">
            <span className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
              Nome do Clube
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
          <label className="block space-y-1">
            <span className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
              Sigla
            </span>
            <input
              type="text"
              maxLength={5}
              value={shortName}
              onChange={(e) => setShortName(e.target.value.toUpperCase())}
              className="w-full px-3 py-2.5 rounded-xl border bg-transparent text-sm uppercase"
              style={{ borderColor: 'var(--border)' }}
            />
          </label>
        </div>

        <div className="grid grid-cols-3 gap-3">
          <label className="block space-y-1">
            <span className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
              Cor 1
            </span>
            <input
              type="color"
              value={primaryColorHex}
              onChange={(e) => setPrimaryColorHex(e.target.value)}
              className="w-full h-10 rounded-xl border bg-transparent cursor-pointer"
              style={{ borderColor: 'var(--border)' }}
            />
          </label>
          <label className="block space-y-1">
            <span className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
              Cor 2
            </span>
            <input
              type="color"
              value={secondaryColorHex}
              onChange={(e) => setSecondaryColorHex(e.target.value)}
              className="w-full h-10 rounded-xl border bg-transparent cursor-pointer"
              style={{ borderColor: 'var(--border)' }}
            />
          </label>
          <label className="block space-y-1">
            <span className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
              Grupo
            </span>
            <select
              value={groupCode}
              onChange={(e) => setGroupCode(e.target.value as GroupCode)}
              className="w-full h-10 px-2 rounded-xl border text-sm"
              style={{ backgroundColor: 'var(--surface-elevated)', borderColor: 'var(--border)' }}
            >
              <option value="A">Grupo A</option>
              <option value="B">Grupo B</option>
            </select>
          </label>
        </div>

        <div className="space-y-2">
          <span className="text-xs font-heading font-semibold" style={{ color: 'var(--text-muted)' }}>
            Escudo (Escolha um padrão ou envie imagem)
          </span>
          <div className="grid grid-cols-6 gap-2">
            {BUNDLED_CREST_OPTIONS.map((opt) => (
              <button
                key={opt.key}
                type="button"
                onClick={() => setCrestImageKey(opt.key)}
                className="p-1 rounded-xl border flex flex-col items-center cursor-pointer"
                style={{
                  borderColor: crestImageKey === opt.key ? 'var(--accent)' : 'var(--border)',
                  backgroundColor:
                    crestImageKey === opt.key
                      ? 'color-mix(in srgb, var(--accent) 18%, transparent)'
                      : 'transparent',
                }}
              >
                <img src={opt.src} alt={opt.label} className="h-9 w-9 rounded-full object-cover" />
              </button>
            ))}
          </div>
          <label className="inline-flex items-center gap-2 px-3 py-2 rounded-xl border text-xs font-heading font-semibold cursor-pointer hover:bg-white/5"
            style={{ borderColor: 'var(--border)' }}
          >
            <Upload className="h-4 w-4" style={{ color: 'var(--accent)' }} />
            {uploading ? 'Enviando escudo...' : 'Enviar imagem do escudo'}
            <input type="file" accept="image/*" className="hidden" onChange={(e) => void handleFile(e)} />
          </label>
        </div>

        <button
          type="submit"
          className="w-full min-h-11 rounded-xl font-heading font-bold text-sm cursor-pointer"
          style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
        >
          Salvar Clube
        </button>
      </form>
    </Modal>
  );
};
