package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.MatchEventType
import com.example.data.remote.LEAGUE_ID
import com.example.data.remote.MatchDoc
import com.example.data.remote.MatchEventDoc
import com.example.data.remote.PlayerDoc
import com.example.data.remote.RoundDoc
import com.example.data.remote.TeamDoc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class LocalTournamentRepository(private val context: Context) {

    companion object {
        private const val CURRENT_SCHEMA_VERSION = 3
    }

    data class LocalTournamentState(
        val teams: List<TeamDoc> = TournamentSeedData.teams(),
        val players: List<PlayerDoc> = TournamentSeedData.players(),
        val rounds: List<RoundDoc> = TournamentSeedData.rounds(),
        val matches: List<MatchDoc> = TournamentSeedData.matches(),
        val events: List<MatchEventDoc> = TournamentSeedData.events(),
        val seasonNumber: Long = 1L
    )

    private val mutex = Mutex()
    private val storageFile = File(context.applicationContext.filesDir, "kings_local_tournament.json")
    private val stateFlow = MutableStateFlow(loadFromDisk())

    val seasonNumberFlow: Flow<Long> = stateFlow.asStateFlow().map { it.seasonNumber }

    fun observeTournamentSnapshot(): Flow<TournamentSnapshot> =
        stateFlow.asStateFlow().map { st ->
            TournamentCalculator.buildSnapshot(
                teams = st.teams,
                players = st.players,
                rounds = st.rounds,
                matches = st.matches,
                events = st.events
            )
        }

    fun currentState(): LocalTournamentState = stateFlow.value

    suspend fun replaceStateFromRemote(
        teams: List<TeamDoc>,
        players: List<PlayerDoc>,
        rounds: List<RoundDoc>,
        matches: List<MatchDoc>,
        events: List<MatchEventDoc>,
        seasonNumber: Long
    ) = mutex.withLock {
        updateAndPersist(
            LocalTournamentState(
                teams = teams,
                players = players,
                rounds = rounds,
                matches = matches,
                events = events,
                seasonNumber = seasonNumber.coerceAtLeast(1L)
            )
        )
    }

    suspend fun claimPlayerSlot(playerId: String, uid: String): Result<Unit> = mutex.withLock {
        runCatching {
            val cleanUid = uid.trim()
            require(cleanUid.isNotEmpty()) { "Conta Google inválida." }
            val cur = stateFlow.value
            val target = cur.players.find { it.id == playerId }
                ?: error("Vaga de atleta não encontrada.")
            if (!target.claimedByUid.isNullOrBlank() && target.claimedByUid != cleanUid) {
                error("Esta vaga já está vinculada a outro jogador.")
            }
            if (cur.players.any { it.claimedByUid == cleanUid && it.id != playerId }) {
                error("Esta conta Google já está vinculada a outro atleta.")
            }
            val updated = cur.players.map {
                if (it.id == playerId) it.copy(claimedByUid = cleanUid) else it
            }
            updateAndPersist(cur.copy(players = updated))
        }
    }

    suspend fun saveTeam(
        existingId: String?,
        name: String,
        shortName: String,
        primaryHex: String,
        secondaryHex: String,
        crestImageKey: String,
        groupCode: String = "A"
    ): Result<Unit> = mutex.withLock {
        runCatching {
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Nome do clube obrigatório." }
            val cleanShort = shortName.trim().uppercase().take(5).ifBlank { cleanName.uppercase().take(3) }
            val cleanGroup = if (groupCode.equals("B", ignoreCase = true)) "B" else "A"
            val cur = stateFlow.value
            val updatedTeams = if (existingId.isNullOrBlank()) {
                cur.teams + TeamDoc(
                    id = "team_${UUID.randomUUID().toString().take(8)}",
                    leagueId = LEAGUE_ID,
                    name = cleanName,
                    shortName = cleanShort,
                    primaryColorHex = primaryHex,
                    secondaryColorHex = secondaryHex,
                    crestImageKey = crestImageKey.take(300),
                    groupCode = cleanGroup
                )
            } else {
                cur.teams.map {
                    if (it.id == existingId) {
                        it.copy(
                            name = cleanName,
                            shortName = cleanShort,
                            primaryColorHex = primaryHex,
                            secondaryColorHex = secondaryHex,
                            crestImageKey = crestImageKey.take(300),
                            groupCode = cleanGroup
                        )
                    } else it
                }
            }
            updateAndPersist(cur.copy(teams = updatedTeams))
        }
    }

    suspend fun assignTeamGroup(teamId: String, groupCode: String): Result<Unit> = mutex.withLock {
        runCatching {
            val cleanGroup = if (groupCode.equals("B", ignoreCase = true)) "B" else "A"
            val cur = stateFlow.value
            require(cur.teams.any { it.id == teamId }) { "Clube não encontrado." }
            val updated = cur.teams.map {
                if (it.id == teamId) it.copy(groupCode = cleanGroup) else it
            }
            updateAndPersist(cur.copy(teams = updated))
        }
    }

    suspend fun randomizeTeamGroups(): Result<Unit> = mutex.withLock {
        runCatching {
            val cur = stateFlow.value
            require(cur.teams.size >= 2) { "Cadastre ao menos 2 times para sortear os grupos." }
            val shuffled = cur.teams.shuffled()
            val half = (shuffled.size + 1) / 2
            val assignments = shuffled.mapIndexed { idx, team ->
                team.id to if (idx < half) "A" else "B"
            }.toMap()
            val updated = cur.teams.map { t ->
                t.copy(groupCode = assignments[t.id] ?: "A")
            }
            updateAndPersist(cur.copy(teams = updated))
        }
    }

    suspend fun savePlayer(
        existingPlayer: PlayerDoc?,
        name: String,
        teamId: String?,
        starter: Boolean,
        category: String,
        jerseyNumber: Int,
        photoUri: String?
    ): Result<Unit> = mutex.withLock {
        runCatching {
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Nome obrigatório." }
            val jersey = jerseyNumber.coerceIn(0, 99).toLong()
            val cur = stateFlow.value
            val updatedPlayers = if (existingPlayer == null) {
                cur.players + PlayerDoc(
                    id = "player_${UUID.randomUUID().toString().take(8)}",
                    leagueId = LEAGUE_ID,
                    name = cleanName,
                    teamId = teamId,
                    starter = starter,
                    category = category,
                    jerseyNumber = jersey,
                    photoUri = photoUri?.take(300)
                )
            } else {
                cur.players.map {
                    if (it.id == existingPlayer.id) {
                        it.copy(
                            name = cleanName,
                            teamId = teamId,
                            starter = starter,
                            category = category,
                            jerseyNumber = jersey,
                            photoUri = photoUri?.take(300)
                        )
                    } else it
                }
            }
            updateAndPersist(cur.copy(players = updatedPlayers))
        }
    }

    suspend fun disconnectPlayerSlot(playerId: String): Result<Unit> = mutex.withLock {
        runCatching {
            val cur = stateFlow.value
            val updated = cur.players.map {
                if (it.id == playerId) it.copy(claimedByUid = null) else it
            }
            updateAndPersist(cur.copy(players = updated))
        }
    }

    suspend fun replacePlayerInSlot(
        oldPlayer: PlayerDoc,
        newName: String,
        newCategory: String,
        newPhotoUri: String?,
        newJerseyNumber: Int
    ): Result<Unit> = mutex.withLock {
        runCatching {
            val cleanName = newName.trim().take(80)
            require(cleanName.isNotEmpty())
            val cur = stateFlow.value
            val detachedEvents = cur.events.map { ev ->
                ev.copy(
                    playerId = if (ev.playerId == oldPlayer.id) null else ev.playerId,
                    assistPlayerId = if (ev.assistPlayerId == oldPlayer.id) null else ev.assistPlayerId
                )
            }
            val updatedPlayers = cur.players.map {
                if (it.id == oldPlayer.id) {
                    it.copy(
                        name = cleanName,
                        category = newCategory,
                        photoUri = newPhotoUri?.take(300),
                        jerseyNumber = newJerseyNumber.coerceIn(0, 99).toLong(),
                        claimedByUid = null
                    )
                } else it
            }
            updateAndPersist(cur.copy(players = updatedPlayers, events = detachedEvents))
        }
    }

    suspend fun createRound(
        number: Int,
        title: String,
        dateLabel: String,
        stage: String = "GROUP",
        turnNumber: Int = 1
    ): Result<String> = mutex.withLock {
        runCatching {
            val id = "round_${UUID.randomUUID().toString().take(8)}"
            val cur = stateFlow.value
            val cleanStage = if (stage.equals("PLAYOFF", ignoreCase = true)) "PLAYOFF" else "GROUP"
            val cleanTurn = if (cleanStage == "PLAYOFF") 0L else turnNumber.coerceIn(1, 2).toLong()
            val newRound = RoundDoc(
                id = id,
                leagueId = LEAGUE_ID,
                number = number.coerceIn(1, 100).toLong(),
                title = title.trim().take(80),
                dateLabel = dateLabel.trim().take(80),
                published = false,
                stage = cleanStage,
                turnNumber = cleanTurn
            )
            updateAndPersist(cur.copy(rounds = cur.rounds + newRound))
            id
        }
    }

    suspend fun updateRoundDate(roundId: String, dateLabel: String): Result<Unit> = mutex.withLock {
        runCatching {
            val cur = stateFlow.value
            require(cur.rounds.any { it.id == roundId }) { "Rodada não encontrada." }
            val cleanDate = dateLabel.trim().take(80).ifBlank { "Data a definir" }
            val updated = cur.rounds.map { r ->
                if (r.id == roundId) r.copy(dateLabel = cleanDate) else r
            }
            updateAndPersist(cur.copy(rounds = updated))
        }
    }

    suspend fun addMatch(
        roundId: String,
        homeTeamId: String,
        awayTeamId: String,
        scheduledTime: String,
        playoffSlot: String? = null
    ): Result<Unit> = mutex.withLock {
        runCatching {
            require(homeTeamId != awayTeamId)
            val cur = stateFlow.value
            val newMatch = MatchDoc(
                id = "match_${UUID.randomUUID().toString().take(8)}",
                leagueId = LEAGUE_ID,
                roundId = roundId,
                homeTeamId = homeTeamId,
                awayTeamId = awayTeamId,
                scheduledTime = scheduledTime.trim().take(20).ifBlank { "17:00" },
                completed = false,
                playoffSlot = playoffSlot
            )
            updateAndPersist(cur.copy(matches = cur.matches + newMatch))
        }
    }

    suspend fun generateDoubleRoundRobinCalendar(): Result<Unit> = mutex.withLock {
        runCatching {
            val cur = stateFlow.value
            require(cur.teams.size >= 2) { "Cadastre pelo menos 2 times." }
            val schedule = TournamentCalculator.generateDoubleRoundRobinSchedule(cur.teams, publishedTurn1Count = 0)
            val suffix = UUID.randomUUID().toString().take(5)
            val idMap = schedule.rounds.associate { it.id to "${it.id}_$suffix" }
            val newRounds = schedule.rounds.map { r -> r.copy(id = idMap.getValue(r.id)) }
            val newMatches = schedule.matches.mapIndexed { idx, m ->
                m.copy(
                    id = "m_${suffix}_${idx + 1}",
                    roundId = idMap.getValue(m.roundId)
                )
            }
            val remainingRounds = cur.rounds.filter { it.playoffStage }
            val remainingRoundIds = remainingRounds.map { it.id }.toSet()
            val remainingMatches = cur.matches.filter { it.roundId in remainingRoundIds }
            val remainingMatchIds = remainingMatches.map { it.id }.toSet()
            val remainingEvents = cur.events.filter { it.matchId in remainingMatchIds }

            updateAndPersist(
                cur.copy(
                    rounds = newRounds + remainingRounds,
                    matches = newMatches + remainingMatches,
                    events = remainingEvents
                )
            )
        }
    }

    suspend fun generatePlayoffSemifinals(
        sf1Home: TeamDoc,
        sf1Away: TeamDoc,
        sf2Home: TeamDoc,
        sf2Away: TeamDoc
    ): Result<String> = mutex.withLock {
        runCatching {
            val cur = stateFlow.value
            if (cur.matches.any { it.playoffSlot.equals("SF1", ignoreCase = true) || it.playoffSlot.equals("SF2", ignoreCase = true) }) {
                error("As Semifinais do Mata-Mata já foram geradas.")
            }
            require(sf1Home.id != sf1Away.id && sf2Home.id != sf2Away.id) {
                "Os confrontos das Semifinais precisam ter clubes diferentes."
            }
            val suffix = UUID.randomUUID().toString().take(6)
            val nextNum = (cur.rounds.maxOfOrNull { it.numberInt } ?: 0) + 1
            val roundId = "round_sf_$suffix"
            val semiRound = RoundDoc(
                id = roundId,
                leagueId = LEAGUE_ID,
                number = nextNum.toLong(),
                title = "Semifinais · Mata-Mata",
                dateLabel = "Fase Final · Sabadou",
                published = false,
                stage = "PLAYOFF",
                turnNumber = 0L
            )
            val sf1 = MatchDoc(
                id = "match_sf1_$suffix",
                leagueId = LEAGUE_ID,
                roundId = roundId,
                homeTeamId = sf1Home.id,
                awayTeamId = sf1Away.id,
                scheduledTime = "16:30",
                completed = false,
                playoffSlot = "SF1"
            )
            val sf2 = MatchDoc(
                id = "match_sf2_$suffix",
                leagueId = LEAGUE_ID,
                roundId = roundId,
                homeTeamId = sf2Home.id,
                awayTeamId = sf2Away.id,
                scheduledTime = "17:45",
                completed = false,
                playoffSlot = "SF2"
            )
            updateAndPersist(
                cur.copy(
                    rounds = cur.rounds + semiRound,
                    matches = cur.matches + sf1 + sf2
                )
            )
            roundId
        }
    }

    suspend fun generatePlayoffFinal(
        finalHome: TeamDoc,
        finalAway: TeamDoc
    ): Result<String> = mutex.withLock {
        runCatching {
            val cur = stateFlow.value
            if (cur.matches.any { it.playoffSlot.equals("FINAL", ignoreCase = true) }) {
                error("A Grande Final do Mata-Mata já foi gerada.")
            }
            require(finalHome.id != finalAway.id) {
                "Os finalistas precisam ser clubes diferentes."
            }
            val suffix = UUID.randomUUID().toString().take(6)
            val nextNum = (cur.rounds.maxOfOrNull { it.numberInt } ?: 0) + 1
            val roundId = "round_final_$suffix"
            val finalRound = RoundDoc(
                id = roundId,
                leagueId = LEAGUE_ID,
                number = nextNum.toLong(),
                title = "Grande Final · Mata-Mata",
                dateLabel = "Decisão do Título",
                published = false,
                stage = "PLAYOFF",
                turnNumber = 0L
            )
            val finalMatch = MatchDoc(
                id = "match_final_$suffix",
                leagueId = LEAGUE_ID,
                roundId = roundId,
                homeTeamId = finalHome.id,
                awayTeamId = finalAway.id,
                scheduledTime = "19:00",
                completed = false,
                playoffSlot = "FINAL"
            )
            updateAndPersist(
                cur.copy(
                    rounds = cur.rounds + finalRound,
                    matches = cur.matches + finalMatch
                )
            )
            roundId
        }
    }

    suspend fun addMatchEvent(
        matchId: String,
        teamId: String,
        player: PlayerDoc,
        assistPlayer: PlayerDoc?,
        type: MatchEventType,
        converted: Boolean,
        minuteLabel: String
    ): Result<Unit> = mutex.withLock {
        runCatching {
            val cur = stateFlow.value
            val ev = MatchEventDoc(
                id = "ev_${UUID.randomUUID().toString().take(8)}",
                leagueId = LEAGUE_ID,
                matchId = matchId,
                teamId = teamId,
                playerId = player.id,
                playerNameSnapshot = player.name.take(80),
                assistPlayerId = assistPlayer?.id,
                assistNameSnapshot = assistPlayer?.name?.take(80),
                type = type.name,
                converted = converted,
                minuteLabel = minuteLabel.trim().take(16)
            )
            updateAndPersist(cur.copy(events = cur.events + ev))
        }
    }

    suspend fun removeMatchEvent(eventId: String): Result<Unit> = mutex.withLock {
        runCatching {
            val cur = stateFlow.value
            updateAndPersist(cur.copy(events = cur.events.filterNot { it.id == eventId }))
        }
    }

    suspend fun saveMatchDraft(matchId: String): Result<Unit> = mutex.withLock {
        runCatching {
            val cur = stateFlow.value
            val updated = cur.matches.map {
                if (it.id == matchId) it.copy(completed = true) else it
            }
            updateAndPersist(cur.copy(matches = updated))
        }
    }

    suspend fun publishRound(round: RoundDoc, matches: List<MatchDoc>): Result<Unit> = mutex.withLock {
        runCatching {
            val cur = stateFlow.value
            val matchIds = matches.map { it.id }.toSet()
            val updatedMatches = cur.matches.map {
                if (it.id in matchIds) it.copy(completed = true) else it
            }
            val updatedRounds = cur.rounds.map {
                if (it.id == round.id) it.copy(published = true) else it
            }
            updateAndPersist(cur.copy(rounds = updatedRounds, matches = updatedMatches))
        }
    }

    suspend fun resetTournamentSeason(currentSeason: Long): Result<Unit> = mutex.withLock {
        runCatching {
            val cur = stateFlow.value
            val resetPlayers = cur.players.map { it.copy(teamId = null, claimedByUid = null) }
            updateAndPersist(
                cur.copy(
                    players = resetPlayers,
                    rounds = emptyList(),
                    matches = emptyList(),
                    events = emptyList(),
                    seasonNumber = currentSeason + 1L
                )
            )
        }
    }

    suspend fun persistPickedImage(uri: Uri, prefix: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val uploadsDir = File(context.applicationContext.filesDir, "uploads").apply { mkdirs() }
            val destFile = File(uploadsDir, "${prefix}_${UUID.randomUUID()}.jpg")
            context.applicationContext.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }
            destFile.toURI().toString()
        }.getOrNull()
    }

    private fun updateAndPersist(next: LocalTournamentState) {
        stateFlow.value = next
        saveToDisk(next)
    }

    private fun saveToDisk(state: LocalTournamentState) {
        runCatching {
            val root = JSONObject().apply {
                put("schemaVersion", CURRENT_SCHEMA_VERSION)
                put("seasonNumber", state.seasonNumber)
                put("teams", JSONArray().apply {
                    state.teams.forEach { t ->
                        put(JSONObject().apply {
                            put("id", t.id)
                            put("name", t.name)
                            put("shortName", t.shortName)
                            put("primaryColorHex", t.primaryColorHex)
                            put("secondaryColorHex", t.secondaryColorHex)
                            put("crestImageKey", t.crestImageKey)
                            put("groupCode", t.groupCode)
                        })
                    }
                })
                put("players", JSONArray().apply {
                    state.players.forEach { p ->
                        put(JSONObject().apply {
                            put("id", p.id)
                            put("name", p.name)
                            put("teamId", p.teamId ?: JSONObject.NULL)
                            put("starter", p.starter)
                            put("category", p.category)
                            put("jerseyNumber", p.jerseyNumber)
                            put("photoUri", p.photoUri ?: JSONObject.NULL)
                            put("claimedByUid", p.claimedByUid ?: JSONObject.NULL)
                        })
                    }
                })
                put("rounds", JSONArray().apply {
                    state.rounds.forEach { r ->
                        put(JSONObject().apply {
                            put("id", r.id)
                            put("number", r.number)
                            put("title", r.title)
                            put("dateLabel", r.dateLabel)
                            put("published", r.published)
                            put("stage", r.stage)
                            put("turnNumber", r.turnNumber)
                        })
                    }
                })
                put("matches", JSONArray().apply {
                    state.matches.forEach { m ->
                        put(JSONObject().apply {
                            put("id", m.id)
                            put("roundId", m.roundId)
                            put("homeTeamId", m.homeTeamId)
                            put("awayTeamId", m.awayTeamId)
                            put("scheduledTime", m.scheduledTime)
                            put("completed", m.completed)
                            put("playoffSlot", m.playoffSlot ?: JSONObject.NULL)
                        })
                    }
                })
                put("events", JSONArray().apply {
                    state.events.forEach { ev ->
                        put(JSONObject().apply {
                            put("id", ev.id)
                            put("matchId", ev.matchId)
                            put("teamId", ev.teamId)
                            put("playerId", ev.playerId ?: JSONObject.NULL)
                            put("playerNameSnapshot", ev.playerNameSnapshot)
                            put("assistPlayerId", ev.assistPlayerId ?: JSONObject.NULL)
                            put("assistNameSnapshot", ev.assistNameSnapshot ?: JSONObject.NULL)
                            put("type", ev.type)
                            put("converted", ev.converted)
                            put("minuteLabel", ev.minuteLabel)
                        })
                    }
                })
            }
            storageFile.writeText(root.toString())
        }
    }

    private fun loadFromDisk(): LocalTournamentState {
        if (!storageFile.exists()) return LocalTournamentState()
        return runCatching {
            val root = JSONObject(storageFile.readText())
            if (root.optInt("schemaVersion", 1) < CURRENT_SCHEMA_VERSION) {
                return LocalTournamentState()
            }
            val seasonNumber = root.optLong("seasonNumber", 1L).coerceAtLeast(1L)

            val teamsArr = root.optJSONArray("teams") ?: return LocalTournamentState()
            val teams = (0 until teamsArr.length()).map { i ->
                val o = teamsArr.getJSONObject(i)
                TeamDoc(
                    id = o.getString("id"),
                    leagueId = LEAGUE_ID,
                    name = o.getString("name"),
                    shortName = o.getString("shortName"),
                    primaryColorHex = o.getString("primaryColorHex"),
                    secondaryColorHex = o.getString("secondaryColorHex"),
                    crestImageKey = o.getString("crestImageKey"),
                    groupCode = o.optString("groupCode", "A").ifBlank { "A" }
                )
            }

            val playersArr = root.optJSONArray("players") ?: JSONArray()
            val players = (0 until playersArr.length()).map { i ->
                val o = playersArr.getJSONObject(i)
                PlayerDoc(
                    id = o.getString("id"),
                    leagueId = LEAGUE_ID,
                    name = o.getString("name"),
                    teamId = o.optStringOrNull("teamId"),
                    starter = o.optBoolean("starter", true),
                    category = o.optString("category", "Mensalista"),
                    jerseyNumber = o.optLong("jerseyNumber", 10L),
                    photoUri = o.optStringOrNull("photoUri"),
                    claimedByUid = o.optStringOrNull("claimedByUid")
                )
            }

            val roundsArr = root.optJSONArray("rounds") ?: JSONArray()
            val rounds = (0 until roundsArr.length()).map { i ->
                val o = roundsArr.getJSONObject(i)
                RoundDoc(
                    id = o.getString("id"),
                    leagueId = LEAGUE_ID,
                    number = o.optLong("number", 1L),
                    title = o.getString("title")
                        .replace(" (Ida)", "")
                        .replace(" (Volta)", ""),
                    dateLabel = o.getString("dateLabel"),
                    published = o.optBoolean("published", false),
                    stage = o.optString("stage", "GROUP").ifBlank { "GROUP" },
                    turnNumber = o.optLong("turnNumber", 1L)
                )
            }

            val matchesArr = root.optJSONArray("matches") ?: JSONArray()
            val matches = (0 until matchesArr.length()).map { i ->
                val o = matchesArr.getJSONObject(i)
                MatchDoc(
                    id = o.getString("id"),
                    leagueId = LEAGUE_ID,
                    roundId = o.getString("roundId"),
                    homeTeamId = o.getString("homeTeamId"),
                    awayTeamId = o.getString("awayTeamId"),
                    scheduledTime = o.optString("scheduledTime", "17:00"),
                    completed = o.optBoolean("completed", false),
                    playoffSlot = o.optStringOrNull("playoffSlot")
                )
            }

            val eventsArr = root.optJSONArray("events") ?: JSONArray()
            val events = (0 until eventsArr.length()).map { i ->
                val o = eventsArr.getJSONObject(i)
                MatchEventDoc(
                    id = o.getString("id"),
                    leagueId = LEAGUE_ID,
                    matchId = o.getString("matchId"),
                    teamId = o.getString("teamId"),
                    playerId = o.optStringOrNull("playerId"),
                    playerNameSnapshot = o.getString("playerNameSnapshot"),
                    assistPlayerId = o.optStringOrNull("assistPlayerId"),
                    assistNameSnapshot = o.optStringOrNull("assistNameSnapshot"),
                    type = o.getString("type"),
                    converted = o.optBoolean("converted", true),
                    minuteLabel = o.optString("minuteLabel", "")
                )
            }

            LocalTournamentState(
                teams = teams,
                players = players,
                rounds = rounds,
                matches = matches,
                events = events,
                seasonNumber = seasonNumber
            )
        }.getOrElse { LocalTournamentState() }
    }

    private fun JSONObject.optStringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() && it != "null" }
    }
}
