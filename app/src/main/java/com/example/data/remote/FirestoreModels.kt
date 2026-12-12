package com.example.data.remote

import androidx.annotation.Keep
import com.example.data.local.MatchEventType
import com.example.data.local.ThemePreference
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.Exclude
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

const val LEAGUE_ID = "kings_sabadou"

@Keep
@IgnoreExtraProperties
data class UserSessionDoc(
    @DocumentId val id: String = "",
    val userId: String = "",
    val email: String = "",
    val displayName: String = "",
    val role: String = "none", // "none" | "player" | "director"
    val playerId: String? = null,
    val themePreference: String = ThemePreference.CLUB_CHAMELEON.name,
    val notifyRoundUpdates: Boolean = true,
    val notifyPush: Boolean = true,
    val notifyEmail: Boolean = false,
    val notifyWhatsapp: Boolean = true,
    val whatsappPhone: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class LeagueConfigDoc(
    @DocumentId val id: String = "",
    val leagueId: String = LEAGUE_ID,
    val masterCode: String = "123456",
    val seasonNumber: Long = 1L,
    val customPosterKey: String? = null,
    val ownerUid: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class TeamDoc(
    @DocumentId val id: String = "",
    val leagueId: String = LEAGUE_ID,
    val name: String = "",
    val shortName: String = "",
    val primaryColorHex: String = "#132054",
    val secondaryColorHex: String = "#E11D2E",
    val crestImageKey: String = "drawable:crest_sabadou",
    val groupCode: String = "A", // "A" | "B"
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PlayerDoc(
    @DocumentId val id: String = "",
    val leagueId: String = LEAGUE_ID,
    val name: String = "",
    val teamId: String? = null,
    val starter: Boolean = true,
    val category: String = "Mensalista",
    val jerseyNumber: Long = 10L,
    val photoUri: String? = null,
    val claimedByUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val jerseyInt: Int get() = jerseyNumber.toInt()
}

@Keep
@IgnoreExtraProperties
data class RoundDoc(
    @DocumentId val id: String = "",
    val leagueId: String = LEAGUE_ID,
    val number: Long = 1L,
    val title: String = "",
    val dateLabel: String = "",
    val published: Boolean = false,
    val stage: String = "GROUP", // "GROUP" | "PLAYOFF"
    val turnNumber: Long = 1L,   // 1 = Ida, 2 = Volta, 0 = Mata-Mata
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    @get:Exclude
    val numberInt: Int get() = number.toInt()

    @get:Exclude
    val turnInt: Int get() = turnNumber.toInt()

    @get:Exclude
    val playoffStage: Boolean get() = stage.equals("PLAYOFF", ignoreCase = true)
}

@Keep
@IgnoreExtraProperties
data class MatchDoc(
    @DocumentId val id: String = "",
    val leagueId: String = LEAGUE_ID,
    val roundId: String = "",
    val homeTeamId: String = "",
    val awayTeamId: String = "",
    val scheduledTime: String = "17:00",
    val completed: Boolean = false,
    val playoffSlot: String? = null, // "SF1" | "SF2" | "FINAL" | null
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class MatchEventDoc(
    @DocumentId val id: String = "",
    val leagueId: String = LEAGUE_ID,
    val matchId: String = "",
    val teamId: String = "",
    val playerId: String? = null,
    val playerNameSnapshot: String = "",
    val assistPlayerId: String? = null,
    val assistNameSnapshot: String? = null,
    val type: String = MatchEventType.GOAL.name,
    val converted: Boolean = true,
    val minuteLabel: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
) {
    @get:Exclude
    val eventType: MatchEventType
        get() = MatchEventType.entries.firstOrNull { it.name == type } ?: MatchEventType.GOAL
}
