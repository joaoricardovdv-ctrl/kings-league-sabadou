package com.example.data.repository

import com.example.data.local.MatchEventType
import com.example.data.remote.LEAGUE_ID
import com.example.data.remote.MatchDoc
import com.example.data.remote.MatchEventDoc
import com.example.data.remote.PlayerDoc
import com.example.data.remote.RoundDoc
import com.example.data.remote.TeamDoc

data class TeamStanding(
    val position: Int,
    val team: TeamDoc,
    val points: Int,
    val played: Int,
    val wins: Int,
    val draws: Int,
    val losses: Int,
    val goalsFor: Int,
    val goalsAgainst: Int,
    val redCards: Int,
    val yellowCards: Int,
    val shootoutWins: Int
) {
    val goalDifference: Int get() = goalsFor - goalsAgainst
}

data class PlayerWithStats(
    val player: PlayerDoc,
    val team: TeamDoc?,
    val goals: Int,
    val assists: Int,
    val yellowCards: Int,
    val redCards: Int
)

data class MatchDetails(
    val match: MatchDoc,
    val round: RoundDoc,
    val homeTeam: TeamDoc,
    val awayTeam: TeamDoc,
    val homeGoals: Int,
    val awayGoals: Int,
    val homeShootout: Int,
    val awayShootout: Int,
    val hasShootout: Boolean,
    val normalEvents: List<MatchEventDoc>,
    val shootoutEvents: List<MatchEventDoc>
)

data class RoundWithMatches(
    val round: RoundDoc,
    val matches: List<MatchDetails>
)

data class PlayoffSlotPreview(
    val slot: String, // "SF1" | "SF2" | "FINAL"
    val label: String,
    val homeLabel: String,
    val awayLabel: String,
    val matchDetails: MatchDetails?,
    val winnerTeam: TeamDoc?
)

data class PlayoffBracket(
    val isUnlocked: Boolean = false,
    val groupStageTotalRounds: Int = 0,
    val groupStagePublishedRounds: Int = 0,
    val semi1: PlayoffSlotPreview = PlayoffSlotPreview("SF1", "Semifinal 1", "1º Grupo A", "2º Grupo B", null, null),
    val semi2: PlayoffSlotPreview = PlayoffSlotPreview("SF2", "Semifinal 2", "1º Grupo B", "2º Grupo A", null, null),
    val finalMatch: PlayoffSlotPreview = PlayoffSlotPreview("FINAL", "Grande Final", "Venc. Semi 1", "Venc. Semi 2", null, null),
    val championTeam: TeamDoc? = null
)

data class TournamentSnapshot(
    val teams: List<TeamDoc> = emptyList(),
    val players: List<PlayerWithStats> = emptyList(),
    val standings: List<TeamStanding> = emptyList(),
    val groupAStandings: List<TeamStanding> = emptyList(),
    val groupBStandings: List<TeamStanding> = emptyList(),
    val rounds: List<RoundWithMatches> = emptyList(),
    val groupRounds: List<RoundWithMatches> = emptyList(),
    val turn1Rounds: List<RoundWithMatches> = emptyList(),
    val turn2Rounds: List<RoundWithMatches> = emptyList(),
    val playoffRounds: List<RoundWithMatches> = emptyList(),
    val playoffBracket: PlayoffBracket = PlayoffBracket(),
    val topScorers: List<PlayerWithStats> = emptyList(),
    val topAssists: List<PlayerWithStats> = emptyList()
)

data class DoubleRoundRobinSchedule(
    val rounds: List<RoundDoc>,
    val matches: List<MatchDoc>
)

object TournamentCalculator {
    fun buildSnapshot(
        teams: List<TeamDoc>,
        players: List<PlayerDoc>,
        rounds: List<RoundDoc>,
        matches: List<MatchDoc>,
        events: List<MatchEventDoc>
    ): TournamentSnapshot {
        val teamMap = teams.associateBy { it.id }
        val roundMap = rounds.associateBy { it.id }
        val eventsByMatch = events.groupBy { it.matchId }

        val matchDetailsList = matches.mapNotNull { match ->
            val round = roundMap[match.roundId] ?: return@mapNotNull null
            val homeTeam = teamMap[match.homeTeamId] ?: return@mapNotNull null
            val awayTeam = teamMap[match.awayTeamId] ?: return@mapNotNull null
            val matchEvents = eventsByMatch[match.id].orEmpty()

            val normalEvents = matchEvents.filter { it.eventType != MatchEventType.SHOOTOUT }
            val shootoutEvents = matchEvents.filter { it.eventType == MatchEventType.SHOOTOUT }

            val homeGoals = normalEvents.count {
                it.teamId == homeTeam.id && (it.eventType == MatchEventType.GOAL || it.eventType == MatchEventType.PENALTY_GOAL)
            }
            val awayGoals = normalEvents.count {
                it.teamId == awayTeam.id && (it.eventType == MatchEventType.GOAL || it.eventType == MatchEventType.PENALTY_GOAL)
            }
            val homeShootout = shootoutEvents.count { it.teamId == homeTeam.id && it.converted }
            val awayShootout = shootoutEvents.count { it.teamId == awayTeam.id && it.converted }

            MatchDetails(
                match = match,
                round = round,
                homeTeam = homeTeam,
                awayTeam = awayTeam,
                homeGoals = homeGoals,
                awayGoals = awayGoals,
                homeShootout = homeShootout,
                awayShootout = awayShootout,
                hasShootout = shootoutEvents.isNotEmpty(),
                normalEvents = normalEvents,
                shootoutEvents = shootoutEvents
            )
        }

        val matchesByRound = matchDetailsList.groupBy { it.round.id }
        val roundsWithMatches = rounds.sortedBy { it.number }.map { round ->
            RoundWithMatches(
                round = round,
                matches = matchesByRound[round.id].orEmpty()
            )
        }

        val groupRounds = roundsWithMatches.filter { !it.round.playoffStage }
        val turn1Rounds = groupRounds.filter { it.round.turnInt != 2 }
        val turn2Rounds = groupRounds.filter { it.round.turnInt == 2 }
        val playoffRounds = roundsWithMatches.filter { it.round.playoffStage }

        // Group/General table standings count ONLY published GROUP stage matches
        val publishedGroupMatches = matchDetailsList.filter { it.round.published && !it.round.playoffStage }
        val publishedAllMatches = matchDetailsList.filter { it.round.published }

        class TeamAccum {
            var points = 0
            var played = 0
            var wins = 0
            var draws = 0
            var losses = 0
            var goalsFor = 0
            var goalsAgainst = 0
            var redCards = 0
            var yellowCards = 0
            var shootoutWins = 0
        }

        val accumMap = teams.associate { it.id to TeamAccum() }

        for (md in publishedGroupMatches) {
            val homeAcc = accumMap[md.homeTeam.id] ?: continue
            val awayAcc = accumMap[md.awayTeam.id] ?: continue

            homeAcc.played += 1
            awayAcc.played += 1
            homeAcc.goalsFor += md.homeGoals
            homeAcc.goalsAgainst += md.awayGoals
            awayAcc.goalsFor += md.awayGoals
            awayAcc.goalsAgainst += md.homeGoals

            homeAcc.yellowCards += md.normalEvents.count { it.teamId == md.homeTeam.id && it.eventType == MatchEventType.YELLOW_CARD }
            awayAcc.yellowCards += md.normalEvents.count { it.teamId == md.awayTeam.id && it.eventType == MatchEventType.YELLOW_CARD }
            homeAcc.redCards += md.normalEvents.count { it.teamId == md.homeTeam.id && it.eventType == MatchEventType.RED_CARD }
            awayAcc.redCards += md.normalEvents.count { it.teamId == md.awayTeam.id && it.eventType == MatchEventType.RED_CARD }

            when {
                md.homeGoals > md.awayGoals -> {
                    homeAcc.wins += 1
                    homeAcc.points += 3
                    awayAcc.losses += 1
                }
                md.awayGoals > md.homeGoals -> {
                    awayAcc.wins += 1
                    awayAcc.points += 3
                    homeAcc.losses += 1
                }
                else -> {
                    homeAcc.draws += 1
                    awayAcc.draws += 1
                    if (md.hasShootout && md.homeShootout != md.awayShootout) {
                        if (md.homeShootout > md.awayShootout) {
                            homeAcc.points += 2
                            homeAcc.shootoutWins += 1
                            awayAcc.points += 1
                        } else {
                            awayAcc.points += 2
                            awayAcc.shootoutWins += 1
                            homeAcc.points += 1
                        }
                    } else {
                        homeAcc.points += 1
                        awayAcc.points += 1
                    }
                }
            }
        }

        val standingComparator = compareByDescending<TeamStanding> { it.points }
            .thenByDescending { it.wins }
            .thenByDescending { it.goalDifference }
            .thenByDescending { it.goalsFor }
            .thenBy { it.redCards }
            .thenBy { it.yellowCards }
            .thenBy { it.team.name }

        val rawStandings = teams.map { team ->
            val a = accumMap[team.id]!!
            TeamStanding(
                position = 0,
                team = team,
                points = a.points,
                played = a.played,
                wins = a.wins,
                draws = a.draws,
                losses = a.losses,
                goalsFor = a.goalsFor,
                goalsAgainst = a.goalsAgainst,
                redCards = a.redCards,
                yellowCards = a.yellowCards,
                shootoutWins = a.shootoutWins
            )
        }.sortedWith(standingComparator)

        val standings = rawStandings.mapIndexed { idx, st -> st.copy(position = idx + 1) }
        val groupAStandings = rawStandings
            .filter { !it.team.groupCode.equals("B", ignoreCase = true) }
            .mapIndexed { idx, st -> st.copy(position = idx + 1) }
        val groupBStandings = rawStandings
            .filter { it.team.groupCode.equals("B", ignoreCase = true) }
            .mapIndexed { idx, st -> st.copy(position = idx + 1) }

        val groupStageTotalRounds = groupRounds.size
        val groupStagePublishedRounds = groupRounds.count { it.round.published }
        val isPlayoffsUnlocked = groupRounds.isNotEmpty() &&
            groupRounds.any { it.matches.isNotEmpty() } &&
            groupRounds.all { it.round.published }

        val playoffMatches = playoffRounds.flatMap { it.matches }
        val sf1Match = playoffMatches.firstOrNull { it.match.playoffSlot.equals("SF1", ignoreCase = true) }
            ?: playoffMatches.getOrNull(0)
        val sf2Match = playoffMatches.firstOrNull { it.match.playoffSlot.equals("SF2", ignoreCase = true) }
            ?: playoffMatches.getOrNull(1)
        val finalMatchDetails = playoffMatches.firstOrNull { it.match.playoffSlot.equals("FINAL", ignoreCase = true) }
            ?: playoffMatches.getOrNull(2)

        val sf1Winner = resolveKnockoutWinner(sf1Match)
        val sf2Winner = resolveKnockoutWinner(sf2Match)
        val championTeam = resolveKnockoutWinner(finalMatchDetails)

        val a1Name = groupAStandings.getOrNull(0)?.team?.name ?: "1º Grupo A"
        val b2Name = groupBStandings.getOrNull(1)?.team?.name ?: "2º Grupo B"
        val b1Name = groupBStandings.getOrNull(0)?.team?.name ?: "1º Grupo B"
        val a2Name = groupAStandings.getOrNull(1)?.team?.name ?: "2º Grupo A"

        val semi1Preview = PlayoffSlotPreview(
            slot = "SF1",
            label = "Semifinal 1",
            homeLabel = sf1Match?.homeTeam?.name ?: if (isPlayoffsUnlocked) a1Name else "1º Grupo A ($a1Name)",
            awayLabel = sf1Match?.awayTeam?.name ?: if (isPlayoffsUnlocked) b2Name else "2º Grupo B ($b2Name)",
            matchDetails = sf1Match,
            winnerTeam = sf1Winner
        )
        val semi2Preview = PlayoffSlotPreview(
            slot = "SF2",
            label = "Semifinal 2",
            homeLabel = sf2Match?.homeTeam?.name ?: if (isPlayoffsUnlocked) b1Name else "1º Grupo B ($b1Name)",
            awayLabel = sf2Match?.awayTeam?.name ?: if (isPlayoffsUnlocked) a2Name else "2º Grupo A ($a2Name)",
            matchDetails = sf2Match,
            winnerTeam = sf2Winner
        )
        val finalPreview = PlayoffSlotPreview(
            slot = "FINAL",
            label = "Grande Final",
            homeLabel = finalMatchDetails?.homeTeam?.name ?: sf1Winner?.name ?: "Vencedor Semi 1",
            awayLabel = finalMatchDetails?.awayTeam?.name ?: sf2Winner?.name ?: "Vencedor Semi 2",
            matchDetails = finalMatchDetails,
            winnerTeam = championTeam
        )

        val playoffBracket = PlayoffBracket(
            isUnlocked = isPlayoffsUnlocked || playoffMatches.isNotEmpty(),
            groupStageTotalRounds = groupStageTotalRounds,
            groupStagePublishedRounds = groupStagePublishedRounds,
            semi1 = semi1Preview,
            semi2 = semi2Preview,
            finalMatch = finalPreview,
            championTeam = championTeam
        )

        val publishedEvents = publishedAllMatches.flatMap { it.normalEvents }
        val goalsByPlayer = mutableMapOf<String, Int>()
        val assistsByPlayer = mutableMapOf<String, Int>()
        val yellowByPlayer = mutableMapOf<String, Int>()
        val redByPlayer = mutableMapOf<String, Int>()

        for (ev in publishedEvents) {
            when (ev.eventType) {
                MatchEventType.GOAL, MatchEventType.PENALTY_GOAL -> {
                    ev.playerId?.let { pid -> goalsByPlayer[pid] = (goalsByPlayer[pid] ?: 0) + 1 }
                    ev.assistPlayerId?.let { aid -> assistsByPlayer[aid] = (assistsByPlayer[aid] ?: 0) + 1 }
                }
                MatchEventType.YELLOW_CARD -> {
                    ev.playerId?.let { pid -> yellowByPlayer[pid] = (yellowByPlayer[pid] ?: 0) + 1 }
                }
                MatchEventType.RED_CARD -> {
                    ev.playerId?.let { pid -> redByPlayer[pid] = (redByPlayer[pid] ?: 0) + 1 }
                }
                MatchEventType.SHOOTOUT -> Unit
            }
        }

        val playersWithStats = players.sortedWith(
            compareBy<PlayerDoc> { it.teamId ?: "zzz" }
                .thenByDescending { it.starter }
                .thenBy { it.name }
        ).map { player ->
            PlayerWithStats(
                player = player,
                team = player.teamId?.let { teamMap[it] },
                goals = goalsByPlayer[player.id] ?: 0,
                assists = assistsByPlayer[player.id] ?: 0,
                yellowCards = yellowByPlayer[player.id] ?: 0,
                redCards = redByPlayer[player.id] ?: 0
            )
        }

        val topScorers = playersWithStats
            .filter { it.goals > 0 || it.player.teamId != null }
            .sortedWith(
                compareByDescending<PlayerWithStats> { it.goals }
                    .thenByDescending { it.assists }
                    .thenBy { it.player.name }
            )

        val topAssists = playersWithStats
            .filter { it.assists > 0 || it.player.teamId != null }
            .sortedWith(
                compareByDescending<PlayerWithStats> { it.assists }
                    .thenByDescending { it.goals }
                    .thenBy { it.player.name }
            )

        return TournamentSnapshot(
            teams = teams.sortedBy { it.name },
            players = playersWithStats,
            standings = standings,
            groupAStandings = groupAStandings,
            groupBStandings = groupBStandings,
            rounds = roundsWithMatches,
            groupRounds = groupRounds,
            turn1Rounds = turn1Rounds,
            turn2Rounds = turn2Rounds,
            playoffRounds = playoffRounds,
            playoffBracket = playoffBracket,
            topScorers = topScorers,
            topAssists = topAssists
        )
    }

    fun resolveKnockoutWinner(md: MatchDetails?): TeamDoc? {
        if (md == null) return null
        if (!md.round.published && !md.match.completed) return null
        return when {
            md.homeGoals > md.awayGoals -> md.homeTeam
            md.awayGoals > md.homeGoals -> md.awayTeam
            md.hasShootout && md.homeShootout > md.awayShootout -> md.homeTeam
            md.hasShootout && md.awayShootout > md.homeShootout -> md.awayTeam
            else -> null
        }
    }

    /**
     * Generates a Brasileirão-style double round-robin schedule (1º Turno Ida + 2º Turno Volta)
     * using the circle/Berger pairing method. Every pair of teams faces once in Turno 1 without
     * repeating, then plays again in Turno 2 with home/away inverted.
     */
    fun generateDoubleRoundRobinSchedule(
        teams: List<TeamDoc>,
        publishedTurn1Count: Int = 0
    ): DoubleRoundRobinSchedule {
        if (teams.size < 2) return DoubleRoundRobinSchedule(emptyList(), emptyList())

        val ids = teams.map { it.id }.toMutableList()
        if (ids.size % 2 != 0) ids.add("BYE")
        val n = ids.size
        val roundsPerTurn = n - 1
        val matchesPerRound = n / 2

        val fixed = ids.first()
        val rotating = ids.drop(1).toMutableList()

        val turn1PairsByRound = mutableListOf<List<Pair<String, String>>>()
        for (roundIdx in 0 until roundsPerTurn) {
            val circle = listOf(fixed) + rotating
            val roundPairs = mutableListOf<Pair<String, String>>()
            for (i in 0 until matchesPerRound) {
                val t1 = circle[i]
                val t2 = circle[n - 1 - i]
                if (t1 != "BYE" && t2 != "BYE") {
                    val ordered = if ((roundIdx + i) % 2 == 0) t1 to t2 else t2 to t1
                    roundPairs.add(ordered)
                }
            }
            turn1PairsByRound.add(roundPairs)
            val last = rotating.removeAt(rotating.lastIndex)
            rotating.add(0, last)
        }

        val rounds = mutableListOf<RoundDoc>()
        val matches = mutableListOf<MatchDoc>()
        val slotTimes = listOf("16:00", "17:10", "18:20", "19:30")

        var matchSeq = 1
        // 1º Turno
        turn1PairsByRound.forEachIndexed { idx, pairs ->
            val roundNum = idx + 1
            val roundId = "round_$roundNum"
            rounds.add(
                RoundDoc(
                    id = roundId,
                    leagueId = LEAGUE_ID,
                    number = roundNum.toLong(),
                    title = "${roundNum}ª Rodada · 1º Turno",
                    dateLabel = "Data a definir",
                    published = roundNum <= publishedTurn1Count,
                    stage = "GROUP",
                    turnNumber = 1L
                )
            )
            pairs.forEachIndexed { mIdx, (homeId, awayId) ->
                matches.add(
                    MatchDoc(
                        id = "match_${matchSeq++}",
                        leagueId = LEAGUE_ID,
                        roundId = roundId,
                        homeTeamId = homeId,
                        awayTeamId = awayId,
                        scheduledTime = slotTimes.getOrElse(mIdx) { "17:00" },
                        completed = roundNum <= publishedTurn1Count,
                        playoffSlot = null
                    )
                )
            }
        }

        // 2º Turno (mandos invertidos)
        turn1PairsByRound.forEachIndexed { idx, pairs ->
            val roundNum = roundsPerTurn + idx + 1
            val roundId = "round_$roundNum"
            rounds.add(
                RoundDoc(
                    id = roundId,
                    leagueId = LEAGUE_ID,
                    number = roundNum.toLong(),
                    title = "${roundNum}ª Rodada · 2º Turno",
                    dateLabel = "Data a definir",
                    published = false,
                    stage = "GROUP",
                    turnNumber = 2L
                )
            )
            pairs.forEachIndexed { mIdx, (homeId, awayId) ->
                matches.add(
                    MatchDoc(
                        id = "match_${matchSeq++}",
                        leagueId = LEAGUE_ID,
                        roundId = roundId,
                        homeTeamId = awayId,
                        awayTeamId = homeId,
                        scheduledTime = slotTimes.getOrElse(mIdx) { "17:00" },
                        completed = false,
                        playoffSlot = null
                    )
                )
            }
        }

        return DoubleRoundRobinSchedule(rounds = rounds, matches = matches)
    }

    fun formatGoalDifference(gd: Int): String = when {
        gd > 0 -> "+$gd"
        else -> gd.toString()
    }

    fun buildWhatsAppShareText(snapshot: TournamentSnapshot): String {
        val sb = StringBuilder()
        sb.append("*KINGS LEAGUE SABADOU — CLASSIFICAÇÃO OFICIAL*\n")

        if (snapshot.groupAStandings.isNotEmpty() || snapshot.groupBStandings.isNotEmpty()) {
            sb.append("\n*GRUPO A* (1º e 2º Mata-Mata | 3º Rebaixado)\n")
            snapshot.groupAStandings.forEach { st ->
                val zone = if (st.position <= 2) "✅" else "🔻"
                sb.append("$zone ${st.position}º ${st.team.name} — *${st.points} pts* (${st.played}J | ${st.wins}V | SG ${formatGoalDifference(st.goalDifference)})\n")
            }
            sb.append("\n*GRUPO B* (1º e 2º Mata-Mata | 3º Rebaixado)\n")
            snapshot.groupBStandings.forEach { st ->
                val zone = if (st.position <= 2) "✅" else "🔻"
                sb.append("$zone ${st.position}º ${st.team.name} — *${st.points} pts* (${st.played}J | ${st.wins}V | SG ${formatGoalDifference(st.goalDifference)})\n")
            }
        }

        sb.append("\n*CLASSIFICAÇÃO GERAL*\n")
        snapshot.standings.forEach { st ->
            sb.append("${st.position}º ${st.team.name} — *${st.points} pts* (${st.played}J | ${st.wins}V ${st.draws}E ${st.losses}D | SG ${formatGoalDifference(st.goalDifference)})\n")
        }

        val latestPublished = snapshot.rounds.lastOrNull { it.round.published }
        if (latestPublished != null) {
            sb.append("\n*${latestPublished.round.title}*\n")
            latestPublished.matches.forEach { m ->
                val so = if (m.hasShootout) " (SO ${m.homeShootout}-${m.awayShootout})" else ""
                sb.append("• ${m.homeTeam.shortName} ${m.homeGoals} x ${m.awayGoals} ${m.awayTeam.shortName}$so\n")
            }
        }

        if (snapshot.playoffBracket.championTeam != null) {
            sb.append("\n🏆 *CAMPEÃO:* ${snapshot.playoffBracket.championTeam.name}!\n")
        }

        val leader = snapshot.topScorers.firstOrNull { it.goals > 0 }
        if (leader != null) {
            sb.append("\nArtilheiro: *${leader.player.name}* (${leader.goals} gols)")
        }
        return sb.toString()
    }
}
