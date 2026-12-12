package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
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
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SwapHoriz
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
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
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.remote.TeamDoc
import com.example.data.repository.PlayerWithStats
import com.example.data.repository.TournamentCalculator
import com.example.data.repository.TournamentSnapshot
import com.example.ui.components.BUNDLED_CREST_OPTIONS
import com.example.ui.components.CrestColorAnalyzer
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.TeamCrest
import com.example.ui.components.TeamCrestByKey
import com.example.ui.theme.KingsGold
import com.example.ui.theme.LocalKingsPalette
import com.example.ui.theme.SabadouIce
import com.example.ui.theme.SabadouNavy
import com.example.ui.theme.StatusWinGreen
import com.example.ui.theme.contrastingTextColor
import com.example.ui.theme.parseHexColor
import kotlinx.coroutines.launch

private val CLUB_COLOR_SWATCHES = listOf(
    "#132054", "#E11D2E", "#18181B", "#D4AF37",
    "#065F46", "#E2E8F0", "#4C1D95", "#06B6D4",
    "#EA580C", "#0F766E", "#BE123C", "#FACC15"
)

@Composable
fun TeamsScreen(
    snapshot: TournamentSnapshot,
    isDirector: Boolean,
    selectedTeamId: String?,
    onSelectTeam: (String?) -> Unit,
    onPlayerClick: (String) -> Unit,
    onSaveTeam: (
        existingId: String?,
        name: String,
        shortName: String,
        primaryHex: String,
        secondaryHex: String,
        crestImageKey: String,
        groupCode: String
    ) -> Unit,
    onAssignGroup: (teamId: String, groupCode: String) -> Unit,
    onRandomizeGroups: () -> Unit,
    onPersistPickedImage: suspend (android.net.Uri, String) -> String?
) {
    val palette = LocalKingsPalette.current
    var editingTeam by remember { mutableStateOf<TeamDoc?>(null) }
    var showTeamEditor by remember { mutableStateOf(false) }

    val detailTeam = snapshot.teams.find { it.id == selectedTeamId }
    if (detailTeam != null) {
        BackHandler { onSelectTeam(null) }
        TeamDetailView(
            team = detailTeam,
            snapshot = snapshot,
            isDirector = isDirector,
            onBack = { onSelectTeam(null) },
            onEditTeam = {
                editingTeam = detailTeam
                showTeamEditor = true
            },
            onPlayerClick = onPlayerClick
        )
    } else {
        val groupACount = snapshot.teams.count { !it.groupCode.equals("B", ignoreCase = true) }
        val groupBCount = snapshot.teams.count { it.groupCode.equals("B", ignoreCase = true) }

        Column(modifier = Modifier.fillMaxSize()) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 14.dp, vertical = 12.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = "TIMES DO CAMPEONATO",
                        style = MaterialTheme.typography.titleLarge,
                        color = MaterialTheme.colorScheme.onBackground
                    )
                    Text(
                        text = "6 clubes · Grupo A ($groupACount) & Grupo B ($groupBCount) · 7 atletas",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
                if (isDirector) {
                    Button(
                        onClick = {
                            editingTeam = null
                            showTeamEditor = true
                        },
                        shape = RoundedCornerShape(10.dp),
                        colors = ButtonDefaults.buttonColors(
                            containerColor = palette.accent,
                            contentColor = palette.onAccent
                        ),
                        modifier = Modifier.testTag("add_team_btn")
                    ) {
                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Novo Time")
                    }
                }
            }

            LazyVerticalGrid(
                columns = GridCells.Adaptive(minSize = 156.dp),
                contentPadding = PaddingValues(horizontal = 14.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier
                    .fillMaxSize()
                    .testTag("teams_grid")
            ) {
                if (isDirector) {
                    item(key = "director_group_draw_banner", span = { GridItemSpan(maxLineSpan) }) {
                        Surface(
                            color = palette.accent.copy(alpha = 0.08f),
                            shape = RoundedCornerShape(12.dp),
                            border = BorderStroke(1.dp, palette.cardBorder),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(horizontal = 12.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = "Chaveamento dos Grupos",
                                        style = MaterialTheme.typography.labelLarge,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Text(
                                        text = "Sorteie ou troque o grupo (A/B) nos cards abaixo.",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                }
                                Spacer(modifier = Modifier.width(8.dp))
                                OutlinedButton(
                                    onClick = onRandomizeGroups,
                                    enabled = snapshot.teams.size >= 2,
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier.testTag("randomize_groups_btn")
                                ) {
                                    Icon(Icons.Default.Shuffle, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Sortear Grupos", style = MaterialTheme.typography.labelMedium)
                                }
                            }
                        }
                    }
                }
                items(snapshot.teams, key = { it.id }) { team ->
                    val normalizedGroup = if (team.groupCode.equals("B", ignoreCase = true)) "B" else "A"
                    val standing = snapshot.standings.find { it.team.id == team.id }
                    val squadCount = snapshot.players.count { it.player.teamId == team.id }
                    val primary = parseHexColor(team.primaryColorHex, SabadouNavy)
                    val secondary = parseHexColor(team.secondaryColorHex, Color.White)
                    val groupBadgeBg = if (normalizedGroup == "A") {
                        StatusWinGreen.copy(alpha = 0.16f)
                    } else {
                        SabadouIce.copy(alpha = 0.22f)
                    }
                    val groupBadgeFg = if (normalizedGroup == "A") StatusWinGreen else KingsGold

                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .clip(RoundedCornerShape(16.dp))
                            .clickable { onSelectTeam(team.id) }
                            .testTag("team_card_${team.id}"),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, palette.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Box(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .height(8.dp)
                                    .background(Brush.horizontalGradient(listOf(primary, secondary)))
                            )
                            Column(
                                modifier = Modifier.padding(14.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Surface(
                                    color = groupBadgeBg,
                                    shape = RoundedCornerShape(6.dp),
                                    modifier = Modifier.testTag("team_group_badge_${team.id}")
                                ) {
                                    Text(
                                        text = "GRUPO $normalizedGroup",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = groupBadgeFg,
                                        fontWeight = FontWeight.ExtraBold,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                                    )
                                }
                                Spacer(modifier = Modifier.height(8.dp))
                                TeamCrest(team = team, size = 58.dp)
                                Spacer(modifier = Modifier.height(10.dp))
                                Text(
                                    text = team.name,
                                    style = MaterialTheme.typography.titleMedium,
                                    textAlign = TextAlign.Center,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Spacer(modifier = Modifier.height(4.dp))
                                Text(
                                    text = "${standing?.position ?: "-"}º Geral · ${standing?.points ?: 0} pts",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = palette.accent
                                )
                                Text(
                                    text = "$squadCount/7 atletas",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                                if (isDirector) {
                                    Spacer(modifier = Modifier.height(8.dp))
                                    val targetGroup = if (normalizedGroup == "A") "B" else "A"
                                    OutlinedButton(
                                        onClick = { onAssignGroup(team.id, targetGroup) },
                                        shape = RoundedCornerShape(8.dp),
                                        contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("toggle_group_${team.id}")
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.SwapHoriz,
                                            contentDescription = null,
                                            modifier = Modifier.size(14.dp)
                                        )
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = "Mover p/ Grupo $targetGroup",
                                            style = MaterialTheme.typography.labelSmall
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

    if (showTeamEditor) {
        TeamEditorDialog(
            existingTeam = editingTeam,
            onDismiss = { showTeamEditor = false },
            onPersistPickedImage = onPersistPickedImage,
            onConfirm = { name, shortName, pHex, sHex, crestKey, groupCode ->
                onSaveTeam(editingTeam?.id, name, shortName, pHex, sHex, crestKey, groupCode)
                showTeamEditor = false
            }
        )
    }
}

@Composable
private fun TeamDetailView(
    team: TeamDoc,
    snapshot: TournamentSnapshot,
    isDirector: Boolean,
    onBack: () -> Unit,
    onEditTeam: () -> Unit,
    onPlayerClick: (String) -> Unit
) {
    val palette = LocalKingsPalette.current
    val primary = parseHexColor(team.primaryColorHex, SabadouNavy)
    val secondary = parseHexColor(team.secondaryColorHex, Color.White)
    val standing = snapshot.standings.find { it.team.id == team.id }
    val teamPlayers = snapshot.players
        .filter { it.player.teamId == team.id }
        .sortedBy { it.player.name }
    val teamMatches = snapshot.rounds.flatMap { r ->
        r.matches.filter { it.homeTeam.id == team.id || it.awayTeam.id == team.id }
    }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar para Times")
            }
            Text(
                text = team.name,
                style = MaterialTheme.typography.titleLarge,
                modifier = Modifier.weight(1f)
            )
            if (isDirector) {
                IconButton(onClick = onEditTeam, modifier = Modifier.testTag("edit_team_btn")) {
                    Icon(Icons.Default.Edit, contentDescription = "Editar Clube")
                }
            }
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "club_banner") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = primary),
                    border = BorderStroke(1.5.dp, secondary.copy(alpha = 0.7f))
                ) {
                    val onClubBg = contrastingTextColor(primary)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        TeamCrest(team = team, size = 68.dp)
                        Spacer(modifier = Modifier.width(16.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = team.name,
                                style = MaterialTheme.typography.headlineMedium,
                                color = onClubBg
                            )
                            Text(
                                text = "GRUPO ${if (team.groupCode.equals("B", true)) "B" else "A"} · ${standing?.position ?: "-"}º na Classificação Geral · ${standing?.points ?: 0} pts",
                                style = MaterialTheme.typography.titleSmall,
                                color = onClubBg.copy(alpha = 0.85f)
                            )
                            Spacer(modifier = Modifier.height(6.dp))
                            Text(
                                text = "${standing?.played ?: 0}J · ${standing?.wins ?: 0}V ${standing?.draws ?: 0}E ${standing?.losses ?: 0}D · SG ${TournamentCalculator.formatGoalDifference(standing?.goalDifference ?: 0)}",
                                style = MaterialTheme.typography.bodySmall,
                                color = onClubBg.copy(alpha = 0.75f)
                            )
                        }
                    }
                }
            }

            item(key = "squad_header") {
                Text(
                    text = "ELENCO (${teamPlayers.size}/7)",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.testTag("team_squad_header")
                )
            }
            if (teamPlayers.isEmpty()) {
                item(key = "squad_empty") {
                    Text(
                        text = "Nenhum jogador vinculado.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(teamPlayers, key = { "squad_player_${it.player.id}" }) { pws ->
                    SquadPlayerRowCard(pws = pws, teamColor = primary, onClick = { onPlayerClick(pws.player.id) })
                }
            }

            item(key = "matches_header") {
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "HISTÓRICO DE PARTIDAS",
                    style = MaterialTheme.typography.titleMedium,
                    color = MaterialTheme.colorScheme.onBackground
                )
            }
            if (teamMatches.isEmpty()) {
                item(key = "matches_empty") {
                    Text(
                        text = "Nenhuma partida registrada.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            } else {
                items(teamMatches, key = { "match_${it.match.id}" }) { match ->
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, palette.cardBorder)
                    ) {
                        Column(modifier = Modifier.padding(10.dp)) {
                            Text(
                                text = match.round.title,
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(bottom = 4.dp)
                            )
                            CompactMatchRowCard(
                                match = match,
                                isRoundPublished = match.round.published,
                                onClick = {}
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun SquadPlayerRowCard(
    pws: PlayerWithStats,
    teamColor: Color,
    onClick: () -> Unit
) {
    val palette = LocalKingsPalette.current
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick),
        shape = RoundedCornerShape(12.dp),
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
                size = 42.dp
            )
            Spacer(modifier = Modifier.width(12.dp))
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = "#${pws.player.jerseyInt} · ${pws.player.name}",
                    style = MaterialTheme.typography.titleSmall
                )
                Text(
                    text = pws.player.category,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            Text(
                text = "${pws.goals}G · ${pws.assists}A",
                style = MaterialTheme.typography.labelLarge,
                color = palette.accent
            )
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun TeamEditorDialog(
    existingTeam: TeamDoc?,
    onDismiss: () -> Unit,
    onPersistPickedImage: suspend (android.net.Uri, String) -> String?,
    onConfirm: (
        name: String,
        shortName: String,
        primaryHex: String,
        secondaryHex: String,
        crestImageKey: String,
        groupCode: String
    ) -> Unit
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    var name by remember { mutableStateOf(existingTeam?.name ?: "") }
    var shortName by remember { mutableStateOf(existingTeam?.shortName ?: "") }
    var crestImageKey by remember {
        mutableStateOf(existingTeam?.crestImageKey ?: BUNDLED_CREST_OPTIONS.first().key)
    }
    var primaryHex by remember { mutableStateOf(existingTeam?.primaryColorHex ?: "#132054") }
    var secondaryHex by remember { mutableStateOf(existingTeam?.secondaryColorHex ?: "#E11D2E") }
    var groupCode by remember {
        mutableStateOf(if (existingTeam?.groupCode.equals("B", ignoreCase = true)) "B" else "A")
    }
    var colorsAutoExtracted by remember { mutableStateOf(false) }

    fun applyCrestAndAnalyze(newKey: String) {
        crestImageKey = newKey
        scope.launch {
            val extracted = CrestColorAnalyzer.analyzeCrestImage(context, newKey)
            primaryHex = extracted.primaryHex
            secondaryHex = extracted.secondaryHex
            colorsAutoExtracted = true
        }
    }

    val photoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri ->
        if (uri != null) {
            scope.launch {
                val saved = onPersistPickedImage(uri, "crest")
                if (saved != null) {
                    applyCrestAndAnalyze(saved)
                }
            }
        }
    }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text(if (existingTeam == null) "Novo Clube" else "Editar Clube") },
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
                    TeamCrestByKey(
                        crestImageKey = crestImageKey,
                        teamName = name.ifBlank { "Clube" },
                        primaryHex = primaryHex,
                        secondaryHex = secondaryHex,
                        size = 58.dp
                    )
                    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        OutlinedButton(
                            onClick = {
                                photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly))
                            },
                            modifier = Modifier.testTag("pick_crest_photo_btn")
                        ) {
                            Icon(Icons.Default.Image, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(6.dp))
                            Text("Selecionar Foto do Escudo")
                        }
                        Text(
                            text = "As cores do app se ajustam ao escudo escolhido.",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                }

                Text("Escudos Oficiais Disponíveis", style = MaterialTheme.typography.labelLarge)
                LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(BUNDLED_CREST_OPTIONS, key = { it.key }) { option ->
                        val isSelected = crestImageKey == option.key
                        Column(
                            horizontalAlignment = Alignment.CenterHorizontally,
                            modifier = Modifier
                                .clip(RoundedCornerShape(12.dp))
                                .border(
                                    width = if (isSelected) 2.dp else 1.dp,
                                    color = if (isSelected) MaterialTheme.colorScheme.primary else Color.Gray.copy(alpha = 0.4f),
                                    shape = RoundedCornerShape(12.dp)
                                )
                                .clickable { applyCrestAndAnalyze(option.key) }
                                .padding(8.dp)
                                .testTag("bundled_crest_${option.key}")
                        ) {
                            Image(
                                painter = painterResource(id = option.drawableRes),
                                contentDescription = option.label,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier
                                    .size(44.dp)
                                    .clip(CircleShape)
                            )
                            Spacer(modifier = Modifier.height(4.dp))
                            Text(
                                text = option.label.substringBefore(" "),
                                style = MaterialTheme.typography.labelSmall,
                                maxLines = 1
                            )
                        }
                    }
                }

                if (colorsAutoExtracted) {
                    Surface(
                        color = MaterialTheme.colorScheme.primary.copy(alpha = 0.12f),
                        shape = RoundedCornerShape(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Icon(
                                imageVector = Icons.Default.AutoAwesome,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(16.dp)
                            )
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = "Paleta extraída da imagem do escudo ($primaryHex / $secondaryHex). Ajuste abaixo se desejar.",
                                style = MaterialTheme.typography.labelSmall
                            )
                        }
                    }
                }

                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Nome do Clube") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = shortName,
                    onValueChange = { shortName = it.take(3).uppercase() },
                    label = { Text("Sigla (3 letras)") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )

                Text("Grupo do Clube", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = groupCode == "A",
                        onClick = { groupCode = "A" },
                        label = { Text("Grupo A") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StatusWinGreen,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier.weight(1f).testTag("editor_group_a_chip")
                    )
                    FilterChip(
                        selected = groupCode == "B",
                        onClick = { groupCode = "B" },
                        label = { Text("Grupo B") },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = MaterialTheme.colorScheme.primary,
                            selectedLabelColor = MaterialTheme.colorScheme.onPrimary
                        ),
                        modifier = Modifier.weight(1f).testTag("editor_group_b_chip")
                    )
                }

                Text("Cor Primária (Ajuste Opcional)", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CLUB_COLOR_SWATCHES.forEach { hex ->
                        val c = parseHexColor(hex)
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (primaryHex.equals(hex, true)) 3.dp else 1.dp,
                                    color = if (primaryHex.equals(hex, true)) MaterialTheme.colorScheme.onSurface else Color.Gray,
                                    shape = CircleShape
                                )
                                .clickable { primaryHex = hex }
                        )
                    }
                }

                Text("Cor Secundária (Ajuste Opcional)", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    CLUB_COLOR_SWATCHES.forEach { hex ->
                        val c = parseHexColor(hex)
                        Box(
                            modifier = Modifier
                                .size(30.dp)
                                .clip(CircleShape)
                                .background(c)
                                .border(
                                    width = if (secondaryHex.equals(hex, true)) 3.dp else 1.dp,
                                    color = if (secondaryHex.equals(hex, true)) MaterialTheme.colorScheme.onSurface else Color.Gray,
                                    shape = CircleShape
                                )
                                .clickable { secondaryHex = hex }
                        )
                    }
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(name, shortName, primaryHex, secondaryHex, crestImageKey, groupCode) },
                enabled = name.isNotBlank()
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
