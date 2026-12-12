package com.example

import android.content.Context
import android.content.Intent
import androidx.core.content.IntentCompat
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.MatchEventType
import com.example.data.local.SessionPreferences
import com.example.data.local.ThemePreference
import com.example.data.local.UserRole
import com.example.data.remote.SupabaseHttpException
import com.example.data.remote.SupabaseKingsClient
import com.example.data.remote.SupabaseSchemaTables
import com.example.data.remote.SupabaseSyncStatus
import com.example.data.repository.LocalTournamentRepository
import com.example.data.repository.SupabaseTournamentRepository
import com.example.data.repository.TournamentCalculator
import com.example.data.repository.TournamentSnapshot
import com.example.ui.share.ShareCardRenderer
import com.example.ui.viewmodel.KingsViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.json.JSONObject
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.Shadows.shadowOf
import org.robolectric.annotation.Config
import java.io.File
import java.io.IOException

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ComprehensiveEndToEndAuditTest {

    private lateinit var context: Context
    private lateinit var storageFile: File

    @Before
    fun setUp() {
        Dispatchers.setMain(Dispatchers.Unconfined)
        context = ApplicationProvider.getApplicationContext()
        storageFile = File(context.filesDir, "kings_local_tournament.json")
        storageFile.delete()
        File(context.cacheDir, "share_cards").deleteRecursively()
    }

    @After
    fun tearDown() = runBlocking {
        val prefs = SessionPreferences(context)
        prefs.logout()
        prefs.setMasterPassword("123456")
        prefs.resetPasswordLockout()
        Dispatchers.resetMain()
    }

    // -------------------------------------------------------------------------
    // 1. DATABASE & LOCAL STORAGE INTEGRITY TESTS
    // -------------------------------------------------------------------------

    @Test
    fun `corrupt or outdated local JSON recovers gracefully to official 6-team seed`() = runBlocking {
        // Case A: corrupted JSON
        storageFile.writeText("{not valid json!!!")
        val repo1 = LocalTournamentRepository(context)
        val snap1 = repo1.observeTournamentSnapshot().first()
        assertEquals(6, snap1.teams.size)
        assertEquals(42, snap1.players.size)
        assertEquals(10, snap1.rounds.size)

        // Case B: legacy schemaVersion = 2 triggers fresh v3 official roster seed
        storageFile.writeText("""{"schemaVersion":2,"teams":[]}""")
        val repo2 = LocalTournamentRepository(context)
        val snap2 = repo2.observeTournamentSnapshot().first()
        assertEquals(6, snap2.teams.size)
        assertEquals(42, snap2.players.size)
        assertEquals(28, snap2.players.count { it.player.category == "Mensalista" })
        assertEquals(14, snap2.players.count { it.player.category == "Convidado" })
        assertTrue(snap2.standings.all { it.points == 0 && it.played == 0 })
    }

    @Test
    fun `database enforces single Google UID per player, blocks slot hijacking, and zeroes stats on replacement`() = runBlocking {
        val repo = LocalTournamentRepository(context)

        // Blank UID rejected
        assertTrue(repo.claimPlayerSlot("p_sab_1", "   ").isFailure)
        // Nonexistent player rejected
        assertTrue(repo.claimPlayerSlot("nonexistent", "uid_a").isFailure)

        // User A claims p_sab_1
        assertTrue(repo.claimPlayerSlot("p_sab_1", "uid_a").isSuccess)
        // Idempotent reclaim by same user succeeds
        assertTrue(repo.claimPlayerSlot("p_sab_1", "uid_a").isSuccess)
        // User B cannot hijack p_sab_1
        assertTrue(repo.claimPlayerSlot("p_sab_1", "uid_b").isFailure)
        // User A cannot claim a second slot p_sab_2 while still holding p_sab_1
        assertTrue(repo.claimPlayerSlot("p_sab_2", "uid_a").isFailure)

        // Disconnect frees slot so User B can claim it
        assertTrue(repo.disconnectPlayerSlot("p_sab_1").isSuccess)
        assertTrue(repo.claimPlayerSlot("p_sab_1", "uid_b").isSuccess)

        // Record a real goal and publish round_1 so scorer has >0 goals before replacement
        val seedSnap = repo.observeTournamentSnapshot().first()
        val round1 = seedSnap.rounds.first { it.round.id == "round_1" }
        val match1 = round1.matches.first().match
        val homeScorer = seedSnap.players.first { it.player.teamId == match1.homeTeamId }.player
        assertTrue(repo.addMatchEvent(match1.id, match1.homeTeamId, homeScorer, null, MatchEventType.GOAL, true, "09'").isSuccess)
        assertTrue(repo.publishRound(round1.round, round1.matches.map { it.match }).isSuccess)

        // Replace player in slot: historical team goals remain, new player starts at 0 goals/assists/cards and unlinked
        val beforeSnap = repo.observeTournamentSnapshot().first()
        val scorer = beforeSnap.players.first { it.player.id == homeScorer.id }
        assertEquals(1, scorer.goals)
        val teamGoalsBefore = beforeSnap.standings.first { it.team.id == scorer.player.teamId }.goalsFor

        assertTrue(
            repo.replacePlayerInSlot(
                oldPlayer = scorer.player,
                newName = "Atleta Novo",
                newCategory = "Convidado",
                newPhotoUri = null,
                newJerseyNumber = 99
            ).isSuccess
        )

        val afterSnap = repo.observeTournamentSnapshot().first()
        val replaced = afterSnap.players.first { it.player.id == scorer.player.id }
        assertEquals("Atleta Novo", replaced.player.name)
        assertEquals(99, replaced.player.jerseyInt)
        assertEquals("Convidado", replaced.player.category)
        assertNull(replaced.player.claimedByUid)
        assertEquals(0, replaced.goals)
        assertEquals(0, replaced.assists)
        assertEquals(0, replaced.yellowCards)
        assertEquals(0, replaced.redCards)
        val teamGoalsAfter = afterSnap.standings.first { it.team.id == scorer.player.teamId }.goalsFor
        assertEquals("Team historical goals must stay intact after player replacement", teamGoalsBefore, teamGoalsAfter)
    }

    @Test
    fun `database validates invalid mutations and blocks duplicate playoff rounds`() = runBlocking {
        val repo = LocalTournamentRepository(context)
        val teams = repo.observeTournamentSnapshot().first().teams

        assertTrue(repo.saveTeam(null, "   ", "AAA", "#000000", "#FFFFFF", "drawable:crest_sabadou", "A").isFailure)
        assertTrue(repo.savePlayer(null, "   ", teams[0].id, true, "Mensalista", 10, null).isFailure)
        assertTrue(repo.assignTeamGroup("invalid_team_id", "B").isFailure)
        assertTrue(repo.addMatch("round_1", teams[0].id, teams[0].id, "17:00").isFailure)

        // Semifinals cannot pair same team against itself
        assertTrue(repo.generatePlayoffSemifinals(teams[0], teams[0], teams[1], teams[2]).isFailure)
        // First semifinals generation succeeds
        assertTrue(repo.generatePlayoffSemifinals(teams[0], teams[3], teams[4], teams[1]).isSuccess)
        // Second duplicate semifinals generation must fail
        assertTrue(repo.generatePlayoffSemifinals(teams[0], teams[3], teams[4], teams[1]).isFailure)

        // Final cannot pair same team against itself
        assertTrue(repo.generatePlayoffFinal(teams[0], teams[0]).isFailure)
        // First final succeeds, second duplicate final fails
        assertTrue(repo.generatePlayoffFinal(teams[0], teams[4]).isSuccess)
        assertTrue(repo.generatePlayoffFinal(teams[0], teams[4]).isFailure)
    }

    // -------------------------------------------------------------------------
    // 2. SUPABASE REST API, STORAGE & SECURITY ISOLATION TESTS
    // -------------------------------------------------------------------------

    @Test
    fun `supabase client enforces kings_ table isolation, PostgREST query contracts, and upload limits`() = runBlocking {
        data class RecordedCall(
            val method: String,
            val path: String,
            val query: String?,
            val prefer: String?,
            val apiKey: String?,
            val auth: String?
        )

        val calls = mutableListOf<RecordedCall>()
        val okHttp = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                calls.add(
                    RecordedCall(
                        method = req.method,
                        path = req.url.encodedPath,
                        query = req.url.encodedQuery,
                        prefer = req.header("Prefer"),
                        apiKey = req.header("apikey"),
                        auth = req.header("Authorization")
                    )
                )
                val body = if (req.method == "GET") "[]" else ""
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val client = SupabaseKingsClient(
            baseUrl = "https://ucphycdgulafgytapssh.supabase.co",
            publishableKey = "sb_publishable_test_valid",
            httpClient = okHttp
        )

        // Rejects tables outside kings_* (especially pelada_*)
        val forbiddenTables = listOf("pelada_times", "pelada_jogadores", "users", "auth.users")
        for (table in forbiddenTables) {
            val failed = runCatching { client.selectTable(table) }.isFailure
            assertTrue("Must block non-kings table: $table", failed)
        }

        // Rejects empty filters on PATCH / DELETE to prevent full-table wipes
        assertTrue(runCatching { client.patchRows(SupabaseSchemaTables.TIMES_COMPAT, emptyMap(), JSONObject()) }.isFailure)
        assertTrue(runCatching { client.deleteRows(SupabaseSchemaTables.EVENTS, emptyMap()) }.isFailure)

        // GET includes select=*, eq filters, and order
        client.selectTable(SupabaseSchemaTables.ROUNDS, mapOf("league_id" to "kings_sabadou"), "round_number.asc")
        val getCall = calls.last()
        assertEquals("GET", getCall.method)
        assertTrue(getCall.query?.contains("select=*") == true)
        assertTrue(getCall.query?.contains("league_id=eq.kings_sabadou") == true)
        assertTrue(getCall.query?.contains("order=round_number.asc") == true)
        assertEquals("sb_publishable_test_valid", getCall.apiKey)
        assertEquals("Bearer sb_publishable_test_valid", getCall.auth)

        // POST / PATCH / DELETE must NOT append ?select=* when using Prefer: return=minimal
        client.upsertRow(SupabaseSchemaTables.CONFIG, JSONObject().put("id", "kings_sabadou"))
        val postCall = calls.last()
        assertEquals("POST", postCall.method)
        assertFalse("POST must not append select=*", postCall.query?.contains("select=") == true)
        assertEquals("resolution=merge-duplicates,return=minimal", postCall.prefer)

        client.patchRows(SupabaseSchemaTables.TEAMS, mapOf("id" to "t1"), JSONObject().put("group_code", "B"))
        val patchCall = calls.last()
        assertEquals("PATCH", patchCall.method)
        assertFalse("PATCH must not append select=*", patchCall.query?.contains("select=") == true)
        assertTrue(patchCall.query?.contains("id=eq.t1") == true)
        assertEquals("return=minimal", patchCall.prefer)

        client.deleteRows(SupabaseSchemaTables.EVENTS, mapOf("id" to "e1"))
        val deleteCall = calls.last()
        assertEquals("DELETE", deleteCall.method)
        assertFalse("DELETE must not append select=*", deleteCall.query?.contains("select=") == true)
        assertTrue(deleteCall.query?.contains("id=eq.e1") == true)

        // Upload guards: reject empty bytes and >8MB payloads
        assertTrue(runCatching { client.uploadImage("crests/empty.jpg", ByteArray(0)) }.isFailure)
        assertTrue(runCatching { client.uploadImage("crests/huge.jpg", ByteArray(8 * 1024 * 1024 + 1)) }.isFailure)

        // Valid upload sanitizes path and returns public kings-imagens URL
        val publicUrl = client.uploadImage("/crests/my crest @#1.png", byteArrayOf(10, 20, 30), "image/png")
        assertTrue(publicUrl.startsWith("https://ucphycdgulafgytapssh.supabase.co/storage/v1/object/public/kings-imagens/crests/"))
        assertFalse(publicUrl.contains(" "))
    }

    @Test
    fun `supabase repository auto-seeds empty remote tables, handles HTTP 500 and offline IOException cleanly`() = runBlocking {
        // Part A: Empty remote kings_times triggers automatic remote seeding of all 6 kings_* tables
        val seededTables = mutableSetOf<String>()
        val emptyRemoteOkHttp = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                val table = req.url.encodedPath.removePrefix("/rest/v1/")
                if (req.method == "POST") seededTables.add(table)
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body("[]".toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val local = LocalTournamentRepository(context)
        val seedClient = SupabaseKingsClient("https://ucphycdgulafgytapssh.supabase.co", "sb_publishable_ok", emptyRemoteOkHttp)
        val repo = SupabaseTournamentRepository(context, local, seedClient)

        assertEquals(SupabaseSyncStatus.CONNECTED, repo.syncFromSupabase())
        assertEquals(
            setOf(
                SupabaseSchemaTables.CONFIG,
                SupabaseSchemaTables.TEAMS,
                SupabaseSchemaTables.PLAYERS,
                SupabaseSchemaTables.ROUNDS,
                SupabaseSchemaTables.MATCHES
            ),
            seededTables
        )

        // Part B: Network IOException falls back gracefully to OFFLINE_FALLBACK without losing local data
        val failingOkHttp = OkHttpClient.Builder()
            .addInterceptor(Interceptor { throw IOException("No network") })
            .build()
        val offlineClient = SupabaseKingsClient("https://ucphycdgulafgytapssh.supabase.co", "sb_publishable_ok", failingOkHttp)
        val offlineRepo = SupabaseTournamentRepository(context, local, offlineClient)

        assertEquals(SupabaseSyncStatus.OFFLINE_FALLBACK, offlineRepo.syncFromSupabase())
        assertEquals(6, offlineRepo.observeTournamentSnapshot().first().teams.size)

        // Part C: HTTP 500 throws SupabaseHttpException on client and transitions repo to OFFLINE_FALLBACK
        val http500OkHttp = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                Response.Builder()
                    .request(chain.request())
                    .protocol(Protocol.HTTP_1_1)
                    .code(500)
                    .message("Internal Server Error")
                    .body("""{"message":"server boom"}""".toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()
        val errClient = SupabaseKingsClient("https://ucphycdgulafgytapssh.supabase.co", "sb_publishable_ok", http500OkHttp)
        val httpErr = runCatching { errClient.selectTable(SupabaseSchemaTables.CONFIG) }.exceptionOrNull()
        assertTrue(httpErr is SupabaseHttpException)
        assertEquals(500, (httpErr as SupabaseHttpException).statusCode)

        val errRepo = SupabaseTournamentRepository(context, local, errClient)
        assertEquals(SupabaseSyncStatus.OFFLINE_FALLBACK, errRepo.syncFromSupabase())
    }

    // -------------------------------------------------------------------------
    // 3. COMPLETE VIEWMODEL LIFECYCLE: LOCKOUT, PASSWORD, PLAYOFFS & RESET
    // -------------------------------------------------------------------------

    @Test
    fun `full tournament E2E via ViewModel covers lockout, password change, Ida-Volta, Mata-Mata champion, and season reset`() = runBlocking {
        val localRepo = LocalTournamentRepository(context)
        val offlineClient = SupabaseKingsClient("https://ucphycdgulafgytapssh.supabase.co", "YOUR_SUPABASE_PUBLISHABLE_KEY")
        val sbRepo = SupabaseTournamentRepository(context, localRepo, offlineClient)
        val prefs = SessionPreferences(context)
        prefs.logout()
        prefs.setMasterPassword("123456")
        prefs.resetPasswordLockout()

        val vm = KingsViewModel(
            repository = null,
            localRepository = localRepo,
            sessionPrefs = prefs,
            currentUserId = null,
            supabaseRepository = sbRepo
        )
        withTimeout(5_000) { vm.uiState.first { it.isReady } }

        // 1. 5 wrong password attempts trigger 60s lockout
        repeat(5) { attempt ->
            val errDeferred = CompletableDeferred<String>()
            vm.attemptDirectorLogin("000000") { errDeferred.complete(it) }
            val msg = withTimeout(3_000) { errDeferred.await() }
            if (attempt < 4) {
                assertTrue(msg.contains("Senha incorreta"))
            } else {
                assertTrue(msg.contains("Bloqueado por 60 segundos"))
            }
        }

        // Attempt during lockout is immediately blocked
        val blockedErr = CompletableDeferred<String>()
        vm.attemptDirectorLogin("123456") { blockedErr.complete(it) }
        assertTrue(withTimeout(3_000) { blockedErr.await() }.contains("bloqueado", ignoreCase = true))

        // Clear lockout and log in as Director
        prefs.resetPasswordLockout()
        vm.attemptDirectorLogin(" 123456 ") { }
        val directorState = withTimeout(5_000) {
            vm.uiState.first { it.isReady && it.role == UserRole.DIRECTOR }
        }
        assertEquals(UserRole.DIRECTOR, directorState.role)

        // 2. Change master password with whitespace trimming + verify persistence
        val changeRes = CompletableDeferred<Pair<Boolean, String>>()
        vm.changeMasterPassword(" 123456 ", " 654321 ") { ok, msg -> changeRes.complete(ok to msg) }
        val (changedOk, _) = withTimeout(3_000) { changeRes.await() }
        assertTrue(changedOk)
        assertEquals("654321", sbRepo.masterCode.value)

        // 3. Randomize groups & edit round dates on both Turno 1 and Turno 2 rounds
        vm.randomizeTeamGroups()
        vm.updateRoundDate("round_1", "04/04/2026")
        vm.updateRoundDate("round_6", "09/05/2026")
        val calState = withTimeout(5_000) {
            vm.uiState.first { state ->
                state.snapshot.rounds.find { it.round.id == "round_1" }?.round?.dateLabel == "04/04/2026" &&
                    state.snapshot.rounds.find { it.round.id == "round_6" }?.round?.dateLabel == "09/05/2026"
            }
        }
        assertEquals(5, calState.snapshot.turn1Rounds.size)
        assertEquals(5, calState.snapshot.turn2Rounds.size)
        assertFalse("Playoffs must be locked until all group rounds are published", calState.snapshot.playoffBracket.isUnlocked)

        // 4. Publish all remaining group rounds -> Playoffs unlock
        for (rwm in calState.snapshot.groupRounds.filter { !it.round.published }) {
            vm.publishRound(rwm)
        }
        val unlockedState = withTimeout(5_000) {
            vm.uiState.first { it.snapshot.playoffBracket.isUnlocked }
        }
        assertEquals(10, unlockedState.snapshot.playoffBracket.groupStagePublishedRounds)

        // 5. Generate Semifinals (1ºA x 2ºB and 1ºB x 2ºA)
        vm.generatePlayoffSemifinals()
        val semisState = withTimeout(5_000) {
            vm.uiState.first { it.snapshot.playoffBracket.semi1.matchDetails != null && it.snapshot.playoffBracket.semi2.matchDetails != null }
        }
        val sf1 = semisState.snapshot.playoffBracket.semi1.matchDetails!!
        val sf2 = semisState.snapshot.playoffBracket.semi2.matchDetails!!
        val sfRound = semisState.snapshot.playoffRounds.first()

        // Semi 1 ends 1-1 -> Away team wins shootout 1-0
        val sf1HomePlayer = semisState.snapshot.players.first { it.player.teamId == sf1.homeTeam.id }.player
        val sf1AwayPlayer = semisState.snapshot.players.first { it.player.teamId == sf1.awayTeam.id }.player
        vm.registerMatchEvent(sf1.match, sf1.homeTeam.id, sf1HomePlayer, null, MatchEventType.GOAL, true, "08'")
        vm.registerMatchEvent(sf1.match, sf1.awayTeam.id, sf1AwayPlayer, null, MatchEventType.GOAL, true, "16'")
        vm.registerMatchEvent(sf1.match, sf1.awayTeam.id, sf1AwayPlayer, null, MatchEventType.SHOOTOUT, true, "")
        vm.registerMatchEvent(sf1.match, sf1.homeTeam.id, sf1HomePlayer, null, MatchEventType.SHOOTOUT, false, "")

        // Semi 2 Home team wins 2-0 in regular time
        val sf2HomePlayer = semisState.snapshot.players.first { it.player.teamId == sf2.homeTeam.id }.player
        vm.registerMatchEvent(sf2.match, sf2.homeTeam.id, sf2HomePlayer, null, MatchEventType.GOAL, true, "05'")
        vm.registerMatchEvent(sf2.match, sf2.homeTeam.id, sf2HomePlayer, null, MatchEventType.GOAL, true, "19'")
        vm.publishRound(sfRound)

        val semisResolved = withTimeout(5_000) {
            vm.uiState.first {
                it.snapshot.playoffBracket.semi1.winnerTeam?.id == sf1.awayTeam.id &&
                    it.snapshot.playoffBracket.semi2.winnerTeam?.id == sf2.homeTeam.id
            }
        }
        assertEquals(sf1.awayTeam.id, semisResolved.snapshot.playoffBracket.semi1.winnerTeam?.id)
        assertEquals(sf2.homeTeam.id, semisResolved.snapshot.playoffBracket.semi2.winnerTeam?.id)

        // 6. Generate Grande Final, score winner, publish -> Champion declared!
        vm.generatePlayoffFinal()
        val finalState = withTimeout(5_000) {
            vm.uiState.first { it.snapshot.playoffBracket.finalMatch.matchDetails != null }
        }
        val fin = finalState.snapshot.playoffBracket.finalMatch.matchDetails!!
        assertEquals(sf1.awayTeam.id, fin.homeTeam.id)
        assertEquals(sf2.homeTeam.id, fin.awayTeam.id)

        val finWinnerPlayer = finalState.snapshot.players.first { it.player.teamId == fin.homeTeam.id }.player
        vm.registerMatchEvent(fin.match, fin.homeTeam.id, finWinnerPlayer, null, MatchEventType.GOAL, true, "14'")
        vm.publishRound(finalState.snapshot.playoffRounds.last())

        val championState = withTimeout(5_000) {
            vm.uiState.first { it.snapshot.playoffBracket.championTeam != null }
        }
        assertEquals(fin.homeTeam.id, championState.snapshot.playoffBracket.championTeam?.id)

        // 7. Theme & notification preferences persist cleanly
        vm.setThemePreference(ThemePreference.DARK)
        vm.updateNotifications(roundUpdates = true, push = false, email = true, whatsapp = true, phone = "11999990000")
        val prefsUpdated = withTimeout(5_000) {
            vm.uiState.first { it.themePreference == ThemePreference.DARK && it.whatsappPhone == "11999990000" }
        }
        assertFalse(prefsUpdated.notifyPush)
        assertTrue(prefsUpdated.notifyEmail)

        // 8. Season reset rejects wrong word or wrong password, succeeds with "reiniciar" + " 654321 "
        val badWord = CompletableDeferred<Boolean>()
        vm.resetFullSeason("654321", "WRONG") { ok, _ -> badWord.complete(ok) }
        assertFalse(withTimeout(3_000) { badWord.await() })

        val badPwd = CompletableDeferred<Boolean>()
        vm.resetFullSeason("123456", "REINICIAR") { ok, _ -> badPwd.complete(ok) }
        assertFalse(withTimeout(3_000) { badPwd.await() })

        val goodReset = CompletableDeferred<Boolean>()
        vm.resetFullSeason(" 654321 ", " reiniciar ") { ok, _ -> goodReset.complete(ok) }
        assertTrue(withTimeout(3_000) { goodReset.await() })

        val postResetState = withTimeout(5_000) {
            vm.uiState.first { it.seasonNumber == 2L && it.snapshot.rounds.isEmpty() }
        }
        assertEquals(2L, postResetState.seasonNumber)
        assertTrue(postResetState.snapshot.rounds.isEmpty())
        assertTrue(postResetState.snapshot.players.all { it.player.teamId == null && it.player.claimedByUid == null })
    }

    // -------------------------------------------------------------------------
    // 4. SHARE CARD RENDERER & FILEPROVIDER EXPORT TESTS
    // -------------------------------------------------------------------------

    @Test
    fun `shareCardRenderer handles empty post-reset snapshot and exports PNG via FileProvider with ClipData`() {
        val emptySnapshot = TournamentSnapshot()
        val emptyGroupsBmp = ShareCardRenderer.renderGroupsCard(context, emptySnapshot)
        assertEquals(1080, emptyGroupsBmp.width)
        assertEquals(1350, emptyGroupsBmp.height)

        val emptyGeneralBmp = ShareCardRenderer.renderGeneralStandingsCard(context, emptySnapshot)
        assertEquals(1080, emptyGeneralBmp.width)

        val emptyBracketBmp = ShareCardRenderer.renderBracketCard(context, emptySnapshot)
        assertEquals(1080, emptyBracketBmp.width)

        val emptyScorersBmp = ShareCardRenderer.renderTopRankingCard(context, true, emptyList())
        assertEquals(1080, emptyScorersBmp.width)

        val emptyAssistsBmp = ShareCardRenderer.renderTopRankingCard(context, false, emptyList())
        assertEquals(1080, emptyAssistsBmp.width)

        assertTrue(ShareCardRenderer.buildGroupsCaption(emptySnapshot).isNotBlank())
        assertTrue(ShareCardRenderer.buildGeneralCaption(emptySnapshot).isNotBlank())
        assertTrue(ShareCardRenderer.buildBracketCaption(emptySnapshot).isNotBlank())
        assertTrue(ShareCardRenderer.buildRankingCaption(true, emptyList()).isNotBlank())
        assertTrue(TournamentCalculator.buildWhatsAppShareText(emptySnapshot).isNotBlank())

        // Verify FileProvider export & Intent.createChooser launch
        val shareResult = ShareCardRenderer.shareBitmapAndText(
            context = context,
            bitmap = emptyGroupsBmp,
            caption = "Card Oficial Teste",
            filePrefix = "kings_audit_test"
        )
        assertTrue("Share export failed: ${shareResult.exceptionOrNull()}", shareResult.isSuccess)

        val shareFiles = File(context.cacheDir, "share_cards").listFiles().orEmpty()
        assertTrue("Expected cached PNG in share_cards/", shareFiles.any { it.name.startsWith("kings_audit_test") && it.length() > 0 })

        val startedIntent = shadowOf(context as android.app.Application).nextStartedActivity
        assertNotNull("Expected Intent.createChooser to be launched", startedIntent)
        assertEquals(Intent.ACTION_CHOOSER, startedIntent.action)
        val innerIntent = IntentCompat.getParcelableExtra(startedIntent, Intent.EXTRA_INTENT, Intent::class.java)
        assertNotNull(innerIntent)
        assertEquals(Intent.ACTION_SEND, innerIntent!!.action)
        assertEquals("image/png", innerIntent.type)
        assertEquals("Card Oficial Teste", innerIntent.getStringExtra(Intent.EXTRA_TEXT))
        assertNotNull(innerIntent.clipData)
        assertTrue((innerIntent.flags and Intent.FLAG_GRANT_READ_URI_PERMISSION) != 0)
    }

    private val SupabaseSchemaTables.TIMES_COMPAT: String get() = SupabaseSchemaTables.TEAMS
}
