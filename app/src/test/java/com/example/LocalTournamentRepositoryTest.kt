package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.MatchEventType
import com.example.data.repository.LocalTournamentRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class LocalTournamentRepositoryTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "kings_local_tournament.json").delete()
    }

    @Test
    fun `initial seed loads 6 teams 28 official mensalistas 14 convidados 10 rounds and zeroed stats`() = runBlocking {
        val repo = LocalTournamentRepository(context)
        val snapshot = repo.observeTournamentSnapshot().first()
        assertEquals(6, snapshot.teams.size)
        assertEquals(42, snapshot.players.size)
        assertEquals(28, snapshot.players.count { it.player.category == "Mensalista" })
        assertEquals(14, snapshot.players.count { it.player.category == "Convidado" })
        assertTrue(snapshot.players.groupBy { it.player.teamId }.values.all { it.size == 7 })
        com.example.data.repository.TournamentSeedData.officialMensalistas.forEach { officialName ->
            assertTrue("Missing official player $officialName", snapshot.players.any { it.player.name == officialName })
        }
        assertEquals(10, snapshot.rounds.size)
        assertEquals(5, snapshot.turn1Rounds.size)
        assertEquals(5, snapshot.turn2Rounds.size)
        assertTrue(snapshot.rounds.all { !it.round.published })
        assertEquals(3, snapshot.groupAStandings.size)
        assertEquals(3, snapshot.groupBStandings.size)
        assertEquals(6, snapshot.standings.size)
        assertTrue(snapshot.standings.all { it.points == 0 && it.played == 0 && it.goalsFor == 0 && it.goalsAgainst == 0 })
        assertTrue(snapshot.players.all { it.goals == 0 && it.assists == 0 && it.yellowCards == 0 && it.redCards == 0 })
    }

    @Test
    fun `director group draw, calendar generation, playoffs, and season reset persist cleanly`() = runBlocking {
        val repo = LocalTournamentRepository(context)

        // Manual group assignment and randomized draw maintain 3+3 split for 6 teams
        val initialTeams = repo.observeTournamentSnapshot().first().teams
        assertTrue(repo.assignTeamGroup(initialTeams.first().id, "B").isSuccess)
        assertEquals("B", repo.observeTournamentSnapshot().first().teams.first { it.id == initialTeams.first().id }.groupCode)

        assertTrue(repo.randomizeTeamGroups().isSuccess)
        val afterDraw = repo.observeTournamentSnapshot().first()
        assertEquals(3, afterDraw.groupAStandings.size)
        assertEquals(3, afterDraw.groupBStandings.size)

        // Add 7th club and create round
        assertTrue(repo.saveTeam(null, "Leões FC", "LEO", "#112233", "#FFD700", "drawable:crest_sabadou", "A").isSuccess)
        val roundId = repo.createRound(11, "11ª Rodada Extra", "Último Sábado", "GROUP", 2).getOrThrow()

        // Reload from disk in a fresh repository instance
        val reloaded = LocalTournamentRepository(context)
        val snapshot = reloaded.observeTournamentSnapshot().first()
        assertEquals(7, snapshot.teams.size)
        assertTrue(snapshot.teams.any { it.name == "Leões FC" && it.shortName == "LEO" && it.groupCode == "A" })
        assertTrue(snapshot.rounds.any { it.round.id == roundId && !it.round.published && it.round.turnInt == 2 })

        // Add match, goal event, publish round, then generate playoff semifinals and final
        val round11 = snapshot.rounds.first { it.round.id == roundId }
        val p1 = snapshot.players.first().player
        val teams = snapshot.teams
        assertTrue(reloaded.addMatch(roundId, teams[0].id, teams[1].id, "18:00").isSuccess)
        val updatedSnap = reloaded.observeTournamentSnapshot().first()
        val m = updatedSnap.rounds.first { it.round.id == roundId }.matches.first().match
        assertTrue(reloaded.addMatchEvent(m.id, teams[0].id, p1, null, MatchEventType.GOAL, true, "10'").isSuccess)
        assertTrue(reloaded.publishRound(round11.round, listOf(m)).isSuccess)
        assertTrue(reloaded.observeTournamentSnapshot().first().rounds.first { it.round.id == roundId }.round.published)

        val semisRoundId = reloaded.generatePlayoffSemifinals(teams[0], teams[3], teams[2], teams[1]).getOrThrow()
        assertTrue(reloaded.observeTournamentSnapshot().first().playoffRounds.any { it.round.id == semisRoundId })

        val finalRoundId = reloaded.generatePlayoffFinal(teams[0], teams[2]).getOrThrow()
        assertTrue(reloaded.observeTournamentSnapshot().first().playoffRounds.any { it.round.id == finalRoundId })

        // Regenerate double round robin calendar
        assertTrue(reloaded.generateDoubleRoundRobinCalendar().isSuccess)
        val afterCalendar = reloaded.observeTournamentSnapshot().first()
        assertTrue(afterCalendar.turn1Rounds.isNotEmpty() && afterCalendar.turn2Rounds.isNotEmpty())

        // Reset season clears all rounds/matches/events
        assertTrue(reloaded.resetTournamentSeason(1L).isSuccess)
        val afterReset = reloaded.observeTournamentSnapshot().first()
        assertEquals(0, afterReset.rounds.size)
        assertEquals(2L, reloaded.seasonNumberFlow.first())
    }
}
