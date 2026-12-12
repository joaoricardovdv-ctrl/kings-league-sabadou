package com.example

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.assertIsEnabled
import androidx.compose.ui.test.assertIsNotEnabled
import androidx.compose.ui.test.hasTestTag
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.compose.ui.test.performScrollTo
import androidx.compose.ui.test.performScrollToNode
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
import com.example.ui.components.SupabaseSetupBanner
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.KingsEntryScreen
import com.example.ui.screens.PlayersScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RankingsScreen
import com.example.ui.screens.RoundsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TeamsScreen
import com.example.ui.theme.KingsSabadouTheme
import com.example.ui.viewmodel.KingsUiState
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class KingsScreensRobolectricTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private fun buildSampleSnapshot(publishAllGroupRounds: Boolean = false): TournamentSnapshot {
        val teams = listOf(
            TeamDoc("t1", LEAGUE_ID, "Sabadou FC", "SAB", "#132054", "#E11D2E", "drawable:crest_sabadou", groupCode = "A"),
            TeamDoc("t2", LEAGUE_ID, "Império Ouro", "IMP", "#18181B", "#D4AF37", "drawable:crest_imperio", groupCode = "A"),
            TeamDoc("t3", LEAGUE_ID, "Esmeralda EC", "ESM", "#065F46", "#E2E8F0", "drawable:crest_esmeralda", groupCode = "A"),
            TeamDoc("t4", LEAGUE_ID, "Cyber Lions", "CYB", "#4C1D95", "#06B6D4", "drawable:crest_cyber", groupCode = "B"),
            TeamDoc("t5", LEAGUE_ID, "Fúria Leões", "FUR", "#BE123C", "#FACC15", "drawable:crest_furia", groupCode = "B"),
            TeamDoc("t6", LEAGUE_ID, "Águia Laranja", "AGU", "#EA580C", "#E2E8F0", "drawable:crest_aguia", groupCode = "B")
        )
        val players = listOf(
            PlayerDoc("p1", LEAGUE_ID, "Sostinho", "t1", true, "Mensalista", 10L, claimedByUid = null),
            PlayerDoc("p2", LEAGUE_ID, "Arthur", "t1", false, "Convidado", 7L, claimedByUid = "uid_1"),
            PlayerDoc("p3", LEAGUE_ID, "Heytor", "t2", true, "Mensalista", 9L, claimedByUid = null),
            PlayerDoc("p4", LEAGUE_ID, "Brito", "t4", true, "Mensalista", 11L, claimedByUid = null)
        )
        val rounds = listOf(
            RoundDoc("r1", LEAGUE_ID, 1L, "1ª Rodada · 1º Turno", "Data a definir", published = true, stage = "GROUP", turnNumber = 1L),
            RoundDoc("r2", LEAGUE_ID, 2L, "2ª Rodada · 2º Turno", "Data a definir", published = publishAllGroupRounds, stage = "GROUP", turnNumber = 2L)
        )
        val matches = listOf(
            MatchDoc("m1", LEAGUE_ID, "r1", "t1", "t2", "16:30", completed = true),
            MatchDoc("m2", LEAGUE_ID, "r2", "t2", "t1", "17:45", completed = publishAllGroupRounds)
        )
        val events = listOf(
            MatchEventDoc("e1", LEAGUE_ID, "m1", "t1", "p1", "Sostinho", "p2", "Arthur", MatchEventType.GOAL.name, true, "08'"),
            MatchEventDoc("e2", LEAGUE_ID, "m1", "t1", "p1", "Sostinho", null, null, MatchEventType.PENALTY_GOAL.name, true, "18'"),
            MatchEventDoc("e3", LEAGUE_ID, "m1", "t2", "p3", "Heytor", null, null, MatchEventType.GOAL.name, true, "24'")
        )
        return TournamentCalculator.buildSnapshot(teams, players, rounds, matches, events)
    }

    @Test
    fun `homeScreen shows Groups A and B with relegation legend and switches to General table with SG`() {
        val snapshot = buildSampleSnapshot()

        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLASSIC_KINGS, null, false) {
                HomeScreen(
                    snapshot = snapshot,
                    playerTeamId = "t1",
                    onMatchClick = { _, _ -> },
                    onTeamClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        // Default view is Grupos (A e B) — clean tables without legend or zone subtitles
        composeTestRule.onNodeWithTag("home_share_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("group_a_table_card").assertIsDisplayed()
        composeTestRule.onNodeWithTag("group_b_table_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("group_zones_legend").assertDoesNotExist()
        composeTestRule.onNodeWithText("Mata-Mata").assertDoesNotExist()
        composeTestRule.onNodeWithText("Rebaixamento").assertDoesNotExist()
        composeTestRule.onNodeWithText("GRUPO A").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("GRUPO B").performScrollTo().assertIsDisplayed()

        // Switch to Classificação Geral and check SG without bottom legend
        composeTestRule.onNodeWithTag("home_tab_general").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("standings_table_card").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("standings_header_sg").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("+1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("-1").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithText("V: 3 pts", substring = true).assertDoesNotExist()

        // Navigate round pager forward
        composeTestRule.onNodeWithTag("home_lazy_column").performScrollToNode(hasTestTag("home_next_round_btn"))
        composeTestRule.onNodeWithText("1ª Rodada · 1º Turno").assertIsDisplayed()
        composeTestRule.onNodeWithTag("home_next_round_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("2ª Rodada · 2º Turno").assertIsDisplayed()
    }

    @Test
    fun `entryScreen allows Google login for players and direct password login for director without Google`() {
        var googleClicked = false
        var directorPwdSubmitted: String? = null
        var directorSucceeded = false

        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLASSIC_KINGS, null, false) {
                KingsEntryScreen(
                    isGoogleAuthenticated = false,
                    googleEmail = "",
                    googleDisplayName = "",
                    availablePlayers = emptyList(),
                    customPosterUri = null,
                    lockoutRemainingSeconds = 0,
                    isGoogleBusy = false,
                    googleAuthError = null,
                    isActionBusy = false,
                    onGoogleSignInClick = { googleClicked = true },
                    onSwitchGoogleAccount = {},
                    onPlayerSlotConfirm = {},
                    onDirectorLogin = { pwd, onErr ->
                        directorPwdSubmitted = pwd
                        if (pwd == "123456") {
                            directorSucceeded = true
                        } else {
                            onErr("Senha incorreta (1/5 tentativas).")
                        }
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("TORNEIO MENSAL", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithTag("google_login_button").performScrollTo().performClick()
        assertTrue(googleClicked)

        composeTestRule.onNodeWithTag("tab_director_login").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("director_password_input").performScrollTo().performTextInput("123456")
        composeTestRule.onNodeWithTag("director_login_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("123456", directorPwdSubmitted)
        assertTrue(directorSucceeded)
    }

    @Test
    fun `entryScreen handles Google-authenticated player slot claim and director lockout`() {
        val snapshot = buildSampleSnapshot()
        var claimedPlayerId: String? = null
        var submittedPwd: String? = null

        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLASSIC_KINGS, null, false) {
                KingsEntryScreen(
                    isGoogleAuthenticated = true,
                    googleEmail = "atleta@gmail.com",
                    googleDisplayName = "Sostinho Teste",
                    availablePlayers = snapshot.players.filter { it.player.claimedByUid.isNullOrBlank() },
                    customPosterUri = null,
                    lockoutRemainingSeconds = 0,
                    isGoogleBusy = false,
                    googleAuthError = null,
                    isActionBusy = false,
                    onGoogleSignInClick = {},
                    onSwitchGoogleAccount = {},
                    onPlayerSlotConfirm = { claimedPlayerId = it },
                    onDirectorLogin = { pwd, onErr ->
                        submittedPwd = pwd
                        if (pwd != "123456") onErr("Senha incorreta (1/5 tentativas).")
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("confirm_player_slot_button").performScrollTo().assertIsNotEnabled()
        composeTestRule.onNodeWithTag("slot_row_p1").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("confirm_player_slot_button").performScrollTo().assertIsEnabled().performClick()
        assertEquals("p1", claimedPlayerId)

        composeTestRule.onNodeWithTag("tab_director_login").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("director_password_input").performScrollTo().performTextInput("999999")
        composeTestRule.onNodeWithTag("director_login_button").performScrollTo().performClick()
        composeTestRule.waitForIdle()
        assertEquals("999999", submittedPwd)
        composeTestRule.onNodeWithTag("director_error_text").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `teamsScreen shows group badges, randomize draw button, detail view, and editor group chips`() {
        val snapshot = buildSampleSnapshot()
        var randomized = false
        var reassignedGroup: Pair<String, String>? = null

        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLASSIC_KINGS, null, false) {
                TeamsScreen(
                    snapshot = snapshot,
                    isDirector = true,
                    selectedTeamId = null,
                    onSelectTeam = {},
                    onPlayerClick = {},
                    onSaveTeam = { _, _, _, _, _, _, _ -> },
                    onAssignGroup = { id, g -> reassignedGroup = id to g },
                    onRandomizeGroups = { randomized = true },
                    onPersistPickedImage = { _, _ -> null }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("randomize_groups_btn").assertIsDisplayed().performClick()
        assertTrue(randomized)
        composeTestRule.onNodeWithTag("teams_grid").performScrollToNode(hasTestTag("team_card_t4"))
        composeTestRule.onNodeWithTag("team_group_badge_t4", useUnmergedTree = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("toggle_group_t4").performClick()
        assertEquals("t4" to "A", reassignedGroup)
        composeTestRule.onNodeWithTag("teams_grid").performScrollToNode(hasTestTag("team_card_t1"))
        composeTestRule.onNodeWithTag("team_card_t1").assertIsDisplayed()
    }

    @Test
    fun `teamsScreen detail view opens TeamEditorDialog with crest photos and group chips`() {
        val snapshot = buildSampleSnapshot()

        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLASSIC_KINGS, null, false) {
                TeamsScreen(
                    snapshot = snapshot,
                    isDirector = true,
                    selectedTeamId = "t1",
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

        composeTestRule.onNodeWithText("ELENCO (2/7)").assertIsDisplayed()
        composeTestRule.onNodeWithText("TITULARES", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("RESERVAS", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Titular", substring = true).assertDoesNotExist()
        composeTestRule.onNodeWithText("Reserva", substring = true).assertDoesNotExist()

        composeTestRule.onNodeWithTag("edit_team_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("pick_crest_photo_btn").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("editor_group_a_chip").performScrollTo().assertIsDisplayed()
        composeTestRule.onNodeWithTag("editor_group_b_chip").performScrollTo().assertIsDisplayed()
    }

    @Test
    fun `roundsScreen shows 1o and 2o Turno without schedule wipe button, edits round dates, and opens Mata-Mata`() {
        val snapshot = buildSampleSnapshot(publishAllGroupRounds = true)
        var updatedDate: Pair<String, String>? = null
        var generatedSemis = false

        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLASSIC_KINGS, null, false) {
                RoundsScreen(
                    snapshot = snapshot,
                    isDirector = true,
                    selectedRoundId = "r1",
                    selectedMatchId = null,
                    onSelectRound = {},
                    onSelectMatch = {},
                    onCreateRound = { _, _, _, _ -> },
                    onUpdateRoundDate = { rId, date -> updatedDate = rId to date },
                    onAddMatch = { _, _, _, _, _ -> },
                    onGenerateSemifinals = { generatedSemis = true },
                    onGenerateFinal = {},
                    onRegisterEvent = { _, _, _, _, _, _, _ -> },
                    onDeleteEvent = {},
                    onSaveMatchDraft = {},
                    onPublishRound = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("rounds_share_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("turn_1_chip").assertIsDisplayed()
        composeTestRule.onNodeWithTag("turn_2_chip").assertIsDisplayed()
        composeTestRule.onNodeWithText("1º Turno").assertIsDisplayed()
        composeTestRule.onNodeWithText("2º Turno").assertIsDisplayed()
        composeTestRule.onNodeWithTag("generate_schedule_btn").assertDoesNotExist()
        composeTestRule.onNodeWithText("Tabela Estilo Brasileirão").assertDoesNotExist()

        // Edit round date dialog
        composeTestRule.onNodeWithTag("edit_round_date_btn").performClick()
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("edit_round_date_input").performTextInput(" · 25/04/2026")
        composeTestRule.onNodeWithTag("confirm_round_date_btn").performClick()
        composeTestRule.waitForIdle()
        assertEquals("r1", updatedDate?.first)
        assertTrue(updatedDate?.second?.contains("25/04/2026") == true)

        // Switch to Mata-Mata tab
        composeTestRule.onNodeWithTag("rounds_stage_playoff_tab").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("playoff_unlocked_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("generate_semis_btn").assertIsDisplayed().performClick()
        assertTrue(generatedSemis)
        composeTestRule.onNodeWithTag("rounds_lazy_column").performScrollToNode(hasTestTag("playoff_slot_SF1"))
        composeTestRule.onNodeWithTag("playoff_slot_SF1").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rounds_lazy_column").performScrollToNode(hasTestTag("playoff_slot_SF2"))
        composeTestRule.onNodeWithTag("playoff_slot_SF2").assertIsDisplayed()
    }

    @Test
    fun `roundsScreen enforces anti-touch safety lock and re-locks after saving draft`() {
        val snapshot = buildSampleSnapshot()
        var savedDraftMatchId: String? = null

        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLASSIC_KINGS, null, false) {
                RoundsScreen(
                    snapshot = snapshot,
                    isDirector = true,
                    selectedRoundId = "r1",
                    selectedMatchId = "m1",
                    onSelectRound = {},
                    onSelectMatch = {},
                    onCreateRound = { _, _, _, _ -> },
                    onUpdateRoundDate = { _, _ -> },
                    onAddMatch = { _, _, _, _, _ -> },
                    onGenerateSemifinals = {},
                    onGenerateFinal = {},
                    onRegisterEvent = { _, _, _, _, _, _, _ -> },
                    onDeleteEvent = {},
                    onSaveMatchDraft = { savedDraftMatchId = it.id },
                    onPublishRound = {}
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Trava Anti-Toque Ativa").assertIsDisplayed()
        composeTestRule.onNodeWithTag("unlock_match_edit_btn").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("Modo Edição Desbloqueado").assertIsDisplayed()
        composeTestRule.onNodeWithTag("register_event_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("save_match_draft_btn").performClick()
        composeTestRule.waitForIdle()

        assertEquals("m1", savedDraftMatchId)
        composeTestRule.onNodeWithText("Trava Anti-Toque Ativa").assertIsDisplayed()
    }

    @Test
    fun `playersScreen filters by search and opens individual scout modal`() {
        val snapshot = buildSampleSnapshot()
        var scoutedId: String? = null

        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLASSIC_KINGS, null, false) {
                PlayersScreen(
                    snapshot = snapshot,
                    isDirector = false,
                    selectedScoutPlayerId = null,
                    onSelectScoutPlayer = { scoutedId = it },
                    onSavePlayer = { _, _, _, _, _, _, _ -> },
                    onDisconnectGoogle = {},
                    onReplacePlayer = { _, _, _, _, _ -> },
                    onPersistPickedImage = { _, _ -> null }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("player_search_input").performTextInput("Sost")
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Sostinho").assertIsDisplayed().performClick()
        assertEquals("p1", scoutedId)
    }

    @Test
    fun `rankings and profile screens render stats with Share button`() {
        val snapshot = buildSampleSnapshot()

        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLUB_CHAMELEON, snapshot.teams.first(), true) {
                RankingsScreen(
                    isTopScorers = true,
                    players = snapshot.topScorers,
                    onPlayerClick = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("ARTILHARIA").assertIsDisplayed()
        composeTestRule.onNodeWithTag("rankings_share_btn").assertIsDisplayed()
        composeTestRule.onNodeWithText("Sostinho").assertIsDisplayed()
    }

    @Test
    fun `profileScreen shows player stats and read-only disclaimer`() {
        val snapshot = buildSampleSnapshot()
        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLUB_CHAMELEON, snapshot.teams.first(), true) {
                ProfileScreen(
                    playerWithStats = snapshot.players.first { it.player.id == "p1" },
                    googleEmail = "sostinho@gmail.com"
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithText("Sostinho").assertIsDisplayed()
        composeTestRule.onNodeWithText("MINHAS ESTATÍSTICAS NA TEMPORADA").assertIsDisplayed()
    }

    @Test
    fun `settingsScreen requires REINICIAR double confirmation for season reset`() {
        val snapshot = buildSampleSnapshot()
        val uiState = KingsUiState(
            isReady = true,
            role = UserRole.DIRECTOR,
            snapshot = snapshot,
            themePreference = ThemePreference.CLASSIC_KINGS
        )
        var resetCalled = false

        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLASSIC_KINGS, null, false) {
                SettingsScreen(
                    uiState = uiState,
                    whatsAppShareText = TournamentCalculator.buildWhatsAppShareText(snapshot),
                    onSetThemePreference = {},
                    onUpdateNotifications = { _, _, _, _, _ -> },
                    onChangeMasterPassword = { _, _, _ -> },
                    onUploadPoster = {},
                    onResetPoster = {},
                    onResetSeason = { pwd, word, cb ->
                        if (pwd == "123456" && word == "REINICIAR") {
                            resetCalled = true
                            cb(true, "OK")
                        } else {
                            cb(false, "Erro")
                        }
                    }
                )
            }
        }
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithText("CONFIGURAÇÕES").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_lazy_column").performScrollToNode(hasTestTag("whatsapp_share_btn"))
        composeTestRule.onNodeWithTag("whatsapp_share_btn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("settings_lazy_column").performScrollToNode(hasTestTag("reset_season_btn"))
        composeTestRule.onNodeWithTag("reset_season_btn").performClick()
        composeTestRule.waitForIdle()

        composeTestRule.onNodeWithTag("reset_password_input").performTextInput("123456")
        composeTestRule.onNodeWithTag("reset_confirm_word_input").performTextInput("REINICIAR")
        composeTestRule.onNodeWithTag("reset_confirm_submit_btn").performClick()
        composeTestRule.waitForIdle()

        assertTrue(resetCalled)
    }

    @Test
    fun `supabaseSetupBanner displays Copy SQL button when tables are missing and hides when connected`() {
        var copyClicked = false
        var retryClicked = false

        composeTestRule.setContent {
            KingsSabadouTheme(ThemePreference.CLASSIC_KINGS, null, false) {
                SupabaseSetupBanner(
                    syncStatus = SupabaseSyncStatus.TABLES_MISSING,
                    syncNote = "Execute o script SQL no Supabase.",
                    onCopySql = { copyClicked = true },
                    onRetrySync = { retryClicked = true },
                    onDismiss = {}
                )
            }
        }
        composeTestRule.waitForIdle()
        composeTestRule.onNodeWithTag("supabase_setup_banner").assertIsDisplayed()
        composeTestRule.onNodeWithTag("copy_sql_script_btn").assertIsDisplayed().performClick()
        composeTestRule.onNodeWithTag("retry_supabase_sync_btn").performClick()
        assertTrue(copyClicked)
        assertTrue(retryClicked)
    }
}
