package com.example.ui.components

import androidx.annotation.DrawableRes
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.alpha
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import coil.compose.AsyncImage
import com.example.R
import com.example.data.remote.TeamDoc
import com.example.ui.theme.KingsGold
import com.example.ui.theme.SabadouNavy
import com.example.ui.theme.SpaceGroteskFontFamily
import com.example.ui.theme.contrastingTextColor
import com.example.ui.theme.parseHexColor

data class BundledCrestOption(
    val key: String,
    val label: String,
    @DrawableRes val drawableRes: Int
)

val BUNDLED_CREST_OPTIONS = listOf(
    BundledCrestOption("drawable:crest_sabadou", "Sabadou FC", R.drawable.crest_sabadou),
    BundledCrestOption("drawable:crest_imperio", "Império Ouro", R.drawable.crest_imperio),
    BundledCrestOption("drawable:crest_esmeralda", "Esmeralda Utd", R.drawable.crest_esmeralda),
    BundledCrestOption("drawable:crest_cyber", "Cyber Atlântico", R.drawable.crest_cyber),
    BundledCrestOption("drawable:crest_furia", "Fúria Leões", R.drawable.crest_furia_1796742644930),
    BundledCrestOption("drawable:crest_atletico", "Águia Laranja", R.drawable.crest_atletico_1796742645926)
)

@DrawableRes
fun resolveBundledCrestDrawable(crestImageKey: String?): Int? =
    BUNDLED_CREST_OPTIONS.firstOrNull { it.key == crestImageKey }?.drawableRes

@Composable
fun TeamCrest(
    team: TeamDoc?,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    TeamCrestByKey(
        crestImageKey = team?.crestImageKey,
        teamName = team?.name ?: "Clube",
        primaryHex = team?.primaryColorHex,
        secondaryHex = team?.secondaryColorHex,
        size = size,
        modifier = modifier
    )
}

@Composable
fun TeamCrestByKey(
    crestImageKey: String?,
    teamName: String,
    primaryHex: String? = null,
    secondaryHex: String? = null,
    size: Dp = 36.dp,
    modifier: Modifier = Modifier
) {
    val borderColor = parseHexColor(secondaryHex, KingsGold).copy(alpha = 0.7f)
    val bundledRes = resolveBundledCrestDrawable(crestImageKey)

    when {
        bundledRes != null -> {
            Image(
                painter = painterResource(id = bundledRes),
                contentDescription = "Escudo $teamName",
                contentScale = ContentScale.Crop,
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .border(1.dp, borderColor, CircleShape)
            )
        }
        !crestImageKey.isNullOrBlank() -> {
            AsyncImage(
                model = crestImageKey,
                contentDescription = "Escudo $teamName",
                contentScale = ContentScale.Crop,
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .border(1.dp, borderColor, CircleShape)
            )
        }
        else -> {
            val primary = parseHexColor(primaryHex, SabadouNavy)
            Box(
                modifier = modifier
                    .size(size)
                    .clip(CircleShape)
                    .background(primary)
                    .border(1.dp, borderColor, CircleShape),
                contentAlignment = Alignment.Center
            ) {
                Icon(
                    imageVector = Icons.Default.Shield,
                    contentDescription = "Escudo $teamName",
                    tint = contrastingTextColor(primary),
                    modifier = Modifier.size(size * 0.56f)
                )
            }
        }
    }
}

@Composable
fun TeamWatermarkBackground(
    team: TeamDoc?,
    modifier: Modifier = Modifier
) {
    if (team == null) return
    Box(
        modifier = modifier.fillMaxSize(),
        contentAlignment = Alignment.Center
    ) {
        TeamCrest(
            team = team,
            size = 280.dp,
            modifier = Modifier.alpha(0.05f)
        )
    }
}

@Composable
fun PlayerAvatar(
    photoUri: String?,
    name: String,
    teamColor: Color,
    size: Dp = 44.dp,
    modifier: Modifier = Modifier
) {
    val initials = name
        .trim()
        .split(" ")
        .filter { it.isNotBlank() }
        .take(2)
        .mapNotNull { it.firstOrNull()?.uppercaseChar() }
        .joinToString("")
        .ifBlank { "KS" }

    if (!photoUri.isNullOrBlank()) {
        AsyncImage(
            model = photoUri,
            contentDescription = "Foto de $name",
            contentScale = ContentScale.Crop,
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .border(1.5.dp, teamColor.copy(alpha = 0.8f), CircleShape)
        )
    } else {
        Box(
            modifier = modifier
                .size(size)
                .clip(CircleShape)
                .background(teamColor.copy(alpha = 0.88f))
                .border(1.5.dp, Color.White.copy(alpha = 0.22f), CircleShape),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = initials,
                fontFamily = SpaceGroteskFontFamily,
                fontWeight = FontWeight.Bold,
                fontSize = (size.value * 0.36f).sp,
                color = contrastingTextColor(teamColor)
            )
        }
    }
}
