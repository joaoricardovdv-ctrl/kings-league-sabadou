package com.example

import com.example.data.local.MatchEventType
import com.example.data.remote.LEAGUE_ID
import com.example.data.remote.MatchDoc
import com.example.data.remote.MatchEventDoc
import com.example.data.remote.PlayerDoc
import com.example.data.remote.RoundDoc
import com.example.data.remote.TeamDoc
import com.example.data.repository.TournamentCalculator
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TournamentCalculatorTest {

    private val teamA = TeamDoc("t_a", LEAGUE_ID, "Alpha FC", "ALP", "#132054", "#E11D2E", groupCode = "A")
    private val teamB = TeamDoc("t_b", LEAGUE_ID, "Bravo SC", "BRA", "#18181B", "#D4AF37", groupCode = "A")
    private val teamC = TeamDoc("t_c", LEAGUE_ID, "Cobra Utd", "COB", "#065F46", "#10B981", groupCode = "A")
    private val teamD = TeamDoc("t_d", LEAGUE_ID, "Delta AC", "DEL", "#4C1D95", "#06B6D4", groupCode = "B")
    private val teamE = TeamDoc("t_e", LEAGUE_ID, "Estrela FC", "EST", "#065F46", "#D4AF37", groupCode = "B")
    private val teamF = TeamDoc("t_f", LEAGUE_ID, "Fênix SC", "FEN", "#E11D2E", "#18181B", groupCode = "B")

    private val pA1 = PlayerDoc("p_a1", LEAGUE_ID, "Arturo", "t_a", true, "Mensalista", 10L)
    private val pA2 = PlayerDoc("p_a2", LEAGUE_ID, "Beto", "t_a", true, "Mensalista", 7L)
    private val pB1 = PlayerDoc("p_b1", LEAGUE_ID, "Carlos", "t_b", true, "Mensalista", 9L)
    private val pC1 = PlayerDoc("p_c1", LEAGUE_ID, "Davi", "t_c", true, "Mensalista", 11L)
    private val pD1 = PlayerDoc("p_d1", LEAGUE_ID, "Eduardo", "t_d", true, "Mensalista", 8L)

    @Test
    fun `standings award 3 pts for win, 2 pts for shootout win, 1 pt for shootout loss, and compute SG accurately`() {
        val rounds = listOf(
            RoundDoc("r1", LEAGUE_ID, 1L, "1ª Rodada", "Sábado", published = true)
        )
        val matches = listOf(
            MatchDoc("m1", LEAGUE_ID, "r1", "t_a", "t_b", "16:00", completed = true),
            MatchDoc("m2", LEAGUE_ID, "r1", "t_c", "t_d", "17:00", completed = true)
        )
        val events = listOf(
            MatchEventDoc("e1", LEAGUE_ID, "m1", "t_a", "p_a1", "Arturo", "p_a2", "Beto", MatchEventType.GOAL.name, true, "05'"),
            MatchEventDoc("e2", LEAGUE_ID, "m1", "t_a", "p_a1", "Arturo", null, null, MatchEventType.PENALTY_GOAL.name, true, "12'"),
            MatchEventDoc("e3", LEAGUE_ID, "m1", "t_a", "p_a2", "Beto", "p_a1", "Arturo", MatchEventType.GOAL.name, true, "20'"),
            MatchEventDoc("e4", LEAGUE_ID, "m1", "t_b", "p_b1", "Carlos", null, null, MatchEventType.GOAL.name, true, "25'"),

            MatchEventDoc("e5", LEAGUE_ID, "m2", "t_c", "p_c1", "Davi", null, null, MatchEventType.GOAL.name, true, "10'"),
            MatchEventDoc("e6", LEAGUE_ID, "m2", "t_c", "p_c1", "Davi", null, null, MatchEventType.GOAL.name, true, "18'"),
            MatchEventDoc("e7", LEAGUE_ID, "m2", "t_d", "p_d1", "Eduardo", null, null, MatchEventType.GOAL.name, true, "15'"),
            MatchEventDoc("e8", LEAGUE_ID, "m2", "t_d", "p_d1", "Eduardo", null, null, MatchEventType.GOAL.name, true, "30'"),
            MatchEventDoc("s1", LEAGUE_ID, "m2", "t_c", "p_c1", "Davi", null, null, MatchEventType.SHOOTOUT.name, true, ""),
            MatchEventDoc("s2", LEAGUE_ID, "m2", "t_d", "p_d1", "Eduardo", null, null, MatchEventType.SHOOTOUT.name, true, ""),
            MatchEventDoc("s3", LEAGUE_ID, "m2", "t_c", "p_c1", "Davi", null, null, MatchEventType.SHOOTOUT.name, true, ""),
            MatchEventDoc("s4", LEAGUE_ID, "m2", "t_d", "p_d1", "Eduardo", null, null, MatchEventType.SHOOTOUT.name, false, "")
        )

        val snapshot = TournamentCalculator.buildSnapshot(
            teams = listOf(teamA, teamB, teamC, teamD),
            players = listOf(pA1, pA2, pB1, pC1, pD1),
            rounds = rounds,
            matches = matches,
            events = events
        )

        val standings = snapshot.standings
        assertEquals(listOf("t_a", "t_c", "t_d", "t_b"), standings.map { it.team.id })

        val alpha = standings[0]
        assertEquals(3, alpha.points)
        assertEquals(3, alpha.goalsFor)
        assertEquals(1, alpha.goalsAgainst)
        assertEquals(2, alpha.goalDifference)

        val cobra = standings[1]
        assertEquals(2, cobra.points)
        assertEquals(2, cobra.goalsFor)
        assertEquals(0, cobra.goalDifference)
        assertEquals(1, cobra.shootoutWins)

        val delta = standings[2]
        assertEquals(1, delta.points)
        assertEquals(0, delta.goalDifference)

        val bravo = standings[3]
        assertEquals(0, bravo.points)
        assertEquals(-2, bravo.goalDifference)

        val daviStats = snapshot.topScorers.first { it.player.id == "p_c1" }
        assertEquals(2, daviStats.goals)

        val arturoStats = snapshot.topScorers.first { it.player.id == "p_a1" }
        assertEquals(2, arturoStats.goals)
        assertEquals(1, arturoStats.assists)
    }

    @Test
    fun `tiebreakers sort by P then V then SG then GP then fewer Red Cards then fewer Yellow Cards`() {
        val round = RoundDoc("r1", LEAGUE_ID, 1L, "R1", "Sáb", published = true)
        val matches = listOf(
            MatchDoc("m1", LEAGUE_ID, "r1", "t_a", "t_c", "16:00", true),
            MatchDoc("m2", LEAGUE_ID, "r1", "t_b", "t_d", "17:00", true)
        )
        val events = listOf(
            MatchEventDoc("e1", LEAGUE_ID, "m1", "t_a", "p_a1", "A", null, null, MatchEventType.GOAL.name, true, "1'"),
            MatchEventDoc("e2", LEAGUE_ID, "m1", "t_a", "p_a1", "A", null, null, MatchEventType.GOAL.name, true, "2'"),
            MatchEventDoc("e3", LEAGUE_ID, "m1", "t_a", "p_a1", "A", null, null, MatchEventType.GOAL.name, true, "3'"),
            MatchEventDoc("e4", LEAGUE_ID, "m1", "t_a", "p_a1", "A", null, null, MatchEventType.GOAL.name, true, "4'"),
            MatchEventDoc("e5", LEAGUE_ID, "m1", "t_c", "p_c1", "C", null, null, MatchEventType.GOAL.name, true, "5'"),

            MatchEventDoc("e6", LEAGUE_ID, "m2", "t_b", "p_b1", "B", null, null, MatchEventType.GOAL.name, true, "1'"),
            MatchEventDoc("e7", LEAGUE_ID, "m2", "t_b", "p_b1", "B", null, null, MatchEventType.GOAL.name, true, "2'"),
            MatchEventDoc("e8", LEAGUE_ID, "m2", "t_b", "p_b1", "B", null, null, MatchEventType.GOAL.name, true, "3'"),
            MatchEventDoc("c1", LEAGUE_ID, "m1", "t_c", "p_c1", "C", null, null, MatchEventType.RED_CARD.name, true, "9'")
        )

        val snapshot = TournamentCalculator.buildSnapshot(
            teams = listOf(teamA, teamB, teamC, teamD),
            players = listOf(pA1, pB1, pC1, pD1),
            rounds = listOf(round),
            matches = matches,
            events = events
        )

        assertEquals(listOf("t_a", "t_b", "t_c", "t_d"), snapshot.standings.map { it.team.id })

        val tiedMatches = listOf(MatchDoc("m3", LEAGUE_ID, "r1", "t_c", "t_d", "18:00", true))
        val tiedEvents = listOf(
            MatchEventDoc("ec", LEAGUE_ID, "m3", "t_c", "p_c1", "C", null, null, MatchEventType.RED_CARD.name, true, "10'"),
            MatchEventDoc("ed", LEAGUE_ID, "m3", "t_d", "p_d1", "D", null, null, MatchEventType.YELLOW_CARD.name, true, "11'")
        )
        val tiedSnapshot = TournamentCalculator.buildSnapshot(
            teams = listOf(teamC, teamD),
            players = listOf(pC1, pD1),
            rounds = listOf(round),
            matches = tiedMatches,
            events = tiedEvents
        )
        assertEquals(listOf("t_d", "t_c"), tiedSnapshot.standings.map { it.team.id })
    }

    @Test
    fun `double round-robin calendar produces 10 rounds without repeating in Turno 1 and inverts home-away in Turno 2`() {
        val teams = listOf(teamA, teamB, teamC, teamD, teamE, teamF)
        val schedule = TournamentCalculator.generateDoubleRoundRobinSchedule(teams, publishedTurn1Count = 5)

        assertEquals(10, schedule.rounds.size)
        assertEquals(30, schedule.matches.size)

        val turn1Rounds = schedule.rounds.filter { it.turnInt == 1 }
        val turn2Rounds = schedule.rounds.filter { it.turnInt == 2 }
        assertEquals(5, turn1Rounds.size)
        assertEquals(5, turn2Rounds.size)
        assertTrue(turn1Rounds.all { it.published })
        assertTrue(turn2Rounds.all { !it.published })

        val turn1Ids = turn1Rounds.map { it.id }.toSet()
        val turn2Ids = turn2Rounds.map { it.id }.toSet()
        val turn1Matches = schedule.matches.filter { it.roundId in turn1Ids }
        val turn2Matches = schedule.matches.filter { it.roundId in turn2Ids }

        val turn1UnorderedPairs = turn1Matches.map { setOf(it.homeTeamId, it.awayTeamId) }.toSet()
        assertEquals(15, turn1UnorderedPairs.size)

        // Every Turno 1 pairing (H -> A) must appear inverted (A -> H) in Turno 2
        val turn1Ordered = turn1Matches.map { it.homeTeamId to it.awayTeamId }.toSet()
        val turn2Ordered = turn2Matches.map { it.homeTeamId to it.awayTeamId }.toSet()
        turn1Ordered.forEach { (h, a) ->
            assertTrue("Missing inverted return leg $a vs $h", (a to h) in turn2Ordered)
        }
    }

    @Test
    fun `groups A and B split accurately, playoffs unlock only when all group rounds published, and knockout shootout resolves finalist`() {
        val teams = listOf(teamA, teamB, teamC, teamD, teamE, teamF)
        val rGroup = RoundDoc("r1", LEAGUE_ID, 1L, "1ª Rodada", "Sábado", published = true, stage = "GROUP", turnNumber = 1L)
        val rSemi = RoundDoc("r_sf", LEAGUE_ID, 2L, "Semifinais", "Sábado", published = true, stage = "PLAYOFF", turnNumber = 0L)
        val rFinal = RoundDoc("r_fin", LEAGUE_ID, 3L, "Grande Final", "Sábado", published = true, stage = "PLAYOFF", turnNumber = 0L)

        val matches = listOf(
            // Group A: teamA beats teamC 3-0; teamB vs teamC not needed
            MatchDoc("m1", LEAGUE_ID, "r1", "t_a", "t_c", "16:00", completed = true),
            MatchDoc("m2", LEAGUE_ID, "r1", "t_d", "t_f", "17:00", completed = true),
            // SF1: 1ºA (teamA) vs 2ºB (teamE) -> 1-1 normal + teamE wins shootout 2-1
            MatchDoc("m_sf1", LEAGUE_ID, "r_sf", "t_a", "t_e", "18:00", completed = true, playoffSlot = "SF1"),
            // SF2: 1ºB (teamD) vs 2ºA (teamB) -> teamD wins 2-0
            MatchDoc("m_sf2", LEAGUE_ID, "r_sf", "t_d", "t_b", "19:00", completed = true, playoffSlot = "SF2"),
            // FINAL: teamE vs teamD -> teamD wins 3-1
            MatchDoc("m_fin", LEAGUE_ID, "r_fin", "t_e", "t_d", "20:00", completed = true, playoffSlot = "FINAL")
        )
        val events = listOf(
            MatchEventDoc("g1", LEAGUE_ID, "m1", "t_a", "p_a1", "Arturo", null, null, MatchEventType.GOAL.name, true, "5'"),
            MatchEventDoc("g2", LEAGUE_ID, "m2", "t_d", "p_d1", "Eduardo", null, null, MatchEventType.GOAL.name, true, "6'"),
            // SF1 draw 1-1 + shootout for t_e
            MatchEventDoc("sf1_g1", LEAGUE_ID, "m_sf1", "t_a", "p_a1", "Arturo", null, null, MatchEventType.GOAL.name, true, "10'"),
            MatchEventDoc("sf1_g2", LEAGUE_ID, "m_sf1", "t_e", null, "Estrela Jogador", null, null, MatchEventType.GOAL.name, true, "15'"),
            MatchEventDoc("sf1_s1", LEAGUE_ID, "m_sf1", "t_e", null, "Estrela Jogador", null, null, MatchEventType.SHOOTOUT.name, true, ""),
            MatchEventDoc("sf1_s2", LEAGUE_ID, "m_sf1", "t_a", "p_a1", "Arturo", null, null, MatchEventType.SHOOTOUT.name, false, ""),
            // SF2 t_d wins 2-0
            MatchEventDoc("sf2_g1", LEAGUE_ID, "m_sf2", "t_d", "p_d1", "Eduardo", null, null, MatchEventType.GOAL.name, true, "12'"),
            MatchEventDoc("sf2_g2", LEAGUE_ID, "m_sf2", "t_d", "p_d1", "Eduardo", null, null, MatchEventType.GOAL.name, true, "20'"),
            // Final t_d wins 2-0
            MatchEventDoc("fin_g1", LEAGUE_ID, "m_fin", "t_d", "p_d1", "Eduardo", null, null, MatchEventType.GOAL.name, true, "8'"),
            MatchEventDoc("fin_g2", LEAGUE_ID, "m_fin", "t_d", "p_d1", "Eduardo", null, null, MatchEventType.GOAL.name, true, "19'")
        )

        val snapshot = TournamentCalculator.buildSnapshot(
            teams = teams,
            players = listOf(pA1, pB1, pC1, pD1),
            rounds = listOf(rGroup, rSemi, rFinal),
            matches = matches,
            events = events
        )

        // Group A has 3 teams, Group B has 3 teams
        assertEquals(3, snapshot.groupAStandings.size)
        assertEquals(3, snapshot.groupBStandings.size)
        assertEquals("t_a", snapshot.groupAStandings.first().team.id)
        assertEquals("t_d", snapshot.groupBStandings.first().team.id)

        // Group standings must NOT count playoff goals (t_a only has 1 goal from m1, not the 1 from sf1)
        assertEquals(1, snapshot.groupAStandings.first().goalsFor)
        // Player stats DO count playoff normal goals (Eduardo has 1 from m2 + 2 from sf2 + 2 from final = 5)
        assertEquals(5, snapshot.topScorers.first { it.player.id == "p_d1" }.goals)

        // Bracket checks
        assertTrue(snapshot.playoffBracket.isUnlocked)
        assertEquals("t_e", snapshot.playoffBracket.semi1.winnerTeam?.id)
        assertEquals("t_d", snapshot.playoffBracket.semi2.winnerTeam?.id)
        assertNotNull(snapshot.playoffBracket.championTeam)
        assertEquals("t_d", snapshot.playoffBracket.championTeam?.id)

        // Unpublished group round locks playoffs when no playoff matches exist yet
        val lockedSnap = TournamentCalculator.buildSnapshot(
            teams = teams,
            players = listOf(pA1),
            rounds = listOf(rGroup.copy(published = false)),
            matches = listOf(matches.first()),
            events = emptyList()
        )
        assertFalse(lockedSnap.playoffBracket.isUnlocked)
        assertNull(lockedSnap.playoffBracket.championTeam)
    }

    @Test
    fun `unpublished rounds are excluded from standings and rankings until published`() {
        val draftRound = RoundDoc("r_draft", LEAGUE_ID, 1L, "Rascunho", "Sáb", published = false)
        val matches = listOf(MatchDoc("m1", LEAGUE_ID, "r_draft", "t_a", "t_b", "16:00", completed = true))
        val events = listOf(
            MatchEventDoc("e1", LEAGUE_ID, "m1", "t_a", "p_a1", "Arturo", "p_a2", "Beto", MatchEventType.GOAL.name, true, "10'")
        )

        val snapshot = TournamentCalculator.buildSnapshot(
            teams = listOf(teamA, teamB),
            players = listOf(pA1, pA2, pB1),
            rounds = listOf(draftRound),
            matches = matches,
            events = events
        )

        assertTrue(snapshot.standings.all { it.played == 0 && it.points == 0 && it.goalDifference == 0 })
        assertTrue(snapshot.players.all { it.goals == 0 && it.assists == 0 })
        assertEquals(1, snapshot.rounds.size)
        assertEquals(1, snapshot.rounds.first().matches.first().homeGoals)
    }

    @Test
    fun `formatGoalDifference and WhatsApp share summary include Groups, SG, and Top Scorer`() {
        assertEquals("+4", TournamentCalculator.formatGoalDifference(4))
        assertEquals("0", TournamentCalculator.formatGoalDifference(0))
        assertEquals("-3", TournamentCalculator.formatGoalDifference(-3))

        val snapshot = TournamentCalculator.buildSnapshot(
            teams = listOf(teamA, teamD),
            players = listOf(pA1, pD1),
            rounds = listOf(RoundDoc("r1", LEAGUE_ID, 1L, "1ª Rodada", "Sáb", published = true)),
            matches = listOf(MatchDoc("m1", LEAGUE_ID, "r1", "t_a", "t_d", "16:00", true)),
            events = listOf(MatchEventDoc("e1", LEAGUE_ID, "m1", "t_a", "p_a1", "Arturo", null, null, MatchEventType.GOAL.name, true, "5'"))
        )
        val text = TournamentCalculator.buildWhatsAppShareText(snapshot)
        assertTrue(text.contains("GRUPO A"))
        assertTrue(text.contains("GRUPO B"))
        assertTrue(text.contains("SG +1"))
        assertTrue(text.contains("SG -1"))
        assertTrue(text.contains("Arturo"))
    }
}
