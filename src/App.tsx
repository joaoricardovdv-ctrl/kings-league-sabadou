import React, { useCallback, useState } from 'react';
import { TournamentProvider, useTournament } from './context/TournamentContext';
import { TabId } from './types/tournament';
import { AppShell } from './components/AppShell';
import { LoginScreen } from './screens/LoginScreen';
import { HomeScreen } from './screens/HomeScreen';
import { RoundsScreen } from './screens/RoundsScreen';
import { TeamsScreen } from './screens/TeamsScreen';
import { PlayersScreen } from './screens/PlayersScreen';
import { RankingsScreen } from './screens/RankingsScreen';
import { ProfileScreen } from './screens/ProfileScreen';
import { SettingsScreen } from './screens/SettingsScreen';

const MainApp: React.FC = () => {
  const { session } = useTournament();
  const [activeTab, setActiveTab] = useState<TabId>('home');
  const [pendingTeamId, setPendingTeamId] = useState<string | null>(null);
  const [pendingPlayerId, setPendingPlayerId] = useState<string | null>(null);
  const [pendingRoundId, setPendingRoundId] = useState<string | null>(null);
  const [pendingMatchId, setPendingMatchId] = useState<string | null>(null);

  const handleOpenTeam = useCallback((teamId: string) => {
    setPendingTeamId(teamId);
    setActiveTab('teams');
  }, []);

  const handleOpenPlayer = useCallback((playerId: string) => {
    setPendingPlayerId(playerId);
    setActiveTab('players');
  }, []);

  const handleOpenMatch = useCallback((roundId: string, matchId: string) => {
    setPendingRoundId(roundId);
    setPendingMatchId(matchId);
    setActiveTab('rounds');
  }, []);

  const clearTeam = useCallback(() => setPendingTeamId(null), []);
  const clearPlayer = useCallback(() => setPendingPlayerId(null), []);
  const clearRoundTarget = useCallback(() => {
    setPendingRoundId(null);
    setPendingMatchId(null);
  }, []);

  if (!session.role) {
    return <LoginScreen />;
  }

  return (
    <AppShell activeTab={activeTab} onSelectTab={setActiveTab}>
      {activeTab === 'home' && (
        <HomeScreen onOpenMatch={handleOpenMatch} onOpenTeam={handleOpenTeam} />
      )}
      {activeTab === 'rounds' && (
        <RoundsScreen
          initialRoundId={pendingRoundId}
          initialMatchId={pendingMatchId}
          onClearInitialTarget={clearRoundTarget}
        />
      )}
      {activeTab === 'teams' && (
        <TeamsScreen
          initialSelectedTeamId={pendingTeamId}
          onClearInitialTeam={clearTeam}
          onSelectPlayer={handleOpenPlayer}
        />
      )}
      {activeTab === 'players' && (
        <PlayersScreen initialPlayerId={pendingPlayerId} onClearInitialPlayer={clearPlayer} />
      )}
      {activeTab === 'scorers' && (
        <RankingsScreen isTopScorers onSelectPlayer={handleOpenPlayer} />
      )}
      {activeTab === 'assists' && (
        <RankingsScreen isTopScorers={false} onSelectPlayer={handleOpenPlayer} />
      )}
      {activeTab === 'profile' && (
        <ProfileScreen onOpenSettings={() => setActiveTab('settings')} />
      )}
      {activeTab === 'settings' && <SettingsScreen />}
    </AppShell>
  );
};

export const App: React.FC = () => (
  <TournamentProvider>
    <MainApp />
  </TournamentProvider>
);

export default App;
