package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import com.example.data.local.SessionPreferences
import com.example.data.local.UserRole
import com.example.data.remote.SupabaseKingsClient
import com.example.data.repository.LocalTournamentRepository
import com.example.data.repository.SupabaseTournamentRepository
import com.example.ui.viewmodel.KingsViewModel
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.setMain
import kotlinx.coroutines.withTimeout
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.io.File

@OptIn(ExperimentalCoroutinesApi::class)
@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KingsViewModelSessionSwitchTest {

    private lateinit var context: Context
    private lateinit var localRepo: LocalTournamentRepository
    private lateinit var supabaseRepo: SupabaseTournamentRepository
    private lateinit var sessionPrefs: SessionPreferences

    @Before
    fun setUp() = runBlocking {
        Dispatchers.setMain(Dispatchers.Unconfined)
        context = ApplicationProvider.getApplicationContext()
        File(context.filesDir, "kings_local_tournament.json").delete()
        localRepo = LocalTournamentRepository(context)
        val offlineClient = SupabaseKingsClient(
            baseUrl = "https://ucphycdgulafgytapssh.supabase.co",
            publishableKey = "YOUR_SUPABASE_PUBLISHABLE_KEY"
        )
        supabaseRepo = SupabaseTournamentRepository(context, localRepo, offlineClient)
        sessionPrefs = SessionPreferences(context)
        sessionPrefs.logout()
        sessionPrefs.setMasterPassword("123456")
        sessionPrefs.resetPasswordLockout()
    }

    @After
    fun tearDown() {
        Dispatchers.resetMain()
    }

    @Test
    fun `switching from player to director and back to same Google player immediately restores player slot without empty snapshot`() = runBlocking {
        val googleUid = "google_uid_player_1"
        val googleEmail = "jogador1@gmail.com"

        // 1. Player signs in with Google for the first time and claims slot p_sab_1
        val playerVm1 = KingsViewModel(
            repository = null,
            localRepository = localRepo,
            sessionPrefs = sessionPrefs,
            currentUserId = googleUid,
            supabaseRepository = supabaseRepo,
            currentUserEmail = googleEmail,
            currentUserDisplayName = "Jogador Um"
        )

        val initialPlayerState = withTimeout(5_000) {
            playerVm1.uiState.first { it.isReady }
        }
        assertEquals(UserRole.NONE, initialPlayerState.role)
        assertEquals(42, initialPlayerState.snapshot.players.size)

        playerVm1.claimPlayerSlot("p_sab_1")
        val claimedState = withTimeout(5_000) {
            playerVm1.uiState.first { it.isReady && it.role == UserRole.PLAYER }
        }
        assertEquals("p_sab_1", claimedState.currentPlayerWithStats?.player?.id)

        // 2. Player logs out (including Google sign-out)
        val playerLogoutDone = CompletableDeferred<Unit>()
        playerVm1.logoutRoleAndGoogle(signOutAuth = true) {
            playerLogoutDone.complete(Unit)
        }
        withTimeout(5_000) { playerLogoutDone.await() }

        // 3. Director logs in with numeric password and then logs out
        val directorVm = KingsViewModel(
            repository = null,
            localRepository = localRepo,
            sessionPrefs = sessionPrefs,
            currentUserId = null,
            supabaseRepository = supabaseRepo
        )
        var loginError: String? = null
        directorVm.attemptDirectorLogin("123456") { loginError = it }
        val directorState = withTimeout(5_000) {
            directorVm.uiState.first { it.isReady && it.role == UserRole.DIRECTOR }
        }
        assertEquals(null, loginError)
        assertEquals(UserRole.DIRECTOR, directorState.role)

        val directorLogoutDone = CompletableDeferred<Unit>()
        directorVm.logoutRoleAndGoogle(signOutAuth = true) {
            directorLogoutDone.complete(Unit)
        }
        withTimeout(5_000) { directorLogoutDone.await() }

        // 4A. Even if the previous ViewModel instance were resumed, it must NOT be stuck with empty snapshot
        playerVm1.onSessionResumed()
        val resumedOldVmState = withTimeout(5_000) {
            playerVm1.uiState.first { it.isReady && it.role == UserRole.PLAYER }
        }
        assertEquals(42, resumedOldVmState.snapshot.players.size)
        assertEquals("p_sab_1", resumedOldVmState.currentPlayerWithStats?.player?.id)

        // 4B. Fresh ViewModel (created via incremented sessionGeneration in MainActivity) immediately enters PLAYER role
        val playerVm2 = KingsViewModel(
            repository = null,
            localRepository = localRepo,
            sessionPrefs = sessionPrefs,
            currentUserId = googleUid,
            supabaseRepository = supabaseRepo,
            currentUserEmail = googleEmail,
            currentUserDisplayName = "Jogador Um"
        )
        playerVm2.onSessionResumed()
        val reloginState = withTimeout(5_000) {
            playerVm2.uiState.first { it.isReady }
        }
        assertEquals(UserRole.PLAYER, reloginState.role)
        assertEquals(42, reloginState.snapshot.players.size)
        assertNotNull(reloginState.currentPlayerWithStats)
        assertEquals("p_sab_1", reloginState.currentPlayerWithStats?.player?.id)

        // 5. Another new Google user signing in after director logout sees all 41 remaining unclaimed slots
        val otherPlayerVm = KingsViewModel(
            repository = null,
            localRepository = localRepo,
            sessionPrefs = sessionPrefs,
            currentUserId = "google_uid_player_2",
            supabaseRepository = supabaseRepo,
            currentUserEmail = "jogador2@gmail.com",
            currentUserDisplayName = "Jogador Dois"
        )
        val otherState = withTimeout(5_000) {
            otherPlayerVm.uiState.first { it.isReady }
        }
        assertEquals(UserRole.NONE, otherState.role)
        val availableSlots = otherState.snapshot.players.filter { it.player.claimedByUid.isNullOrBlank() }
        assertTrue("Expected 41 available slots, got ${availableSlots.size}", availableSlots.size == 41)
    }
}
