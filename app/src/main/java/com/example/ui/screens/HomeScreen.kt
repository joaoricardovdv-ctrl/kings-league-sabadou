package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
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
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.pager.HorizontalPager
import androidx.compose.foundation.pager.rememberPagerState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowLeft
import androidx.compose.material.icons.automirrored.filled.KeyboardArrowRight
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Share
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.rememberCoroutineScope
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
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import com.example.data.repository.MatchDetails
import com.example.data.repository.RoundWithMatches
import com.example.data.repository.TeamStanding
import com.example.data.repository.TournamentCalculator
import com.example.data.repository.TournamentSnapshot
import com.example.ui.components.TeamCrest
import com.example.ui.share.ShareCardRenderer
import com.example.ui.theme.CardRedColor
import com.example.ui.theme.KingsGold
import com.example.ui.theme.LocalKingsPalette
import com.example.ui.theme.StatusShootoutBlue
import com.example.ui.theme.StatusWinGreen
import kotlinx.coroutines.launch

enum class HomeStandingsView {
    GROUPS,
    GENERAL
}

@Composable
fun HomeScreen(
    snapshot: TournamentSnapshot,
    playerTeamId: String?,
    onMatchClick: (roundId: String, matchId: String) -> Unit,
    onTeamClick: (teamId: String) -> Unit
) {
    val palette = LocalKingsPalette.current
    val context = LocalContext.current
    var selectedView by rememberSaveable { mutableStateOf(HomeStandingsView.GROUPS) }

    val rounds = snapshot.rounds
    val initialRoundIndex = rounds.indexOfLast { it.round.published }.let { idx ->
        if (idx >= 0) idx else 0
    }
    val pagerState = rememberPagerState(
        initialPage = initialRoundIndex.coerceIn(0, (rounds.size - 1).coerceAtLeast(0)),
        pageCount = { rounds.size.coerceAtLeast(1) }
    )
    val coroutineScope = rememberCoroutineScope()

    LaunchedEffect(rounds.size) {
        if (rounds.isNotEmpty() && pagerState.currentPage >= rounds.size) {
            pagerState.scrollToPage(rounds.lastIndex)
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .testTag("home_lazy_column"),
        contentPadding = PaddingValues(horizontal = 14.dp, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        // TOP BLOCK: Groups / General Standings Selector + Share
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(20.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "CLASSIFICAÇÃO",
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground
                        )
                    }

                    OutlinedButton(
                        onClick = {
                            if (selectedView == HomeStandingsView.GROUPS) {
                                val bmp = ShareCardRenderer.renderGroupsCard(context, snapshot)
                                ShareCardRenderer.shareBitmapAndText(
                                    context = context,
                                    bitmap = bmp,
                                    caption = ShareCardRenderer.buildGroupsCaption(snapshot),
                                    filePrefix = "kings_grupos"
                                )
                            } else {
                                val bmp = ShareCardRenderer.renderGeneralStandingsCard(context, snapshot)
                                ShareCardRenderer.shareBitmapAndText(
                                    context = context,
                                    bitmap = bmp,
                                    caption = ShareCardRenderer.buildGeneralCaption(snapshot),
                                    filePrefix = "kings_classificacao"
                                )
                            }
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("home_share_btn")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Compartilhar tabela", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Compartilhar", style = MaterialTheme.typography.labelMedium)
                    }
                }

                Spacer(modifier = Modifier.height(8.dp))

                // Quick toggle: Grupos (A & B) vs Classificação Geral
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    FilterChip(
                        selected = selectedView == HomeStandingsView.GROUPS,
                        onClick = { selectedView = HomeStandingsView.GROUPS },
                        label = {
                            Text(
                                text = "Grupos (A e B)",
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent,
                            selectedLabelColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tab_groups")
                    )
                    FilterChip(
                        selected = selectedView == HomeStandingsView.GENERAL,
                        onClick = { selectedView = HomeStandingsView.GENERAL },
                        label = {
                            Text(
                                text = "Classificação Geral",
                                style = MaterialTheme.typography.labelLarge
                            )
                        },
                        colors = FilterChipDefaults.filterChipColors(
                            selectedContainerColor = palette.accent,
                            selectedLabelColor = palette.onAccent
                        ),
                        modifier = Modifier
                            .weight(1f)
                            .testTag("home_tab_general")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                if (selectedView == HomeStandingsView.GROUPS) {
                    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                        StandingsTableCard(
                            title = "GRUPO A",
                            standings = snapshot.groupAStandings,
                            highlightTeamId = playerTeamId,
                            isGroupTable = true,
                            sgHeaderTag = "group_a_header_sg",
                            cardTag = "group_a_table_card",
                            onTeamClick = onTeamClick
                        )
                        StandingsTableCard(
                            title = "GRUPO B",
                            standings = snapshot.groupBStandings,
                            highlightTeamId = playerTeamId,
                            isGroupTable = true,
                            sgHeaderTag = "group_b_header_sg",
                            cardTag = "group_b_table_card",
                            onTeamClick = onTeamClick
                        )
                    }
                } else {
                    StandingsTableCard(
                        title = "TABELA GERAL",
                        standings = snapshot.standings,
                        highlightTeamId = playerTeamId,
                        isGroupTable = false,
                        sgHeaderTag = "standings_header_sg",
                        cardTag = "standings_table_card",
                        onTeamClick = onTeamClick
                    )
                }
            }
        }

        // BOTTOM BLOCK: Quick Round Navigator
        item {
            Column(modifier = Modifier.fillMaxWidth()) {
                Text(
                    text = "CENTRAL DE RODADAS",
                    style = MaterialTheme.typography.titleLarge,
                    color = MaterialTheme.colorScheme.onBackground
                )
                Spacer(modifier = Modifier.height(8.dp))

                if (rounds.isEmpty()) {
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, palette.cardBorder),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Column(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(24.dp),
                            horizontalAlignment = Alignment.CenterHorizontally
                        ) {
                            Icon(
                                imageVector = Icons.Default.Schedule,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(32.dp)
                            )
                            Spacer(modifier = Modifier.height(8.dp))
                            Text(
                                text = "Nenhuma rodada cadastrada nesta temporada.",
                                style = MaterialTheme.typography.bodyMedium,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                textAlign = TextAlign.Center
                            )
                        }
                    }
                } else {
                    val activeRound = rounds.getOrNull(pagerState.currentPage)
                    Card(
                        modifier = Modifier.fillMaxWidth(),
                        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                        border = BorderStroke(1.dp, palette.cardBorder),
                        shape = RoundedCornerShape(16.dp)
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .background(palette.tableHeaderBg)
                                .padding(horizontal = 6.dp, vertical = 6.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            IconButton(
                                onClick = {
                                    if (pagerState.currentPage > 0) {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(pagerState.currentPage - 1)
                                        }
                                    }
                                },
                                enabled = pagerState.currentPage > 0,
                                modifier = Modifier.testTag("home_prev_round_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowLeft,
                                    contentDescription = "Rodada anterior"
                                )
                            }

                            Column(
                                horizontalAlignment = Alignment.CenterHorizontally,
                                modifier = Modifier.weight(1f)
                            ) {
                                Text(
                                    text = activeRound?.round?.title ?: "",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Row(
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(6.dp)
                                ) {
                                    Text(
                                        text = activeRound?.round?.dateLabel ?: "",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant
                                    )
                                    RoundStatusPill(isPublished = activeRound?.round?.published == true)
                                }
                            }

                            IconButton(
                                onClick = {
                                    if (pagerState.currentPage < rounds.lastIndex) {
                                        coroutineScope.launch {
                                            pagerState.animateScrollToPage(pagerState.currentPage + 1)
                                        }
                                    }
                                },
                                enabled = pagerState.currentPage < rounds.lastIndex,
                                modifier = Modifier.testTag("home_next_round_btn")
                            ) {
                                Icon(
                                    imageVector = Icons.AutoMirrored.Filled.KeyboardArrowRight,
                                    contentDescription = "Próxima rodada"
                                )
                            }
                        }

                        HorizontalPager(
                            state = pagerState,
                            modifier = Modifier.fillMaxWidth()
                        ) { page ->
                            val rwm: RoundWithMatches = rounds[page]
                            Column(
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(12.dp),
                                verticalArrangement = Arrangement.spacedBy(10.dp)
                            ) {
                                if (rwm.matches.isEmpty()) {
                                    Text(
                                        text = "Confrontos ainda não definidos para esta rodada.",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        modifier = Modifier.padding(12.dp)
                                    )
                                } else {
                                    rwm.matches.forEach { match ->
                                        CompactMatchRowCard(
                                            match = match,
                                            isRoundPublished = rwm.round.published,
                                            onClick = { onMatchClick(rwm.round.id, match.match.id) }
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

@Composable
private fun StandingsTableCard(
    title: String,
    standings: List<TeamStanding>,
    highlightTeamId: String?,
    isGroupTable: Boolean,
    sgHeaderTag: String,
    cardTag: String,
    onTeamClick: (String) -> Unit
) {
    val palette = LocalKingsPalette.current

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(cardTag),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, palette.cardBorder)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            // Table Title + Headers
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(palette.tableHeaderBg)
                    .padding(horizontal = 8.dp, vertical = 10.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text("#", Modifier.width(24.dp), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant, textAlign = TextAlign.Center)
                Text(
                    text = title,
                    modifier = Modifier.weight(1f),
                    style = MaterialTheme.typography.labelMedium,
                    fontWeight = FontWeight.ExtraBold,
                    color = if (isGroupTable) palette.accent else MaterialTheme.colorScheme.onSurfaceVariant
                )
                StatColHeader("P", width = 23.dp)
                StatColHeader("J")
                StatColHeader("V")
                StatColHeader("E")
                StatColHeader("D")
                if (!isGroupTable) {
                    StatColHeader("GP")
                    StatColHeader("GC")
                }
                StatColHeader("SG", width = 27.dp, modifier = Modifier.testTag(sgHeaderTag))
            }

            if (standings.isEmpty()) {
                Text(
                    text = "Nenhum time neste grupo ainda.",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(16.dp)
                )
            } else {
                standings.forEachIndexed { idx, row ->
                    val isUserClub = row.team.id == highlightTeamId
                    val isQualifierZone = isGroupTable && row.position <= 2
                    val isRelegationZone = isGroupTable && row.position >= 3 && standings.size >= 3

                    val zoneStripColor = when {
                        isQualifierZone -> StatusWinGreen
                        isRelegationZone -> CardRedColor
                        else -> Color.Transparent
                    }
                    val rowBg = if (isUserClub) palette.accent.copy(alpha = 0.12f) else Color.Transparent

                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .background(rowBg)
                            .clickable { onTeamClick(row.team.id) }
                            .padding(horizontal = 8.dp, vertical = 10.dp)
                            .testTag("${cardTag}_row_${row.team.id}"),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            modifier = Modifier.width(24.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.Center
                        ) {
                            if (zoneStripColor != Color.Transparent) {
                                Box(
                                    modifier = Modifier
                                        .width(4.dp)
                                        .height(20.dp)
                                        .clip(RoundedCornerShape(2.dp))
                                        .background(zoneStripColor)
                                )
                                Spacer(modifier = Modifier.width(4.dp))
                            }
                            val posColor = when {
                                isGroupTable -> MaterialTheme.colorScheme.onSurfaceVariant
                                row.position == 1 -> KingsGold
                                row.position == 2 -> palette.accent
                                else -> MaterialTheme.colorScheme.onSurfaceVariant
                            }
                            Text(
                                text = "${row.position}",
                                style = MaterialTheme.typography.labelLarge,
                                color = posColor,
                                fontWeight = FontWeight.Bold
                            )
                        }

                        Row(
                            modifier = Modifier.weight(1f),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            TeamCrest(team = row.team, size = 22.dp)
                            Spacer(modifier = Modifier.width(6.dp))
                            Text(
                                text = if (!isGroupTable) "${row.team.name} (${row.team.groupCode})" else row.team.name,
                                style = MaterialTheme.typography.bodySmall,
                                fontWeight = if (isUserClub || row.position == 1) FontWeight.Bold else FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis
                            )
                        }

                        StatCell(row.points.toString(), bold = true, color = palette.accent, width = 23.dp)
                        StatCell(row.played.toString())
                        StatCell(row.wins.toString())
                        StatCell(row.draws.toString())
                        StatCell(row.losses.toString())
                        if (!isGroupTable) {
                            StatCell(row.goalsFor.toString())
                            StatCell(row.goalsAgainst.toString())
                        }

                        val sgColor = when {
                            row.goalDifference > 0 -> StatusWinGreen
                            row.goalDifference < 0 -> CardRedColor
                            else -> MaterialTheme.colorScheme.onSurfaceVariant
                        }
                        StatCell(
                            value = TournamentCalculator.formatGoalDifference(row.goalDifference),
                            bold = row.goalDifference != 0,
                            color = sgColor,
                            width = 27.dp,
                            modifier = Modifier.testTag("${cardTag}_sg_${row.team.id}")
                        )
                    }

                    if (idx < standings.lastIndex) {
                        HorizontalDivider(color = palette.cardBorder.copy(alpha = 0.55f))
                    }
                }
            }
        }
    }
}

@Composable
private fun StatColHeader(
    label: String,
    width: Dp = 21.dp,
    modifier: Modifier = Modifier
) {
    Text(
        text = label,
        modifier = modifier.width(width),
        style = MaterialTheme.typography.labelSmall,
        color = MaterialTheme.colorScheme.onSurfaceVariant,
        textAlign = TextAlign.Center,
        fontWeight = FontWeight.Bold
    )
}

@Composable
private fun StatCell(
    value: String,
    bold: Boolean = false,
    color: Color = MaterialTheme.colorScheme.onSurface,
    width: Dp = 21.dp,
    modifier: Modifier = Modifier
) {
    Text(
        text = value,
        modifier = modifier.width(width),
        style = MaterialTheme.typography.bodySmall,
        fontWeight = if (bold) FontWeight.ExtraBold else FontWeight.Medium,
        color = color,
        textAlign = TextAlign.Center,
        maxLines = 1
    )
}

@Composable
fun RoundStatusPill(isPublished: Boolean) {
    val (bg, fg, text) = if (isPublished) {
        Triple(StatusWinGreen.copy(alpha = 0.16f), StatusWinGreen, "PUBLICADA")
    } else {
        Triple(KingsGold.copy(alpha = 0.16f), KingsGold, "AGENDADA / RASCUNHO")
    }
    Surface(color = bg, shape = RoundedCornerShape(6.dp)) {
        Text(
            text = text,
            style = MaterialTheme.typography.labelSmall,
            color = fg,
            modifier = Modifier.padding(horizontal = 6.dp, vertical = 2.dp)
        )
    }
}

@Composable
fun CompactMatchRowCard(
    match: MatchDetails,
    isRoundPublished: Boolean,
    onClick: () -> Unit
) {
    val palette = LocalKingsPalette.current
    val showScores = isRoundPublished || match.match.completed || match.normalEvents.isNotEmpty()

    Surface(
        modifier = Modifier
            .fillMaxWidth()
            .clip(RoundedCornerShape(12.dp))
            .clickable(onClick = onClick)
            .testTag("match_card_${match.match.id}"),
        color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.45f),
        shape = RoundedCornerShape(12.dp),
        border = BorderStroke(1.dp, palette.cardBorder.copy(alpha = 0.7f))
    ) {
        Column(modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.End
                ) {
                    Text(
                        text = match.homeTeam.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                        textAlign = TextAlign.End
                    )
                    Spacer(modifier = Modifier.width(8.dp))
                    TeamCrest(team = match.homeTeam, size = 28.dp)
                }

                Column(
                    modifier = Modifier.padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    if (showScores) {
                        Text(
                            text = "${match.homeGoals} - ${match.awayGoals}",
                            style = MaterialTheme.typography.headlineLarge,
                            color = MaterialTheme.colorScheme.onSurface
                        )
                    } else {
                        Text(
                            text = match.match.scheduledTime,
                            style = MaterialTheme.typography.labelLarge,
                            color = palette.accent
                        )
                    }
                }

                Row(
                    modifier = Modifier.weight(1f),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.Start
                ) {
                    TeamCrest(team = match.awayTeam, size = 28.dp)
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        text = match.awayTeam.name,
                        style = MaterialTheme.typography.bodyMedium,
                        fontWeight = FontWeight.SemiBold,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                }
            }

            if (match.hasShootout) {
                Spacer(modifier = Modifier.height(6.dp))
                Box(modifier = Modifier.fillMaxWidth(), contentAlignment = Alignment.Center) {
                    Surface(
                        color = StatusShootoutBlue.copy(alpha = 0.15f),
                        shape = CircleShape
                    ) {
                        Text(
                            text = "Shootout: ${match.homeShootout} - ${match.awayShootout}",
                            style = MaterialTheme.typography.labelSmall,
                            color = StatusShootoutBlue,
                            modifier = Modifier.padding(horizontal = 10.dp, vertical = 2.dp)
                        )
                    }
                }
            }
        }
    }
}
