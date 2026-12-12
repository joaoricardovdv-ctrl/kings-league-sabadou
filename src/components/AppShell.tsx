import React from 'react';
import {
  Award,
  CalendarDays,
  Cloud,
  CloudOff,
  Flame,
  Home,
  LogOut,
  RefreshCw,
  Settings,
  Shield,
  User,
  Users,
} from 'lucide-react';
import { TabId } from '../types/tournament';
import { useTournament } from '../context/TournamentContext';
import { resolveCrestUrl } from '../lib/assets';
import { TeamCrest } from './TeamCrest';

interface AppShellProps {
  activeTab: TabId;
  onSelectTab: (tab: TabId) => void;
  children: React.ReactNode;
}

const NAV_ITEMS: { id: TabId; label: string; shortLabel: string; icon: React.FC<{ className?: string }> }[] = [
  { id: 'home', label: 'Classificação', shortLabel: 'Home', icon: Home },
  { id: 'rounds', label: 'Rodadas & Mata-Mata', shortLabel: 'Rodadas', icon: CalendarDays },
  { id: 'teams', label: 'Times', shortLabel: 'Times', icon: Shield },
  { id: 'players', label: 'Jogadores', shortLabel: 'Atletas', icon: Users },
  { id: 'scorers', label: 'Artilharia', shortLabel: 'Gols', icon: Flame },
  { id: 'assists', label: 'Assistências', shortLabel: 'Assist.', icon: Award },
  { id: 'profile', label: 'Meu Perfil', shortLabel: 'Perfil', icon: User },
  { id: 'settings', label: 'Configurações', shortLabel: 'Config', icon: Settings },
];

const MOBILE_PRIMARY_TABS: TabId[] = ['home', 'rounds', 'teams', 'players', 'profile'];

export const AppShell: React.FC<AppShellProps> = ({ activeTab, onSelectTab, children }) => {
  const {
    raw,
    snapshot,
    session,
    themeTokens,
    syncStatus,
    refreshFromSupabase,
    logout,
    toast,
    dismissToast,
  } = useTournament();

  const isDirector = session.role === 'DIRECTOR';
  const currentPlayer = session.playerId
    ? snapshot.players.find((p) => p.player.id === session.playerId) ?? null
    : null;
  const watermarkSrc = resolveCrestUrl(themeTokens.watermarkTeam?.crestImageKey);

  return (
    <div
      className="min-h-dvh flex flex-col md:flex-row relative overflow-x-hidden"
      style={{ backgroundColor: 'var(--bg)', color: 'var(--text-primary)' }}
    >
      {/* Club Chameleon Subtle Watermark */}
      {watermarkSrc && (
        <div
          aria-hidden="true"
          className="pointer-events-none fixed inset-0 z-0 flex items-center justify-center opacity-[0.045]"
        >
          <img src={watermarkSrc} alt="" className="w-[420px] h-[420px] object-contain" />
        </div>
      )}

      {/* Desktop / Tablet Sidebar Navigation Rail */}
      <aside
        className="hidden md:flex md:flex-col md:w-64 lg:w-72 shrink-0 border-r z-20 sticky top-0 h-dvh"
        style={{ backgroundColor: 'var(--surface)', borderColor: 'var(--border)' }}
      >
        <div className="p-4 border-b flex items-center gap-3" style={{ borderColor: 'var(--border)' }}>
          <img
            src="/icons/icon-192.png"
            alt="Kings League Sabadou"
            className="h-11 w-11 rounded-xl border object-cover"
            style={{ borderColor: 'var(--accent)' }}
          />
          <div className="min-w-0">
            <h1 className="font-display text-xl font-extrabold tracking-wide leading-tight truncate">
              KINGS SABADOU
            </h1>
            <p className="text-xs font-heading" style={{ color: 'var(--text-muted)' }}>
              Temporada {raw.config.seasonNumber} · {isDirector ? 'Diretoria' : 'Atleta'}
            </p>
          </div>
        </div>

        <nav className="flex-1 overflow-y-auto p-3 space-y-1">
          {NAV_ITEMS.map((item) => {
            const Icon = item.icon;
            const active = activeTab === item.id;
            return (
              <button
                key={item.id}
                type="button"
                onClick={() => onSelectTab(item.id)}
                className="w-full flex items-center gap-3 px-3.5 py-2.5 rounded-xl font-heading text-sm font-semibold transition-all cursor-pointer"
                style={
                  active
                    ? { backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }
                    : { color: 'var(--text-primary)' }
                }
              >
                <Icon className="h-4 w-4 shrink-0" />
                <span className="truncate">{item.label}</span>
              </button>
            );
          })}
        </nav>

        <div className="p-3 border-t space-y-2" style={{ borderColor: 'var(--border)' }}>
          <div
            className="flex items-center justify-between px-3 py-2 rounded-xl border text-xs"
            style={{ backgroundColor: 'var(--surface-elevated)', borderColor: 'var(--border)' }}
          >
            <div className="flex items-center gap-2 min-w-0">
              {syncStatus === 'CONNECTED' ? (
                <Cloud className="h-3.5 w-3.5 text-emerald-500 shrink-0" />
              ) : (
                <CloudOff className="h-3.5 w-3.5 text-amber-400 shrink-0" />
              )}
              <span className="truncate" style={{ color: 'var(--text-muted)' }}>
                {syncStatus === 'CONNECTED'
                  ? 'Supabase Online'
                  : syncStatus === 'SYNCING'
                    ? 'Sincronizando...'
                    : 'Modo Local'}
              </span>
            </div>
            <button
              type="button"
              onClick={() => void refreshFromSupabase()}
              aria-label="Sincronizar agora"
              className="p-1 rounded-md hover:bg-white/10 cursor-pointer"
            >
              <RefreshCw className={`h-3.5 w-3.5 ${syncStatus === 'SYNCING' ? 'animate-spin' : ''}`} />
            </button>
          </div>

          <button
            type="button"
            onClick={logout}
            className="w-full flex items-center justify-center gap-2 px-3 py-2 rounded-xl border text-xs font-heading font-semibold hover:bg-white/5 transition-colors cursor-pointer"
            style={{ borderColor: 'var(--border)', color: 'var(--text-muted)' }}
          >
            <LogOut className="h-3.5 w-3.5" />
            Trocar Perfil / Sair
          </button>
        </div>
      </aside>

      {/* Main Content Area */}
      <div className="flex-1 flex flex-col min-w-0 relative z-10">
        {/* Mobile Top App Bar */}
        <header
          className="md:hidden sticky top-0 z-30 border-b safe-top backdrop-blur-md"
          style={{
            backgroundColor: 'color-mix(in srgb, var(--surface) 92%, transparent)',
            borderColor: 'var(--border)',
          }}
        >
          <div className="flex items-center justify-between px-3.5 py-2.5 gap-2">
            <div className="flex items-center gap-2.5 min-w-0">
              {currentPlayer?.team ? (
                <TeamCrest team={currentPlayer.team} size={32} />
              ) : (
                <img
                  src="/icons/icon-192.png"
                  alt="Kings League Sabadou"
                  className="h-8 w-8 rounded-lg border object-cover"
                  style={{ borderColor: 'var(--accent)' }}
                />
              )}
              <div className="min-w-0">
                <p className="font-display text-lg font-extrabold leading-none tracking-wide truncate">
                  KINGS SABADOU
                </p>
                <p className="text-[11px] truncate" style={{ color: 'var(--text-muted)' }}>
                  {isDirector
                    ? `Diretoria · Temp. ${raw.config.seasonNumber}`
                    : currentPlayer
                      ? `${currentPlayer.player.name}${currentPlayer.team ? ` · ${currentPlayer.team.shortName}` : ''}`
                      : `Temporada ${raw.config.seasonNumber}`}
                </p>
              </div>
            </div>

            <div className="flex items-center gap-1">
              <button
                type="button"
                onClick={() => onSelectTab('scorers')}
                aria-label="Artilharia"
                className="h-9 w-9 rounded-lg flex items-center justify-center transition-colors cursor-pointer"
                style={
                  activeTab === 'scorers'
                    ? { backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }
                    : { color: 'var(--text-muted)' }
                }
              >
                <Flame className="h-4 w-4" />
              </button>
              <button
                type="button"
                onClick={() => onSelectTab('assists')}
                aria-label="Assistências"
                className="h-9 w-9 rounded-lg flex items-center justify-center transition-colors cursor-pointer"
                style={
                  activeTab === 'assists'
                    ? { backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }
                    : { color: 'var(--text-muted)' }
                }
              >
                <Award className="h-4 w-4" />
              </button>
              <button
                type="button"
                onClick={() => onSelectTab('settings')}
                aria-label="Configurações"
                className="h-9 w-9 rounded-lg flex items-center justify-center transition-colors cursor-pointer"
                style={
                  activeTab === 'settings'
                    ? { backgroundColor: 'var(--accent)', color: 'var(--on-accent)' }
                    : { color: 'var(--text-muted)' }
                }
              >
                <Settings className="h-4 w-4" />
              </button>
              <button
                type="button"
                onClick={() => void refreshFromSupabase()}
                aria-label="Sincronizar"
                className="h-9 w-9 rounded-lg flex items-center justify-center cursor-pointer"
                style={{ color: syncStatus === 'CONNECTED' ? '#16A34A' : 'var(--text-muted)' }}
              >
                <RefreshCw className={`h-4 w-4 ${syncStatus === 'SYNCING' ? 'animate-spin' : ''}`} />
              </button>
            </div>
          </div>
        </header>

        {/* Page Body */}
        <main className="flex-1 w-full max-w-4xl mx-auto px-3.5 sm:px-6 pt-4 pb-24 md:pb-10">
          {children}
        </main>

        {/* Mobile Bottom Navigation Bar */}
        <nav
          className="md:hidden fixed bottom-0 inset-x-0 z-30 border-t safe-bottom backdrop-blur-md"
          style={{
            backgroundColor: 'color-mix(in srgb, var(--surface) 96%, transparent)',
            borderColor: 'var(--border)',
          }}
        >
          <div className="grid grid-cols-5 px-1 pt-1.5">
            {MOBILE_PRIMARY_TABS.map((id) => {
              const item = NAV_ITEMS.find((n) => n.id === id)!;
              const Icon = item.icon;
              const active = activeTab === id;
              return (
                <button
                  key={id}
                  type="button"
                  onClick={() => onSelectTab(id)}
                  className="flex flex-col items-center justify-center gap-0.5 py-1.5 rounded-xl transition-colors cursor-pointer"
                  style={{ color: active ? 'var(--accent)' : 'var(--text-muted)' }}
                >
                  <span
                    className="px-3 py-1 rounded-full transition-colors"
                    style={
                      active
                        ? { backgroundColor: 'color-mix(in srgb, var(--accent) 18%, transparent)' }
                        : undefined
                    }
                  >
                    <Icon className="h-5 w-5" />
                  </span>
                  <span className="text-[10px] font-heading font-semibold">{item.shortLabel}</span>
                </button>
              );
            })}
          </div>
        </nav>
      </div>

      {/* Floating Toast Notification */}
      {toast && (
        <div
          onClick={dismissToast}
          className="fixed bottom-20 md:bottom-6 right-4 left-4 md:left-auto md:max-w-sm z-50 px-4 py-3 rounded-xl border shadow-2xl text-sm font-medium cursor-pointer flex items-center justify-between gap-3"
          style={{
            backgroundColor:
              toast.tone === 'error'
                ? '#7F1D1D'
                : toast.tone === 'success'
                  ? '#14532D'
                  : 'var(--surface-elevated)',
            borderColor:
              toast.tone === 'error'
                ? '#EF4444'
                : toast.tone === 'success'
                  ? '#16A34A'
                  : 'var(--accent)',
            color: '#FFFFFF',
          }}
        >
          <span>{toast.text}</span>
        </div>
      )}
    </div>
  );
};
