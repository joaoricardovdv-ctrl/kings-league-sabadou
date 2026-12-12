package com.example.ui.screens

import androidx.compose.animation.AnimatedContent
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.VisibilityOff
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.TabRow
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.input.VisualTransformation
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.repository.PlayerWithStats
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.TeamCrest
import com.example.ui.theme.KingsBlack
import com.example.ui.theme.KingsGold
import com.example.ui.theme.KingsSurfaceDark
import com.example.ui.theme.SabadouNavy
import com.example.ui.theme.SabadouRed
import com.example.ui.theme.parseHexColor

@Composable
fun KingsEntryScreen(
    isGoogleAuthenticated: Boolean,
    googleEmail: String,
    googleDisplayName: String,
    availablePlayers: List<PlayerWithStats>,
    customPosterUri: String?,
    lockoutRemainingSeconds: Int,
    isGoogleBusy: Boolean,
    googleAuthError: String?,
    isActionBusy: Boolean,
    onGoogleSignInClick: () -> Unit,
    onSwitchGoogleAccount: () -> Unit,
    onPlayerSlotConfirm: (String) -> Unit,
    onDirectorLogin: (String, (String) -> Unit) -> Unit
) {
    var selectedTab by rememberSaveable { mutableIntStateOf(0) } // 0 = Jogador, 1 = Diretoria
    var selectedPlayerId by rememberSaveable { mutableStateOf<String?>(null) }

    var passwordInput by rememberSaveable { mutableStateOf("") }
    var showPassword by rememberSaveable { mutableStateOf(false) }
    var directorError by rememberSaveable { mutableStateOf<String?>(null) }

    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(
                Brush.verticalGradient(
                    colors = listOf(KingsBlack, Color(0xFF0E1733), KingsBlack)
                )
            )
            .statusBarsPadding()
            .navigationBarsPadding(),
        contentAlignment = Alignment.TopCenter
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .widthIn(max = 560.dp)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 20.dp, vertical = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            TournamentPosterBanner(customPosterUri = customPosterUri)

            Spacer(modifier = Modifier.height(18.dp))

            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = KingsSurfaceDark),
                border = BorderStroke(1.dp, Color.White.copy(alpha = 0.1f))
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    TabRow(
                        selectedTabIndex = selectedTab,
                        containerColor = Color.Transparent,
                        contentColor = KingsGold
                    ) {
                        Tab(
                            selected = selectedTab == 0,
                            onClick = { selectedTab = 0 },
                            modifier = Modifier.testTag("tab_player_login"),
                            text = {
                                Text(
                                    text = "JOGADOR",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selectedTab == 0) KingsGold else Color.White.copy(alpha = 0.6f)
                                )
                            }
                        )
                        Tab(
                            selected = selectedTab == 1,
                            onClick = { selectedTab = 1 },
                            modifier = Modifier.testTag("tab_director_login"),
                            text = {
                                Text(
                                    text = "DIRETORIA",
                                    style = MaterialTheme.typography.labelLarge,
                                    color = if (selectedTab == 1) KingsGold else Color.White.copy(alpha = 0.6f)
                                )
                            }
                        )
                    }

                    Spacer(modifier = Modifier.height(18.dp))

                    AnimatedContent(targetState = selectedTab, label = "login_tabs") { tab ->
                        if (tab == 0) {
                            if (!isGoogleAuthenticated) {
                                // Player Google Sign-In Gate (only for players)
                                Column(
                                    modifier = Modifier.fillMaxWidth(),
                                    verticalArrangement = Arrangement.spacedBy(12.dp)
                                ) {
                                    Text(
                                        text = "Entrar como Jogador",
                                        style = MaterialTheme.typography.titleLarge,
                                        color = Color.White
                                    )
                                    Text(
                                        text = "Faça login com a conta Google do seu celular para vincular seu perfil de atleta e salvar suas informações na nuvem.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = Color.White.copy(alpha = 0.76f)
                                    )

                                    if (!googleAuthError.isNullOrBlank()) {
                                        Surface(
                                            color = SabadouRed.copy(alpha = 0.2f),
                                            shape = RoundedCornerShape(10.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = googleAuthError,
                                                style = MaterialTheme.typography.bodySmall,
                                                color = Color(0xFFFCA5A5),
                                                modifier = Modifier.padding(12.dp)
                                            )
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(4.dp))

                                    Button(
                                        onClick = onGoogleSignInClick,
                                        enabled = !isGoogleBusy,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .height(52.dp)
                                            .testTag("google_login_button"),
                                        shape = RoundedCornerShape(12.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = Color.White,
                                            contentColor = Color(0xFF111827)
                                        )
                                    ) {
                                        if (isGoogleBusy) {
                                            CircularProgressIndicator(
                                                modifier = Modifier.size(20.dp),
                                                strokeWidth = 2.dp,
                                                color = SabadouNavy
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text("Conectando...", style = MaterialTheme.typography.labelLarge)
                                        } else {
                                            Icon(
                                                imageVector = Icons.Default.AccountCircle,
                                                contentDescription = null,
                                                tint = SabadouNavy
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Text(
                                                text = "Entrar com Conta Google",
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                    }
                                }
                            } else {
                                // Google account connected -> Pick Player Slot
                                Column(modifier = Modifier.fillMaxWidth()) {
                                    Surface(
                                        modifier = Modifier.fillMaxWidth(),
                                        shape = RoundedCornerShape(12.dp),
                                        color = Color.White.copy(alpha = 0.05f),
                                        border = BorderStroke(1.dp, KingsGold.copy(alpha = 0.35f))
                                    ) {
                                        Row(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .padding(horizontal = 12.dp, vertical = 10.dp),
                                            verticalAlignment = Alignment.CenterVertically
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.AccountCircle,
                                                contentDescription = null,
                                                tint = KingsGold,
                                                modifier = Modifier.size(28.dp)
                                            )
                                            Spacer(modifier = Modifier.width(10.dp))
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(
                                                    text = googleDisplayName.ifBlank { "Conta Google conectada" },
                                                    style = MaterialTheme.typography.titleSmall,
                                                    color = Color.White,
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                                Text(
                                                    text = googleEmail.ifBlank { "Autenticado" },
                                                    style = MaterialTheme.typography.bodySmall,
                                                    color = Color.White.copy(alpha = 0.7f),
                                                    maxLines = 1,
                                                    overflow = TextOverflow.Ellipsis
                                                )
                                            }
                                            TextButton(
                                                onClick = onSwitchGoogleAccount,
                                                modifier = Modifier.testTag("switch_google_account_btn")
                                            ) {
                                                Text("Trocar conta", color = SabadouRed)
                                            }
                                        }
                                    }

                                    Spacer(modifier = Modifier.height(14.dp))

                                    Text(
                                        text = "Vagas Disponíveis",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = KingsGold
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Text(
                                        text = "Selecione seu perfil pré-cadastrado pela diretoria para vincular à sua Conta Google.",
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color.White.copy(alpha = 0.7f)
                                    )

                                    Spacer(modifier = Modifier.height(12.dp))

                                    if (availablePlayers.isEmpty()) {
                                        Surface(
                                            color = Color.White.copy(alpha = 0.06f),
                                            shape = RoundedCornerShape(12.dp),
                                            modifier = Modifier.fillMaxWidth()
                                        ) {
                                            Text(
                                                text = "Nenhuma vaga aguardando vínculo no momento. Solicite à Diretoria a liberação da sua vaga.",
                                                style = MaterialTheme.typography.bodyMedium,
                                                color = Color.White.copy(alpha = 0.8f),
                                                modifier = Modifier.padding(16.dp)
                                            )
                                        }
                                    } else {
                                        LazyColumn(
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(260.dp),
                                            verticalArrangement = Arrangement.spacedBy(8.dp),
                                            contentPadding = PaddingValues(vertical = 4.dp)
                                        ) {
                                            items(availablePlayers, key = { "slot_${it.player.id}" }) { pws ->
                                                val isSelected = selectedPlayerId == pws.player.id
                                                val teamColor = parseHexColor(pws.team?.primaryColorHex, SabadouNavy)
                                                Row(
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .clip(RoundedCornerShape(12.dp))
                                                        .background(
                                                            if (isSelected) KingsGold.copy(alpha = 0.16f)
                                                            else Color.White.copy(alpha = 0.05f)
                                                        )
                                                        .border(
                                                            width = if (isSelected) 1.5.dp else 1.dp,
                                                            color = if (isSelected) KingsGold else Color.White.copy(alpha = 0.08f),
                                                            shape = RoundedCornerShape(12.dp)
                                                        )
                                                        .clickable { selectedPlayerId = pws.player.id }
                                                        .padding(horizontal = 12.dp, vertical = 10.dp)
                                                        .testTag("slot_row_${pws.player.id}"),
                                                    verticalAlignment = Alignment.CenterVertically
                                                ) {
                                                    PlayerAvatar(
                                                        photoUri = pws.player.photoUri,
                                                        name = pws.player.name,
                                                        teamColor = teamColor,
                                                        size = 40.dp
                                                    )
                                                    Spacer(modifier = Modifier.width(12.dp))
                                                    Column(modifier = Modifier.weight(1f)) {
                                                        Text(
                                                            text = pws.player.name,
                                                            style = MaterialTheme.typography.titleSmall,
                                                            color = Color.White,
                                                            maxLines = 1,
                                                            overflow = TextOverflow.Ellipsis
                                                        )
                                                        Text(
                                                            text = "${pws.team?.name ?: "Sem Time"} · ${if (pws.player.starter) "Titular" else "Reserva"}",
                                                            style = MaterialTheme.typography.bodySmall,
                                                            color = Color.White.copy(alpha = 0.65f)
                                                        )
                                                    }
                                                    TeamCrest(team = pws.team, size = 28.dp)
                                                    if (isSelected) {
                                                        Spacer(modifier = Modifier.width(8.dp))
                                                        Icon(
                                                            imageVector = Icons.Default.CheckCircle,
                                                            contentDescription = "Selecionado",
                                                            tint = KingsGold
                                                        )
                                                    }
                                                }
                                            }
                                        }

                                        Spacer(modifier = Modifier.height(14.dp))

                                        Button(
                                            onClick = {
                                                selectedPlayerId?.let { onPlayerSlotConfirm(it) }
                                            },
                                            enabled = selectedPlayerId != null && !isActionBusy,
                                            modifier = Modifier
                                                .fillMaxWidth()
                                                .height(50.dp)
                                                .testTag("confirm_player_slot_button"),
                                            shape = RoundedCornerShape(12.dp),
                                            colors = ButtonDefaults.buttonColors(
                                                containerColor = KingsGold,
                                                contentColor = KingsBlack
                                            )
                                        ) {
                                            Text(
                                                text = "Confirmar Perfil e Entrar",
                                                style = MaterialTheme.typography.labelLarge
                                            )
                                        }
                                    }
                                }
                            }
                        } else {
                            // Diretoria Tab — password-only access (no Google Sign-In required)
                            Column(modifier = Modifier.fillMaxWidth()) {
                                Row(verticalAlignment = Alignment.CenterVertically) {
                                    Icon(
                                        imageVector = Icons.Default.AdminPanelSettings,
                                        contentDescription = null,
                                        tint = KingsGold
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = "Painel da Diretoria",
                                        style = MaterialTheme.typography.titleMedium,
                                        color = Color.White
                                    )
                                }
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Digite a Senha Mestra para gerenciar times, atletas, fotos, rodadas e súmulas oficiais.",
                                    style = MaterialTheme.typography.bodyMedium,
                                    color = Color.White.copy(alpha = 0.72f)
                                )
                                Spacer(modifier = Modifier.height(14.dp))

                                OutlinedTextField(
                                    value = passwordInput,
                                    onValueChange = {
                                        passwordInput = it
                                        directorError = null
                                    },
                                    label = { Text("Senha Mestra") },
                                    placeholder = { Text("Padrão inicial: 123456") },
                                    singleLine = true,
                                    leadingIcon = {
                                        Icon(Icons.Default.Lock, contentDescription = null)
                                    },
                                    trailingIcon = {
                                        IconButton(onClick = { showPassword = !showPassword }) {
                                            Icon(
                                                imageVector = if (showPassword) Icons.Default.VisibilityOff else Icons.Default.Visibility,
                                                contentDescription = "Alternar visibilidade da senha"
                                            )
                                        }
                                    },
                                    visualTransformation = if (showPassword) VisualTransformation.None else PasswordVisualTransformation(),
                                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.NumberPassword),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("director_password_input")
                                )

                                if (lockoutRemainingSeconds > 0) {
                                    Spacer(modifier = Modifier.height(10.dp))
                                    Surface(
                                        color = SabadouRed.copy(alpha = 0.2f),
                                        shape = RoundedCornerShape(10.dp),
                                        modifier = Modifier.fillMaxWidth()
                                    ) {
                                        Text(
                                            text = "Bloqueio temporário ativo após 5 erros. Tente em ${lockoutRemainingSeconds}s.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = Color(0xFFFCA5A5),
                                            modifier = Modifier.padding(10.dp)
                                        )
                                    }
                                } else if (directorError != null) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Text(
                                        text = directorError!!,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = Color(0xFFFCA5A5),
                                        modifier = Modifier.testTag("director_error_text")
                                    )
                                }

                                Spacer(modifier = Modifier.height(16.dp))

                                Button(
                                    onClick = {
                                        onDirectorLogin(passwordInput) { err ->
                                            directorError = err
                                        }
                                    },
                                    enabled = lockoutRemainingSeconds == 0 && passwordInput.isNotEmpty() && !isActionBusy,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .height(50.dp)
                                        .testTag("director_login_button"),
                                    shape = RoundedCornerShape(12.dp),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = KingsGold,
                                        contentColor = KingsBlack
                                    )
                                ) {
                                    Text(
                                        text = "Entrar como Diretoria",
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }
                            }
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun TournamentPosterBanner(customPosterUri: String?) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .height(210.dp)
            .clip(RoundedCornerShape(20.dp))
            .border(1.dp, KingsGold.copy(alpha = 0.45f), RoundedCornerShape(20.dp))
    ) {
        if (!customPosterUri.isNullOrBlank()) {
            AsyncImage(
                model = customPosterUri,
                contentDescription = "Pôster oficial Kings League Sabadou",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        } else {
            Image(
                painter = painterResource(id = R.drawable.kings_sabadou_poster),
                contentDescription = "Pôster oficial Kings League Sabadou",
                contentScale = ContentScale.Crop,
                modifier = Modifier.fillMaxSize()
            )
        }
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(
                    Brush.verticalGradient(
                        colors = listOf(Color.Transparent, Color.Black.copy(alpha = 0.85f))
                    )
                )
        )
        Column(
            modifier = Modifier
                .align(Alignment.BottomStart)
                .padding(16.dp)
        ) {
            Text(
                text = "KINGS LEAGUE SABADOU",
                style = MaterialTheme.typography.headlineLarge,
                color = KingsGold
            )
        }
    }
}
