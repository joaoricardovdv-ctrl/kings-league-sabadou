import {
  Match,
  MatchDetails,
  MatchEvent,
  PlayoffBracket,
  Player,
  PlayerWithStats,
  Round,
  RoundWithMatches,
  Team,
  TeamStanding,
  TournamentSnapshot,
} from '../types/tournament';

export function formatGoalDifference(gd: number): string {
  return gd > 0 ? `+${gd}` : `${gd}`;
}

export function resolveKnockoutWinner(md: MatchDetails | null): Team | null {
  if (!md) return null;
  if (!md.round.published && !md.match.completed) return null;
  if (md.homeGoals > md.awayGoals) return md.homeTeam;
  if (md.awayGoals > md.homeGoals) return md.awayTeam;
  if (md.hasShootout && md.homeShootout > md.awayShootout) return md.homeTeam;
  if (md.hasShootout && md.awayShootout > md.homeShootout) return md.awayTeam;
  return null;
}

export function buildTournamentSnapshot(
  teams: Team[],
  players: Player[],
  rounds: Round[],
  matches: Match[],
  events: MatchEvent[]
): TournamentSnapshot {
  const teamMap = new Map(teams.map((t) => [t.id, t]));
  const roundMap = new Map(rounds.map((r) => [r.id, r]));
  const eventsByMatch = new Map<string, MatchEvent[]>();

  for (const ev of events) {
    const arr = eventsByMatch.get(ev.matchId);
    if (arr) {
      arr.push(ev);
    } else {
      eventsByMatch.set(ev.matchId, [ev]);
    }
  }

  const matchDetailsList: MatchDetails[] = [];
  for (const match of matches) {
    const round = roundMap.get(match.roundId);
    const homeTeam = teamMap.get(match.homeTeamId);
    const awayTeam = teamMap.get(match.awayTeamId);
    if (!round || !homeTeam || !awayTeam) continue;

    const matchEvents = eventsByMatch.get(match.id) ?? [];
    const normalEvents = matchEvents.filter((e) => e.eventType !== 'SHOOTOUT');
    const shootoutEvents = matchEvents.filter((e) => e.eventType === 'SHOOTOUT');

    const homeGoals = normalEvents.filter(
      (e) => e.teamId === homeTeam.id && (e.eventType === 'GOAL' || e.eventType === 'PENALTY_GOAL')
    ).length;
    const awayGoals = normalEvents.filter(
      (e) => e.teamId === awayTeam.id && (e.eventType === 'GOAL' || e.eventType === 'PENALTY_GOAL')
    ).length;
    const homeShootout = shootoutEvents.filter((e) => e.teamId === homeTeam.id && e.converted).length;
    const awayShootout = shootoutEvents.filter((e) => e.teamId === awayTeam.id && e.converted).length;

    matchDetailsList.push({
      match,
      round,
      homeTeam,
      awayTeam,
      homeGoals,
      awayGoals,
      homeShootout,
      awayShootout,
      hasShootout: shootoutEvents.length > 0,
      normalEvents,
      shootoutEvents,
    });
  }

  const matchesByRound = new Map<string, MatchDetails[]>();
  for (const md of matchDetailsList) {
    const arr = matchesByRound.get(md.round.id);
    if (arr) {
      arr.push(md);
    } else {
      matchesByRound.set(md.round.id, [md]);
    }
  }

  const roundsWithMatches: RoundWithMatches[] = [...rounds]
    .sort((a, b) => a.roundNumber - b.roundNumber)
    .map((round) => ({
      round,
      matches: matchesByRound.get(round.id) ?? [],
    }));

  const groupRounds = roundsWithMatches.filter((r) => r.round.stage !== 'PLAYOFF');
  const turn1Rounds = groupRounds.filter((r) => r.round.turnNumber !== 2);
  const turn2Rounds = groupRounds.filter((r) => r.round.turnNumber === 2);
  const playoffRounds = roundsWithMatches.filter((r) => r.round.stage === 'PLAYOFF');

  const publishedGroupMatches = matchDetailsList.filter(
    (m) => m.round.published && m.round.stage !== 'PLAYOFF'
  );
  const publishedAllMatches = matchDetailsList.filter((m) => m.round.published);

  interface TeamAccum {
    points: number;
    played: number;
    wins: number;
    draws: number;
    losses: number;
    goalsFor: number;
    goalsAgainst: number;
    redCards: number;
    yellowCards: number;
    shootoutWins: number;
  }

  const accumMap = new Map<string, TeamAccum>();
  for (const t of teams) {
    accumMap.set(t.id, {
      points: 0,
      played: 0,
      wins: 0,
      draws: 0,
      losses: 0,
      goalsFor: 0,
      goalsAgainst: 0,
      redCards: 0,
      yellowCards: 0,
      shootoutWins: 0,
    });
  }

  for (const md of publishedGroupMatches) {
    const home = accumMap.get(md.homeTeam.id);
    const away = accumMap.get(md.awayTeam.id);
    if (!home || !away) continue;

    home.played += 1;
    away.played += 1;
    home.goalsFor += md.homeGoals;
    home.goalsAgainst += md.awayGoals;
    away.goalsFor += md.awayGoals;
    away.goalsAgainst += md.homeGoals;

    home.yellowCards += md.normalEvents.filter(
      (e) => e.teamId === md.homeTeam.id && e.eventType === 'YELLOW_CARD'
    ).length;
    away.yellowCards += md.normalEvents.filter(
      (e) => e.teamId === md.awayTeam.id && e.eventType === 'YELLOW_CARD'
    ).length;
    home.redCards += md.normalEvents.filter(
      (e) => e.teamId === md.homeTeam.id && e.eventType === 'RED_CARD'
    ).length;
    away.redCards += md.normalEvents.filter(
      (e) => e.teamId === md.awayTeam.id && e.eventType === 'RED_CARD'
    ).length;

    if (md.homeGoals > md.awayGoals) {
      home.wins += 1;
      home.points += 3;
      away.losses += 1;
    } else if (md.awayGoals > md.homeGoals) {
      away.wins += 1;
      away.points += 3;
      home.losses += 1;
    } else {
      home.draws += 1;
      away.draws += 1;
      if (md.hasShootout && md.homeShootout !== md.awayShootout) {
        if (md.homeShootout > md.awayShootout) {
          home.points += 2;
          home.shootoutWins += 1;
          away.points += 1;
        } else {
          away.points += 2;
          away.shootoutWins += 1;
          home.points += 1;
        }
      } else {
        home.points += 1;
        away.points += 1;
      }
    }
  }

  const compareStandings = (a: TeamStanding, b: TeamStanding): number =>
    b.points - a.points ||
    b.wins - a.wins ||
    b.goalDifference - a.goalDifference ||
    b.goalsFor - a.goalsFor ||
    a.redCards - b.redCards ||
    a.yellowCards - b.yellowCards ||
    a.team.name.localeCompare(b.team.name, 'pt-BR');

  const rawStandings: TeamStanding[] = teams
    .map((team) => {
      const a = accumMap.get(team.id)!;
      return {
        position: 0,
        team,
        points: a.points,
        played: a.played,
        wins: a.wins,
        draws: a.draws,
        losses: a.losses,
        goalsFor: a.goalsFor,
        goalsAgainst: a.goalsAgainst,
        goalDifference: a.goalsFor - a.goalsAgainst,
        redCards: a.redCards,
        yellowCards: a.yellowCards,
        shootoutWins: a.shootoutWins,
      };
    })
    .sort(compareStandings);

  const standings = rawStandings.map((st, idx) => ({ ...st, position: idx + 1 }));
  const groupAStandings = rawStandings
    .filter((st) => st.team.groupCode !== 'B')
    .map((st, idx) => ({ ...st, position: idx + 1 }));
  const groupBStandings = rawStandings
    .filter((st) => st.team.groupCode === 'B')
    .map((st, idx) => ({ ...st, position: idx + 1 }));

  const groupStageTotalRounds = groupRounds.length;
  const groupStagePublishedRounds = groupRounds.filter((r) => r.round.published).length;
  const isPlayoffsUnlocked =
    groupRounds.length > 0 &&
    groupRounds.some((r) => r.matches.length > 0) &&
    groupRounds.every((r) => r.round.published);

  const playoffMatches = playoffRounds.flatMap((r) => r.matches);
  const sf1Match =
    playoffMatches.find((m) => m.match.playoffSlot === 'SF1') ?? playoffMatches[0] ?? null;
  const sf2Match =
    playoffMatches.find((m) => m.match.playoffSlot === 'SF2') ?? playoffMatches[1] ?? null;
  const finalMatchDetails =
    playoffMatches.find((m) => m.match.playoffSlot === 'FINAL') ?? playoffMatches[2] ?? null;

  const sf1Winner = resolveKnockoutWinner(sf1Match);
  const sf2Winner = resolveKnockoutWinner(sf2Match);
  const championTeam = resolveKnockoutWinner(finalMatchDetails);

  const a1Name = groupAStandings[0]?.team.name ?? '1º Grupo A';
  const b2Name = groupBStandings[1]?.team.name ?? '2º Grupo B';
  const b1Name = groupBStandings[0]?.team.name ?? '1º Grupo B';
  const a2Name = groupAStandings[1]?.team.name ?? '2º Grupo A';

  const playoffBracket: PlayoffBracket = {
    isUnlocked: isPlayoffsUnlocked || playoffMatches.length > 0,
    groupStageTotalRounds,
    groupStagePublishedRounds,
    semi1: {
      slot: 'SF1',
      label: 'Semifinal 1',
      homeLabel: sf1Match?.homeTeam.name ?? (isPlayoffsUnlocked ? a1Name : `1º Grupo A (${a1Name})`),
      awayLabel: sf1Match?.awayTeam.name ?? (isPlayoffsUnlocked ? b2Name : `2º Grupo B (${b2Name})`),
      matchDetails: sf1Match,
      winnerTeam: sf1Winner,
    },
    semi2: {
      slot: 'SF2',
      label: 'Semifinal 2',
      homeLabel: sf2Match?.homeTeam.name ?? (isPlayoffsUnlocked ? b1Name : `1º Grupo B (${b1Name})`),
      awayLabel: sf2Match?.awayTeam.name ?? (isPlayoffsUnlocked ? a2Name : `2º Grupo A (${a2Name})`),
      matchDetails: sf2Match,
      winnerTeam: sf2Winner,
    },
    finalMatch: {
      slot: 'FINAL',
      label: 'Grande Final',
      homeLabel: finalMatchDetails?.homeTeam.name ?? sf1Winner?.name ?? 'Vencedor Semi 1',
      awayLabel: finalMatchDetails?.awayTeam.name ?? sf2Winner?.name ?? 'Vencedor Semi 2',
      matchDetails: finalMatchDetails,
      winnerTeam: championTeam,
    },
    championTeam,
  };

  const publishedEvents = publishedAllMatches.flatMap((m) => m.normalEvents);
  const goalsByPlayer = new Map<string, number>();
  const assistsByPlayer = new Map<string, number>();
  const yellowByPlayer = new Map<string, number>();
  const redByPlayer = new Map<string, number>();

  for (const ev of publishedEvents) {
    if (ev.eventType === 'GOAL' || ev.eventType === 'PENALTY_GOAL') {
      if (ev.playerId) goalsByPlayer.set(ev.playerId, (goalsByPlayer.get(ev.playerId) ?? 0) + 1);
      if (ev.assistPlayerId) {
        assistsByPlayer.set(ev.assistPlayerId, (assistsByPlayer.get(ev.assistPlayerId) ?? 0) + 1);
      }
    } else if (ev.eventType === 'YELLOW_CARD' && ev.playerId) {
      yellowByPlayer.set(ev.playerId, (yellowByPlayer.get(ev.playerId) ?? 0) + 1);
    } else if (ev.eventType === 'RED_CARD' && ev.playerId) {
      redByPlayer.set(ev.playerId, (redByPlayer.get(ev.playerId) ?? 0) + 1);
    }
  }

  const playersWithStats: PlayerWithStats[] = [...players]
    .sort((a, b) => {
      const ta = a.teamId ?? 'zzz';
      const tb = b.teamId ?? 'zzz';
      if (ta !== tb) return ta.localeCompare(tb);
      if (a.isStarter !== b.isStarter) return a.isStarter ? -1 : 1;
      return a.name.localeCompare(b.name, 'pt-BR');
    })
    .map((player) => ({
      player,
      team: player.teamId ? teamMap.get(player.teamId) ?? null : null,
      goals: goalsByPlayer.get(player.id) ?? 0,
      assists: assistsByPlayer.get(player.id) ?? 0,
      yellowCards: yellowByPlayer.get(player.id) ?? 0,
      redCards: redByPlayer.get(player.id) ?? 0,
    }));

  const topScorers = playersWithStats
    .filter((p) => p.goals > 0 || p.player.teamId !== null)
    .sort(
      (a, b) =>
        b.goals - a.goals ||
        b.assists - a.assists ||
        a.player.name.localeCompare(b.player.name, 'pt-BR')
    );

  const topAssists = playersWithStats
    .filter((p) => p.assists > 0 || p.player.teamId !== null)
    .sort(
      (a, b) =>
        b.assists - a.assists ||
        b.goals - a.goals ||
        a.player.name.localeCompare(b.player.name, 'pt-BR')
    );

  return {
    teams: [...teams].sort((a, b) => a.name.localeCompare(b.name, 'pt-BR')),
    players: playersWithStats,
    standings,
    groupAStandings,
    groupBStandings,
    rounds: roundsWithMatches,
    groupRounds,
    turn1Rounds,
    turn2Rounds,
    playoffRounds,
    playoffBracket,
    topScorers,
    topAssists,
  };
}

export function buildGroupsCaption(snapshot: TournamentSnapshot): string {
  const lines: string[] = ['🏆 *KINGS LEAGUE SABADOU — GRUPOS A & B*', ''];
  lines.push('*GRUPO A*');
  for (const st of snapshot.groupAStandings) {
    const icon = st.position <= 2 ? '✅' : '🔻';
    lines.push(
      `${icon} ${st.position}º ${st.team.name}: *${st.points} pts* (${st.played}J | ${st.wins}V | SG ${formatGoalDifference(st.goalDifference)})`
    );
  }
  lines.push('', '*GRUPO B*');
  for (const st of snapshot.groupBStandings) {
    const icon = st.position <= 2 ? '✅' : '🔻';
    lines.push(
      `${icon} ${st.position}º ${st.team.name}: *${st.points} pts* (${st.played}J | ${st.wins}V | SG ${formatGoalDifference(st.goalDifference)})`
    );
  }
  return lines.join('\n');
}

export function buildGeneralCaption(snapshot: TournamentSnapshot): string {
  const lines: string[] = ['🏆 *KINGS LEAGUE SABADOU — CLASSIFICAÇÃO GERAL*', ''];
  for (const st of snapshot.standings) {
    lines.push(
      `${st.position}º ${st.team.name} (${st.team.groupCode}) — *${st.points} pts* (${st.played}J | ${st.wins}V ${st.draws}E ${st.losses}D | SG ${formatGoalDifference(st.goalDifference)})`
    );
  }
  if (snapshot.playoffBracket.championTeam) {
    lines.push('', `👑 *CAMPEÃO:* ${snapshot.playoffBracket.championTeam.name}!`);
  }
  const leader = snapshot.topScorers.find((p) => p.goals > 0);
  if (leader) {
    lines.push('', `⚽ Artilheiro: *${leader.player.name}* (${leader.goals} gols)`);
  }
  return lines.join('\n');
}

export function buildRoundCaption(rwm: RoundWithMatches): string {
  const lines: string[] = [
    `⚽ *KINGS LEAGUE SABADOU — ${rwm.round.title}*`,
    `📅 ${rwm.round.dateLabel}`,
    '',
  ];
  for (const md of rwm.matches) {
    const so = md.hasShootout ? ` (SO ${md.homeShootout}-${md.awayShootout})` : '';
    lines.push(`• ${md.homeTeam.shortName} ${md.homeGoals} x ${md.awayGoals} ${md.awayTeam.shortName}${so}`);
  }
  return lines.join('\n');
}

export function buildBracketCaption(snapshot: TournamentSnapshot): string {
  const b = snapshot.playoffBracket;
  const lines = [
    '🔥 *MATA-MATA — KINGS LEAGUE SABADOU*',
    '',
    `• Semifinal 1: ${b.semi1.homeLabel} x ${b.semi1.awayLabel}`,
    `• Semifinal 2: ${b.semi2.homeLabel} x ${b.semi2.awayLabel}`,
    `• Grande Final: ${b.finalMatch.homeLabel} x ${b.finalMatch.awayLabel}`,
  ];
  if (b.championTeam) {
    lines.push('', `🏆 CAMPEÃO: *${b.championTeam.name}*!`);
  }
  return lines.join('\n');
}

export function buildRankingCaption(isTopScorers: boolean, players: PlayerWithStats[]): string {
  const title = isTopScorers
    ? '⚽ *ARTILHARIA — KINGS LEAGUE SABADOU*'
    : '🎯 *ASSISTÊNCIAS — KINGS LEAGUE SABADOU*';
  const lines: string[] = [title, ''];
  players.slice(0, 5).forEach((pws, idx) => {
    const v = isTopScorers ? pws.goals : pws.assists;
    const unit = isTopScorers ? 'gols' : 'assist.';
    lines.push(`${idx + 1}º ${pws.player.name} (${pws.team?.shortName ?? '-'}) — *${v} ${unit}*`);
  });
  return lines.join('\n');
}
