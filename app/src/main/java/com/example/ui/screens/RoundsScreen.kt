package com.example.ui.screens

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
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
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.CalendarMonth
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.DeleteOutline
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material.icons.filled.LockOpen
import androidx.compose.material.icons.filled.Publish
import androidx.compose.material.icons.filled.Save
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.local.MatchEventType
import com.example.data.remote.MatchDoc
import com.example.data.remote.MatchEventDoc
import com.example.data.remote.PlayerDoc
import com.example.data.remote.RoundDoc
import com.example.data.remote.TeamDoc
import com.example.data.repository.MatchDetails
import com.example.data.repository.PlayerWithStats
import com.example.data.repository.PlayoffSlotPreview
import com.example.data.repository.RoundWithMatches
import com.example.data.repository.TournamentSnapshot
import com.example.ui.components.TeamCrest
import com.example.ui.share.ShareCardRenderer
import com.example.ui.theme.CardRedColor
import com.example.ui.theme.CardYellowColor
import com.example.ui.theme.KingsGold
import com.example.ui.theme.LocalKingsPalette
import com.example.ui.theme.StatusShootoutBlue
import com.example.ui.theme.StatusWinGreen
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

private enum class RoundsStageTab {
    GROUP_STAGE,
    PLAYOFFS
}

@Composable
fun RoundsScreen(
    snapshot: TournamentSnapshot,
    isDirector: Boolean,
    selectedRoundId: String?,
    selectedMatchId: String?,
    onSelectRound: (String) -> Unit,
    onSelectMatch: (String?) -> Unit,
    onCreateRound: (title: String, dateLabel: String, stage: String, turnNumber: Int) -> Unit,
    onUpdateRoundDate: (roundId: String, dateLabel: String) -> Unit,
    onAddMatch: (roundId: String, homeId: String, awayId: String, time: String, playoffSlot: String?) -> Unit,
    onGenerateSemifinals: () -> Unit,
    onGenerateFinal: () -> Unit,
    onRegisterEvent: (
        match: MatchDoc,
        teamId: String,
        player: PlayerDoc,
        assistPlayer: PlayerDoc?,
        type: MatchEventType,
        shootoutConverted: Boolean,
        minuteLabel: String
    ) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onSaveMatchDraft: (MatchDoc) -> Unit,
    onPublishRound: (RoundWithMatches) -> Unit
) {
    val context = LocalContext.current
    val rounds = snapshot.rounds
    val groupRounds = snapshot.groupRounds
    val playoffRounds = snapshot.playoffRounds

    var stageTab by rememberSaveable { mutableStateOf(RoundsStageTab.GROUP_STAGE) }
    var selectedTurn by rememberSaveable { mutableIntStateOf(1) }

    LaunchedEffect(selectedRoundId) {
        val target = rounds.find { it.round.id == selectedRoundId }
        if (target != null) {
            if (target.round.playoffStage) {
                stageTab = RoundsStageTab.PLAYOFFS
            } else {
                stageTab = RoundsStageTab.GROUP_STAGE
                selectedTurn = if (target.round.turnInt == 2) 2 else 1
            }
        }
    }

    val filteredGroupRounds = remember(groupRounds, selectedTurn) {
        val byTurn = groupRounds.filter { it.round.turnInt == selectedTurn }
        byTurn.ifEmpty { groupRounds }
    }

    val activeGroupRound = filteredGroupRounds.find { it.round.id == selectedRoundId }
        ?: filteredGroupRounds.lastOrNull { it.round.published }
        ?: filteredGroupRounds.firstOrNull()
        ?: groupRounds.firstOrNull()

    val selectedMatch = activeGroupRound?.matches?.find { it.match.id == selectedMatchId }
        ?: rounds.flatMap { it.matches }.find { it.match.id == selectedMatchId }

    var showCreateRoundDialog by remember { mutableStateOf(false) }
    var showAddMatchDialog by remember { mutableStateOf(false) }
    var editingDateRound by remember { mutableStateOf<RoundDoc?>(null) }

    if (selectedMatch != null) {
        BackHandler { onSelectMatch(null) }
        MatchDetailView(
            matchDetails = selectedMatch,
            allPlayers = snapshot.players,
            isDirector = isDirector,
            onBack = { onSelectMatch(null) },
            onRegisterEvent = onRegisterEvent,
            onDeleteEvent = onDeleteEvent,
            onSaveMatchDraft = onSaveMatchDraft
        )
        return
    }

    val palette = LocalKingsPalette.current
    val bracket = snapshot.playoffBracket

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("rounds_lazy_column"),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        item(key = "rounds_header") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.SpaceBetween
            ) {
                Text(
                    text = "RODADAS E MATA-MATA",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                    modifier = Modifier.weight(1f)
                )

                Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    OutlinedButton(
                        onClick = {
                            if (stageTab == RoundsStageTab.PLAYOFFS) {
                                val bmp = ShareCardRenderer.renderBracketCard(context, snapshot)
                                ShareCardRenderer.shareBitmapAndText(
                                    context = context,
                                    bitmap = bmp,
                                    caption = ShareCardRenderer.buildBracketCaption(snapshot),
                                    filePrefix = "kings_matamata"
                                )
                            } else if (activeGroupRound != null) {
                                val bmp = ShareCardRenderer.renderRoundResultsCard(context, activeGroupRound)
                                ShareCardRenderer.shareBitmapAndText(
                                    context = context,
                                    bitmap = bmp,
                                    caption = ShareCardRenderer.buildRoundCaption(activeGroupRound),
                                    filePrefix = "kings_rodada_${activeGroupRound.round.numberInt}"
                                )
                            }
                        },
                        enabled = stageTab == RoundsStageTab.PLAYOFFS || activeGroupRound != null,
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("rounds_share_btn")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Compartilhar rodada", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(4.dp))
                        Text("Compartilhar", style = MaterialTheme.typography.labelMedium)
                    }

                    if (isDirector && stageTab == RoundsStageTab.GROUP_STAGE) {
                        Button(
                            onClick = { showCreateRoundDialog = true },
                            shape = RoundedCornerShape(10.dp),
                            contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                            colors = ButtonDefaults.buttonColors(
                                containerColor = palette.accent,
                                contentColor = palette.onAccent
                            ),
                            modifier = Modifier.testTag("create_round_btn")
                        ) {
                            Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Rodada", style = MaterialTheme.typography.labelMedium)
                        }
                    }
                }
            }
        }

        // Top Stage Switcher: Fase de Grupos vs Mata-Mata
        item(key = "stage_switcher") {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                FilterChip(
                    selected = stageTab == RoundsStageTab.GROUP_STAGE,
                    onClick = { stageTab = RoundsStageTab.GROUP_STAGE },
                    label = { Text("Fase de Grupos", style = MaterialTheme.typography.labelLarge) },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("rounds_stage_group_tab")
                )
                FilterChip(
                    selected = stageTab == RoundsStageTab.PLAYOFFS,
                    onClick = { stageTab = RoundsStageTab.PLAYOFFS },
                    leadingIcon = {
                        Icon(
                            imageVector = if (bracket.isUnlocked) Icons.Default.EmojiEvents else Icons.Default.Lock,
                            contentDescription = null,
                            modifier = Modifier.size(16.dp)
                        )
                    },
                    label = {
                        Text(
                            text = if (bracket.isUnlocked) "Mata-Mata" else "Mata-Mata (Bloq.)",
                            style = MaterialTheme.typography.labelLarge
                        )
                    },
                    colors = FilterChipDefaults.filterChipColors(
                        selectedContainerColor = palette.accent,
                        selectedLabelColor = palette.onAccent
                    ),
                    modifier = Modifier
                        .weight(1f)
                        .testTag("rounds_stage_playoff_tab")
                )
            }
        }

        if (stageTab == RoundsStageTab.GROUP_STAGE) {
            // Turno selector (1º Turno vs 2º Turno)
            item(key = "turn_selector") {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedTurn == 1,
                        onClick = {
                            selectedTurn = 1
                            snapshot.turn1Rounds.firstOrNull()?.let { onSelectRound(it.round.id) }
                        },
                        label = {
                            Text("1º Turno", style = MaterialTheme.typography.labelMedium)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = StatusWinGreen,
                            selectedLabelColor = Color.White
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("turn_1_chip")
                    )
                    FilterChip(
                        selected = selectedTurn == 2,
                        onClick = {
                            selectedTurn = 2
                            snapshot.turn2Rounds.firstOrNull()?.let { onSelectRound(it.round.id) }
                        },
                        label = {
                            Text("2º Turno", style = MaterialTheme.typography.labelMedium)
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = KingsGold,
                            selectedLabelColor = Color.Black
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("turn_2_chip")
                    )
                }
            }

            if (filteredGroupRounds.isNotEmpty()) {
                item(key = "round_chips") {
                    LazyRow(
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        items(filteredGroupRounds, key = { "chip_${it.round.id}" }) { rwm ->
                            val isSelected = rwm.round.id == activeGroupRound?.round?.id
                            FilterChip(
                                selected = isSelected,
                                onClick = { onSelectRound(rwm.round.id) },
                                label = {
                                    Text(
                                        text = "R${rwm.round.numberInt} · ${if (rwm.round.published) "Publicada" else "Aberta"}",
                                        style = MaterialTheme.typography.labelMedium
                                    )
                                },
                                colors = FilterChipDefaults.filterChipColors(
                                    selectedContainerColor = palette.accent,
                                    selectedLabelColor = palette.onAccent
                                )
                            )
                        }
                    }
                }
            }

            if (activeGroupRound == null) {
                item(key = "no_rounds") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, palette.cardBorder),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Text(
                            text = "Nenhuma rodada criada neste turno.${if (isDirector) " Use '+ Rodada' para criar." else ""}",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(20.dp)
                        )
                    }
                }
            } else {
                item(key = "active_round_card") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, palette.cardBorder),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = activeGroupRound.round.title,
                                        style = MaterialTheme.typography.titleMedium,
                                        color = MaterialTheme.colorScheme.onSurface
                                    )
                                    Spacer(modifier = Modifier.height(4.dp))
                                    Row(
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = Icons.Default.CalendarMonth,
                                            contentDescription = "Data da rodada",
                                            tint = palette.accent,
                                            modifier = Modifier.size(16.dp)
                                        )
                                        Text(
                                            text = activeGroupRound.round.dateLabel.ifBlank { "Data a definir" },
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            modifier = Modifier.testTag("active_round_date_text")
                                        )
                                    }
                                }
                                RoundStatusPill(isPublished = activeGroupRound.round.published)
                            }

                            if (isDirector) {
                                Spacer(modifier = Modifier.height(8.dp))
                                OutlinedButton(
                                    onClick = { editingDateRound = activeGroupRound.round },
                                    shape = RoundedCornerShape(10.dp),
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 6.dp),
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("edit_round_date_btn")
                                ) {
                                    Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Editar data da rodada", style = MaterialTheme.typography.labelMedium)
                                }
                            }

                            if (isDirector) {
                                Spacer(modifier = Modifier.height(12.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    OutlinedButton(
                                        onClick = { showAddMatchDialog = true },
                                        modifier = Modifier.weight(1f),
                                        shape = RoundedCornerShape(10.dp),
                                        enabled = snapshot.teams.size >= 2
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Confronto", style = MaterialTheme.typography.labelLarge)
                                    }

                                    Button(
                                        onClick = { onPublishRound(activeGroupRound) },
                                        modifier = Modifier
                                            .weight(1.2f)
                                            .testTag("publish_round_btn"),
                                        shape = RoundedCornerShape(10.dp),
                                        enabled = activeGroupRound.matches.isNotEmpty(),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StatusWinGreen,
                                            contentColor = Color.White
                                        )
                                    ) {
                                        Icon(Icons.Default.Publish, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text(
                                            text = if (activeGroupRound.round.published) "Republicar" else "Lançar Rodada",
                                            style = MaterialTheme.typography.labelLarge
                                        )
                                    }
                                }
                            }
                        }
                    }
                }

                if (activeGroupRound.matches.isEmpty()) {
                    item(key = "no_matches") {
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, palette.cardBorder),
                            shape = RoundedCornerShape(16.dp)
                        ) {
                            Text(
                                text = "Nenhum confronto adicionado a esta rodada ainda.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.padding(18.dp)
                            )
                        }
                    }
                } else {
                    items(activeGroupRound.matches, key = { "round_match_${it.match.id}" }) { match ->
                        Card(
                            modifier = Modifier.fillMaxWidth(),
                            colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                            border = BorderStroke(1.dp, palette.cardBorder),
                            shape = RoundedCornerShape(14.dp)
                        ) {
                            Column(modifier = Modifier.padding(10.dp)) {
                                CompactMatchRowCard(
                                    match = match,
                                    isRoundPublished = activeGroupRound.round.published,
                                    onClick = { onSelectMatch(match.match.id) }
                                )
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = "Toque para abrir a súmula e eventos",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    modifier = Modifier.align(Alignment.CenterHorizontally)
                                )
                            }
                        }
                    }
                }
            }
        } else {
            // MATA-MATA (PLAYOFFS)
            item(key = "playoff_status_banner") {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(if (bracket.isUnlocked) "playoff_unlocked_banner" else "playoff_locked_banner"),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(
                        containerColor = if (bracket.isUnlocked) {
                            StatusWinGreen.copy(alpha = 0.12f)
                        } else {
                            MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                        }
                    ),
                    border = BorderStroke(1.dp, if (bracket.isUnlocked) StatusWinGreen else palette.cardBorder)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Icon(
                            imageVector = if (bracket.isUnlocked) Icons.Default.EmojiEvents else Icons.Default.Lock,
                            contentDescription = null,
                            tint = if (bracket.isUnlocked) StatusWinGreen else KingsGold,
                            modifier = Modifier.size(26.dp)
                        )
                        Spacer(modifier = Modifier.width(12.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = if (bracket.isUnlocked) {
                                    "MATA-MATA LIBERADO!"
                                } else {
                                    "MATA-MATA AGUARDANDO FASE CLASSIFICATÓRIA"
                                },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.ExtraBold
                            )
                            Text(
                                text = "Progresso: ${bracket.groupStagePublishedRounds}/${bracket.groupStageTotalRounds} rodadas da fase de grupos publicadas. Cruzamento oficial: 1ºA × 2ºB e 1ºB × 2ºA.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        }
                    }
                }
            }

            if (bracket.championTeam != null) {
                item(key = "champion_banner") {
                    Card(
                        modifier = Modifier
                            .fillMaxWidth()
                            .testTag("playoff_champion_banner"),
                        shape = RoundedCornerShape(18.dp),
                        colors = CardDefaults.cardColors(containerColor = KingsGold.copy(alpha = 0.16f)),
                        border = BorderStroke(1.5.dp, KingsGold)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(16.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TeamCrest(team = bracket.championTeam, size = 56.dp)
                            Spacer(modifier = Modifier.width(14.dp))
                            Column(modifier = Modifier.weight(1f)) {
                                Text(
                                    text = "CAMPEÃO DA KINGS LEAGUE SABADOU",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = KingsGold,
                                    fontWeight = FontWeight.ExtraBold
                                )
                                Text(
                                    text = bracket.championTeam.name,
                                    style = MaterialTheme.typography.headlineMedium,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                            }
                            Icon(
                                imageVector = Icons.Default.EmojiEvents,
                                contentDescription = "Troféu",
                                tint = KingsGold,
                                modifier = Modifier.size(32.dp)
                            )
                        }
                    }
                }
            }

            if (isDirector && bracket.isUnlocked) {
                item(key = "director_playoff_controls") {
                    val semisRound = playoffRounds.firstOrNull { r ->
                        r.matches.any { it.match.playoffSlot == "SF1" || it.match.playoffSlot == "SF2" }
                    }
                    val finalRound = playoffRounds.firstOrNull { r ->
                        r.matches.any { it.match.playoffSlot == "FINAL" }
                    }

                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, palette.cardBorder)
                    ) {
                        Column(
                            modifier = Modifier.padding(14.dp),
                            verticalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Text("CONTROLE DO MATA-MATA (DIRETORIA)", style = MaterialTheme.typography.titleSmall)

                            if (bracket.semi1.matchDetails == null || bracket.semi2.matchDetails == null) {
                                Button(
                                    onClick = onGenerateSemifinals,
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .testTag("generate_semis_btn"),
                                    colors = ButtonDefaults.buttonColors(
                                        containerColor = palette.accent,
                                        contentColor = palette.onAccent
                                    ),
                                    shape = RoundedCornerShape(10.dp)
                                ) {
                                    Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                                    Spacer(modifier = Modifier.width(6.dp))
                                    Text("Gerar Semifinais (1ºA × 2ºB e 1ºB × 2ºA)")
                                }
                            } else {
                                if (semisRound != null && !semisRound.round.published) {
                                    Button(
                                        onClick = { onPublishRound(semisRound) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("publish_semis_btn"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StatusWinGreen,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Publicar Resultados das Semifinais")
                                    }
                                }

                                if (bracket.semi1.winnerTeam != null && bracket.semi2.winnerTeam != null &&
                                    bracket.finalMatch.matchDetails == null
                                ) {
                                    Button(
                                        onClick = onGenerateFinal,
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("generate_final_btn"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = KingsGold,
                                            contentColor = Color.Black
                                        ),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.EmojiEvents, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Gerar Grande Final")
                                    }
                                }

                                if (finalRound != null && !finalRound.round.published) {
                                    Button(
                                        onClick = { onPublishRound(finalRound) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .testTag("publish_final_btn"),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StatusWinGreen,
                                            contentColor = Color.White
                                        ),
                                        shape = RoundedCornerShape(10.dp)
                                    ) {
                                        Icon(Icons.Default.Publish, contentDescription = null, modifier = Modifier.size(18.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Publicar Grande Final & Coroar Campeão")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "bracket_semi1") {
                PlayoffSlotCard(
                    slot = bracket.semi1,
                    isUnlocked = bracket.isUnlocked,
                    isDirector = isDirector,
                    onEditDate = { editingDateRound = it },
                    onMatchClick = { md -> onSelectMatch(md.match.id) }
                )
            }
            item(key = "bracket_semi2") {
                PlayoffSlotCard(
                    slot = bracket.semi2,
                    isUnlocked = bracket.isUnlocked,
                    isDirector = isDirector,
                    onEditDate = { editingDateRound = it },
                    onMatchClick = { md -> onSelectMatch(md.match.id) }
                )
            }
            item(key = "bracket_final") {
                PlayoffSlotCard(
                    slot = bracket.finalMatch,
                    isUnlocked = bracket.isUnlocked,
                    isFinal = true,
                    isDirector = isDirector,
                    onEditDate = { editingDateRound = it },
                    onMatchClick = { md -> onSelectMatch(md.match.id) }
                )
            }
        }
    }

    if (showCreateRoundDialog) {
        CreateRoundDialog(
            nextNumber = (rounds.maxOfOrNull { it.round.numberInt } ?: 0) + 1,
            defaultTurn = selectedTurn,
            onDismiss = { showCreateRoundDialog = false },
            onConfirm = { title, dateLabel, stage, turnNum ->
                onCreateRound(title, dateLabel, stage, turnNum)
                showCreateRoundDialog = false
            }
        )
    }

    if (showAddMatchDialog && activeGroupRound != null) {
        AddMatchDialog(
            teams = snapshot.teams,
            onDismiss = { showAddMatchDialog = false },
            onConfirm = { homeId, awayId, time ->
                onAddMatch(activeGroupRound.round.id, homeId, awayId, time, null)
                showAddMatchDialog = false
            }
        )
    }

    editingDateRound?.let { roundToEdit ->
        EditRoundDateDialog(
            round = roundToEdit,
            onDismiss = { editingDateRound = null },
            onConfirm = { newDate ->
                onUpdateRoundDate(roundToEdit.id, newDate)
                editingDateRound = null
            }
        )
    }
}

@Composable
private fun PlayoffSlotCard(
    slot: PlayoffSlotPreview,
    isUnlocked: Boolean,
    isFinal: Boolean = false,
    isDirector: Boolean = false,
    onEditDate: (RoundDoc) -> Unit = {},
    onMatchClick: (MatchDetails) -> Unit
) {
    val palette = LocalKingsPalette.current
    val md = slot.matchDetails
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("playoff_slot_${slot.slot}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(
            width = if (isFinal) 1.5.dp else 1.dp,
            color = if (isFinal) KingsGold else palette.cardBorder
        )
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(
                    text = slot.label.uppercase(),
                    style = MaterialTheme.typography.titleSmall,
                    color = if (isFinal) KingsGold else palette.accent,
                    fontWeight = FontWeight.ExtraBold
                )
                if (slot.winnerTeam != null) {
                    Surface(
                        color = StatusWinGreen.copy(alpha = 0.16f),
                        shape = RoundedCornerShape(6.dp)
                    ) {
                        Text(
                            text = if (isFinal) "CAMPEÃO: ${slot.winnerTeam.shortName}" else "AVANÇA: ${slot.winnerTeam.shortName}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusWinGreen,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 2.dp)
                        )
                    }
                } else if (!isUnlocked) {
                    Text(
                        text = "Projeção atual",
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }

            if (md != null) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(6.dp),
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = Icons.Default.CalendarMonth,
                            contentDescription = "Data do confronto",
                            tint = if (isFinal) KingsGold else palette.accent,
                            modifier = Modifier.size(15.dp)
                        )
                        Text(
                            text = md.round.dateLabel.ifBlank { "Data a definir" },
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant
                        )
                    }
                    if (isDirector) {
                        TextButton(
                            onClick = { onEditDate(md.round) },
                            contentPadding = PaddingValues(horizontal = 8.dp, vertical = 2.dp),
                            modifier = Modifier.testTag("edit_playoff_date_${slot.slot}")
                        ) {
                            Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(14.dp))
                            Spacer(modifier = Modifier.width(4.dp))
                            Text("Editar data", style = MaterialTheme.typography.labelSmall)
                        }
                    }
                }
                CompactMatchRowCard(
                    match = md,
                    isRoundPublished = md.round.published,
                    onClick = { onMatchClick(md) }
                )
                Text(
                    text = "Toque para abrir a súmula oficial (gols, shootout em caso de empate e cartões)",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            } else {
                Surface(
                    color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
                    shape = RoundedCornerShape(12.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(14.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Text(
                            text = slot.homeLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.End
                        )
                        Text(
                            text = "VS",
                            style = MaterialTheme.typography.labelLarge,
                            color = KingsGold,
                            modifier = Modifier.padding(horizontal = 12.dp)
                        )
                        Text(
                            text = slot.awayLabel,
                            style = MaterialTheme.typography.bodyMedium,
                            fontWeight = FontWeight.SemiBold,
                            modifier = Modifier.weight(1f),
                            textAlign = TextAlign.Start
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun MatchDetailView(
    matchDetails: MatchDetails,
    allPlayers: List<PlayerWithStats>,
    isDirector: Boolean,
    onBack: () -> Unit,
    onRegisterEvent: (
        match: MatchDoc,
        teamId: String,
        player: PlayerDoc,
        assistPlayer: PlayerDoc?,
        type: MatchEventType,
        shootoutConverted: Boolean,
        minuteLabel: String
    ) -> Unit,
    onDeleteEvent: (String) -> Unit,
    onSaveMatchDraft: (MatchDoc) -> Unit
) {
    val palette = LocalKingsPalette.current
    var isEditingUnlocked by rememberSaveable(matchDetails.match.id) { mutableStateOf(false) }
    var showRegisterEventDialog by remember { mutableStateOf(false) }

    LaunchedEffect(matchDetails.match.id) {
        isEditingUnlocked = false
    }

    val homePlayers = allPlayers.filter { it.player.teamId == matchDetails.homeTeam.id }.map { it.player }
    val awayPlayers = allPlayers.filter { it.player.teamId == matchDetails.awayTeam.id }.map { it.player }

    val homeNormalEvents = matchDetails.normalEvents.filter { it.teamId == matchDetails.homeTeam.id }
    val awayNormalEvents = matchDetails.normalEvents.filter { it.teamId == matchDetails.awayTeam.id }

    Column(modifier = Modifier.fillMaxSize()) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 8.dp, vertical = 6.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            IconButton(onClick = onBack, modifier = Modifier.testTag("match_detail_back")) {
                Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Voltar para Rodadas")
            }
            Column(modifier = Modifier.weight(1f)) {
                Text(
                    text = matchDetails.round.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurface
                )
                Text(
                    text = "Súmula Oficial · ${matchDetails.match.scheduledTime}",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
            RoundStatusPill(isPublished = matchDetails.round.published)
        }

        LazyColumn(
            modifier = Modifier.fillMaxSize(),
            contentPadding = PaddingValues(14.dp),
            verticalArrangement = Arrangement.spacedBy(14.dp)
        ) {
            item(key = "scoreboard") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(18.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, palette.cardBorder)
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                TeamCrest(team = matchDetails.homeTeam, size = 48.dp)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = matchDetails.homeTeam.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2
                                )
                            }

                            Column(
                                modifier = Modifier.padding(horizontal = 12.dp),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                Text(
                                    text = "${matchDetails.homeGoals}  :  ${matchDetails.awayGoals}",
                                    style = MaterialTheme.typography.displayLarge,
                                    color = MaterialTheme.colorScheme.onSurface
                                )
                                if (matchDetails.hasShootout) {
                                    Surface(
                                        color = StatusShootoutBlue.copy(alpha = 0.16f),
                                        shape = RoundedCornerShape(8.dp)
                                    ) {
                                        Text(
                                            text = "SHOOTOUT ${matchDetails.homeShootout} - ${matchDetails.awayShootout}",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = StatusShootoutBlue,
                                            modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                        )
                                    }
                                }
                            }

                            Column(
                                modifier = Modifier.weight(1f),
                                horizontalAlignment = Alignment.CenterHorizontally
                            ) {
                                TeamCrest(team = matchDetails.awayTeam, size = 48.dp)
                                Spacer(modifier = Modifier.height(6.dp))
                                Text(
                                    text = matchDetails.awayTeam.name,
                                    style = MaterialTheme.typography.titleSmall,
                                    textAlign = TextAlign.Center,
                                    maxLines = 2
                                )
                            }
                        }
                    }
                }
            }

            if (isDirector) {
                item(key = "director_lock_bar") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(14.dp),
                        colors = CardDefaults.cardColors(
                            containerColor = if (isEditingUnlocked) {
                                palette.accent.copy(alpha = 0.12f)
                            } else {
                                MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.6f)
                            }
                        ),
                        border = BorderStroke(
                            1.dp,
                            if (isEditingUnlocked) palette.accent else palette.cardBorder
                        )
                    ) {
                        Column(modifier = Modifier.padding(12.dp)) {
                            Row(
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    modifier = Modifier.weight(1f)
                                ) {
                                    Icon(
                                        imageVector = if (isEditingUnlocked) Icons.Default.LockOpen else Icons.Default.Lock,
                                        contentDescription = null,
                                        tint = if (isEditingUnlocked) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.size(18.dp)
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = if (isEditingUnlocked) {
                                            "Modo Edição Desbloqueado"
                                        } else {
                                            "Trava Anti-Toque Ativa"
                                        },
                                        style = MaterialTheme.typography.labelLarge
                                    )
                                }

                                if (!isEditingUnlocked) {
                                    Button(
                                        onClick = { isEditingUnlocked = true },
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.accent,
                                            contentColor = palette.onAccent
                                        ),
                                        modifier = Modifier.testTag("unlock_match_edit_btn")
                                    ) {
                                        Icon(Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(6.dp))
                                        Text("Editar Partida")
                                    }
                                }
                            }

                            if (isEditingUnlocked) {
                                Spacer(modifier = Modifier.height(10.dp))
                                Row(
                                    modifier = Modifier.fillMaxWidth(),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                                ) {
                                    Button(
                                        onClick = { showRegisterEventDialog = true },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("register_event_btn"),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = palette.accent,
                                            contentColor = palette.onAccent
                                        )
                                    ) {
                                        Icon(Icons.Default.Add, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Registrar Evento")
                                    }

                                    Button(
                                        onClick = {
                                            onSaveMatchDraft(matchDetails.match)
                                            isEditingUnlocked = false
                                        },
                                        modifier = Modifier
                                            .weight(1f)
                                            .testTag("save_match_draft_btn"),
                                        shape = RoundedCornerShape(10.dp),
                                        colors = ButtonDefaults.buttonColors(
                                            containerColor = StatusWinGreen,
                                            contentColor = Color.White
                                        )
                                    ) {
                                        Icon(Icons.Default.Save, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(modifier = Modifier.width(4.dp))
                                        Text("Salvar Rascunho")
                                    }
                                }
                            }
                        }
                    }
                }
            }

            item(key = "match_summary") {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    shape = RoundedCornerShape(16.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, palette.cardBorder)
                ) {
                    Column(modifier = Modifier.padding(14.dp)) {
                        Text(
                            text = "RESUMO DA PARTIDA",
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                        Spacer(modifier = Modifier.height(10.dp))

                        if (matchDetails.normalEvents.isEmpty()) {
                            Text(
                                text = "Nenhum evento registrado no tempo normal.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant
                            )
                        } else {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                TeamEventColumn(
                                    teamName = matchDetails.homeTeam.shortName,
                                    events = homeNormalEvents,
                                    isUnlocked = isEditingUnlocked,
                                    onDelete = onDeleteEvent,
                                    modifier = Modifier.weight(1f)
                                )
                                Box(
                                    modifier = Modifier
                                        .width(1.dp)
                                        .height((maxOf(homeNormalEvents.size, awayNormalEvents.size, 1) * 48).dp)
                                        .background(palette.cardBorder)
                                )
                                TeamEventColumn(
                                    teamName = matchDetails.awayTeam.shortName,
                                    events = awayNormalEvents,
                                    isUnlocked = isEditingUnlocked,
                                    onDelete = onDeleteEvent,
                                    modifier = Modifier.weight(1f)
                                )
                            }
                        }
                    }
                }
            }

            if (matchDetails.shootoutEvents.isNotEmpty()) {
                item(key = "shootout_summary") {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        shape = RoundedCornerShape(16.dp),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, StatusShootoutBlue.copy(alpha = 0.4f))
                    ) {
                        Column(modifier = Modifier.padding(14.dp)) {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = Arrangement.SpaceBetween,
                                verticalAlignment = Alignment.CenterVertically
                            ) {
                                Text(
                                    text = "DISPUTA DE SHOOTOUT",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = StatusShootoutBlue
                                )
                                Text(
                                    text = "Decide o ponto extra (não soma na artilharia)",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                            Spacer(modifier = Modifier.height(10.dp))
                            HorizontalDivider(color = palette.cardBorder)
                            Spacer(modifier = Modifier.height(8.dp))

                            matchDetails.shootoutEvents.forEach { ev ->
                                val teamLabel = if (ev.teamId == matchDetails.homeTeam.id) {
                                    matchDetails.homeTeam.shortName
                                } else {
                                    matchDetails.awayTeam.shortName
                                }
                                Row(
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .padding(vertical = 4.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Surface(
                                        color = if (ev.converted) {
                                            StatusWinGreen.copy(alpha = 0.16f)
                                        } else {
                                            CardRedColor.copy(alpha = 0.16f)
                                        },
                                        shape = RoundedCornerShape(6.dp)
                                    ) {
                                        Icon(
                                            imageVector = if (ev.converted) Icons.Default.Check else Icons.Default.Close,
                                            contentDescription = if (ev.converted) "Convertido" else "Perdido",
                                            tint = if (ev.converted) StatusWinGreen else CardRedColor,
                                            modifier = Modifier
                                                .padding(4.dp)
                                                .size(16.dp)
                                        )
                                    }
                                    Spacer(modifier = Modifier.width(10.dp))
                                    Text(
                                        text = ev.playerNameSnapshot,
                                        style = MaterialTheme.typography.bodyMedium,
                                        fontWeight = FontWeight.SemiBold,
                                        modifier = Modifier.weight(1f)
                                    )
                                    Text(
                                        text = teamLabel,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    if (isEditingUnlocked) {
                                        IconButton(
                                            onClick = { onDeleteEvent(ev.id) },
                                            modifier = Modifier.size(32.dp)
                                        ) {
                                            Icon(
                                                imageVector = Icons.Default.DeleteOutline,
                                                contentDescription = "Remover cobrança",
                                                tint = CardRedColor,
                                                modifier = Modifier.size(18.dp)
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
    }

    if (showRegisterEventDialog) {
        RegisterEvent3TapDialog(
            homeTeam = matchDetails.homeTeam,
            awayTeam = matchDetails.awayTeam,
            homePlayers = homePlayers,
            awayPlayers = awayPlayers,
            onDismiss = { showRegisterEventDialog = false },
            onConfirm = { teamId, player, assistPlayer, type, converted, minute ->
                onRegisterEvent(matchDetails.match, teamId, player, assistPlayer, type, converted, minute)
                showRegisterEventDialog = false
            }
        )
    }
}

@Composable
private fun TeamEventColumn(
    teamName: String,
    events: List<MatchEventDoc>,
    isUnlocked: Boolean,
    onDelete: (String) -> Unit,
    modifier: Modifier = Modifier
) {
    Column(
        modifier = modifier,
        verticalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        Text(
            text = teamName,
            style = MaterialTheme.typography.labelMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
        if (events.isEmpty()) {
            Text(
                text = "—",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        } else {
            events.forEach { ev ->
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    EventTypeIcon(ev.eventType)
                    Spacer(modifier = Modifier.width(6.dp))
                    Column(modifier = Modifier.weight(1f)) {
                        val suffix = if (ev.eventType == MatchEventType.PENALTY_GOAL) " (Pên.)" else ""
                        val minPrefix = if (ev.minuteLabel.isNotBlank()) "${ev.minuteLabel} " else ""
                        Text(
                            text = "$minPrefix${ev.playerNameSnapshot}$suffix",
                            style = MaterialTheme.typography.bodySmall,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 2,
                            overflow = TextOverflow.Ellipsis
                        )
                        if (!ev.assistNameSnapshot.isNullOrBlank()) {
                            Text(
                                text = "Assist.: ${ev.assistNameSnapshot}",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }
                    }
                    if (isUnlocked) {
                        IconButton(
                            onClick = { onDelete(ev.id) },
                            modifier = Modifier.size(28.dp)
                        ) {
                            Icon(
                                imageVector = Icons.Default.DeleteOutline,
                                contentDescription = "Remover evento",
                                tint = CardRedColor,
                                modifier = Modifier.size(16.dp)
                            )
                        }
                    }
                }
            }
        }
    }
}

@Composable
private fun EventTypeIcon(type: MatchEventType) {
    when (type) {
        MatchEventType.GOAL, MatchEventType.PENALTY_GOAL -> {
            Icon(
                imageVector = Icons.Default.SportsSoccer,
                contentDescription = "Gol",
                tint = MaterialTheme.colorScheme.onSurface,
                modifier = Modifier.size(16.dp)
            )
        }
        MatchEventType.YELLOW_CARD -> {
            Box(
                modifier = Modifier
                    .size(width = 11.dp, height = 15.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(CardYellowColor)
            )
        }
        MatchEventType.RED_CARD -> {
            Box(
                modifier = Modifier
                    .size(width = 11.dp, height = 15.dp)
                    .clip(RoundedCornerShape(2.dp))
                    .background(CardRedColor)
            )
        }
        MatchEventType.SHOOTOUT -> Unit
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun RegisterEvent3TapDialog(
    homeTeam: TeamDoc,
    awayTeam: TeamDoc,
    homePlayers: List<PlayerDoc>,
    awayPlayers: List<PlayerDoc>,
    onDismiss: () -> Unit,
    onConfirm: (
        teamId: String,
        player: PlayerDoc,
        assistPlayer: PlayerDoc?,
        type: MatchEventType,
        shootoutConverted: Boolean,
        minuteLabel: String
    ) -> Unit
) {
    var selectedType by remember { mutableStateOf(MatchEventType.GOAL) }
    var selectedTeamId by remember { mutableStateOf(homeTeam.id) }
    val teamPlayers = if (selectedTeamId == homeTeam.id) homePlayers else awayPlayers
    var selectedPlayer by remember(selectedTeamId) { mutableStateOf(teamPlayers.firstOrNull()) }
    var selectedAssist by remember(selectedTeamId) { mutableStateOf<PlayerDoc?>(null) }
    var shootoutConverted by remember { mutableStateOf(true) }
    var minuteLabel by remember { mutableStateOf("") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Registrar Evento") },
        text = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .verticalScroll(rememberScrollState()),
                verticalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                Text("1. Tipo de Evento", style = MaterialTheme.typography.labelLarge)
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    val types = listOf(
                        MatchEventType.GOAL to "Gol",
                        MatchEventType.PENALTY_GOAL to "Pênalti",
                        MatchEventType.SHOOTOUT to "Shootout",
                        MatchEventType.YELLOW_CARD to "Amarelo",
                        MatchEventType.RED_CARD to "Vermelho"
                    )
                    types.forEach { (type, label) ->
                        FilterChip(
                            selected = selectedType == type,
                            onClick = { selectedType = type },
                            label = { Text(label) }
                        )
                    }
                }

                Text("2. Time e Atleta (Elenco de 7)", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = selectedTeamId == homeTeam.id,
                        onClick = { selectedTeamId = homeTeam.id },
                        label = { Text(homeTeam.shortName) },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = selectedTeamId == awayTeam.id,
                        onClick = { selectedTeamId = awayTeam.id },
                        label = { Text(awayTeam.shortName) },
                        modifier = Modifier.weight(1f)
                    )
                }

                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp)
                ) {
                    teamPlayers.forEach { p ->
                        FilterChip(
                            selected = selectedPlayer?.id == p.id,
                            onClick = {
                                selectedPlayer = p
                                if (selectedAssist?.id == p.id) selectedAssist = null
                            },
                            label = {
                                Text(
                                    text = "${p.name.substringBefore(" ")} (${if (p.starter) "T" else "R"})",
                                    maxLines = 1
                                )
                            }
                        )
                    }
                }

                if (selectedType == MatchEventType.SHOOTOUT) {
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        FilterChip(
                            selected = shootoutConverted,
                            onClick = { shootoutConverted = true },
                            label = { Text("✓ Convertido") }
                        )
                        FilterChip(
                            selected = !shootoutConverted,
                            onClick = { shootoutConverted = false },
                            label = { Text("✕ Perdido") }
                        )
                    }
                }

                if (selectedType == MatchEventType.GOAL || selectedType == MatchEventType.PENALTY_GOAL) {
                    Text("3. Assistência (opcional)", style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(6.dp)
                    ) {
                        FilterChip(
                            selected = selectedAssist == null,
                            onClick = { selectedAssist = null },
                            label = { Text("Sem Assist.") }
                        )
                        teamPlayers.filter { it.id != selectedPlayer?.id }.forEach { p ->
                            FilterChip(
                                selected = selectedAssist?.id == p.id,
                                onClick = { selectedAssist = p },
                                label = { Text(p.name.substringBefore(" ")) }
                            )
                        }
                    }
                }

                if (selectedType != MatchEventType.SHOOTOUT) {
                    OutlinedTextField(
                        value = minuteLabel,
                        onValueChange = { minuteLabel = it },
                        label = { Text("Minuto (opcional, ex: 24')") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        },
        confirmButton = {
            Button(
                onClick = {
                    val p = selectedPlayer ?: return@Button
                    onConfirm(selectedTeamId, p, selectedAssist, selectedType, shootoutConverted, minuteLabel)
                },
                enabled = selectedPlayer != null
            ) {
                Text("Adicionar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun EditRoundDateDialog(
    round: RoundDoc,
    onDismiss: () -> Unit,
    onConfirm: (String) -> Unit
) {
    var dateText by remember(round.id, round.dateLabel) {
        mutableStateOf(if (round.dateLabel == "Data a definir") "" else round.dateLabel)
    }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Data da Rodada") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text(
                    text = round.title,
                    style = MaterialTheme.typography.titleSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
                OutlinedTextField(
                    value = dateText,
                    onValueChange = { dateText = it },
                    label = { Text("Data da Rodada") },
                    placeholder = { Text("Ex: 25/04/2026") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("edit_round_date_input")
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("open_date_picker_btn")
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Escolher no Calendário")
                }
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(dateText) },
                modifier = Modifier.testTag("confirm_round_date_btn")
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

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            dateText = formatUtcMillisAsBrazilianDate(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Confirmar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

private fun formatUtcMillisAsBrazilianDate(utcMillis: Long): String {
    val formatter = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("pt-BR")).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    return formatter.format(Date(utcMillis))
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun CreateRoundDialog(
    nextNumber: Int,
    defaultTurn: Int,
    onDismiss: () -> Unit,
    onConfirm: (title: String, dateLabel: String, stage: String, turnNumber: Int) -> Unit
) {
    var turnNumber by remember { mutableIntStateOf(defaultTurn.coerceIn(1, 2)) }
    var title by remember {
        mutableStateOf("${nextNumber}ª Rodada · ${if (turnNumber == 2) "2º Turno" else "1º Turno"}")
    }
    var dateLabel by remember { mutableStateOf("") }
    var showDatePicker by remember { mutableStateOf(false) }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Nova Rodada") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Turno da Fase Classificatória", style = MaterialTheme.typography.labelLarge)
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    FilterChip(
                        selected = turnNumber == 1,
                        onClick = {
                            turnNumber = 1
                            title = "${nextNumber}ª Rodada · 1º Turno"
                        },
                        label = { Text("1º Turno") },
                        modifier = Modifier.weight(1f)
                    )
                    FilterChip(
                        selected = turnNumber == 2,
                        onClick = {
                            turnNumber = 2
                            title = "${nextNumber}ª Rodada · 2º Turno"
                        },
                        label = { Text("2º Turno") },
                        modifier = Modifier.weight(1f)
                    )
                }
                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Título da Rodada") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedTextField(
                    value = dateLabel,
                    onValueChange = { dateLabel = it },
                    label = { Text("Data da Rodada") },
                    placeholder = { Text("Ex: 25/04/2026") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
                OutlinedButton(
                    onClick = { showDatePicker = true },
                    shape = RoundedCornerShape(10.dp),
                    modifier = Modifier.fillMaxWidth()
                ) {
                    Icon(Icons.Default.CalendarMonth, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text("Escolher no Calendário")
                }
            }
        },
        confirmButton = {
            Button(onClick = { onConfirm(title, dateLabel, "GROUP", turnNumber) }) {
                Text("Criar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )

    if (showDatePicker) {
        val datePickerState = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { showDatePicker = false },
            confirmButton = {
                TextButton(
                    onClick = {
                        datePickerState.selectedDateMillis?.let { millis ->
                            dateLabel = formatUtcMillisAsBrazilianDate(millis)
                        }
                        showDatePicker = false
                    }
                ) {
                    Text("Confirmar")
                }
            },
            dismissButton = {
                TextButton(onClick = { showDatePicker = false }) {
                    Text("Cancelar")
                }
            }
        ) {
            DatePicker(state = datePickerState)
        }
    }
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun AddMatchDialog(
    teams: List<TeamDoc>,
    onDismiss: () -> Unit,
    onConfirm: (homeId: String, awayId: String, time: String) -> Unit
) {
    var homeId by remember { mutableStateOf(teams.firstOrNull()?.id ?: "") }
    var awayId by remember { mutableStateOf(teams.getOrNull(1)?.id ?: teams.firstOrNull()?.id ?: "") }
    var time by remember { mutableStateOf("17:00") }

    AlertDialog(
        onDismissRequest = onDismiss,
        title = { Text("Novo Confronto") },
        text = {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                Text("Time Mandante", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    teams.forEach { t ->
                        FilterChip(
                            selected = homeId == t.id,
                            onClick = { homeId = t.id },
                            label = { Text(t.shortName) }
                        )
                    }
                }
                Text("Time Visitante", style = MaterialTheme.typography.labelLarge)
                FlowRow(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                    teams.forEach { t ->
                        FilterChip(
                            selected = awayId == t.id,
                            onClick = { awayId = t.id },
                            label = { Text(t.shortName) }
                        )
                    }
                }
                OutlinedTextField(
                    value = time,
                    onValueChange = { time = it },
                    label = { Text("Horário") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth()
                )
            }
        },
        confirmButton = {
            Button(
                onClick = { onConfirm(homeId, awayId, time) },
                enabled = homeId.isNotBlank() && awayId.isNotBlank() && homeId != awayId
            ) {
                Text("Adicionar")
            }
        },
        dismissButton = {
            TextButton(onClick = onDismiss) {
                Text("Cancelar")
            }
        }
    )
}
