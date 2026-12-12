import React, { useMemo, useState } from 'react';
import { ArrowLeft, KeyRound, Lock, Search, ShieldCheck, UserCheck } from 'lucide-react';
import { useTournament } from '../context/TournamentContext';
import { resolvePosterUrl } from '../lib/assets';
import { TeamCrest } from '../components/TeamCrest';

type LoginStep = 'CHOICE' | 'PLAYER_PICK' | 'DIRECTOR_PWD';

export const LoginScreen: React.FC = () => {
  const {
    raw,
    snapshot,
    attemptDirectorLogin,
    loginAsPlayer,
    lockoutRemainingSeconds,
    syncStatus,
  } = useTournament();

  const [step, setStep] = useState<LoginStep>('CHOICE');
  const [search, setSearch] = useState('');
  const [password, setPassword] = useState('');
  const [errorMsg, setErrorMsg] = useState<string | null>(null);

  const posterUrl = resolvePosterUrl(raw.config.customPosterUrl);

  const filteredPlayers = useMemo(() => {
    const q = search.trim().toLowerCase();
    return snapshot.players.filter((pws) => {
      if (!q) return true;
      return (
        pws.player.name.toLowerCase().includes(q) ||
        (pws.team?.name.toLowerCase().includes(q) ?? false)
      );
    });
  }, [snapshot.players, search]);

  const handleDirectorSubmit = (e: React.FormEvent) => {
    e.preventDefault();
    setErrorMsg(null);
    const res = attemptDirectorLogin(password);
    if (!res.ok) {
      setErrorMsg(res.error ?? 'Senha incorreta.');
    }
  };

  return (
    <div
      className="min-h-dvh flex flex-col items-center justify-center px-4 py-8 safe-top safe-bottom"
      style={{ backgroundColor: '#0A0D14', color: '#F8FAFC' }}
    >
      <div className="w-full max-w-md space-y-5">
        {/* Official Tournament Poster (Clean — No Red Badge) */}
        <div
          className="relative overflow-hidden rounded-3xl border shadow-2xl"
          style={{ borderColor: '#263142', backgroundColor: '#000000' }}
        >
          <img
            src={posterUrl}
            alt="Kings League Sabadou"
            className="w-full aspect-[4/3] object-cover object-center"
          />
          <div className="absolute inset-x-0 bottom-0 h-24 bg-gradient-to-t from-[#0A0D14] via-[#0A0D14]/65 to-transparent" />
          <div className="absolute bottom-3 inset-x-4 flex items-end justify-between">
            <div>
              <h1 className="font-display text-3xl font-extrabold tracking-wide text-white leading-none">
                KINGS LEAGUE SABADOU
              </h1>
              <p className="text-xs font-heading text-[#D4AF37] mt-1">
                Temporada {raw.config.seasonNumber} · Oficial
              </p>
            </div>
            <span className="text-[11px] font-heading px-2.5 py-1 rounded-full bg-white/10 text-slate-300 border border-white/10">
              {syncStatus === 'CONNECTED' ? 'Online' : 'Pronto'}
            </span>
          </div>
        </div>

        {/* Step 1: Role Selection */}
        {step === 'CHOICE' && (
          <div
            className="rounded-2xl border p-5 space-y-3.5 shadow-xl"
            style={{ backgroundColor: '#121722', borderColor: '#263142' }}
          >
            <div className="space-y-1">
              <h2 className="font-heading text-lg font-bold">Escolha seu acesso</h2>
              <p className="text-xs text-slate-400">
                Atletas acompanham classificação, jogos e perfil personalizado. A diretoria gerencia súmulas, rodadas e elencos.
              </p>
            </div>

            <button
              type="button"
              onClick={() => {
                setErrorMsg(null);
                setStep('PLAYER_PICK');
              }}
              className="w-full min-h-12 flex items-center justify-center gap-2.5 px-4 py-3.5 rounded-xl font-heading font-bold text-sm transition-transform active:scale-[0.99] cursor-pointer"
              style={{ backgroundColor: '#D4AF37', color: '#0B1120' }}
            >
              <UserCheck className="h-5 w-5" />
              Entrar como Jogador
            </button>

            <button
              type="button"
              onClick={() => {
                setErrorMsg(null);
                setPassword('');
                setStep('DIRECTOR_PWD');
              }}
              className="w-full min-h-12 flex items-center justify-center gap-2.5 px-4 py-3.5 rounded-xl border font-heading font-bold text-sm hover:bg-white/5 transition-colors cursor-pointer"
              style={{ borderColor: '#263142', color: '#F8FAFC' }}
            >
              <ShieldCheck className="h-5 w-5 text-[#D4AF37]" />
              Entrar como Diretoria
            </button>
          </div>
        )}

        {/* Step 2: Direct Athlete Picker */}
        {step === 'PLAYER_PICK' && (
          <div
            className="rounded-2xl border p-4 space-y-3 shadow-xl"
            style={{ backgroundColor: '#121722', borderColor: '#263142' }}
          >
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => setStep('CHOICE')}
                aria-label="Voltar"
                className="h-9 w-9 rounded-lg flex items-center justify-center hover:bg-white/10 cursor-pointer"
              >
                <ArrowLeft className="h-5 w-5" />
              </button>
              <div>
                <h2 className="font-heading text-base font-bold">Selecione seu nome</h2>
                <p className="text-xs text-slate-400">
                  Sua sessão e o Tema Camaleão do seu time ficam salvos neste aparelho.
                </p>
              </div>
            </div>

            <div className="relative">
              <Search className="h-4 w-4 text-slate-400 absolute left-3.5 top-1/2 -translate-y-1/2" />
              <input
                type="text"
                value={search}
                onChange={(e) => setSearch(e.target.value)}
                placeholder="Buscar atleta ou time..."
                className="w-full pl-10 pr-4 py-2.5 rounded-xl border bg-[#0A0D14] text-sm text-white placeholder:text-slate-500 focus:outline-none focus:border-[#D4AF37]"
                style={{ borderColor: '#263142' }}
              />
            </div>

            <div className="max-h-80 overflow-y-auto space-y-1.5 pr-1">
              {filteredPlayers.map((pws) => (
                <button
                  key={pws.player.id}
                  type="button"
                  onClick={() => loginAsPlayer(pws.player.id)}
                  className="w-full flex items-center justify-between gap-3 px-3 py-2.5 rounded-xl border hover:border-[#D4AF37] hover:bg-white/5 transition-colors text-left cursor-pointer"
                  style={{ backgroundColor: '#1A2130', borderColor: '#263142' }}
                >
                  <div className="flex items-center gap-3 min-w-0">
                    <TeamCrest team={pws.team} size={34} />
                    <div className="min-w-0">
                      <p className="text-sm font-semibold text-white truncate">{pws.player.name}</p>
                      <p className="text-xs text-slate-400 truncate">
                        {pws.team ? pws.team.name : 'Sem clube'} · #{pws.player.jerseyNumber}
                      </p>
                    </div>
                  </div>
                  <span className="text-[11px] font-heading px-2 py-0.5 rounded-md bg-white/5 text-slate-300 shrink-0">
                    {pws.player.category}
                  </span>
                </button>
              ))}
              {filteredPlayers.length === 0 && (
                <p className="text-center text-xs text-slate-400 py-6">
                  Nenhum atleta encontrado para "{search}".
                </p>
              )}
            </div>
          </div>
        )}

        {/* Step 3: Director Numeric Password */}
        {step === 'DIRECTOR_PWD' && (
          <form
            onSubmit={handleDirectorSubmit}
            className="rounded-2xl border p-5 space-y-4 shadow-xl"
            style={{ backgroundColor: '#121722', borderColor: '#263142' }}
          >
            <div className="flex items-center gap-2">
              <button
                type="button"
                onClick={() => setStep('CHOICE')}
                aria-label="Voltar"
                className="h-9 w-9 rounded-lg flex items-center justify-center hover:bg-white/10 cursor-pointer"
              >
                <ArrowLeft className="h-5 w-5" />
              </button>
              <div>
                <h2 className="font-heading text-base font-bold">Acesso da Diretoria</h2>
                <p className="text-xs text-slate-400">Digite a senha numérica mestre.</p>
              </div>
            </div>

            <div className="relative">
              <KeyRound className="h-4 w-4 text-[#D4AF37] absolute left-3.5 top-1/2 -translate-y-1/2" />
              <input
                type="password"
                inputMode="numeric"
                pattern="[0-9]*"
                autoComplete="current-password"
                value={password}
                onChange={(e) => setPassword(e.target.value.replace(/\D/g, ''))}
                placeholder="Senha numérica"
                disabled={lockoutRemainingSeconds > 0}
                className="w-full pl-10 pr-4 py-3 rounded-xl border bg-[#0A0D14] text-base tracking-[0.25em] text-white placeholder:tracking-normal placeholder:text-slate-500 focus:outline-none focus:border-[#D4AF37]"
                style={{ borderColor: '#263142' }}
              />
            </div>

            {lockoutRemainingSeconds > 0 && (
              <div className="flex items-center gap-2 text-xs text-red-400 bg-red-950/50 border border-red-500/40 rounded-xl px-3 py-2.5">
                <Lock className="h-4 w-4 shrink-0" />
                <span>Acesso bloqueado por segurança. Aguarde {lockoutRemainingSeconds}s.</span>
              </div>
            )}

            {errorMsg && lockoutRemainingSeconds <= 0 && (
              <p className="text-xs text-red-400 font-medium">{errorMsg}</p>
            )}

            <button
              type="submit"
              disabled={lockoutRemainingSeconds > 0 || password.length === 0}
              className="w-full min-h-12 rounded-xl font-heading font-bold text-sm disabled:opacity-50 cursor-pointer"
              style={{ backgroundColor: '#D4AF37', color: '#0B1120' }}
            >
              Entrar no Painel da Diretoria
            </button>
          </form>
        )}
      </div>
    </div>
  );
};
