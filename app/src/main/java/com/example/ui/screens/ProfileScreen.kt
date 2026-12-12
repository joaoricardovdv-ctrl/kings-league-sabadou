package com.example.ui.screens

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import com.example.data.repository.PlayerWithStats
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

@Composable
fun ProfileScreen(
    playerWithStats: PlayerWithStats?,
    googleEmail: String?
) {
    val palette = LocalKingsPalette.current

    if (playerWithStats == null) {
        BoxEmptyProfile()
        return
    }

    val clubPrimary = parseHexColor(playerWithStats.team?.primaryColorHex, SabadouNavy)
    val clubSecondary = parseHexColor(playerWithStats.team?.secondaryColorHex, KingsGold)
    val onClubBg = contrastingTextColor(clubPrimary)

    LazyColumn(
        modifier = Modifier.fillMaxSize(),
        contentPadding = PaddingValues(14.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp)
    ) {
        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(20.dp),
                colors = CardDefaults.cardColors(containerColor = clubPrimary),
                border = BorderStroke(1.5.dp, clubSecondary.copy(alpha = 0.75f))
            ) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(18.dp),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween
                    ) {
                        Surface(
                            color = clubSecondary,
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                text = "#${playerWithStats.player.jerseyInt} · ${if (playerWithStats.player.starter) "TITULAR" else "RESERVA"}",
                                style = MaterialTheme.typography.labelSmall,
                                color = contrastingTextColor(clubSecondary),
                                modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                            )
                        }
                        TeamCrest(team = playerWithStats.team, size = 36.dp)
                    }

                    Spacer(modifier = Modifier.height(14.dp))

                    PlayerAvatar(
                        photoUri = playerWithStats.player.photoUri,
                        name = playerWithStats.player.name,
                        teamColor = clubSecondary,
                        size = 86.dp
                    )

                    Spacer(modifier = Modifier.height(12.dp))

                    Text(
                        text = playerWithStats.player.name,
                        style = MaterialTheme.typography.headlineMedium,
                        color = onClubBg
                    )
                    Text(
                        text = "${playerWithStats.team?.name ?: "Sem Clube"} · ${playerWithStats.player.category}",
                        style = MaterialTheme.typography.titleSmall,
                        color = onClubBg.copy(alpha = 0.85f)
                    )
                    if (!googleEmail.isNullOrBlank()) {
                        Spacer(modifier = Modifier.height(4.dp))
                        Text(
                            text = googleEmail,
                            style = MaterialTheme.typography.bodySmall,
                            color = onClubBg.copy(alpha = 0.65f)
                        )
                    }
                }
            }
        }

        item {
            Text(
                text = "MINHAS ESTATÍSTICAS NA TEMPORADA",
                style = MaterialTheme.typography.titleMedium,
                color = MaterialTheme.colorScheme.onBackground
            )
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProfileStatCard("Gols", playerWithStats.goals.toString(), StatusWinGreen, Modifier.weight(1f))
                ProfileStatCard("Assistências", playerWithStats.assists.toString(), palette.accent, Modifier.weight(1f))
            }
        }

        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(10.dp)
            ) {
                ProfileStatCard("Cartões Amarelos", playerWithStats.yellowCards.toString(), CardYellowColor, Modifier.weight(1f))
                ProfileStatCard("Cartões Vermelhos", playerWithStats.redCards.toString(), CardRedColor, Modifier.weight(1f))
            }
        }

        item {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(14.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
                border = BorderStroke(1.dp, palette.cardBorder)
            ) {
                Text(
                    text = "Modo leitura: fotos de perfil, escalação e estatísticas oficiais são gerenciadas exclusivamente pela Diretoria.",
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(14.dp)
                )
            }
        }
    }
}

@Composable
private fun ProfileStatCard(
    label: String,
    value: String,
    accent: Color,
    modifier: Modifier = Modifier
) {
    val palette = LocalKingsPalette.current
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surface),
        border = BorderStroke(1.dp, palette.cardBorder)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = value,
                style = MaterialTheme.typography.displayMedium,
                color = accent
            )
            Spacer(modifier = Modifier.height(4.dp))
            Text(
                text = label,
                style = MaterialTheme.typography.labelMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant
            )
        }
    }
}

@Composable
private fun BoxEmptyProfile() {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
        Text(
            text = "Perfil de atleta indisponível.",
            style = MaterialTheme.typography.titleMedium
        )
    }
}
