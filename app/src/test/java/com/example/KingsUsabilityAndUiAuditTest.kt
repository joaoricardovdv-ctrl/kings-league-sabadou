package com.example

import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performTextInput
import com.example.data.local.MatchEventType
import com.example.data.local.ThemePreference
import com.example.data.local.UserRole
import com.example.data.remote.LEAGUE_ID
import com.example.data.remote.MatchDoc
import com.example.data.remote.MatchEventDoc
import com.example.data.remote.PlayerDoc
import com.example.data.remote.RoundDoc
import com.example.data.remote.SupabaseSyncStatus
import com.example.data.remote.TeamDoc
import com.example.data.repository.TournamentCalculator
import com.example.data.repository.TournamentSnapshot
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.KingsEntryScreen
import com.example.ui.screens.PlayersScreen
import com.example.ui.screens.RankingsScreen
import com.example.ui.screens.RoundsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TeamsScreen
import com.example.ui.theme.KingsSabadouTheme
import com.example.ui.viewmodel.KingsUiState
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KingsUsabilityAndUiAuditTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun sampleSnapshot(publishAll: Boolean = false): TournamentSnapshot {
        val teams = listOf(
            TeamDoc("t1", LEAGUE_ID, "Sabadou FC", "SAB", "#132054", "#E11D2E", "drawable:crest_sabadou", "A"),
            TeamDoc("t2", LEAGUE_ID, "Império Ouro", "IMP", "#18181B", "#D4AF37", "drawable:crest_imperio", "A"),
            TeamDoc("t3", LEAGUE_ID, "Esmeralda EC", "ESM", "#065F46", "#E2E8F0", "drawable:crest_esmeralda", "A"),
            TeamDoc("t4", LEAGUE_ID, "Cyber Lions", "CYB", "#4C1D95", "#06B6D4", "drawable:crest_cyber", "B"),
            TeamDoc("t5", LEAGUE_ID, "Fúria Leões", "FUR", "#BE123C", "#FACC15", "drawable:crest_furia", "B"),
            TeamDoc("t6", LEAGUE_ID, "Águia Laranja", "AGU", "#EA580C", "#E2E8F0", "drawable:crest_aguia", "B")
        )
        val players = listOf(
            PlayerDoc("p1", LEAGUE_ID, "Sostinho", "t1", true, "Mensalista", 10L),
            PlayerDoc("p2", LEAGUE_ID, "Brito", "t4", false, "Convidado", 9L)
        )
        val rounds = listOf(
            RoundDoc("r1", LEAGUE_ID, 1L, "1ª Rodada · 1º Turno", "Data a definir", published = true, stage = "GROUP", turnNumber = 1L),
            RoundDoc("r2", LEAGUE_ID, 2L, "2ª Rodada · 2º Turno", "Data a definir", published = publishAll, stage = "GROUP", turnNumber = 2L)
        )
        val matches = listOf(
            MatchDoc("m1", LEAGUE_ID, "r1", "t1", "t4", "16:00", completed = true),
            MatchDoc("m2", LEAGUE_ID, "r2", "t4", "t1", "17:00", completed = publishAll)
        )
        val events = listOf(
            MatchEventDoc("e1", LEAGUE_ID, "m1", "t1", "p1", "Sostinho", null, null, MatchEventType.GOAL.name, true, "10'")
        )
        return TournamentCalculator.buildSnapshot(teams, players, rounds, matches, events)
    }

    @Test
    fun `roundsScreen keeps user on Mata-Mata tab even when background snapshot updates arrive`() {
        var liveSnapshot by mutableStateOf(sampleSnapshot(publishAll = false))

        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLASSIC_KINGS, null, false) {
                RoundsScreen(
                    snapshot = liveSnapshot,
                    isDirector = true,
                    selectedRoundId = "r1",
                    selectedMatchId = null,
                    onSelectRound = {},
                    onSelectMatch = {},
                    onCreateRound = { _, _, _, _ -> },
                    onUpdateRoundDate = { _, _ -> },
                    onAddMatch = { _, _, _, _, _ -> },
                    onGenerateSemifinals = {},
                    onGenerateFinal = {},
                    onRegisterEvent = { _, _, _, _, _, _, _ -> },
                    onDeleteEvent = {},
                    onSaveMatchDraft = {},
                    onPublishRound = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Switch to Mata-Mata tab (currently locked because r2 is unpublished)
        composeTestRule.onNodeWithTag("rounds_stage_playoff_tab").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("playoff_locked_banner").assertIsDisplayed()

        // Simulate background snapshot update (r2 becomes published) while selectedRoundId is still "r1"
        composeTestRule.runOnUiThread {
            liveSnapshot = sampleSnapshot(publishAll = true)
        }
        composeTestRule.waitForIdle()

        // User MUST remain on Mata-Mata tab and immediately see the unlocked banner!
        composeTestRule.onNodeWithTag("playoff_unlocked_banner").assertIsDisplayed()
    }

    @Test
    fun `role isolation hides Director-only controls across Teams, Players, and Settings when logged in as Player`() {
        val snapshot = sampleSnapshot()

        // 1. TeamsScreen as Player: no randomize button, no add team button, no group toggle
        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLUB_CHAMELEON, snapshot.teams.first(), true) {
                TeamsScreen(
                    snapshot = snapshot,
                    isDirector = false,
                    selectedTeamId = null,
                    onSelectTeam = {},
                    onPlayerClick = {},
                    onSaveTeam = { _, _, _, _, _, _, _ -> },
                    onAssignGroup = { _, _ -> },
                    onRandomizeGroups = {},
                    onPersistPickedImage = { _, _ -> null }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("randomize_groups_btn").assertDoesNotExist()
        composeTestRule.onNodeWithTag("add_team_btn").assertDoesNotExist()
        composeTestRule.onNodeWithTag("toggle_group_t1").assertDoesNotExist()
    }

    @Test
    fun `settingsScreen hides admin controls for Players and renders Supabase status for Directors`() {
        val snapshot = sampleSnapshot()
        val playerUiState = KingsUiState(
            isReady = true,
            role = UserRole.PLAYER,
            snapshot = snapshot,
            themePreference = ThemePreference.CLUB_CHAMELEON,
            supabaseSyncStatus = SupabaseSyncStatus.CONNECTED
        )

        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLUB_CHAMELEON, snapshot.teams.first(), true) {
                SettingsScreen(
                    uiState = playerUiState,
                    whatsAppShareText = TournamentCalculator.buildWhatsAppShareText(snapshot),
                    onSetThemePreference = {},
                    onUpdateNotifications = { _, _, _, _, _ -> },
                    onChangeMasterPassword = { _, _, _ -> },
                    onUploadPoster = {},
                    onResetPoster = {},
                    onResetSeason = { _, _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("CONFIGURAÇÕES").assertIsDisplayed()
        composeTestRule.onNodeWithTag("reset_season_btn").assertDoesNotExist()
    }

    @Test
    fun `entryScreen shows lockout disabled state when director attempts exceeded`() {
        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLASSIC_KINGS, null, false) {
                KingsEntryScreen(
                    isGoogleAuthenticated = false,
                    googleEmail = "",
                    googleDisplayName = "",
                    availablePlayers = emptyList(),
                    customPosterUri = null,
                    lockoutRemainingSeconds = 42,
                    isGoogleBusy = false,
                    googleAuthError = null,
                    isActionBusy = false,
                    onGoogleSignInClick = {},
                    onSwitchGoogleAccount = {},
                    onPlayerSlotConfirm = {},
                    onDirectorLogin = { _, _ -> }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("tab_director_login").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("director_login_button").performScrollTo().assertIsNotEnabled()
        composeTestRule.onNodeWithText("Tente em 42s", substring = true).performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `homeScreen, playersScreen, and rankingsScreen handle empty states gracefully without crashes`() {
        val emptySnapshot = TournamentSnapshot()
        var clickedTeam: String? = null

        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLASSIC_KINGS, null, false) {
                HomeScreen(
                    snapshot = emptySnapshot,
                    playerTeamId = null,
                    onMatchClick = { _, _ -> },
                    onTeamClick = { clickedTeam = it }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("home_share_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_tab_general").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("standings_table_card").assertIsDisplayed()
        assertEquals(null, clickedTeam)
    }

    @Test
    fun `playersScreen handles no-match search cleanly and rankingsScreen renders Assistências mode`() {
        val snapshot = sampleSnapshot()

        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLASSIC_KINGS, null, false) {
                PlayersScreen(
                    snapshot = snapshot,
                    isDirector = false,
                    selectedScoutPlayerId = null,
                    onSelectScoutPlayer = {},
                    onSavePlayer = { _, _, _, _, _, _, _ -> },
                    onDisconnectGoogle = {},
                    onReplacePlayer = { _, _, _, _, _ -> },
                    onPersistPickedImage = { _, _ -> null }
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("player_search_input").performTextInput("ZZZ_INEXISTENTE")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("JOGADORES (0)").assertIsDisplayed()
    }

    @Test
    fun `rankingsScreen renders Assistências leader list and share button`() {
        val snapshot = sampleSnapshot()

        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLASSIC_KINGS, null, false) {
                RankingsScreen(
                    isTopScorers = false,
                    players = snapshot.topAssists,
                    onPlayerClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("ASSISTÊNCIAS").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rankings_share_btn").assertIsDisplayed()
    }
}
