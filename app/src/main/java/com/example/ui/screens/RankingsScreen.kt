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
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.EmojiEvents
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.SportsSoccer
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.example.data.repository.PlayerWithStats
import com.example.ui.components.PlayerAvatar
import com.example.ui.components.TeamCrest
import com.example.ui.share.ShareCardRenderer
import com.example.ui.theme.KingsGold
import com.example.ui.theme.LocalKingsPalette
import com.example.ui.theme.SabadouNavy
import com.example.ui.theme.parseHexColor

@Composable
fun RankingsScreen(
    isTopScorers: Boolean,
    players: List<PlayerWithStats>,
    onPlayerClick: (String) -> Unit
) {
    val palette = LocalKingsPalette.current
    val context = LocalContext.current
    val title = if (isTopScorers) "ARTILHARIA" else "ASSISTÊNCIAS"
    val subtitle = if (isTopScorers) {
        "Gols em tempo normal e pênaltis (shootout não contabiliza)"
    } else {
        "Passes decisivos convertidos em gol no torneio"
    }
    val metricLabel = if (isTopScorers) "GOLS" else "ASSIST."

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(10.dp)
    ) {
        item {
            Column(modifier = Modifier.padding(bottom = 4.dp)) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        modifier = Modifier.weight(1f)
                    ) {
                        Icon(
                            imageVector = if (isTopScorers) Icons.Default.SportsSoccer else Icons.Default.EmojiEvents,
                            contentDescription = null,
                            tint = palette.accent,
                            modifier = Modifier.size(22.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = title,
                            style = MaterialTheme.typography.titleLarge,
                            color = MaterialTheme.colorScheme.onBackground,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis
                        )
                    }
                    OutlinedButton(
                        onClick = {
                            val bmp = ShareCardRenderer.renderTopRankingCard(context, isTopScorers, players)
                            ShareCardRenderer.shareBitmapAndText(
                                context = context,
                                bitmap = bmp,
                                caption = ShareCardRenderer.buildRankingCaption(isTopScorers, players),
                                filePrefix = if (isTopScorers) "kings_artilharia" else "kings_assistencias"
                            )
                        },
                        shape = RoundedCornerShape(10.dp),
                        contentPadding = PaddingValues(horizontal = 10.dp, vertical = 4.dp),
                        modifier = Modifier.testTag("rankings_share_btn")
                    ) {
                        Icon(Icons.Default.Share, contentDescription = "Compartilhar ranking", modifier = Modifier.size(16.dp))
                        Spacer(modifier = Modifier.width(6.dp))
                        Text("Compartilhar", style = MaterialTheme.typography.labelMedium)
                    }
                }
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = subtitle,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant
                )
            }
        }

        if (players.isEmpty()) {
            item {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, palette.cardBorder),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Text(
                        text = "Nenhuma estatística publicada ainda.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(20.dp)
                    )
                }
            }
        } else {
            itemsIndexed(players, key = { _, item -> item.player.id }) { index, pws ->
                val value = if (isTopScorers) pws.goals else pws.assists
                val teamColor = parseHexColor(pws.team?.primaryColorHex, SabadouNavy)
                val teamAccent = parseHexColor(pws.team?.secondaryColorHex, palette.accent)

                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(74.dp)
                        .clip(RoundedCornerShape(14.dp))
                        .clickable { onPlayerClick(pws.player.id) },
                    shape = RoundedCornerShape(14.dp),
                    colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                    border = BorderStroke(1.dp, palette.cardBorder)
                ) {
                    Box(modifier = Modifier.fillMaxSize()) {
                        // Subtle team crest watermark on right background
                        if (pws.team != null) {
                            Box(
                                modifier = Modifier
                                    .align(Alignment.CenterEnd)
                                    .padding(end = 36.dp)
                            ) {
                                TeamCrest(
                                    team = pws.team,
                                    size = 64.dp,
                                    modifier = Modifier.alpha(0.12f)
                                )
                            }
                        }

                        // Right edge team color accent strip
                        Box(
                            modifier = Modifier
                                .align(Alignment.CenterEnd)
                                .width(6.dp)
                                .fillMaxHeight()
                                .background(teamAccent)
                        )

                        Row(
                            modifier = Modifier
                                .fillMaxSize()
                                .padding(start = 12.dp, end = 18.dp),
                            verticalAlignment = Alignment.CenterVertically
                        ) {
                            // Rank position
                            Text(
                                text = "${index + 1}º",
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.ExtraBold,
                                color = if (index == 0) KingsGold else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.width(34.dp)
                            )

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
                                    color = MaterialTheme.colorScheme.onSurface,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                                Text(
                                    text = pws.team?.name ?: "Sem Clube",
                                    style = MaterialTheme.typography.bodySmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    maxLines = 1,
                                    overflow = TextOverflow.Ellipsis
                                )
                            }

                            Column(horizontalAlignment = Alignment.End) {
                                Text(
                                    text = value.toString(),
                                    style = MaterialTheme.typography.headlineLarge,
                                    color = if (index == 0) KingsGold else MaterialTheme.colorScheme.onSurface
                                )
                                Text(
                                    text = metricLabel,
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant
                                )
                            }
                        }
                    }
                }
            }
        }
    }
}
