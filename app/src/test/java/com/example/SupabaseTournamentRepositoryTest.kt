package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.remote.SupabaseKingsClient
import com.example.data.remote.SupabaseSchemaTables
import com.example.data.remote.SupabaseSyncStatus
import com.example.data.repository.LocalTournamentRepository
import com.example.data.repository.SupabaseTournamentRepository
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import okhttp3.Interceptor
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Protocol
import okhttp3.Response
import okhttp3.ResponseBody.Companion.toResponseBody
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class SupabaseTournamentRepositoryTest {

    private lateinit var context: Context

    @Before
    fun setUp() {
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "kings_local_tournament.json").delete()
    }

    @Test
    fun `embedded SQL script defines all kings_ tables, RLS policies, kings-imagens bucket, and seed`() {
        val sql = SupabaseKingsClient.loadEmbeddedSqlScript(context)
        assertTrue(sql.isNotBlank())
        SupabaseSchemaTables.ALL_TABLES.forEach { table ->
            assertTrue("Missing table $table", sql.contains("CREATE TABLE IF NOT EXISTS public.$table"))
            assertTrue("Missing RLS on $table", sql.contains("ALTER TABLE public.$table"))
        }
        assertTrue(sql.contains("'kings-imagens'"))
        assertTrue(sql.contains("INSERT INTO public.kings_times"))
        assertTrue(sql.contains("INSERT INTO public.kings_jogadores"))
        assertTrue(sql.contains("INSERT INTO public.kings_rodadas"))
        assertTrue(sql.contains("INSERT INTO public.kings_partidas"))
        assertFalse("Initial SQL seed must start with zeroed events", sql.contains("INSERT INTO public.kings_eventos"))
        com.example.data.repository.TournamentSeedData.officialMensalistas.forEach { officialName ->
            assertTrue("SQL missing official mensalista: $officialName", sql.contains("'$officialName'"))
        }
        assertTrue(sql.contains("'Convidado 01'"))
        assertTrue(sql.contains("'Convidado 14'"))
        assertFalse("Old fictional player still present in SQL", sql.contains("Lucas ''Rei'' Moura"))
        assertFalse("Must never touch pelada_ tables", sql.contains("CREATE TABLE IF NOT EXISTS public.pelada_"))
    }

    @Test
    fun `client configuration validation rejects placeholder keys and non-https URLs`() {
        assertFalse(SupabaseKingsClient("https://example.supabase.co", "YOUR_SUPABASE_PUBLISHABLE_KEY").isConfigured())
        assertFalse(SupabaseKingsClient("http://example.supabase.co", "sb_publishable_test_valid").isConfigured())
        assertFalse(SupabaseKingsClient("https://example.supabase.co", "").isConfigured())
        assertTrue(SupabaseKingsClient("https://example.supabase.co", "sb_publishable_test_valid").isConfigured())
    }

    @Test
    fun `when publishable key is placeholder, repository stays in KEY_NOT_CONFIGURED with local seed active`() = runTest {
        val local = LocalTournamentRepository(context)
        val client = SupabaseKingsClient(
            baseUrl = "https://ucphycdgulafgytapssh.supabase.co",
            publishableKey = "YOUR_SUPABASE_PUBLISHABLE_KEY"
        )
        val repo = SupabaseTournamentRepository(context, local, client)

        val status = repo.syncFromSupabase()
        assertEquals(SupabaseSyncStatus.KEY_NOT_CONFIGURED, status)
        val snap = repo.observeTournamentSnapshot().first()
        assertEquals(6, snap.teams.size)
        assertEquals(42, snap.players.size)
        assertEquals(10, snap.rounds.size)
    }

    @Test
    fun `when kings_ tables are missing in Supabase, repository switches cleanly to TABLES_MISSING without error loop`() = runTest {
        val requestedPaths = mutableListOf<String>()
        val okHttp = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                requestedPaths.add(req.url.encodedPath)
                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(404)
                    .message("Not Found")
                    .body("""{"code":"PGRST205","message":"Could not find the table 'public.kings_config'"}"""
                        .toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val local = LocalTournamentRepository(context)
        val client = SupabaseKingsClient(
            baseUrl = "https://ucphycdgulafgytapssh.supabase.co",
            publishableKey = "sb_publishable_test_key",
            httpClient = okHttp
        )
        val repo = SupabaseTournamentRepository(context, local, client)

        val status = repo.syncFromSupabase()
        assertEquals(SupabaseSyncStatus.TABLES_MISSING, status)
        assertEquals(1, requestedPaths.size)
        assertEquals("/rest/v1/kings_config", requestedPaths.first())

        val snap = repo.observeTournamentSnapshot().first()
        assertEquals(6, snap.teams.size)
        assertEquals(42, snap.players.size)
    }

    @Test
    fun `when Supabase tables exist, repository syncs kings_ data, pushes mutations, and uploads to kings-imagens`() = runTest {
        val recordedRequests = mutableListOf<Pair<String, String>>()
        val okHttp = OkHttpClient.Builder()
            .addInterceptor(Interceptor { chain ->
                val req = chain.request()
                val path = req.url.encodedPath
                recordedRequests.add(req.method to path)

                val body = when {
                    req.method == "GET" && path.endsWith("/kings_config") ->
                        """[{"id":"kings_sabadou","league_name":"Kings League Sabadou","season_number":2,"master_code":"654321","custom_poster_url":null}]"""
                    req.method == "GET" && path.endsWith("/kings_times") ->
                        """[
                            {"id":"team_a1","league_id":"kings_sabadou","name":"Clube Alpha","short_name":"ALP","primary_color_hex":"#132054","secondary_color_hex":"#E11D2E","crest_image_key":"drawable:crest_sabadou","group_code":"A"},
                            {"id":"team_b1","league_id":"kings_sabadou","name":"Clube Beta","short_name":"BET","primary_color_hex":"#18181B","secondary_color_hex":"#D4AF37","crest_image_key":"drawable:crest_imperio","group_code":"B"}
                        ]"""
                    req.method == "GET" && path.endsWith("/kings_jogadores") ->
                        """[{"id":"p1","league_id":"kings_sabadou","name":"Jogador Remoto","team_id":"team_a1","is_starter":true,"category":"Mensalista","jersey_number":10,"photo_uri":null,"claimed_by_uid":null}]"""
                    req.method == "GET" -> "[]"
                    else -> """{"Key":"kings-imagens/test.jpg"}"""
                }

                Response.Builder()
                    .request(req)
                    .protocol(Protocol.HTTP_1_1)
                    .code(200)
                    .message("OK")
                    .body(body.toResponseBody("application/json".toMediaType()))
                    .build()
            })
            .build()

        val local = LocalTournamentRepository(context)
        val client = SupabaseKingsClient(
            baseUrl = "https://ucphycdgulafgytapssh.supabase.co",
            publishableKey = "sb_publishable_test_key",
            httpClient = okHttp
        )
        val repo = SupabaseTournamentRepository(context, local, client)

        val status = repo.syncFromSupabase()
        assertEquals(SupabaseSyncStatus.CONNECTED, status)
        assertEquals("654321", repo.masterCode.value)

        val snap = repo.observeTournamentSnapshot().first()
        assertEquals(2, snap.teams.size)
        assertEquals("Clube Alpha", snap.teams.first().name)
        assertEquals(1, snap.players.size)

        // Mutate group and verify PATCH goes to kings_times
        val patchRes = repo.assignTeamGroup("team_a1", "B")
        assertTrue(patchRes.isSuccess)
        assertTrue(recordedRequests.any { it.first == "PATCH" && it.second == "/rest/v1/kings_times" })

        // Upload image directly through client to kings-imagens
        val uploadedUrl = client.uploadImage("crests/sample.jpg", byteArrayOf(1, 2, 3, 4))
        assertEquals(
            "https://ucphycdgulafgytapssh.supabase.co/storage/v1/object/public/kings-imagens/crests/sample.jpg",
            uploadedUrl
        )
        assertTrue(recordedRequests.any { it.first == "POST" && it.second == "/storage/v1/object/kings-imagens/crests/sample.jpg" })

        // Verify every REST path used kings_* isolation
        recordedRequests
            .filter { it.second.startsWith("/rest/v1/") }
            .forEach { (_, path) ->
                val table = path.removePrefix("/rest/v1/")
                assertTrue("Unexpected table path: $table", table.startsWith("kings_"))
            }
    }
}
