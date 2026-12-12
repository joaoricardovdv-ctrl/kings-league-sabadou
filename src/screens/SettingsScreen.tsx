import React, { useState } from 'react';
import {
  AlertTriangle,
  Cloud,
  CloudOff,
  Image as ImageIcon,
  KeyRound,
  LogOut,
  Palette,
  RefreshCw,
  RotateCcw,
  Upload,
} from 'lucide-react';
import { useTournament } from '../context/TournamentContext';
import { ThemePreference } from '../types/tournament';
import { resolvePosterUrl } from '../lib/assets';

export const SettingsScreen: React.FC = () => {
  const {
    raw,
    snapshot,
    session,
    syncStatus,
    syncNote,
    refreshFromSupabase,
    setThemePreference,
    uploadMedia,
    updateCustomPoster,
    changeMasterPassword,
    resetFullSeason,
    logout,
    showToast,
  } = useTournament();

  const isDirector = session.role === 'DIRECTOR';
  const currentPlayer = session.playerId
    ? snapshot.players.find((p) => p.player.id === session.playerId) ?? null
    : null;
  const hasClub = Boolean(currentPlayer?.team);

  // Poster upload state
  const [uploadingPoster, setUploadingPoster] = useState(false);

  // Change password form
  const [currentPwd, setCurrentPwd] = useState('');
  const [newPwd, setNewPwd] = useState('');
  const [pwdFeedback, setPwdFeedback] = useState<string | null>(null);

  // Season reset form
  const [resetPwd, setResetPwd] = useState('');
  const [resetWord, setResetWord] = useState('');
  const [resetFeedback, setResetFeedback] = useState<string | null>(null);
  const [resetting, setResetting] = useState(false);

  const themeOptions: { id: ThemePreference; title: string; desc: string; hidden?: boolean }[] = [
    {
      id: 'CLASSIC_KINGS',
      title: 'Kings Clássico',
      desc: 'Preto fosco e dourado oficial',
    },
    {
      id: 'CLUB_CHAMELEON',
      title: 'Tema Camaleão',
      desc: currentPlayer?.team
        ? `Cores e marca d'água do ${currentPlayer.team.name}`
        : 'Disponível para atletas com clube',
      hidden: isDirector || !hasClub,
    },
    {
      id: 'DARK',
      title: 'Modo Escuro',
      desc: 'Grafite profundo com destaque dourado',
    },
    {
      id: 'LIGHT',
      title: 'Modo Claro',
      desc: 'Fundo claro com alto contraste diurno',
    },
  ];

  const handlePosterFile = async (e: React.ChangeEvent<HTMLInputElement>) => {
    const file = e.target.files?.[0];
    if (!file) return;
    setUploadingPoster(true);
    try {
      const url = await uploadMedia('poster', file);
      await updateCustomPoster(url);
    } catch {
      showToast('Erro ao enviar imagem do pôster.', 'error');
    } finally {
      setUploadingPoster(false);
    }
  };

  const handlePasswordChange = async (e: React.FormEvent) => {
    e.preventDefault();
    setPwdFeedback(null);
    const res = await changeMasterPassword(currentPwd, newPwd);
    setPwdFeedback(res.message);
    if (res.ok) {
      setCurrentPwd('');
      setNewPwd('');
    }
  };

  const handleSeasonReset = async (e: React.FormEvent) => {
    e.preventDefault();
    setResetFeedback(null);
    setResetting(true);
    try {
      const res = await resetFullSeason(resetPwd, resetWord);
      setResetFeedback(res.message);
      if (res.ok) {
        setResetPwd('');
        setResetWord('');
      }
    } finally {
      setResetting(false);
    }
  };

  return (
    <div className="space-y-4">
      <div>
        <h2 className="font-display text-2xl sm:text-3xl font-extrabold tracking-wide leading-none">
          CONFIGURAÇÕES
        </h2>
        <p className="text-xs mt-1" style={{ color: 'var(--text-muted)' }}>
          Aparência, sincronização em nuvem e controles da temporada
        </p>
      </div>

      {/* Theme Selector */}
      <section
        className="rounded-2xl border p-4 space-y-3"
        style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
      >
        <div className="flex items-center gap-2">
          <Palette className="h-4 w-4" style={{ color: 'var(--accent)' }} />
          <h3 className="font-heading text-sm font-bold">Aparência & Tema</h3>
        </div>

        <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
          {themeOptions
            .filter((o) => !o.hidden)
            .map((opt) => {
              const active = session.themePreference === opt.id;
              return (
                <button
                  key={opt.id}
                  type="button"
                  onClick={() => setThemePreference(opt.id)}
                  className="p-3.5 rounded-xl border text-left transition-colors cursor-pointer"
                  style={
                    active
                      ? {
                          borderColor: 'var(--accent)',
                          backgroundColor: 'color-mix(in srgb, var(--accent) 14%, var(--surface-elevated))',
                        }
                      : {
                          borderColor: 'var(--border)',
                          backgroundColor: 'var(--surface-elevated)',
                        }
                  }
                >
                  <p className="font-heading text-sm font-bold">{opt.title}</p>
                  <p className="text-xs mt-0.5" style={{ color: 'var(--text-muted)' }}>
                    {opt.desc}
                  </p>
                </button>
              );
            })}
        </div>
      </section>

      {/* Supabase Sync Status */}
      <section
        className="rounded-2xl border p-4 flex flex-wrap items-center justify-between gap-3"
        style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
      >
        <div className="flex items-center gap-3 min-w-0">
          {syncStatus === 'CONNECTED' ? (
            <Cloud className="h-5 w-5 text-emerald-500 shrink-0" />
          ) : (
            <CloudOff className="h-5 w-5 text-amber-400 shrink-0" />
          )}
          <div className="min-w-0">
            <p className="font-heading text-sm font-bold">Banco Compartilhado Supabase</p>
            <p className="text-xs" style={{ color: 'var(--text-muted)' }}>
              {syncNote}
            </p>
          </div>
        </div>

        <button
          type="button"
          onClick={() => void refreshFromSupabase()}
          className="min-h-10 px-3.5 rounded-xl border text-xs font-heading font-bold inline-flex items-center gap-1.5 cursor-pointer"
          style={{ borderColor: 'var(--border)', backgroundColor: 'var(--surface-elevated)' }}
        >
          <RefreshCw className={`h-3.5 w-3.5 ${syncStatus === 'SYNCING' ? 'animate-spin' : ''}`} />
          Sincronizar Agora
        </button>
      </section>

      {/* Director Only Controls */}
      {isDirector && (
        <>
          {/* Poster Management */}
          <section
            className="rounded-2xl border p-4 space-y-3"
            style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
          >
            <div className="flex items-center gap-2">
              <ImageIcon className="h-4 w-4" style={{ color: 'var(--accent)' }} />
              <h3 className="font-heading text-sm font-bold">Arte Oficial da Tela Inicial</h3>
            </div>

            <div className="flex flex-col sm:flex-row items-center gap-4">
              <img
                src={resolvePosterUrl(raw.config.customPosterUrl)}
                alt="Pôster oficial"
                className="w-36 h-24 rounded-xl object-cover border shrink-0"
                style={{ borderColor: 'var(--border)' }}
              />
              <div className="flex flex-wrap gap-2">
                <label
                  className="min-h-10 px-3.5 rounded-xl text-xs font-heading font-bold inline-flex items-center gap-1.5 cursor-pointer"
                  style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
                >
                  <Upload className="h-3.5 w-3.5" />
                  {uploadingPoster ? 'Enviando...' : 'Enviar Nova Arte'}
                  <input
                    type="file"
                    accept="image/*"
                    className="hidden"
                    disabled={uploadingPoster}
                    onChange={(e) => void handlePosterFile(e)}
                  />
                </label>

                {raw.config.customPosterUrl && (
                  <button
                    type="button"
                    onClick={() => void updateCustomPoster(null)}
                    className="min-h-10 px-3.5 rounded-xl border text-xs font-heading font-bold inline-flex items-center gap-1.5 cursor-pointer"
                    style={{ borderColor: 'var(--border)' }}
                  >
                    <RotateCcw className="h-3.5 w-3.5" />
                    Restaurar Padrão
                  </button>
                )}
              </div>
            </div>
          </section>

          {/* Change Director Master Password */}
          <section
            className="rounded-2xl border p-4 space-y-3"
            style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
          >
            <div className="flex items-center gap-2">
              <KeyRound className="h-4 w-4" style={{ color: 'var(--accent)' }} />
              <h3 className="font-heading text-sm font-bold">Alterar Senha da Diretoria</h3>
            </div>

            <form onSubmit={(e) => void handlePasswordChange(e)} className="space-y-3">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                <input
                  type="password"
                  inputMode="numeric"
                  placeholder="Senha atual"
                  value={currentPwd}
                  onChange={(e) => setCurrentPwd(e.target.value.replace(/\D/g, ''))}
                  className="px-3 py-2.5 rounded-xl border bg-transparent text-sm"
                  style={{ borderColor: 'var(--border)' }}
                />
                <input
                  type="password"
                  inputMode="numeric"
                  placeholder="Nova senha (4 a 12 dígitos)"
                  value={newPwd}
                  onChange={(e) => setNewPwd(e.target.value.replace(/\D/g, ''))}
                  className="px-3 py-2.5 rounded-xl border bg-transparent text-sm"
                  style={{ borderColor: 'var(--border)' }}
                />
              </div>

              {pwdFeedback && (
                <p className="text-xs font-medium" style={{ color: 'var(--accent)' }}>
                  {pwdFeedback}
                </p>
              )}

              <button
                type="submit"
                disabled={!currentPwd || !newPwd}
                className="min-h-10 px-4 rounded-xl text-xs font-heading font-bold cursor-pointer disabled:opacity-40"
                style={{ backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }}
              >
                Atualizar Senha
              </button>
            </form>
          </section>

          {/* Protected Annual Season Reset */}
          <section
            className="rounded-2xl border p-4 space-y-3"
            style={{ backgroundColor: 'var(--surface)', borderColor: 'rgba(239, 68, 68, 0.45)' }}
          >
            <div className="flex items-center gap-2 text-red-400">
              <AlertTriangle className="h-4 w-4" />
              <h3 className="font-heading text-sm font-bold">Reinício Anual da Temporada</h3>
            </div>
            <p className="text-xs" style={{ color: 'var(--text-muted)' }}>
              Zera todas as rodadas, partidas, eventos e desvinculará os atletas dos clubes para iniciar a
              Temporada {raw.config.seasonNumber + 1}. Os clubes e o cadastro dos atletas permanecem salvos.
            </p>

            <form onSubmit={(e) => void handleSeasonReset(e)} className="space-y-3">
              <div className="grid grid-cols-1 sm:grid-cols-2 gap-2.5">
                <input
                  type="password"
                  inputMode="numeric"
                  placeholder="Senha da diretoria"
                  value={resetPwd}
                  onChange={(e) => setResetPwd(e.target.value.replace(/\D/g, ''))}
                  className="px-3 py-2.5 rounded-xl border bg-transparent text-sm"
                  style={{ borderColor: 'var(--border)' }}
                />
                <input
                  type="text"
                  placeholder="Digite REINICIAR"
                  value={resetWord}
                  onChange={(e) => setResetWord(e.target.value)}
                  className="px-3 py-2.5 rounded-xl border bg-transparent text-sm uppercase"
                  style={{ borderColor: 'var(--border)' }}
                />
              </div>

              {resetFeedback && <p className="text-xs font-semibold text-red-400">{resetFeedback}</p>}

              <button
                type="submit"
                disabled={resetting || !resetPwd || resetWord.trim().toUpperCase() !== 'REINICIAR'}
                className="min-h-10 px-4 rounded-xl text-xs font-heading font-bold bg-red-600 text-white hover:bg-red-500 cursor-pointer disabled:opacity-40"
              >
                {resetting ? 'Reiniciando...' : `Iniciar Temporada ${raw.config.seasonNumber + 1}`}
              </button>
            </form>
          </section>
        </>
      )}

      {/* Session Logout */}
      <button
        type="button"
        onClick={logout}
        className="w-full min-h-11 rounded-xl border text-xs font-heading font-bold inline-flex items-center justify-center gap-2 cursor-pointer"
        style={{ borderColor: 'var(--border)', backgroundColor: 'var(--surface)' }}
      >
        <LogOut className="h-4 w-4" />
        Trocar Perfil / Sair da Sessão
      </button>
    </div>
  );
};
