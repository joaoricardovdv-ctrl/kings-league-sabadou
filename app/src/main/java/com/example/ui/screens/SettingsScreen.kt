package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CloudDone
import androidx.compose.material.icons.filled.CloudOff
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.LockReset
import androidx.compose.material.icons.filled.Palette
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Warning
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.local.ThemePreference
import com.example.data.local.UserRole
import com.example.data.remote.SupabaseSyncStatus
import com.example.ui.theme.CardRedColor
import com.example.ui.theme.KingsGold
import com.example.ui.theme.LocalKingsPalette
import com.example.ui.theme.StatusWinGreen
import com.example.ui.viewmodel.KingsUiState
import java.net.URLEncoder

@Composable
fun SettingsScreen(
    uiState: KingsUiState,
    whatsAppShareText: String,
    onSetThemePreference: (ThemePreference) -> Unit,
    onUpdateNotifications: (roundUpdates: Boolean, push: Boolean, email: Boolean, whatsapp: Boolean, phone: String) -> Unit,
    onChangeMasterPassword: (current: String, newPwd: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onUploadPoster: (Uri) -> Unit,
    onResetPoster: () -> Unit,
    onResetSeason: (password: String, confirmWord: String, onResult: (Boolean, String) -> Unit) -> Unit,
    onSyncSupabase: () -> Unit = {},
    onCopySqlScript: () -> Unit = {}
) {
    val palette = LocalKingsPalette.current
    val context = LocalContext.current
    val isDirector = uiState.role == UserRole.DIRECTOR

    var phoneInput by remember(uiState.whatsappPhone) { mutableStateOf(uiState.whatsappPhone) }
    var showChangePasswordDialog by remember { mutableStateOf(false) }
    var showResetSeasonDialog by remember { mutableStateOf(false) }

    val posterPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            onUploadPoster(uri)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("settings_lazy_column"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item(key = "settings_title") {
            Text(
                text = "CONFIGURAÇÕES",
                style = MaterialTheme.typography.titleLarge,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        item(key = "appearance_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, palette.cardBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(Icons.Default.Palette, contentDescription = null, tint = palette.accent)
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Aparência do App", style = MaterialTheme.typography.titleMedium)
                    }
                    Spacer(modifier = Modifier.height(8.dp))

                    val options = if (uiState.role == UserRole.PLAYER) {
                        listOf(
                            ThemePreference.CLUB_CHAMELEON,
                            ThemePreference.CLASSIC_KINGS,
                            ThemePreference.DARK,
                            ThemePreference.LIGHT
                        )
                    } else {
                        listOf(
                            ThemePreference.CLASSIC_KINGS,
                            ThemePreference.DARK,
                            ThemePreference.LIGHT
                        )
                    }

                    options.forEach { option ->
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .clip(RoundedCornerShape(10.dp))
                                .clickable { onSetThemePreference(option) }
                                .padding(vertical = 4.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            RadioButton(
                                selected = uiState.themePreference == option,
                                onClick = { onSetThemePreference(option) }
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = option.label,
                                style = MaterialTheme.typography.bodyLarge
                            )
                        }
                    }
                }
            }
        }

        item(key = "notifications_card") {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, palette.cardBorder)
            ) {
                Column(modifier = Modifier.padding(14.dp)) {
                    Text("Notificações e WhatsApp", style = MaterialTheme.typography.titleMedium)
                    Spacer(modifier = Modifier.height(8.dp))

                    NotificationSwitchRow(
                        label = "Aviso de abertura / resultados de Rodada",
                        checked = uiState.notifyRoundUpdates,
                        onCheckedChange = {
                            onUpdateNotifications(
                                it,
                                uiState.notifyPush,
                                uiState.notifyEmail,
                                uiState.notifyWhatsapp,
                                phoneInput
                            )
                        }
                    )
                    NotificationSwitchRow(
                        label = "Push no Celular",
                        checked = uiState.notifyPush,
                        onCheckedChange = {
                            onUpdateNotifications(
                                uiState.notifyRoundUpdates,
                                it,
                                uiState.notifyEmail,
                                uiState.notifyWhatsapp,
                                phoneInput
                            )
                        }
                    )
                    NotificationSwitchRow(
                        label = "E-mail",
                        checked = uiState.notifyEmail,
                        onCheckedChange = {
                            onUpdateNotifications(
                                uiState.notifyRoundUpdates,
                                uiState.notifyPush,
                                it,
                                uiState.notifyWhatsapp,
                                phoneInput
                            )
                        }
                    )
                    NotificationSwitchRow(
                        label = "WhatsApp",
                        checked = uiState.notifyWhatsapp,
                        onCheckedChange = {
                            onUpdateNotifications(
                                uiState.notifyRoundUpdates,
                                uiState.notifyPush,
                                uiState.notifyEmail,
                                it,
                                phoneInput
                            )
                        }
                    )

                    if (uiState.notifyWhatsapp) {
                        Spacer(modifier = Modifier.height(8.dp))
                        OutlinedTextField(
                            value = phoneInput,
                            onValueChange = {
                                phoneInput = it.filter { ch -> ch.isDigit() }.take(13)
                                onUpdateNotifications(
                                    uiState.notifyRoundUpdates,
                                    uiState.notifyPush,
                                    uiState.notifyEmail,
                                    uiState.notifyWhatsapp,
                                    phoneInput
                                )
                            },
                            label = { Text("WhatsApp com DDD (ex: 11999998888)") },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Phone),
                            singleLine = true,
                            modifier = Modifier.fillMaxWidth()
                        )
                    }

                    Spacer(modifier = Modifier.height(12.dp))
                    Button(
                        onClick = {
                            val encoded = URLEncoder.encode(whatsAppShareText, "UTF-8")
                            val digits = phoneInput.filter { it.isDigit() }
                            val url = if (digits.length >= 10) {
                                val withCountry = if (digits.startsWith("55")) digits else "55$digits"
                                "https://wa.me/$withCountry?text=$encoded"
                            } else {
                                "https://wa.me/?text=$encoded"
                            }
                            runCatching {
                                context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("whatsapp_share_btn"),
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = StatusWinGreen,
                            contentColor = Color.White
                        )
                    ) {
                        Icon(Icons.Default.Share, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(8.dp))
                        Text("Compartilhar Tabela/Resultados no WhatsApp")
                    }
                }
            }
        }

        if (isDirector) {
            item(key = "director_identity_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, palette.cardBorder)
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Text("Identidade e Segurança (Diretoria)", style = MaterialTheme.typography.titleMedium)

                        if (!uiState.customPosterUri.isNullOrBlank()) {
                            AsyncImage(
                                model = uiState.customPosterUri,
                                contentDescription = "Logo / Pôster oficial",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        } else {
                            Image(
                                painter = painterResource(id = R.drawable.kings_sabadou_poster),
                                contentDescription = "Pôster oficial padrão",
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(140.dp)
                                    .clip(RoundedCornerShape(12.dp))
                            )
                        }

                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = {
                                    posterPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                                },
                                modifier = Modifier.weight(1f)
                            ) {
                                Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Subir Logo/Pôster")
                            }
                            if (!uiState.customPosterUri.isNullOrBlank()) {
                                TextButton(onClick = onResetPoster) {
                                    Text("Padrão")
                                }
                            }
                        }

                        HorizontalDivider()

                        OutlinedButton(
                            onClick = { showChangePasswordDialog = true },
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.LockReset, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Alterar Senha Mestra")
                        }
                    }
                }
            }

            item(key = "supabase_sync_card") {
                val isConnected = uiState.supabaseSyncStatus == SupabaseSyncStatus.CONNECTED
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, if (isConnected) StatusWinGreen.copy(alpha = 0.5f) else KingsGold.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(
                                imageVector = if (isConnected) Icons.Default.CloudDone else Icons.Default.CloudOff,
                                contentDescription = null,
                                tint = if (isConnected) StatusWinGreen else KingsGold
                            )
                            Spacer(modifier = Modifier.width(8.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Banco Compartilhado (Supabase)", style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = if (isConnected) {
                                        "Conectado · Tabelas kings_* & Bucket kings-imagens"
                                    } else {
                                        uiState.supabaseSyncNote ?: "Tabelas kings_* pendentes · Dados locais ativos"
                                    },
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            OutlinedButton(
                                onClick = onSyncSupabase,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_supabase_sync_btn"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Sincronizar")
                            }
                            OutlinedButton(
                                onClick = onCopySqlScript,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("settings_copy_sql_btn"),
                                shape = RoundedCornerShape(10.dp)
                            ) {
                                Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(modifier = Modifier.width(6.dp))
                                Text("Copiar SQL")
                            }
                        }
                    }
                }
            }

            item(key = "danger_zone_card") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = CardRedColor.copy(alpha = 0.08f)),
                    border = BorderStroke(1.dp, CardRedColor.copy(alpha = 0.55f))
                ) {
                    Column(
                        modifier = Modifier.padding(14.dp),
                        verticalArrangement = Arrangement.spacedBy(10.dp)
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Default.Warning, contentDescription = null, tint = CardRedColor)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text(
                                text = "Zona de Perigo — Encerramento Anual",
                                style = MaterialTheme.typography.titleSmall,
                                color = CardRedColor
                            )
                        }
                        Text(
                            text = "Zera todas as tabelas, rodadas, gols, assistências, cartões e vínculos de times/Google dos atletas para o início de uma nova temporada.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                        Button(
                            onClick = { showResetSeasonDialog = true },
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("reset_season_btn"),
                            shape = RoundedCornerShape(10.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = CardRedColor,
                                contentColor = Color.White
                            )
                        ) {
                            Text("Restaurar Tudo (Nova Temporada Kings)")
                        }
                    }
                }
            }
        }
    }

    if (showChangePasswordDialog) {
        ChangePasswordDialog(
            onDismiss = { showChangePasswordDialog = false },
            onConfirm = onChangeMasterPassword
        )
    }

    if (showResetSeasonDialog) {
        DoubleConfirmResetDialog(
            onDismiss = { showResetSeasonDialog = false },
            onConfirm = onResetSeason
        )
    }
}

@Composable
private fun NotificationSwitchRow(
    label: String,
    checked: Boolean,
    onCheckedChange: (Boolean) -> Unit
) {
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            modifier = Modifier.weight(1f)
        )
        Switch(checked = checked, onCheckedChange = onCheckedChange)
    }
}

@Composable
private fun ChangePasswordDialog(
    onDismiss: () -> Unit,
    onConfirm: (current: String, newPwd: String, onResult: (Boolean, String) -> Unit) -> Unit
) {
    var currentPwd by remember { mutableStateOf("") }
    var newPwd by remember { mutableStateOf("") }
    var feedback by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Alterar Senha Mestra") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedTextField(
                    value = currentPwd,
                    onValueChange = { currentPwd = it },
                    label = { Text("Senha Atual") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = newPwd,
                    onValueChange = { newPwd = it },
                    label = { Text("Nova Senha") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                feedback?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = CardRedColor)
                }
            }
        },
        confirmButton = {
            Button(onClick = {
                onConfirm(currentPwd, newPwd) { ok, msg ->
                    if (ok) onDismiss() else feedback = msg
                }
            }) {
                Text("Atualizar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@Composable
private fun DoubleConfirmResetDialog(
    onDismiss: () -> Unit,
    onConfirm: (password: String, confirmWord: String, onResult: (Boolean, String) -> Unit) -> Unit
) {
    var password by remember { mutableStateOf("") }
    var confirmWord by remember { mutableStateOf("") }
    var errorMsg by remember { mutableStateOf<String?>(null) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Confirmar Nova Temporada") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Ação irreversível: exige a Senha Mestra da Diretoria e a palavra REINICIAR.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = password,
                    onValueChange = { password = it },
                    label = { Text("Senha Mestra") },
                    visualTransformation = PasswordVisualTransformation(),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reset_password_input")
                )
                OutlinedTextField(
                    value = confirmWord,
                    onValueChange = { confirmWord = it },
                    label = { Text("Digite REINICIAR") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("reset_confirm_word_input")
                )
                errorMsg?.let {
                    Text(it, style = MaterialTheme.typography.bodySmall, color = CardRedColor)
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(password, confirmWord) { ok, msg ->
                        if (ok) onDismiss() else errorMsg = msg
                    }
                },
                colors = ButtonDefaults.buttonColors(containerColor = CardRedColor, contentColor = Color.White),
                modifier = Modifier.testTag("reset_confirm_submit_btn")
            ) {
                Text("Zerar Temporada")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
