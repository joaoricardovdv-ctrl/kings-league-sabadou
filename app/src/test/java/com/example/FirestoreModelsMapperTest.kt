package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.MatchEventType
import com.example.data.remote.LEAGUE_ID
import com.example.data.remote.LeagueConfigDoc
import com.example.data.remote.MatchDoc
import com.example.data.remote.MatchEventDoc
import com.example.data.remote.PlayerDoc
import com.example.data.remote.RoundDoc
import com.example.data.remote.TeamDoc
import com.example.data.remote.UserSessionDoc
import com.google.firebase.FirebaseApp
import com.google.firebase.firestore.DocumentReference
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.util.CustomClassMapper
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class FirestoreModelsMapperTest {

    private lateinit var docRef: DocumentReference

    @Before
    fun setUp() {
        val context = ApplicationProvider.getApplicationContext<Context>()
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }
        val db = FirebaseFirestore.getInstance(context.getString(R.string.firestore_database_id))
        docRef = db.collection("test").document("doc_1")
    }

    private fun <T> mapTo(data: Map<String, Any?>, clazz: Class<T>): T =
        CustomClassMapper.convertToCustomClass(data, clazz, docRef)

    @Test
    fun `all Firestore document models deserialize cleanly via CustomClassMapper including group and playoff fields`() {
        val user = mapTo(
            mapOf(
                "userId" to "uid_1",
                "email" to "atleta@gmail.com",
                "displayName" to "Sostinho",
                "role" to "player",
                "playerId" to "p_sab_1",
                "themePreference" to "CLUB_CHAMELEON"
            ),
            UserSessionDoc::class.java
        )
        assertEquals("doc_1", user.id)
        assertEquals("uid_1", user.userId)
        assertEquals("p_sab_1", user.playerId)

        val config = mapTo(
            mapOf(
                "leagueId" to LEAGUE_ID,
                "masterCode" to "123456",
                "seasonNumber" to 1L,
                "ownerUid" to "uid_1"
            ),
            LeagueConfigDoc::class.java
        )
        assertEquals("doc_1", config.id)
        assertEquals("123456", config.masterCode)

        val team = mapTo(
            mapOf(
                "leagueId" to LEAGUE_ID,
                "name" to "Sabadou FC",
                "shortName" to "SAB",
                "primaryColorHex" to "#132054",
                "secondaryColorHex" to "#E11D2E",
                "crestImageKey" to "drawable:crest_sabadou",
                "groupCode" to "B"
            ),
            TeamDoc::class.java
        )
        assertEquals("doc_1", team.id)
        assertEquals("Sabadou FC", team.name)
        assertEquals("B", team.groupCode)

        val player = mapTo(
            mapOf(
                "leagueId" to LEAGUE_ID,
                "name" to "Sostinho",
                "teamId" to "team_sabadou",
                "starter" to false,
                "category" to "Convidado",
                "jerseyNumber" to 10L
            ),
            PlayerDoc::class.java
        )
        assertEquals("doc_1", player.id)
        assertEquals("Sostinho", player.name)
        assertFalse(player.starter)
        assertEquals(10, player.jerseyInt)

        val round = mapTo(
            mapOf(
                "leagueId" to LEAGUE_ID,
                "number" to 11L,
                "title" to "Semifinais · Mata-Mata",
                "dateLabel" to "Último Sábado",
                "published" to true,
                "stage" to "PLAYOFF",
                "turnNumber" to 0L
            ),
            RoundDoc::class.java
        )
        assertEquals("doc_1", round.id)
        assertEquals(11, round.numberInt)
        assertTrue(round.published)
        assertTrue(round.playoffStage)
        assertEquals(0, round.turnInt)

        val match = mapTo(
            mapOf(
                "leagueId" to LEAGUE_ID,
                "roundId" to "round_sf",
                "homeTeamId" to "team_sabadou",
                "awayTeamId" to "team_cyber",
                "scheduledTime" to "16:30",
                "completed" to true,
                "playoffSlot" to "SF1"
            ),
            MatchDoc::class.java
        )
        assertEquals("doc_1", match.id)
        assertTrue(match.completed)
        assertEquals("SF1", match.playoffSlot)

        val event = mapTo(
            mapOf(
                "leagueId" to LEAGUE_ID,
                "matchId" to "match_1",
                "teamId" to "team_sabadou",
                "playerId" to "p_sab_1",
                "playerNameSnapshot" to "Sostinho",
                "type" to "PENALTY_GOAL",
                "converted" to true,
                "minuteLabel" to "15'"
            ),
            MatchEventDoc::class.java
        )
        assertEquals("doc_1", event.id)
        assertEquals(MatchEventType.PENALTY_GOAL, event.eventType)
    }
}
