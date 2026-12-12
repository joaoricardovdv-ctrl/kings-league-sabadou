package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.MatchEventType
import com.example.data.remote.LEAGUE_ID
import com.example.data.remote.MatchDoc
import com.example.data.remote.MatchEventDoc
import com.example.data.remote.RoundDoc
import com.example.data.repository.TournamentCalculator
import com.example.data.repository.TournamentSeedData
import com.example.ui.share.ShareCardRenderer
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ShareCardRendererTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
    }

    @Test
    fun `all official 1080x1350 Canvas share cards render cleanly with non-empty captions`() {
        val teams = TournamentSeedData.teams()
        val players = TournamentSeedData.players()
        val baseRounds = TournamentSeedData.rounds()
        val baseMatches = TournamentSeedData.matches()
        val baseEvents = TournamentSeedData.events()

        val sfRound = RoundDoc("r_sf", LEAGUE_ID, 11L, "Semifinais · Mata-Mata", "Sábado", published = true, stage = "PLAYOFF", turnNumber = 0L)
        val sfMatch = MatchDoc("m_sf1", LEAGUE_ID, "r_sf", teams[0].id, teams[3].id, "18:00", completed = true, playoffSlot = "SF1")
        val sfEvent = MatchEventDoc("e_sf", LEAGUE_ID, "m_sf1", teams[0].id, players[0].id, players[0].name, null, null, MatchEventType.GOAL.name, true, "12'")

        val snapshot = TournamentCalculator.buildSnapshot(
            teams = teams,
            players = players,
            rounds = baseRounds + sfRound,
            matches = baseMatches + sfMatch,
            events = baseEvents + sfEvent
        )

        val groupsBmp = ShareCardRenderer.renderGroupsCard(context, snapshot)
        assertEquals(1080, groupsBmp.width)
        assertEquals(1350, groupsBmp.height)

        val generalBmp = ShareCardRenderer.renderGeneralStandingsCard(context, snapshot)
        assertEquals(1080, generalBmp.width)
        assertEquals(1350, generalBmp.height)

        val roundBmp = ShareCardRenderer.renderRoundResultsCard(context, snapshot.turn1Rounds.first())
        assertEquals(1080, roundBmp.width)
        assertEquals(1350, roundBmp.height)

        val bracketBmp = ShareCardRenderer.renderBracketCard(context, snapshot)
        assertEquals(1080, bracketBmp.width)
        assertEquals(1350, bracketBmp.height)

        val scorersBmp = ShareCardRenderer.renderTopRankingCard(context, isTopScorers = true, players = snapshot.topScorers)
        assertEquals(1080, scorersBmp.width)
        assertEquals(1350, scorersBmp.height)

        val assistsBmp = ShareCardRenderer.renderTopRankingCard(context, isTopScorers = false, players = snapshot.topAssists)
        assertEquals(1080, assistsBmp.width)
        assertEquals(1350, assistsBmp.height)

        assertTrue(ShareCardRenderer.buildGroupsCaption(snapshot).contains("GRUPO A"))
        assertTrue(ShareCardRenderer.buildGeneralCaption(snapshot).contains("CLASSIFICAÇÃO GERAL"))
        assertTrue(ShareCardRenderer.buildRoundCaption(snapshot.turn1Rounds.first()).contains("1ª Rodada"))
        assertTrue(ShareCardRenderer.buildBracketCaption(snapshot).contains("Semifinal 1"))
        assertTrue(ShareCardRenderer.buildRankingCaption(true, snapshot.topScorers).contains("ARTILHARIA"))
        assertTrue(ShareCardRenderer.buildRankingCaption(false, snapshot.topAssists).contains("ASSISTÊNCIAS"))
    }
}
