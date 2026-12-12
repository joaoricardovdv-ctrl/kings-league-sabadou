package com.example.ui.viewmodel

import android.net.Uri
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.local.MatchEventType
import com.example.data.local.SessionPreferences
import com.example.data.local.ThemePreference
import com.example.data.local.UserRole
import com.example.data.remote.LeagueConfigDoc
import com.example.data.remote.MatchDoc
import com.example.data.remote.PlayerDoc
import com.example.data.remote.RoundDoc
import com.example.data.remote.SupabaseSyncStatus
import com.example.data.remote.TeamDoc
import com.example.data.repository.FirestoreTournamentRepository
import com.example.data.repository.LocalTournamentRepository
import com.example.data.repository.PlayerWithStats
import com.example.data.repository.RoundWithMatches
import com.example.data.repository.SupabaseTournamentRepository
import com.example.data.repository.TournamentCalculator
import com.example.data.repository.TournamentSnapshot
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharedFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch
import kotlinx.coroutines.yield

enum class AppDestination(val label: String) {
    HOME("Home"),
    TEAMS("Times"),
    PLAYERS("Jogadores"),
    ROUNDS("Rodadas"),
    TOP_SCORERS("Artilharia"),
    TOP_ASSISTS("Assistências"),
    PROFILE("Meu Perfil"),
    SETTINGS("Configurações")
}

data class KingsUiState(
    val isReady: Boolean = false,
    val errorMessage: String? = null,
    val currentUserId: String = "",
    val role: UserRole = UserRole.NONE,
    val userEmail: String = "",
    val userDisplayName: String = "",
    val themePreference: ThemePreference = ThemePreference.CLUB_CHAMELEON,
    val customPosterUri: String? = null,
    val notifyRoundUpdates: Boolean = true,
    val notifyPush: Boolean = true,
    val notifyEmail: Boolean = false,
    val notifyWhatsapp: Boolean = true,
    val whatsappPhone: String = "",
    val seasonNumber: Long = 1L,
    val snapshot: TournamentSnapshot = TournamentSnapshot(),
    val currentDestination: AppDestination = AppDestination.HOME,
    val currentPlayerWithStats: PlayerWithStats? = null,
    val activeTeamForTheme: TeamDoc? = null,
    val selectedTeamDetailId: String? = null,
    val selectedMatchId: String? = null,
    val selectedRoundId: String? = null,
    val selectedScoutPlayerId: String? = null,
    val lockoutRemainingSeconds: Int = 0,
    val isActionBusy: Boolean = false,
    val supabaseSyncStatus: SupabaseSyncStatus = SupabaseSyncStatus.CONNECTED,
    val supabaseSyncNote: String? = null
)

class KingsViewModel(
    private val repository: FirestoreTournamentRepository?,
    private val localRepository: LocalTournamentRepository?,
    private val sessionPrefs: SessionPreferences,
    private val currentUserId: String?,
    private val supabaseRepository: SupabaseTournamentRepository? = null,
    private val currentUserEmail: String = "",
    private val currentUserDisplayName: String = ""
) : ViewModel() {

    private val isSupabaseMode: Boolean = supabaseRepository != null
    private val isCloudMode: Boolean = !isSupabaseMode && !currentUserId.isNullOrBlank() && repository != null

    private val currentDestination = MutableStateFlow(AppDestination.HOME)
    private val selectedTeamDetailId = MutableStateFlow<String?>(null)
    private val selectedMatchId = MutableStateFlow<String?>(null)
    private val selectedRoundId = MutableStateFlow<String?>(null)
    private val selectedScoutPlayerId = MutableStateFlow<String?>(null)
    private val lockoutRemainingSeconds = MutableStateFlow(0)
    private val isCloudBootstrapped = MutableStateFlow(!isCloudMode)
    private val cloudError = MutableStateFlow<String?>(null)
    private val leagueConfig = MutableStateFlow<LeagueConfigDoc?>(null)
    private val isActionBusy = MutableStateFlow(false)
    private val isSigningOut = MutableStateFlow(false)

    private val _snackbarMessages = MutableSharedFlow<String>(extraBufferCapacity = 6)
    val snackbarMessages: SharedFlow<String> = _snackbarMessages.asSharedFlow()

    private data class NavSubState(
        val destination: AppDestination,
        val teamDetailId: String?,
        val matchId: String?,
        val roundId: String?,
        val scoutPlayerId: String?
    )

    private data class SupabaseMeta(
        val status: SupabaseSyncStatus,
        val note: String?,
        val posterUrl: String?,
        val season: Long
    )

    private data class MetaSubState(
        val bootstrapped: Boolean,
        val error: String?,
        val config: LeagueConfigDoc?,
        val lockoutSec: Int,
        val busy: Boolean,
        val localSeason: Long,
        val supabaseStatus: SupabaseSyncStatus,
        val supabaseNote: String?,
        val supabasePosterUrl: String?
    )

    private val navFlow = combine(
        currentDestination,
        selectedTeamDetailId,
        selectedMatchId,
        selectedRoundId,
        selectedScoutPlayerId
    ) { dest, teamId, matchId, roundId, scoutId ->
        NavSubState(dest, teamId, matchId, roundId, scoutId)
    }

    private val supabaseMetaFlow = combine(
        supabaseRepository?.syncStatus ?: flowOf(SupabaseSyncStatus.CONNECTED),
        supabaseRepository?.syncNote ?: flowOf(null),
        supabaseRepository?.customPosterUrl ?: flowOf(null),
        supabaseRepository?.seasonNumberFlow ?: localRepository?.seasonNumberFlow ?: flowOf(1L)
    ) { status, note, poster, season ->
        SupabaseMeta(status, note, poster, season)
    }

    private val baseMetaFlow = combine(
        isCloudBootstrapped,
        cloudError,
        leagueConfig,
        lockoutRemainingSeconds,
        isActionBusy
    ) { bootstrapped, err, cfg, lockout, busy ->
        MetaSubState(
            bootstrapped = bootstrapped,
            error = err,
            config = cfg,
            lockoutSec = lockout,
            busy = busy,
            localSeason = 1L,
            supabaseStatus = SupabaseSyncStatus.CONNECTED,
            supabaseNote = null,
            supabasePosterUrl = null
        )
    }

    private val metaFlow = combine(baseMetaFlow, supabaseMetaFlow) { base, sb ->
        base.copy(
            localSeason = sb.season,
            supabaseStatus = sb.status,
            supabaseNote = sb.note,
            supabasePosterUrl = sb.posterUrl
        )
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val userSessionFlow = isSigningOut.flatMapLatest { signingOut ->
        if (!signingOut && isCloudMode) {
            repository!!.observeUserSession(currentUserId!!)
                .catch { err ->
                    if (!isSigningOut.value) {
                        cloudError.value = err.localizedMessage ?: "Erro ao sincronizar sessão do usuário."
                    }
                    emit(null)
                }
        } else {
            flowOf(null)
        }
    }

    @OptIn(ExperimentalCoroutinesApi::class)
    private val tournamentFlow = isSigningOut.flatMapLatest { signingOut ->
        when {
            signingOut -> flowOf(TournamentSnapshot())
            isSupabaseMode -> supabaseRepository!!.observeTournamentSnapshot()
            isCloudMode -> repository!!.observeTournamentSnapshot(currentUserId!!)
                .catch { err ->
                    if (!isSigningOut.value) {
                        cloudError.value = err.localizedMessage ?: "Erro ao carregar dados do campeonato."
                    }
                    emit(TournamentSnapshot())
                }
            else -> localRepository?.observeTournamentSnapshot() ?: flowOf(TournamentSnapshot())
        }
    }

    val uiState: StateFlow<KingsUiState> = combine(
        metaFlow,
        sessionPrefs.sessionFlow,
        userSessionFlow,
        tournamentFlow,
        navFlow
    ) { meta, localPrefs, remoteUser, snapshot, nav ->
        when {
            isSupabaseMode -> {
                val claimedPlayer = if (!currentUserId.isNullOrBlank()) {
                    snapshot.players.find { it.player.claimedByUid == currentUserId }
                } else null

                val role = when {
                    localPrefs.role == UserRole.DIRECTOR -> UserRole.DIRECTOR
                    claimedPlayer != null -> UserRole.PLAYER
                    else -> UserRole.NONE
                }

                val activePlayer = if (role == UserRole.PLAYER) claimedPlayer else null
                val effectiveTheme = if (role == UserRole.DIRECTOR && localPrefs.themePreference == ThemePreference.CLUB_CHAMELEON) {
                    ThemePreference.CLASSIC_KINGS
                } else {
                    localPrefs.themePreference
                }

                KingsUiState(
                    isReady = true,
                    errorMessage = null,
                    currentUserId = currentUserId ?: "local_director",
                    role = role,
                    userEmail = currentUserEmail.ifBlank { localPrefs.googleEmail ?: "" },
                    userDisplayName = currentUserDisplayName.ifBlank {
                        if (role == UserRole.DIRECTOR) "Diretoria" else activePlayer?.player?.name ?: ""
                    },
                    themePreference = effectiveTheme,
                    customPosterUri = meta.supabasePosterUrl ?: localPrefs.customPosterUri,
                    notifyRoundUpdates = localPrefs.notifyRoundUpdates,
                    notifyPush = localPrefs.notifyPush,
                    notifyEmail = localPrefs.notifyEmail,
                    notifyWhatsapp = localPrefs.notifyWhatsapp,
                    whatsappPhone = localPrefs.whatsappPhone,
                    seasonNumber = meta.localSeason,
                    snapshot = snapshot,
                    currentDestination = nav.destination,
                    currentPlayerWithStats = activePlayer,
                    activeTeamForTheme = activePlayer?.team,
                    selectedTeamDetailId = nav.teamDetailId,
                    selectedMatchId = nav.matchId,
                    selectedRoundId = nav.roundId,
                    selectedScoutPlayerId = nav.scoutPlayerId,
                    lockoutRemainingSeconds = meta.lockoutSec,
                    isActionBusy = meta.busy,
                    supabaseSyncStatus = meta.supabaseStatus,
                    supabaseSyncNote = meta.supabaseNote
                )
            }

            isCloudMode -> {
                val role = when (remoteUser?.role) {
                    "director" -> UserRole.DIRECTOR
                    "player" -> UserRole.PLAYER
                    else -> UserRole.NONE
                }

                val currentPlayer = if (role == UserRole.PLAYER && !remoteUser?.playerId.isNullOrBlank()) {
                    snapshot.players.find { it.player.id == remoteUser.playerId }
                } else null

                if (meta.bootstrapped && role == UserRole.PLAYER && snapshot.players.isNotEmpty()) {
                    if (currentPlayer == null || currentPlayer.player.claimedByUid != currentUserId) {
                        viewModelScope.launch {
                            repository?.clearActiveRoleOnSignOut()
                            _snackbarMessages.tryEmit("Sua vaga foi desconectada pela Diretoria.")
                        }
                    }
                }

                val themePref = runCatching {
                    ThemePreference.valueOf(remoteUser?.themePreference ?: ThemePreference.CLUB_CHAMELEON.name)
                }.getOrDefault(ThemePreference.CLUB_CHAMELEON)

                KingsUiState(
                    isReady = meta.bootstrapped,
                    errorMessage = meta.error,
                    currentUserId = currentUserId ?: "",
                    role = role,
                    userEmail = remoteUser?.email ?: "",
                    userDisplayName = remoteUser?.displayName ?: "",
                    themePreference = themePref,
                    customPosterUri = meta.config?.customPosterKey ?: localPrefs.customPosterUri,
                    notifyRoundUpdates = remoteUser?.notifyRoundUpdates ?: true,
                    notifyPush = remoteUser?.notifyPush ?: true,
                    notifyEmail = remoteUser?.notifyEmail ?: false,
                    notifyWhatsapp = remoteUser?.notifyWhatsapp ?: true,
                    whatsappPhone = remoteUser?.whatsappPhone ?: "",
                    seasonNumber = meta.config?.seasonNumber ?: 1L,
                    snapshot = snapshot,
                    currentDestination = nav.destination,
                    currentPlayerWithStats = currentPlayer,
                    activeTeamForTheme = currentPlayer?.team,
                    selectedTeamDetailId = nav.teamDetailId,
                    selectedMatchId = nav.matchId,
                    selectedRoundId = nav.roundId,
                    selectedScoutPlayerId = nav.scoutPlayerId,
                    lockoutRemainingSeconds = meta.lockoutSec,
                    isActionBusy = meta.busy
                )
            }

            else -> {
                val directorTheme = if (localPrefs.themePreference == ThemePreference.CLUB_CHAMELEON) {
                    ThemePreference.CLASSIC_KINGS
                } else {
                    localPrefs.themePreference
                }
                KingsUiState(
                    isReady = true,
                    errorMessage = null,
                    currentUserId = "local_director",
                    role = localPrefs.role,
                    userEmail = "",
                    userDisplayName = "Diretoria",
                    themePreference = directorTheme,
                    customPosterUri = localPrefs.customPosterUri,
                    notifyRoundUpdates = localPrefs.notifyRoundUpdates,
                    notifyPush = localPrefs.notifyPush,
                    notifyEmail = localPrefs.notifyEmail,
                    notifyWhatsapp = localPrefs.notifyWhatsapp,
                    whatsappPhone = localPrefs.whatsappPhone,
                    seasonNumber = meta.localSeason,
                    snapshot = snapshot,
                    currentDestination = nav.destination,
                    currentPlayerWithStats = null,
                    activeTeamForTheme = null,
                    selectedTeamDetailId = nav.teamDetailId,
                    selectedMatchId = nav.matchId,
                    selectedRoundId = nav.roundId,
                    selectedScoutPlayerId = nav.scoutPlayerId,
                    lockoutRemainingSeconds = meta.lockoutSec,
                    isActionBusy = meta.busy
                )
            }
        }
    }.stateIn(
        scope = viewModelScope,
        started = SharingStarted.WhileSubscribed(5_000),
        initialValue = KingsUiState(
            isReady = false,
            currentUserId = currentUserId ?: "local_director"
        )
    )

    init {
        if (isSupabaseMode) {
            syncSupabase(userInitiated = false)
        } else if (isCloudMode) {
            bootstrapCloud()
        }
        startLockoutTicker()
    }

    fun onSessionResumed() {
        if (isSigningOut.value) {
            isSigningOut.value = false
        }
        if (isSupabaseMode) {
            syncSupabase(userInitiated = false)
        }
    }

    fun syncSupabase(userInitiated: Boolean = true) {
        val sb = supabaseRepository ?: return
        viewModelScope.launch {
            val status = sb.syncFromSupabase()
            if (userInitiated) {
                val msg = when (status) {
                    SupabaseSyncStatus.CONNECTED -> "Sincronizado com o Supabase (tabelas kings_*)!"
                    SupabaseSyncStatus.TABLES_MISSING -> "Tabelas kings_* ainda não existem no Supabase. Copie e rode o Script SQL."
                    SupabaseSyncStatus.KEY_NOT_CONFIGURED -> "Configure SUPABASE_PUBLISHABLE_KEY nos Secrets do AI Studio."
                    SupabaseSyncStatus.OFFLINE_FALLBACK -> "Sem conexão no momento. Dados locais mantidos."
                    SupabaseSyncStatus.SYNCING -> null
                }
                if (msg != null) _snackbarMessages.tryEmit(msg)
            }
        }
    }

    fun bootstrapCloud() {
        if (!isCloudMode || repository == null) {
            isCloudBootstrapped.value = true
            return
        }
        viewModelScope.launch {
            cloudError.value = null
            isCloudBootstrapped.value = false
            val userInit = repository.ensureUserDocumentInitialized()
            if (userInit.isFailure) {
                cloudError.value = userInit.exceptionOrNull()?.localizedMessage
                    ?: "Falha ao inicializar conta na nuvem."
                isCloudBootstrapped.value = true
                return@launch
            }
            val seedRes = repository.ensureSeededInCloud()
            if (seedRes.isFailure) {
                cloudError.value = seedRes.exceptionOrNull()?.localizedMessage
                    ?: "Falha ao carregar torneio na nuvem."
            }
            if (userInit.getOrNull()?.role == "director") {
                leagueConfig.value = repository.readLeagueConfigForAdmin().getOrNull()
            }
            isCloudBootstrapped.value = true
        }
    }

    private fun startLockoutTicker() {
        viewModelScope.launch {
            sessionPrefs.sessionFlow.collect { prefs ->
                while (true) {
                    val now = System.currentTimeMillis()
                    val rem = ((prefs.lockoutUntilMillis - now + 999) / 1000).toInt().coerceAtLeast(0)
                    if (lockoutRemainingSeconds.value != rem) {
                        lockoutRemainingSeconds.value = rem
                    }
                    if (rem == 0) break
                    delay(500L)
                }
            }
        }
    }

    // --- Navigation ---
    fun navigateTo(destination: AppDestination) {
        currentDestination.value = destination
        selectedTeamDetailId.value = null
        selectedMatchId.value = null
    }

    fun openMatchDetail(roundId: String, matchId: String) {
        selectedRoundId.value = roundId
        selectedMatchId.value = matchId
        currentDestination.value = AppDestination.ROUNDS
    }

    fun selectRound(roundId: String) {
        selectedRoundId.value = roundId
        selectedMatchId.value = null
    }

    fun openTeamDetail(teamId: String?) {
        selectedTeamDetailId.value = teamId
    }

    fun openMatchSheet(matchId: String?) {
        selectedMatchId.value = matchId
    }

    fun openPlayerScout(playerId: String?) {
        selectedScoutPlayerId.value = playerId
    }

    // --- Role & Access ---
    fun attemptDirectorLogin(password: String, onError: (String) -> Unit) {
        viewModelScope.launch {
            val prefs = sessionPrefs.latestSnapshot()
            val now = System.currentTimeMillis()
            if (prefs.lockoutUntilMillis > now) {
                val sec = ((prefs.lockoutUntilMillis - now + 999) / 1000).toInt()
                onError("Acesso bloqueado. Aguarde ${sec}s.")
                return@launch
            }
            val cleanPwd = password.trim()
            if (cleanPwd.length < 4) {
                onError("Digite uma Senha Mestra válida.")
                return@launch
            }

            if (isSupabaseMode && supabaseRepository != null) {
                val expected = supabaseRepository.masterCode.value ?: prefs.masterPassword
                if (cleanPwd == expected) {
                    sessionPrefs.loginAsDirector()
                    currentDestination.value = AppDestination.HOME
                } else {
                    recordFailedAttempt(prefs.failedAttempts, onError)
                }
            } else if (isCloudMode && repository != null) {
                isActionBusy.value = true
                val result = repository.enterDirectorMode(cleanPwd)
                isActionBusy.value = false

                if (result.isSuccess) {
                    sessionPrefs.resetPasswordLockout()
                    leagueConfig.value = repository.readLeagueConfigForAdmin().getOrNull()
                    currentDestination.value = AppDestination.HOME
                } else {
                    recordFailedAttempt(prefs.failedAttempts, onError)
                }
            } else {
                if (cleanPwd == prefs.masterPassword) {
                    sessionPrefs.loginAsDirector()
                    currentDestination.value = AppDestination.HOME
                } else {
                    recordFailedAttempt(prefs.failedAttempts, onError)
                }
            }
        }
    }

    private suspend fun recordFailedAttempt(currentFailed: Int, onError: (String) -> Unit) {
        val nextAttempts = currentFailed + 1
        if (nextAttempts >= 5) {
            val lockoutEnd = System.currentTimeMillis() + 60_000L
            sessionPrefs.recordFailedPasswordAttempt(0, lockoutEnd)
            onError("5 tentativas incorretas. Bloqueado por 60 segundos.")
        } else {
            sessionPrefs.recordFailedPasswordAttempt(nextAttempts, 0L)
            onError("Senha incorreta ($nextAttempts/5 tentativas).")
        }
    }

    fun claimPlayerSlot(playerId: String) {
        viewModelScope.launch {
            isActionBusy.value = true
            val res = when {
                isSupabaseMode && supabaseRepository != null && !currentUserId.isNullOrBlank() -> {
                    val claim = supabaseRepository.claimPlayerSlot(playerId, currentUserId)
                    if (claim.isSuccess) {
                        sessionPrefs.loginAsPlayerDoc(playerId, currentUserEmail)
                    }
                    claim
                }
                repository != null -> repository.claimPlayerSlot(playerId)
                else -> Result.failure(IllegalStateException("Conta Google não autenticada."))
            }
            isActionBusy.value = false
            if (res.isSuccess) {
                currentDestination.value = AppDestination.HOME
                _snackbarMessages.tryEmit("Vaga vinculada à sua conta Google!")
            } else {
                _snackbarMessages.tryEmit(
                    res.exceptionOrNull()?.localizedMessage ?: "Não foi possível vincular esta vaga."
                )
            }
        }
    }

    fun logoutRoleAndGoogle(signOutAuth: Boolean = true, onComplete: () -> Unit) {
        viewModelScope.launch {
            if (isSupabaseMode) {
                sessionPrefs.logout()
            } else if (isCloudMode && repository != null) {
                repository.clearActiveRoleOnSignOut()
                if (signOutAuth) {
                    isSigningOut.value = true
                    yield()
                }
            } else {
                sessionPrefs.logout()
            }
            leagueConfig.value = null
            currentDestination.value = AppDestination.HOME
            selectedTeamDetailId.value = null
            selectedMatchId.value = null
            selectedScoutPlayerId.value = null
            onComplete()
        }
    }

    // --- Teams (Director) ---
    fun saveTeam(
        existingId: String?,
        name: String,
        shortName: String,
        primaryHex: String,
        secondaryHex: String,
        crestImageKey: String,
        groupCode: String = "A"
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val res = when {
                isSupabaseMode && supabaseRepository != null ->
                    supabaseRepository.saveTeam(existingId, name, shortName, primaryHex, secondaryHex, crestImageKey, groupCode)
                isCloudMode && repository != null ->
                    repository.saveTeam(existingId, name, shortName, primaryHex, secondaryHex, crestImageKey, groupCode)
                else ->
                    localRepository?.saveTeam(existingId, name, shortName, primaryHex, secondaryHex, crestImageKey, groupCode)
                        ?: Result.failure(IllegalStateException("Repositório indisponível."))
            }
            if (res.isSuccess) {
                _snackbarMessages.tryEmit(if (existingId.isNullOrBlank()) "Time cadastrado!" else "Time atualizado!")
            } else {
                _snackbarMessages.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Erro ao salvar time.")
            }
        }
    }

    fun assignTeamGroup(teamId: String, groupCode: String) {
        viewModelScope.launch {
            val res = when {
                isSupabaseMode && supabaseRepository != null ->
                    supabaseRepository.assignTeamGroup(teamId, groupCode)
                isCloudMode && repository != null ->
                    repository.assignTeamGroup(teamId, groupCode)
                else ->
                    localRepository?.assignTeamGroup(teamId, groupCode)
                        ?: Result.failure(IllegalStateException("Repositório indisponível."))
            }
            if (res.isSuccess) {
                _snackbarMessages.tryEmit("Clube movido para o Grupo ${groupCode.uppercase()}!")
            } else {
                _snackbarMessages.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Erro ao definir grupo.")
            }
        }
    }

    fun randomizeTeamGroups() {
        viewModelScope.launch {
            val teams = uiState.value.snapshot.teams
            val res = when {
                isSupabaseMode && supabaseRepository != null ->
                    supabaseRepository.randomizeTeamGroups()
                isCloudMode && repository != null ->
                    repository.randomizeTeamGroups(teams)
                else ->
                    localRepository?.randomizeTeamGroups()
                        ?: Result.failure(IllegalStateException("Repositório indisponível."))
            }
            if (res.isSuccess) {
                _snackbarMessages.tryEmit("Grupos A e B sorteados com sucesso!")
            } else {
                _snackbarMessages.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Erro ao sortear grupos.")
            }
        }
    }

    // --- Players (Director) ---
    fun savePlayer(
        existingPlayer: PlayerDoc?,
        name: String,
        teamId: String?,
        starter: Boolean,
        category: String,
        jerseyNumber: Int,
        photoUri: String?
    ) {
        if (name.isBlank()) return
        viewModelScope.launch {
            val res = when {
                isSupabaseMode && supabaseRepository != null ->
                    supabaseRepository.savePlayer(existingPlayer, name, teamId, starter, category, jerseyNumber, photoUri)
                isCloudMode && repository != null ->
                    repository.savePlayer(existingPlayer, name, teamId, starter, category, jerseyNumber, photoUri)
                else ->
                    localRepository?.savePlayer(existingPlayer, name, teamId, starter, category, jerseyNumber, photoUri)
                        ?: Result.failure(IllegalStateException("Repositório indisponível."))
            }
            if (res.isSuccess) {
                _snackbarMessages.tryEmit(if (existingPlayer == null) "Atleta adicionado!" else "Atleta atualizado!")
            } else {
                _snackbarMessages.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Erro ao salvar atleta.")
            }
        }
    }

    fun disconnectPlayerGoogle(playerId: String) {
        viewModelScope.launch {
            val res = when {
                isSupabaseMode && supabaseRepository != null ->
                    supabaseRepository.disconnectPlayerSlot(playerId)
                isCloudMode && repository != null ->
                    repository.disconnectPlayerSlot(playerId)
                else ->
                    localRepository?.disconnectPlayerSlot(playerId)
                        ?: Result.failure(IllegalStateException("Repositório indisponível."))
            }
            if (res.isSuccess) {
                _snackbarMessages.tryEmit("Vínculo Google desconectado. Vaga disponível novamente.")
            } else {
                _snackbarMessages.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Erro ao desconectar atleta.")
            }
        }
    }

    fun replacePlayerInSlot(
        oldPlayer: PlayerDoc,
        newName: String,
        newCategory: String,
        newPhotoUri: String?,
        newJerseyNumber: Int
    ) {
        if (newName.isBlank()) return
        viewModelScope.launch {
            val res = when {
                isSupabaseMode && supabaseRepository != null ->
                    supabaseRepository.replacePlayerInSlot(oldPlayer, newName, newCategory, newPhotoUri, newJerseyNumber)
                isCloudMode && repository != null ->
                    repository.replacePlayerInSlot(oldPlayer, newName, newCategory, newPhotoUri, newJerseyNumber)
                else ->
                    localRepository?.replacePlayerInSlot(oldPlayer, newName, newCategory, newPhotoUri, newJerseyNumber)
                        ?: Result.failure(IllegalStateException("Repositório indisponível."))
            }
            if (res.isSuccess) {
                _snackbarMessages.tryEmit("Substituição concluída com estatísticas zeradas para a vaga.")
            } else {
                _snackbarMessages.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Erro na substituição.")
            }
        }
    }

    // --- Rounds & Match Events (Director) ---
    fun createRound(title: String, dateLabel: String, stage: String = "GROUP", turnNumber: Int = 1) {
        viewModelScope.launch {
            val nextNum = (uiState.value.snapshot.rounds.maxOfOrNull { it.round.numberInt } ?: 0) + 1
            val finalTitle = title.trim().ifBlank { "${nextNum}ª Rodada" }
            val finalDate = dateLabel.trim().ifBlank { "Data a definir" }
            val res = when {
                isSupabaseMode && supabaseRepository != null ->
                    supabaseRepository.createRound(nextNum, finalTitle, finalDate, stage, turnNumber)
                isCloudMode && repository != null ->
                    repository.createRound(nextNum, finalTitle, finalDate, stage, turnNumber)
                else ->
                    localRepository?.createRound(nextNum, finalTitle, finalDate, stage, turnNumber)
                        ?: Result.failure(IllegalStateException("Repositório indisponível."))
            }
            if (res.isSuccess) {
                selectedRoundId.value = res.getOrNull()
                _snackbarMessages.tryEmit("$finalTitle criada!")
            } else {
                _snackbarMessages.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Erro ao criar rodada.")
            }
        }
    }

    fun updateRoundDate(roundId: String, dateLabel: String) {
        viewModelScope.launch {
            val cleanDate = dateLabel.trim().ifBlank { "Data a definir" }
            val res = when {
                isSupabaseMode && supabaseRepository != null ->
                    supabaseRepository.updateRoundDate(roundId, cleanDate)
                isCloudMode && repository != null ->
                    repository.updateRoundDate(roundId, cleanDate)
                else ->
                    localRepository?.updateRoundDate(roundId, cleanDate)
                        ?: Result.failure(IllegalStateException("Repositório indisponível."))
            }
            if (res.isSuccess) {
                _snackbarMessages.tryEmit("Data da rodada atualizada!")
            } else {
                _snackbarMessages.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Erro ao atualizar data da rodada.")
            }
        }
    }

    fun addMatch(
        roundId: String,
        homeTeamId: String,
        awayTeamId: String,
        scheduledTime: String,
        playoffSlot: String? = null
    ) {
        if (homeTeamId == awayTeamId) {
            _snackbarMessages.tryEmit("Selecione dois times diferentes.")
            return
        }
        viewModelScope.launch {
            val res = when {
                isSupabaseMode && supabaseRepository != null ->
                    supabaseRepository.addMatch(roundId, homeTeamId, awayTeamId, scheduledTime, playoffSlot)
                isCloudMode && repository != null ->
                    repository.addMatch(roundId, homeTeamId, awayTeamId, scheduledTime, playoffSlot)
                else ->
                    localRepository?.addMatch(roundId, homeTeamId, awayTeamId, scheduledTime, playoffSlot)
                        ?: Result.failure(IllegalStateException("Repositório indisponível."))
            }
            if (res.isSuccess) {
                _snackbarMessages.tryEmit("Confronto adicionado à rodada!")
            } else {
                _snackbarMessages.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Erro ao adicionar confronto.")
            }
        }
    }

    fun generatePlayoffSemifinals() {
        viewModelScope.launch {
            val snap = uiState.value.snapshot
            val a1 = snap.groupAStandings.getOrNull(0)?.team
            val a2 = snap.groupAStandings.getOrNull(1)?.team
            val b1 = snap.groupBStandings.getOrNull(0)?.team
            val b2 = snap.groupBStandings.getOrNull(1)?.team
            if (a1 == null || a2 == null || b1 == null || b2 == null) {
                _snackbarMessages.tryEmit("É necessário ter ao menos 2 times no Grupo A e 2 no Grupo B.")
                return@launch
            }
            val nextNum = (snap.rounds.maxOfOrNull { it.round.numberInt } ?: 0) + 1
            val res = when {
                isSupabaseMode && supabaseRepository != null ->
                    supabaseRepository.generatePlayoffSemifinals(a1, b2, b1, a2)
                isCloudMode && repository != null ->
                    repository.generatePlayoffSemifinals(nextNum, a1, b2, b1, a2)
                else ->
                    localRepository?.generatePlayoffSemifinals(a1, b2, b1, a2)
                        ?: Result.failure(IllegalStateException("Repositório indisponível."))
            }
            if (res.isSuccess) {
                selectedRoundId.value = res.getOrNull()
                _snackbarMessages.tryEmit("Semifinais geradas: 1ºA x 2ºB e 1ºB x 2ºA!")
            } else {
                _snackbarMessages.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Erro ao gerar semifinais.")
            }
        }
    }

    fun generatePlayoffFinal() {
        viewModelScope.launch {
            val snap = uiState.value.snapshot
            val w1 = snap.playoffBracket.semi1.winnerTeam
            val w2 = snap.playoffBracket.semi2.winnerTeam
            if (w1 == null || w2 == null) {
                _snackbarMessages.tryEmit("Finalize e publique as duas Semifinais (ou decida no shootout) antes de gerar a Final.")
                return@launch
            }
            val nextNum = (snap.rounds.maxOfOrNull { it.round.numberInt } ?: 0) + 1
            val res = when {
                isSupabaseMode && supabaseRepository != null ->
                    supabaseRepository.generatePlayoffFinal(w1, w2)
                isCloudMode && repository != null ->
                    repository.generatePlayoffFinal(nextNum, w1, w2)
                else ->
                    localRepository?.generatePlayoffFinal(w1, w2)
                        ?: Result.failure(IllegalStateException("Repositório indisponível."))
            }
            if (res.isSuccess) {
                selectedRoundId.value = res.getOrNull()
                _snackbarMessages.tryEmit("Grande Final do Mata-Mata gerada!")
            } else {
                _snackbarMessages.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Erro ao gerar Grande Final.")
            }
        }
    }

    fun registerMatchEvent(
        match: MatchDoc,
        teamId: String,
        player: PlayerDoc,
        assistPlayer: PlayerDoc?,
        type: MatchEventType,
        shootoutConverted: Boolean,
        minuteLabel: String
    ) {
        viewModelScope.launch {
            val res = when {
                isSupabaseMode && supabaseRepository != null ->
                    supabaseRepository.addMatchEvent(match.id, teamId, player, assistPlayer, type, shootoutConverted, minuteLabel)
                isCloudMode && repository != null ->
                    repository.addMatchEvent(match.id, teamId, player, assistPlayer, type, shootoutConverted, minuteLabel)
                else ->
                    localRepository?.addMatchEvent(match.id, teamId, player, assistPlayer, type, shootoutConverted, minuteLabel)
                        ?: Result.failure(IllegalStateException("Repositório indisponível."))
            }
            if (res.isFailure) {
                _snackbarMessages.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Erro ao registrar evento.")
            }
        }
    }

    fun deleteMatchEvent(eventId: String) {
        viewModelScope.launch {
            val res = when {
                isSupabaseMode && supabaseRepository != null ->
                    supabaseRepository.removeMatchEvent(eventId)
                isCloudMode && repository != null ->
                    repository.removeMatchEvent(eventId)
                else ->
                    localRepository?.removeMatchEvent(eventId)
                        ?: Result.failure(IllegalStateException("Repositório indisponível."))
            }
            if (res.isFailure) {
                _snackbarMessages.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Erro ao remover evento.")
            }
        }
    }

    fun saveMatchDraft(match: MatchDoc) {
        viewModelScope.launch {
            val res = when {
                isSupabaseMode && supabaseRepository != null ->
                    supabaseRepository.saveMatchDraft(match.id)
                isCloudMode && repository != null ->
                    repository.saveMatchDraft(match.id)
                else ->
                    localRepository?.saveMatchDraft(match.id)
                        ?: Result.failure(IllegalStateException("Repositório indisponível."))
            }
            if (res.isSuccess) {
                _snackbarMessages.tryEmit("Rascunho salvo e controles travados.")
            } else {
                _snackbarMessages.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Erro ao salvar rascunho.")
            }
        }
    }

    fun publishRound(roundWithMatches: RoundWithMatches) {
        viewModelScope.launch {
            val matches = roundWithMatches.matches.map { it.match }
            val res = when {
                isSupabaseMode && supabaseRepository != null ->
                    supabaseRepository.publishRound(roundWithMatches.round, matches)
                isCloudMode && repository != null ->
                    repository.publishRound(roundWithMatches.round, matches)
                else ->
                    localRepository?.publishRound(roundWithMatches.round, matches)
                        ?: Result.failure(IllegalStateException("Repositório indisponível."))
            }
            if (res.isSuccess) {
                _snackbarMessages.tryEmit("Rodada lançada! Classificação, artilharia e perfis atualizados.")
            } else {
                _snackbarMessages.tryEmit(res.exceptionOrNull()?.localizedMessage ?: "Erro ao lançar rodada.")
            }
        }
    }

    // --- Settings & Picked Media ---
    fun setThemePreference(preference: ThemePreference) {
        viewModelScope.launch {
            if (isCloudMode && repository != null) {
                repository.updateUserPreferences(themePreference = preference)
            } else {
                sessionPrefs.setThemePreference(preference)
            }
        }
    }

    fun updateNotifications(
        roundUpdates: Boolean,
        push: Boolean,
        email: Boolean,
        whatsapp: Boolean,
        phone: String
    ) {
        viewModelScope.launch {
            if (isCloudMode && repository != null) {
                repository.updateUserPreferences(
                    notifyRoundUpdates = roundUpdates,
                    notifyPush = push,
                    notifyEmail = email,
                    notifyWhatsapp = whatsapp,
                    whatsappPhone = phone
                )
            } else {
                sessionPrefs.updateNotifications(roundUpdates, push, email, whatsapp, phone)
            }
        }
    }

    fun changeMasterPassword(currentPwd: String, newPwd: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            if (newPwd.trim().length < 4) {
                onResult(false, "A nova senha deve ter pelo menos 4 caracteres.")
                return@launch
            }
            val cleanCurrent = currentPwd.trim()
            if (isSupabaseMode && supabaseRepository != null) {
                val currentConfigured = supabaseRepository.masterCode.value ?: sessionPrefs.latestSnapshot().masterPassword
                if (cleanCurrent != currentConfigured) {
                    onResult(false, "Senha atual incorreta.")
                    return@launch
                }
                supabaseRepository.updateMasterCode(newPwd.trim())
                sessionPrefs.setMasterPassword(newPwd.trim())
                onResult(true, "Senha Mestra atualizada!")
            } else if (isCloudMode && repository != null) {
                val currentConfigured = leagueConfig.value?.masterCode
                    ?: repository.readLeagueConfigForAdmin().getOrNull()?.masterCode
                    ?: "123456"
                if (cleanCurrent != currentConfigured) {
                    onResult(false, "Senha atual incorreta.")
                    return@launch
                }
                val res = repository.updateMasterCode(newPwd.trim())
                if (res.isSuccess) {
                    leagueConfig.value = leagueConfig.value?.copy(masterCode = newPwd.trim())
                    sessionPrefs.setMasterPassword(newPwd.trim())
                    onResult(true, "Senha Mestra atualizada!")
                } else {
                    onResult(false, res.exceptionOrNull()?.localizedMessage ?: "Erro ao atualizar senha.")
                }
            } else {
                val currentConfigured = sessionPrefs.latestSnapshot().masterPassword
                if (cleanCurrent != currentConfigured) {
                    onResult(false, "Senha atual incorreta.")
                    return@launch
                }
                sessionPrefs.setMasterPassword(newPwd.trim())
                onResult(true, "Senha Mestra atualizada!")
            }
        }
    }

    fun uploadCustomPoster(uri: Uri) {
        viewModelScope.launch {
            val saved = persistPickedImage(uri, "poster")
            if (saved != null) {
                sessionPrefs.setCustomPosterUri(saved)
                if (isSupabaseMode && supabaseRepository != null) {
                    supabaseRepository.updateCustomPosterUrl(saved)
                } else if (isCloudMode && repository != null) {
                    repository.updateCustomPosterKey(saved)
                    leagueConfig.value = leagueConfig.value?.copy(customPosterKey = saved)
                }
                _snackbarMessages.tryEmit("Logo/Pôster oficial atualizado!")
            }
        }
    }

    fun resetCustomPoster() {
        viewModelScope.launch {
            sessionPrefs.setCustomPosterUri(null)
            if (isSupabaseMode && supabaseRepository != null) {
                supabaseRepository.updateCustomPosterUrl(null)
            } else if (isCloudMode && repository != null) {
                repository.updateCustomPosterKey(null)
                leagueConfig.value = leagueConfig.value?.copy(customPosterKey = null)
            }
            _snackbarMessages.tryEmit("Pôster oficial restaurado para o padrão.")
        }
    }

    suspend fun persistPickedImage(uri: Uri, prefix: String): String? =
        when {
            isSupabaseMode && supabaseRepository != null ->
                supabaseRepository.persistPickedImage(uri, prefix)
            isCloudMode && repository != null ->
                repository.persistPickedImage(uri, prefix)
            else ->
                localRepository?.persistPickedImage(uri, prefix)
        }

    fun buildWhatsAppShareText(): String =
        TournamentCalculator.buildWhatsAppShareText(uiState.value.snapshot)

    fun resetFullSeason(password: String, confirmWord: String, onResult: (Boolean, String) -> Unit) {
        viewModelScope.launch {
            if (confirmWord.trim().uppercase() != "REINICIAR") {
                onResult(false, "Digite exatamente REINICIAR para confirmar.")
                return@launch
            }
            val cleanPassword = password.trim()
            if (isSupabaseMode && supabaseRepository != null) {
                val currentConfigured = supabaseRepository.masterCode.value ?: sessionPrefs.latestSnapshot().masterPassword
                if (cleanPassword != currentConfigured) {
                    onResult(false, "Senha Mestra incorreta.")
                    return@launch
                }
                val res = supabaseRepository.resetTournamentSeason(uiState.value.seasonNumber)
                if (res.isSuccess) {
                    selectedMatchId.value = null
                    selectedRoundId.value = null
                    selectedTeamDetailId.value = null
                    onResult(true, "Nova Temporada Kings iniciada! Tabelas kings_* e vínculos zerados.")
                } else {
                    onResult(false, res.exceptionOrNull()?.localizedMessage ?: "Erro ao reiniciar temporada.")
                }
            } else if (isCloudMode && repository != null) {
                val currentConfigured = leagueConfig.value?.masterCode
                    ?: repository.readLeagueConfigForAdmin().getOrNull()?.masterCode
                    ?: "123456"
                if (cleanPassword != currentConfigured) {
                    onResult(false, "Senha Mestra incorreta.")
                    return@launch
                }
                val res = repository.resetTournamentSeason(uiState.value.seasonNumber)
                if (res.isSuccess) {
                    leagueConfig.value = leagueConfig.value?.copy(seasonNumber = uiState.value.seasonNumber + 1L)
                    selectedMatchId.value = null
                    selectedRoundId.value = null
                    selectedTeamDetailId.value = null
                    onResult(true, "Nova Temporada Kings iniciada! Tabelas e vínculos zerados.")
                } else {
                    onResult(false, res.exceptionOrNull()?.localizedMessage ?: "Erro ao reiniciar temporada.")
                }
            } else {
                val currentConfigured = sessionPrefs.latestSnapshot().masterPassword
                if (cleanPassword != currentConfigured) {
                    onResult(false, "Senha Mestra incorreta.")
                    return@launch
                }
                val res = localRepository?.resetTournamentSeason(uiState.value.seasonNumber)
                    ?: Result.failure(IllegalStateException("Repositório indisponível."))
                if (res.isSuccess) {
                    selectedMatchId.value = null
                    selectedRoundId.value = null
                    selectedTeamDetailId.value = null
                    onResult(true, "Nova Temporada Kings iniciada! Tabelas e vínculos zerados.")
                } else {
                    onResult(false, res.exceptionOrNull()?.localizedMessage ?: "Erro ao reiniciar temporada.")
                }
            }
        }
    }
}
