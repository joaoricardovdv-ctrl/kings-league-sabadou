package com.example

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ExitToApp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Groups
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.Menu
import androidx.compose.material.icons.filled.Person
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Settings
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material.icons.filled.WorkspacePremium
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.DrawerValue
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalDrawerSheet
import androidx.compose.material3.ModalNavigationDrawer
import androidx.compose.material3.NavigationDrawerItem
import androidx.compose.material3.NavigationDrawerItemDefaults
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SnackbarHost
import androidx.compose.material3.SnackbarHostState
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.TopAppBarDefaults
import androidx.compose.material3.rememberDrawerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.credentials.CredentialManager
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import androidx.lifecycle.viewmodel.initializer
import androidx.lifecycle.viewmodel.viewModelFactory
import coil.compose.AsyncImage
import com.example.data.local.SessionPreferences
import com.example.data.local.SessionState
import com.example.data.local.ThemePreference
import com.example.data.local.UserRole
import com.example.data.remote.attemptAutoSignIn
import com.example.data.remote.authStateFlow
import com.example.data.remote.onGoogleSignInClicked
import com.example.data.remote.signOutGoogle
import com.example.data.repository.FirestoreTournamentRepository
import com.example.data.repository.LocalTournamentRepository
import com.example.data.repository.SupabaseTournamentRepository
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.SupabaseSetupBanner
import com.example.ui.components.TeamCrest
import com.example.ui.components.TeamWatermarkBackground
import com.example.ui.components.copySupabaseSqlToClipboard
import com.example.ui.screens.HomeScreen
import com.example.ui.screens.KingsEntryScreen
import com.example.ui.screens.PlayerScoutDialog
import com.example.ui.screens.PlayersScreen
import com.example.ui.screens.ProfileScreen
import com.example.ui.screens.RankingsScreen
import com.example.ui.screens.RoundsScreen
import com.example.ui.screens.SettingsScreen
import com.example.ui.screens.TeamsScreen
import com.example.ui.theme.CardRedColor
import com.example.ui.theme.KingsBlack
import com.example.ui.theme.KingsGold
import com.example.ui.theme.KingsSabadouTheme
import com.example.ui.theme.LocalKingsPalette
import com.example.ui.theme.SabadouNavy
import com.example.ui.theme.parseHexColor
import com.example.ui.viewmodel.AppDestination
import com.example.ui.viewmodel.KingsUiState
import com.example.ui.viewmodel.KingsViewModel
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        setContent {
            KingsAuthGate()
        }
    }
}

@Composable
fun KingsAuthGate() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val credentialManager = remember(context) { CredentialManager.create(context) }
    val sessionPrefs = remember(context) { SessionPreferences(context.applicationContext) }
    val localRepo = remember(context) { LocalTournamentRepository(context.applicationContext) }
    val supabaseRepo = remember(context, localRepo) {
        SupabaseTournamentRepository(context.applicationContext, localRepo)
    }

    LaunchedEffect(supabaseRepo) {
        supabaseRepo.syncFromSupabase()
    }

    val prefsPair by remember(sessionPrefs) {
        sessionPrefs.sessionFlow.map { it to true }
    }.collectAsStateWithLifecycle(initialValue = SessionState() to false)
    val localPrefs = prefsPair.first
    val prefsLoaded = prefsPair.second

    val currentUser by Firebase.auth.authStateFlow()
        .collectAsStateWithLifecycle(initialValue = Firebase.auth.currentUser)

    var autoSignInAttempted by remember { mutableStateOf(false) }
    var isGoogleBusy by remember { mutableStateOf(false) }
    var googleError by remember { mutableStateOf<String?>(null) }
    var localLockoutSec by remember { mutableStateOf(0) }
    var sessionGeneration by remember { mutableStateOf(0) }

    LaunchedEffect(localPrefs.lockoutUntilMillis) {
        while (true) {
            val rem = ((localPrefs.lockoutUntilMillis - System.currentTimeMillis() + 999) / 1000)
                .toInt().coerceAtLeast(0)
            localLockoutSec = rem
            if (rem == 0) break
            delay(500L)
        }
    }

    LaunchedEffect(prefsLoaded) {
        if (prefsLoaded && currentUser == null && localPrefs.role != UserRole.DIRECTOR && !autoSignInAttempted) {
            autoSignInAttempted = true
            isGoogleBusy = true
            attemptAutoSignIn(
                context = context,
                credentialManager = credentialManager,
                onAuthSuccess = {
                    isGoogleBusy = false
                    googleError = null
                },
                onUnauthenticated = {
                    isGoogleBusy = false
                },
                scope = scope
            )
        }
    }

    if (!prefsLoaded) {
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(KingsBlack),
            contentAlignment = Alignment.Center
        ) {
            CircularProgressIndicator(color = KingsGold)
        }
        return
    }

    if (currentUser != null) {
        val uid = currentUser!!.uid
        val userEmail = currentUser!!.email.orEmpty()
        val userName = currentUser!!.displayName.orEmpty()
        val vmKey = "${uid}_$sessionGeneration"
        key(vmKey) {
            val viewModel: KingsViewModel = viewModel(
                key = vmKey,
                factory = viewModelFactory {
                    initializer {
                        KingsViewModel(
                            repository = null,
                            localRepository = localRepo,
                            sessionPrefs = sessionPrefs,
                            currentUserId = uid,
                            supabaseRepository = supabaseRepo,
                            currentUserEmail = userEmail,
                            currentUserDisplayName = userName
                        )
                    }
                }
            )
            LaunchedEffect(vmKey) {
                viewModel.onSessionResumed()
            }
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            KingsSabadouApp(
                viewModel = viewModel,
                uiState = uiState,
                onSignOutAll = {
                    val wasDirector = uiState.role == UserRole.DIRECTOR
                    viewModel.logoutRoleAndGoogle(signOutAuth = !wasDirector) {
                        sessionGeneration++
                        if (!wasDirector) {
                            signOutGoogle(credentialManager, scope)
                        }
                    }
                }
            )
        }
    } else if (localPrefs.role == UserRole.DIRECTOR) {
        val dirKey = "local_director_$sessionGeneration"
        key(dirKey) {
            val viewModel: KingsViewModel = viewModel(
                key = dirKey,
                factory = viewModelFactory {
                    initializer {
                        KingsViewModel(
                            repository = null,
                            localRepository = localRepo,
                            sessionPrefs = sessionPrefs,
                            currentUserId = null,
                            supabaseRepository = supabaseRepo
                        )
                    }
                }
            )
            LaunchedEffect(dirKey) {
                viewModel.onSessionResumed()
            }
            val uiState by viewModel.uiState.collectAsStateWithLifecycle()
            KingsSabadouApp(
                viewModel = viewModel,
                uiState = uiState,
                onSignOutAll = {
                    viewModel.logoutRoleAndGoogle {
                        sessionGeneration++
                    }
                }
            )
        }
    } else {
        KingsSabadouTheme(
            themePreference = ThemePreference.CLASSIC_KINGS,
            playerTeam = null,
            isPlayerLoggedIn = false
        ) {
            KingsEntryScreen(
                isGoogleAuthenticated = false,
                googleEmail = "",
                googleDisplayName = "",
                availablePlayers = emptyList(),
                customPosterUri = localPrefs.customPosterUri,
                lockoutRemainingSeconds = localLockoutSec,
                isGoogleBusy = isGoogleBusy,
                googleAuthError = googleError,
                isActionBusy = false,
                onGoogleSignInClick = {
                    isGoogleBusy = true
                    googleError = null
                    onGoogleSignInClicked(
                        context = context,
                        credentialManager = credentialManager,
                        onAuthSuccess = {
                            isGoogleBusy = false
                            googleError = null
                        },
                        onAuthError = { err ->
                            isGoogleBusy = false
                            googleError = err
                        },
                        onAuthCancelled = {
                            isGoogleBusy = false
                        },
                        scope = scope
                    )
                },
                onSwitchGoogleAccount = {},
                onPlayerSlotConfirm = {},
                onDirectorLogin = { pwd, onErr ->
                    scope.launch {
                        val snapshotPrefs = sessionPrefs.latestSnapshot()
                        val now = System.currentTimeMillis()
                        if (snapshotPrefs.lockoutUntilMillis > now) {
                            val sec = ((snapshotPrefs.lockoutUntilMillis - now + 999) / 1000).toInt()
                            onErr("Acesso bloqueado. Aguarde ${sec}s.")
                            return@launch
                        }
                        val cleanPwd = pwd.trim()
                        if (cleanPwd.length < 4) {
                            onErr("Digite uma Senha Mestra válida.")
                            return@launch
                        }
                        val expectedPwd = supabaseRepo.masterCode.value ?: snapshotPrefs.masterPassword
                        if (cleanPwd == expectedPwd) {
                            sessionPrefs.loginAsDirector()
                        } else {
                            val nextAttempts = snapshotPrefs.failedAttempts + 1
                            if (nextAttempts >= 5) {
                                val lockoutEnd = System.currentTimeMillis() + 60_000L
                                sessionPrefs.recordFailedPasswordAttempt(0, lockoutEnd)
                                onErr("5 tentativas incorretas. Bloqueado por 60 segundos.")
                            } else {
                                sessionPrefs.recordFailedPasswordAttempt(nextAttempts, 0L)
                                onErr("Senha incorreta ($nextAttempts/5 tentativas).")
                            }
                        }
                    }
                }
            )
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KingsSabadouApp(
    viewModel: KingsViewModel,
    uiState: KingsUiState,
    onSignOutAll: () -> Unit
) {
    val snackbarHostState = remember { SnackbarHostState() }
    val appContext = LocalContext.current
    val bannerScope = rememberCoroutineScope()
    var bannerDismissed by remember { mutableStateOf(false) }

    val handleCopySqlScript: () -> Unit = {
        val copied = copySupabaseSqlToClipboard(appContext)
        bannerScope.launch {
            snackbarHostState.showSnackbar(
                if (copied) "Script SQL copiado! Cole no SQL Editor do Supabase."
                else "Não foi possível copiar o script SQL."
            )
        }
    }

    LaunchedEffect(Unit) {
        viewModel.snackbarMessages.collect { msg ->
            snackbarHostState.showSnackbar(msg)
        }
    }

    val isPlayerLoggedIn = uiState.role == UserRole.PLAYER
    val isDirector = uiState.role == UserRole.DIRECTOR

    KingsSabadouTheme(
        themePreference = uiState.themePreference,
        playerTeam = uiState.activeTeamForTheme,
        isPlayerLoggedIn = isPlayerLoggedIn
    ) {
        if (!uiState.isReady) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(KingsBlack),
                contentAlignment = Alignment.Center
            ) {
                Column(horizontalAlignment = Alignment.CenterHorizontally) {
                    CircularProgressIndicator(color = KingsGold)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        text = "Sincronizando campeonato...",
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f)
                    )
                }
            }
            return@KingsSabadouTheme
        }

        if (uiState.errorMessage != null && uiState.snapshot.teams.isEmpty()) {
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(KingsBlack)
                    .padding(24.dp),
                contentAlignment = Alignment.Center
            ) {
                Column(
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Text(
                        text = "Falha na conexão com o servidor",
                        style = MaterialTheme.typography.titleLarge,
                        color = KingsGold
                    )
                    Text(
                        text = uiState.errorMessage,
                        style = MaterialTheme.typography.bodyMedium,
                        color = Color.White.copy(alpha = 0.8f),
                        textAlign = TextAlign.Center
                    )
                    Button(
                        onClick = { viewModel.bootstrapCloud() },
                        colors = ButtonDefaults.buttonColors(containerColor = KingsGold, contentColor = KingsBlack)
                    ) {
                        Icon(Icons.Default.Refresh, contentDescription = null)
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Tentar novamente")
                    }
                    TextButton(onClick = onSignOutAll) {
                        Text("Trocar Conta Google", color = CardRedColor)
                    }
                }
            }
            return@KingsSabadouTheme
        }

        if (uiState.role == UserRole.NONE) {
            val availableSlots = remember(uiState.snapshot.players) {
                uiState.snapshot.players.filter { it.player.claimedByUid.isNullOrBlank() }
            }
            KingsEntryScreen(
                isGoogleAuthenticated = true,
                googleEmail = uiState.userEmail,
                googleDisplayName = uiState.userDisplayName,
                availablePlayers = availableSlots,
                customPosterUri = uiState.customPosterUri,
                lockoutRemainingSeconds = uiState.lockoutRemainingSeconds,
                isGoogleBusy = false,
                googleAuthError = null,
                isActionBusy = uiState.isActionBusy,
                onGoogleSignInClick = {},
                onSwitchGoogleAccount = onSignOutAll,
                onPlayerSlotConfirm = { playerId -> viewModel.claimPlayerSlot(playerId) },
                onDirectorLogin = { pwd, onErr -> viewModel.attemptDirectorLogin(pwd, onErr) }
            )
            return@KingsSabadouTheme
        }

        val drawerState = rememberDrawerState(initialValue = DrawerValue.Closed)
        val scope = rememberCoroutineScope()
        var showLogoutConfirm by remember { mutableStateOf(false) }

        if (drawerState.isOpen) {
            BackHandler {
                scope.launch { drawerState.close() }
            }
        } else if (uiState.currentDestination != AppDestination.HOME) {
            BackHandler {
                viewModel.navigateTo(AppDestination.HOME)
            }
        }

        val palette = LocalKingsPalette.current

        val menuItems = remember(isDirector) {
            buildList {
                add(DrawerMenuItem(AppDestination.HOME, Icons.Default.Home))
                add(DrawerMenuItem(AppDestination.TEAMS, Icons.Default.Shield))
                add(DrawerMenuItem(AppDestination.PLAYERS, Icons.Default.Groups))
                add(DrawerMenuItem(AppDestination.ROUNDS, Icons.Default.CalendarMonth))
                add(DrawerMenuItem(AppDestination.TOP_SCORERS, Icons.Default.SportsSoccer))
                add(DrawerMenuItem(AppDestination.TOP_ASSISTS, Icons.Default.EmojiEvents))
                if (!isDirector) {
                    add(DrawerMenuItem(AppDestination.PROFILE, Icons.Default.Person))
                }
                add(DrawerMenuItem(AppDestination.SETTINGS, Icons.Default.Settings))
            }
        }

        ModalNavigationDrawer(
            drawerState = drawerState,
            drawerContent = {
                ModalDrawerSheet(
                    modifier = Modifier.width(290.dp),
                    drawerContainerColor = MaterialTheme.colorScheme.surface
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .verticalScroll(rememberScrollState())
                    ) {
                        Box(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.accent.copy(alpha = 0.14f))
                                .padding(horizontal = 18.dp, vertical = 20.dp)
                        ) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (isPlayerLoggedIn && uiState.currentPlayerWithStats != null) {
                                    val pws = uiState.currentPlayerWithStats
                                    PlayerAvatar(
                                        photoUri = pws.player.photoUri,
                                        name = pws.player.name,
                                        teamColor = parseHexColor(pws.team?.primaryColorHex, SabadouNavy),
                                        size = 52.dp
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = pws.player.name,
                                            style = MaterialTheme.typography.titleMedium,
                                            maxLines = 1,
                                            overflow = TextOverflow.Ellipsis
                                        )
                                        Text(
                                            text = pws.team?.name ?: "Atleta Kings",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = palette.accent
                                        )
                                    }
                                    TeamCrest(team = pws.team, size = 32.dp)
                                } else {
                                    Box(
                                        modifier = Modifier
                                            .size(50.dp)
                                            .clip(RoundedCornerShape(12.dp))
                                    ) {
                                        if (!uiState.customPosterUri.isNullOrBlank()) {
                                            AsyncImage(
                                                model = uiState.customPosterUri,
                                                contentDescription = "Logo Kings Sabadou",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        } else {
                                            Image(
                                                painter = painterResource(id = R.drawable.kings_sabadou_poster),
                                                contentDescription = "Logo Kings Sabadou",
                                                contentScale = ContentScale.Crop,
                                                modifier = Modifier.fillMaxSize()
                                            )
                                        }
                                    }
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            text = "DIRETORIA",
                                            style = MaterialTheme.typography.titleMedium,
                                            color = palette.accent
                                        )
                                        Text(
                                            text = "Kings League Sabadou",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant
                                        )
                                    }
                                    Icon(
                                        imageVector = Icons.Default.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = palette.accent
                                    )
                                }
                            }
                        }

                        Spacer(modifier = Modifier.height(10.dp))

                        menuItems.forEach { item ->
                            val selected = uiState.currentDestination == item.destination
                            NavigationDrawerItem(
                                icon = {
                                    Icon(
                                        imageVector = item.icon,
                                        contentDescription = null
                                    )
                                },
                                label = {
                                    Text(
                                        text = item.destination.label,
                                        style = MaterialTheme.typography.titleSmall
                                    )
                                },
                                selected = selected,
                                onClick = {
                                    viewModel.navigateTo(item.destination)
                                    scope.launch { drawerState.close() }
                                },
                                colors = NavigationDrawerItemDefaults.colors(
                                    selectedContainerColor = palette.accent,
                                    selectedIconColor = palette.onAccent,
                                    selectedTextColor = palette.onAccent
                                ),
                                modifier = Modifier
                                    .padding(horizontal = 12.dp, vertical = 2.dp)
                                    .testTag("drawer_item_${item.destination.name.lowercase()}")
                            )
                        }

                        HorizontalDivider(modifier = Modifier.padding(horizontal = 16.dp, vertical = 10.dp))

                        NavigationDrawerItem(
                            icon = {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.ExitToApp,
                                    contentDescription = null,
                                    tint = CardRedColor
                                )
                            },
                            label = {
                                Text(
                                    text = "Sair",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = CardRedColor
                                )
                            },
                            selected = false,
                            onClick = {
                                scope.launch { drawerState.close() }
                                showLogoutConfirm = true
                            },
                            modifier = Modifier
                                .padding(horizontal = 12.dp)
                                .testTag("drawer_item_logout")
                        )
                    }
                }
            }
        ) {
            Scaffold(
                contentWindowInsets = WindowInsets.safeDrawing,
                snackbarHost = { SnackbarHost(hostState = snackbarHostState) },
                topBar = {
                    TopAppBar(
                        title = {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                if (isPlayerLoggedIn && uiState.activeTeamForTheme != null) {
                                    TeamCrest(team = uiState.activeTeamForTheme, size = 28.dp)
                                    Spacer(modifier = Modifier.width(10.dp))
                                } else {
                                    Icon(
                                        imageVector = Icons.Default.WorkspacePremium,
                                        contentDescription = null,
                                        tint = palette.accent,
                                        modifier = Modifier.size(24.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                }
                                Column {
                                    Text(
                                        text = "KINGS SABADOU",
                                        style = MaterialTheme.typography.titleMedium,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text(
                                        text = uiState.currentDestination.label.uppercase(),
                                        style = MaterialTheme.typography.labelSmall,
                                        color = palette.accent
                                    )
                                }
                            }
                        },
                        navigationIcon = {
                            IconButton(
                                onClick = { scope.launch { drawerState.open() } },
                                modifier = Modifier.testTag("drawer_menu_button")
                            ) {
                                Icon(
                                    imageVector = Icons.Default.Menu,
                                    contentDescription = "Abrir menu lateral"
                                )
                            }
                        },
                        actions = {
                            Surface(
                                color = palette.accent.copy(alpha = 0.16f),
                                shape = RoundedCornerShape(8.dp),
                                modifier = Modifier.padding(end = 12.dp)
                            ) {
                                Text(
                                    text = if (isDirector) "DIRETORIA" else uiState.activeTeamForTheme?.shortName ?: "ATLETA",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = palette.accent,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        },
                        colors = TopAppBarDefaults.topAppBarColors(
                            containerColor = MaterialTheme.colorScheme.surface,
                            titleContentColor = MaterialTheme.colorScheme.onSurface
                        )
                    )
                }
            ) { innerPadding ->
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .padding(innerPadding)
                ) {
                    TeamWatermarkBackground(team = palette.watermarkTeam)

                    Column(
                        modifier = Modifier
                            .fillMaxSize()
                            .widthIn(max = 720.dp)
                            .align(Alignment.TopCenter)
                    ) {
                        if (!bannerDismissed) {
                            SupabaseSetupBanner(
                                syncStatus = uiState.supabaseSyncStatus,
                                syncNote = uiState.supabaseSyncNote,
                                onCopySql = handleCopySqlScript,
                                onRetrySync = { viewModel.syncSupabase(userInitiated = true) },
                                onDismiss = { bannerDismissed = true }
                            )
                        }
                        Box(modifier = Modifier.weight(1f).fillMaxWidth()) {
                        when (uiState.currentDestination) {
                            AppDestination.HOME -> HomeScreen(
                                snapshot = uiState.snapshot,
                                playerTeamId = uiState.activeTeamForTheme?.id,
                                onMatchClick = { roundId, matchId ->
                                    viewModel.openMatchDetail(roundId, matchId)
                                },
                                onTeamClick = { teamId ->
                                    viewModel.navigateTo(AppDestination.TEAMS)
                                    viewModel.openTeamDetail(teamId)
                                }
                            )

                            AppDestination.TEAMS -> TeamsScreen(
                                snapshot = uiState.snapshot,
                                isDirector = isDirector,
                                selectedTeamId = uiState.selectedTeamDetailId,
                                onSelectTeam = { viewModel.openTeamDetail(it) },
                                onPlayerClick = { viewModel.openPlayerScout(it) },
                                onSaveTeam = { id, name, short, pHex, sHex, crestKey, groupCode ->
                                    viewModel.saveTeam(id, name, short, pHex, sHex, crestKey, groupCode)
                                },
                                onAssignGroup = { teamId, groupCode ->
                                    viewModel.assignTeamGroup(teamId, groupCode)
                                },
                                onRandomizeGroups = {
                                    viewModel.randomizeTeamGroups()
                                },
                                onPersistPickedImage = { uri, prefix ->
                                    viewModel.persistPickedImage(uri, prefix)
                                }
                            )

                            AppDestination.PLAYERS -> PlayersScreen(
                                snapshot = uiState.snapshot,
                                isDirector = isDirector,
                                selectedScoutPlayerId = uiState.selectedScoutPlayerId,
                                onSelectScoutPlayer = { viewModel.openPlayerScout(it) },
                                onSavePlayer = { existing, name, teamId, starter, cat, jersey, photoUri ->
                                    viewModel.savePlayer(existing, name, teamId, starter, cat, jersey, photoUri)
                                },
                                onDisconnectGoogle = { viewModel.disconnectPlayerGoogle(it) },
                                onReplacePlayer = { oldP, newName, newCat, newPhoto, newJersey ->
                                    viewModel.replacePlayerInSlot(oldP, newName, newCat, newPhoto, newJersey)
                                },
                                onPersistPickedImage = { uri, prefix ->
                                    viewModel.persistPickedImage(uri, prefix)
                                }
                            )

                            AppDestination.ROUNDS -> RoundsScreen(
                                snapshot = uiState.snapshot,
                                isDirector = isDirector,
                                selectedRoundId = uiState.selectedRoundId,
                                selectedMatchId = uiState.selectedMatchId,
                                onSelectRound = { viewModel.selectRound(it) },
                                onSelectMatch = { viewModel.openMatchSheet(it) },
                                onCreateRound = { title, date, stage, turn ->
                                    viewModel.createRound(title, date, stage, turn)
                                },
                                onUpdateRoundDate = { roundId, dateLabel ->
                                    viewModel.updateRoundDate(roundId, dateLabel)
                                },
                                onAddMatch = { roundId, hId, aId, time, slot ->
                                    viewModel.addMatch(roundId, hId, aId, time, slot)
                                },
                                onGenerateSemifinals = { viewModel.generatePlayoffSemifinals() },
                                onGenerateFinal = { viewModel.generatePlayoffFinal() },
                                onRegisterEvent = { m, tId, p, a, type, conv, min ->
                                    viewModel.registerMatchEvent(m, tId, p, a, type, conv, min)
                                },
                                onDeleteEvent = { viewModel.deleteMatchEvent(it) },
                                onSaveMatchDraft = { viewModel.saveMatchDraft(it) },
                                onPublishRound = { viewModel.publishRound(it) }
                            )

                            AppDestination.TOP_SCORERS -> RankingsScreen(
                                isTopScorers = true,
                                players = uiState.snapshot.topScorers,
                                onPlayerClick = { viewModel.openPlayerScout(it) }
                            )

                            AppDestination.TOP_ASSISTS -> RankingsScreen(
                                isTopScorers = false,
                                players = uiState.snapshot.topAssists,
                                onPlayerClick = { viewModel.openPlayerScout(it) }
                            )

                            AppDestination.PROFILE -> ProfileScreen(
                                playerWithStats = uiState.currentPlayerWithStats,
                                googleEmail = uiState.userEmail
                            )

                            AppDestination.SETTINGS -> SettingsScreen(
                                uiState = uiState,
                                whatsAppShareText = viewModel.buildWhatsAppShareText(),
                                onSetThemePreference = { viewModel.setThemePreference(it) },
                                onUpdateNotifications = { r, p, e, w, ph ->
                                    viewModel.updateNotifications(r, p, e, w, ph)
                                },
                                onChangeMasterPassword = { cur, newPwd, cb ->
                                    viewModel.changeMasterPassword(cur, newPwd, cb)
                                },
                                onUploadPoster = { viewModel.uploadCustomPoster(it) },
                                onResetPoster = { viewModel.resetCustomPoster() },
                                onResetSeason = { pwd, word, cb ->
                                    viewModel.resetFullSeason(pwd, word, cb)
                                },
                                onSyncSupabase = { viewModel.syncSupabase(userInitiated = true) },
                                onCopySqlScript = handleCopySqlScript
                            )
                        }
                        }
                    }

                    if (uiState.currentDestination != AppDestination.PLAYERS && uiState.selectedScoutPlayerId != null) {
                        val target = uiState.snapshot.players.find { it.player.id == uiState.selectedScoutPlayerId }
                        if (target != null) {
                            PlayerScoutDialog(
                                pws = target,
                                isDirector = false,
                                onDismiss = { viewModel.openPlayerScout(null) },
                                onEdit = {},
                                onDisconnectGoogle = {},
                                onReplaceInSlot = {}
                            )
                        }
                    }
                }
            }
        }

        if (showLogoutConfirm) {
            AlertDialog(
                onDismissRequest = { showLogoutConfirm = false },
                title = { Text("Sair da Sessão") },
                text = {
                    Text(
                        if (isDirector) {
                            "Deseja encerrar a sessão da Diretoria?"
                        } else {
                            "Deseja sair da sua conta Google? Na próxima vez será necessário fazer login novamente."
                        }
                    )
                },
                confirmButton = {
                    Button(
                        onClick = {
                            showLogoutConfirm = false
                            onSignOutAll()
                        },
                        colors = ButtonDefaults.buttonColors(containerColor = CardRedColor, contentColor = Color.White)
                    ) {
                        Text("Confirmar Saída")
                    }
                },
                dismissButton = {
                    TextButton(onClick = { showLogoutConfirm = false }) {
                        Text("Cancelar")
                    }
                }
            )
        }
    }
}

private data class DrawerMenuItem(
    val destination: AppDestination,
    val icon: ImageVector
)
