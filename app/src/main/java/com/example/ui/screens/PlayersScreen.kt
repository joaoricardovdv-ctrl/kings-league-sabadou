package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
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
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.LinkOff
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoCamera
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.remote.PlayerDoc
import com.example.data.remote.TeamDoc
import com.example.data.repository.PlayerWithStats
import com.example.data.repository.TournamentSnapshot
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.TeamCrest
import com.example.ui.theme.CardRedColor
import com.example.ui.theme.CardYellowColor
import com.example.ui.theme.KingsGold
import com.example.ui.theme.LocalKingsPalette
import com.example.ui.theme.SabadouNavy
import com.example.ui.theme.StatusWinGreen
import com.example.ui.theme.contrastingTextColor
import com.example.ui.theme.parseHexColor
import kotlinx.coroutines.launch

@Composable
fun PlayersScreen(
    snapshot: TournamentSnapshot,
    isDirector: Boolean,
    selectedScoutPlayerId: String?,
    onSelectScoutPlayer: (String?) -> Unit,
    onSavePlayer: (
        existingPlayer: PlayerDoc?,
        name: String,
        teamId: String?,
        starter: Boolean,
        category: String,
        jerseyNumber: Int,
        photoUri: String?
    ) -> Unit,
    onDisconnectGoogle: (String) -> Unit,
    onReplacePlayer: (
        oldPlayer: PlayerDoc,
        newName: String,
        newCategory: String,
        newPhotoUri: String?,
        newJerseyNumber: Int
    ) -> Unit,
    onPersistPickedImage: suspend (android.net.Uri, String) -> String?
) {
    val palette = LocalKingsPalette.current
    var searchQuery by remember { mutableStateOf("") }
    var filterTeamId by remember { mutableStateOf<String?>(null) }

    var showPlayerForm by remember { mutableStateOf(false) }
    var editingPlayer by remember { mutableStateOf<PlayerDoc?>(null) }
    var replacingPlayer by remember { mutableStateOf<PlayerDoc?>(null) }

    val filteredPlayers = remember(snapshot.players, searchQuery, filterTeamId) {
        snapshot.players.filter { pws ->
            val matchesName = searchQuery.isBlank() ||
                pws.player.name.contains(searchQuery, ignoreCase = true)
            val matchesTeam = filterTeamId == null || pws.player.teamId == filterTeamId
            matchesName && matchesTeam
        }
    }

    val scoutTarget = snapshot.players.find { it.player.id == selectedScoutPlayerId }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp, vertical = 10.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Column {
                Text(
                    text = "JOGADORES (${filteredPlayers.size})",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Text(
                    text = "Toque em um atleta para ver o Scout Individual",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            if (isDirector) {
                Button(
                    onClick = {
                        editingPlayer = null
                        showPlayerForm = true
                    },
                    shape = RoundedCornerShape(10.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = palette.accent,
                        contentColor = palette.onAccent
                    ),
                    modifier = Modifier.testTag("add_player_btn")
                ) {
                    Icon(Icons.Default.PersonAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Novo Atleta")
                }
            }
        }

        OutlinedTextField(
            value = searchQuery,
            onValueChange = { searchQuery = it },
            placeholder = { Text("Buscar atleta por nome...") },
            leadingIcon = { Icon(Icons.Default.Search, contentDescription = null) },
            singleLine = true,
            shape = RoundedCornerShape(12.dp),
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 14.dp)
                .testTag("player_search_input")
        )

        Spacer(modifier = Modifier.height(10.dp))

        LazyRow(
            contentPadding = PaddingValues(horizontal = 14.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp)
        ) {
            item(key = "filter_all") {
                FilterChip(
                    selected = filterTeamId == null,
                    onClick = { filterTeamId = null },
                    label = { Text("Todos") },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = palette.onAccent
                    )
                )
            }
            items(snapshot.teams, key = { "filter_team_${it.id}" }) { team ->
                FilterChip(
                    selected = filterTeamId == team.id,
                    onClick = { filterTeamId = if (filterTeamId == team.id) null else team.id },
                    label = { Text(team.name) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = palette.onAccent
                    )
                )
            }
        }

        Spacer(modifier = Modifier.height(8.dp))

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp)
        ) {
            if (filteredPlayers.isEmpty()) {
                item(key = "empty_players") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, palette.cardBorder),
                        shape = RoundedCornerShape(14.dp)
                    ) {
                        Text(
                            text = "Nenhum atleta encontrado para esse filtro.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp)
                        )
                    }
                }
            } else {
                items(filteredPlayers, key = { "player_${it.player.id}" }) { pws ->
                    val teamColor = parseHexColor(pws.team?.primaryColorHex, SabadouNavy)
                    val isLinked = !pws.player.claimedByUid.isNullOrBlank()

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(14.dp))
                            .clickable { onSelectScoutPlayer(pws.player.id) }
                            .testTag("player_row_${pws.player.id}"),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, palette.cardBorder)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            PlayerAvatar(
                                photoUri = pws.player.photoUri,
                                name = pws.player.name,
                                teamColor = teamColor,
                                size = 46.dp
                            )
                            Spacer(modifier = Modifier.width(12.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = pws.player.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = "${pws.team?.name ?: "Sem Time"} · ${if (pws.player.starter) "Titular" else "Reserva"}",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (isDirector) {
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Surface(
                                        color = if (isLinked) StatusWinGreen.copy(alpha = 0.16f) else KingsGold.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Text(
                                            text = if (isLinked) "Google: Ativo" else "Aguardando Acesso",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = if (isLinked) StatusWinGreen else KingsGold,
                                            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
                                        )
                                    }
                                }
                            }
                            TeamCrest(team = pws.team, size = 34.dp)
                        }
                    }
                }
            }
        }
    }

    if (scoutTarget != null) {
        PlayerScoutDialog(
            pws = scoutTarget,
            isDirector = isDirector,
            onDismiss = { onSelectScoutPlayer(null) },
            onEdit = {
                editingPlayer = scoutTarget.player
                onSelectScoutPlayer(null)
                showPlayerForm = true
            },
            onDisconnectGoogle = {
                onDisconnectGoogle(scoutTarget.player.id)
                onSelectScoutPlayer(null)
            },
            onReplaceInSlot = {
                replacingPlayer = scoutTarget.player
                onSelectScoutPlayer(null)
            }
        )
    }

    if (showPlayerForm) {
        PlayerEditorDialog(
            existingPlayer = editingPlayer,
            teams = snapshot.teams,
            allPlayers = snapshot.players.map { it.player },
            onDismiss = { showPlayerForm = false },
            onPersistPickedImage = onPersistPickedImage,
            onConfirm = { name, teamId, starter, category, jerseyNumber, photoUri ->
                onSavePlayer(editingPlayer, name, teamId, starter, category, jerseyNumber, photoUri)
                showPlayerForm = false
            }
        )
    }

    replacingPlayer?.let { target ->
        SubstitutePlayerDialog(
            oldPlayer = target,
            onDismiss = { replacingPlayer = null },
            onPersistPickedImage = onPersistPickedImage,
            onConfirm = { newName, newCategory, newPhotoUri, newJersey ->
                onReplacePlayer(target, newName, newCategory, newPhotoUri, newJersey)
                replacingPlayer = null
            }
        )
    }
}

@Composable
fun PlayerScoutDialog(
    pws: PlayerWithStats,
    isDirector: Boolean,
    onDismiss: () -> Unit,
    onEdit: () -> Unit,
    onDisconnectGoogle: () -> Unit,
    onReplaceInSlot: () -> Unit
) {
    val clubPrimary = parseHexColor(pws.team?.primaryColorHex, SabadouNavy)
    val clubSecondary = parseHexColor(pws.team?.secondaryColorHex, KingsGold)
    val headerTextColor = contrastingTextColor(clubPrimary)

    AlertDialog(
        onDismissRequest = onDismiss,
        title = null,
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(12.dp)
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = clubPrimary),
                    border = BorderStroke(1.5.dp, clubSecondary.copy(alpha = 0.7f))
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        PlayerAvatar(
                            photoUri = pws.player.photoUri,
                            name = pws.player.name,
                            teamColor = clubSecondary,
                            size = 58.dp
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = pws.player.name,
                                style = MaterialTheme.typography.titleMedium,
                                color = headerTextColor
                            )
                            Text(
                                text = pws.team?.name ?: "Sem Clube",
                                style = MaterialTheme.typography.bodySmall,
                                color = headerTextColor.copy(alpha = 0.85f)
                            )
                            Text(
                                text = "#${pws.player.jerseyInt} · ${if (pws.player.starter) "Titular" else "Reserva"} · ${pws.player.category}",
                                style = MaterialTheme.typography.labelSmall,
                                color = headerTextColor.copy(alpha = 0.75f)
                            )
                        }
                        TeamCrest(team = pws.team, size = 34.dp)
                    }
                }

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScoutStatBox("Gols", pws.goals.toString(), StatusWinGreen, Modifier.weight(1f))
                    ScoutStatBox("Assist.", pws.assists.toString(), MaterialTheme.colorScheme.primary, Modifier.weight(1f))
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    ScoutStatBox("Amarelos", pws.yellowCards.toString(), CardYellowColor, Modifier.weight(1f))
                    ScoutStatBox("Vermelhos", pws.redCards.toString(), CardRedColor, Modifier.weight(1f))
                }

                if (isDirector) {
                    HorizontalDivider()
                    Text(
                        text = if (!pws.player.claimedByUid.isNullOrBlank()) {
                            "Status Google: Conta vinculada"
                        } else {
                            "Status Google: Aguardando Acesso"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )

                    OutlinedButton(
                        onClick = onEdit,
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Editar Dados / Foto do Atleta")
                    }

                    if (!pws.player.claimedByUid.isNullOrBlank()) {
                        OutlinedButton(
                            onClick = onDisconnectGoogle,
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Icon(Icons.Default.LinkOff, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Desconectar Conta Google")
                        }
                    }

                    OutlinedButton(
                        onClick = onReplaceInSlot,
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.outlinedButtonColors(contentColor = CardRedColor)
                    ) {
                        Icon(Icons.Default.SwapHoriz, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Substituir Atleta na Vaga")
                    }
                }
            }
        },
        confirmButton = {
            TextButton(onClick = onDismiss) {
                Text("Fechar")
            }
        }
    )
}

@Composable
private fun ScoutStatBox(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    Surface(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.5f),
        border = BorderStroke(1.dp, accent.copy(alpha = 0.45f))
    ) {
        Column(
            modifier = Modifier.padding(12.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.headlineLarge,
                color = accent
            )
            Text(
                text = label,
                style = MaterialTheme.typography.labelSmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun PlayerEditorDialog(
    existingPlayer: PlayerDoc?,
    teams: List<TeamDoc>,
    allPlayers: List<PlayerDoc>,
    onDismiss: () -> Unit,
    onPersistPickedImage: suspend (android.net.Uri, String) -> String?,
    onConfirm: (
        name: String,
        teamId: String?,
        starter: Boolean,
        category: String,
        jerseyNumber: Int,
        photoUri: String?
    ) -> Unit
) {
    var name by remember { mutableStateOf(existingPlayer?.name ?: "") }
    var teamId by remember { mutableStateOf(existingPlayer?.teamId ?: teams.firstOrNull()?.id) }
    var isStarter by remember { mutableStateOf(existingPlayer?.starter ?: true) }
    var category by remember { mutableStateOf(existingPlayer?.category ?: "Mensalista") }
    var jerseyText by remember { mutableStateOf((existingPlayer?.jerseyInt ?: 10).toString()) }
    var photoUri by remember { mutableStateOf(existingPlayer?.photoUri) }

    val squadCount = teamId?.let { tid ->
        allPlayers.count { it.teamId == tid && it.id != existingPlayer?.id }
    } ?: 0
    val roleCount = teamId?.let { tid ->
        allPlayers.count { it.teamId == tid && it.starter == isStarter && it.id != existingPlayer?.id }
    } ?: 0
    val maxForRole = if (isStarter) 5 else 2
    val exceedsSquad = teamId != null && (squadCount >= 7 || roleCount >= maxForRole)

    val scope = rememberCoroutineScope()
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = onPersistPickedImage(uri, "player")
                if (saved != null) photoUri = saved
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingPlayer == null) "Novo Atleta" else "Editar Atleta") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PlayerAvatar(
                        photoUri = photoUri,
                        name = name.ifBlank { "Atleta" },
                        teamColor = MaterialTheme.colorScheme.primary,
                        size = 56.dp
                    )
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        Icon(Icons.Default.PhotoCamera, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Subir Foto")
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome do Atleta") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                OutlinedTextField(
                    value = jerseyText,
                    onValueChange = { jerseyText = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text("Número da Camisa") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Clube", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    teams.forEach { team ->
                        val count = allPlayers.count { it.teamId == team.id && it.id != existingPlayer?.id }
                        FilterChip(
                            selected = teamId == team.id,
                            onClick = { teamId = team.id },
                            label = { Text("${team.shortName} ($count/7)") }
                        )
                    }
                }

                Text("Condição no Elenco", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = isStarter,
                        onClick = { isStarter = true },
                        label = { Text("Titular (5)") }
                    )
                    FilterChip(
                        selected = !isStarter,
                        onClick = { isStarter = false },
                        label = { Text("Reserva (2)") }
                    )
                }

                Text("Vínculo", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = category == "Mensalista",
                        onClick = { category = "Mensalista" },
                        label = { Text("Mensalista") }
                    )
                    FilterChip(
                        selected = category == "Convidado",
                        onClick = { category = "Convidado" },
                        label = { Text("Convidado") }
                    )
                }

                if (exceedsSquad) {
                    Text(
                        text = "Vaga cheia: este clube já possui ${if (isStarter) "5 titulares" else "2 reservas"} (ou 7 atletas). Substitua um atleta ou escolha outra vaga.",
                        style = MaterialTheme.typography.bodySmall,
                        color = CardRedColor
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val jersey = jerseyText.toIntOrNull() ?: 10
                    onConfirm(name, teamId, isStarter, category, jersey, photoUri)
                },
                enabled = name.isNotBlank() && !exceedsSquad
            ) {
                Text("Salvar")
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
private fun SubstitutePlayerDialog(
    oldPlayer: PlayerDoc,
    onDismiss: () -> Unit,
    onPersistPickedImage: suspend (android.net.Uri, String) -> String?,
    onConfirm: (
        newName: String,
        newCategory: String,
        newPhotoUri: String?,
        newJerseyNumber: Int
    ) -> Unit
) {
    var newName by remember { mutableStateOf("") }
    var newCategory by remember { mutableStateOf("Mensalista") }
    var jerseyText by remember { mutableStateOf(oldPlayer.jerseyInt.toString()) }
    var newPhotoUri by remember { mutableStateOf<String?>(null) }

    val scope = rememberCoroutineScope()
    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = onPersistPickedImage(uri, "player_sub")
                if (saved != null) newPhotoUri = saved
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Substituir Atleta na Vaga") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = "Substituindo ${oldPlayer.name}. O novo atleta assumirá a vaga (${if (oldPlayer.starter) "Titular" else "Reserva"}) com gols, assistências e cartões zerados, preservando os placares já publicados.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    PlayerAvatar(
                        photoUri = newPhotoUri,
                        name = newName.ifBlank { "Novo" },
                        teamColor = MaterialTheme.colorScheme.primary,
                        size = 48.dp
                    )
                    OutlinedButton(
                        onClick = {
                            photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                        }
                    ) {
                        Text("Foto do Substituto")
                    }
                }
                OutlinedTextField(
                    value = newName,
                    onValueChange = { newName = it },
                    label = { Text("Nome do Substituto") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = jerseyText,
                    onValueChange = { jerseyText = it.filter { ch -> ch.isDigit() }.take(2) },
                    label = { Text("Camisa") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = newCategory == "Mensalista",
                        onClick = { newCategory = "Mensalista" },
                        label = { Text("Mensalista") }
                    )
                    FilterChip(
                        selected = newCategory == "Convidado",
                        onClick = { newCategory = "Convidado" },
                        label = { Text("Convidado") }
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    onConfirm(newName, newCategory, newPhotoUri, jerseyText.toIntOrNull() ?: 10)
                },
                enabled = newName.isNotBlank()
            ) {
                Text("Confirmar Substituição")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
