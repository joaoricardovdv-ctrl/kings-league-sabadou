package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.data.local.MatchEventType
import com.example.data.remote.LEAGUE_ID
import com.example.data.remote.MatchDoc
import com.example.data.remote.MatchEventDoc
import com.example.data.remote.PlayerDoc
import com.example.data.remote.RoundDoc
import com.example.data.remote.SupabaseKingsClient
import com.example.data.remote.SupabaseSchemaTables
import com.example.data.remote.SupabaseSyncStatus
import com.example.data.remote.SupabaseTablesMissingException
import com.example.data.remote.TeamDoc
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

class SupabaseTournamentRepository(
    private val context: Context,
    private val localCache: LocalTournamentRepository,
    private val client: SupabaseKingsClient = SupabaseKingsClient()
) {
    private val syncMutex = Mutex()

    private val _syncStatus = MutableStateFlow(SupabaseSyncStatus.SYNCING)
    val syncStatus: StateFlow<SupabaseSyncStatus> = _syncStatus.asStateFlow()

    private val _syncNote = MutableStateFlow<String?>(null)
    val syncNote: StateFlow<String?> = _syncNote.asStateFlow()

    private val _masterCode = MutableStateFlow<String?>(null)
    val masterCode: StateFlow<String?> = _masterCode.asStateFlow()

    private val _customPosterUrl = MutableStateFlow<String?>(null)
    val customPosterUrl: StateFlow<String?> = _customPosterUrl.asStateFlow()

    val seasonNumberFlow: Flow<Long> get() = localCache.seasonNumberFlow

    fun observeTournamentSnapshot(): Flow<TournamentSnapshot> = localCache.observeTournamentSnapshot()

    fun isRemoteConnected(): Boolean = _syncStatus.value == SupabaseSyncStatus.CONNECTED

    /**
     * Performs a single non-looping sync against Supabase kings_* tables.
     * If keys are not configured or tables do not exist yet, gracefully keeps local seed data active.
     */
    suspend fun syncFromSupabase(): SupabaseSyncStatus = syncMutex.withLock {
        if (!client.isConfigured()) {
            _syncStatus.value = SupabaseSyncStatus.KEY_NOT_CONFIGURED
            _syncNote.value = "Dados locais ativos. Configure SUPABASE_PUBLISHABLE_KEY nos Secrets e rode o script SQL."
            return@withLock _syncStatus.value
        }

        _syncStatus.value = SupabaseSyncStatus.SYNCING
        try {
            val leagueFilter = mapOf("league_id" to LEAGUE_ID)
            val configRows = client.selectTable(
                table = SupabaseSchemaTables.CONFIG,
                eqFilters = mapOf("id" to LEAGUE_ID)
            )
            val teamRows = client.selectTable(SupabaseSchemaTables.TEAMS, leagueFilter)
            val playerRows = client.selectTable(SupabaseSchemaTables.PLAYERS, leagueFilter)
            val roundRows = client.selectTable(SupabaseSchemaTables.ROUNDS, leagueFilter, orderBy = "round_number.asc")
            val matchRows = client.selectTable(SupabaseSchemaTables.MATCHES, leagueFilter)
            val eventRows = client.selectTable(SupabaseSchemaTables.EVENTS, leagueFilter)

            if (teamRows.length() == 0) {
                seedInitialDataIntoSupabase()
                val seeded = localCache.currentState()
                _masterCode.value = _masterCode.value ?: "123456"
                localCache.replaceStateFromRemote(
                    teams = seeded.teams,
                    players = seeded.players,
                    rounds = seeded.rounds,
                    matches = seeded.matches,
                    events = seeded.events,
                    seasonNumber = seeded.seasonNumber
                )
            } else {
                val cfgObj = if (configRows.length() > 0) configRows.getJSONObject(0) else null
                val seasonNum = cfgObj?.optLong("season_number", 1L)?.coerceAtLeast(1L) ?: 1L
                _masterCode.value = cfgObj?.optStringOrNull("master_code") ?: "123456"
                _customPosterUrl.value = cfgObj?.optStringOrNull("custom_poster_url")

                val teams = parseTeams(teamRows)
                val players = parsePlayers(playerRows)
                val rounds = parseRounds(roundRows)
                val matches = parseMatches(matchRows)
                val events = parseEvents(eventRows)

                localCache.replaceStateFromRemote(
                    teams = teams,
                    players = players,
                    rounds = rounds,
                    matches = matches,
                    events = events,
                    seasonNumber = seasonNum
                )
            }

            _syncStatus.value = SupabaseSyncStatus.CONNECTED
            _syncNote.value = "Sincronizado com Supabase (tabelas kings_*)"
            SupabaseSyncStatus.CONNECTED
        } catch (missing: SupabaseTablesMissingException) {
            _syncStatus.value = SupabaseSyncStatus.TABLES_MISSING
            _syncNote.value = "Tabelas kings_* ainda não existem no Supabase. Execute o script SQL para ativar a nuvem."
            SupabaseSyncStatus.TABLES_MISSING
        } catch (_: Exception) {
            _syncStatus.value = SupabaseSyncStatus.OFFLINE_FALLBACK
            _syncNote.value = "Modo offline ativo. Os dados iniciais seguem disponíveis localmente."
            SupabaseSyncStatus.OFFLINE_FALLBACK
        }
    }

    private suspend fun seedInitialDataIntoSupabase() {
        val teams = TournamentSeedData.teams()
        val players = TournamentSeedData.players()
        val rounds = TournamentSeedData.rounds()
        val matches = TournamentSeedData.matches()
        val events = TournamentSeedData.events()

        client.upsertRow(
            SupabaseSchemaTables.CONFIG,
            JSONObject().apply {
                put("id", LEAGUE_ID)
                put("league_name", "Kings League Sabadou")
                put("season_number", 1)
                put("master_code", "123456")
                put("custom_poster_url", JSONObject.NULL)
            }
        )
        client.upsertRows(SupabaseSchemaTables.TEAMS, JSONArray().apply { teams.forEach { put(it.toSupabaseJson()) } })
        client.upsertRows(SupabaseSchemaTables.PLAYERS, JSONArray().apply { players.forEach { put(it.toSupabaseJson()) } })
        client.upsertRows(SupabaseSchemaTables.ROUNDS, JSONArray().apply { rounds.forEach { put(it.toSupabaseJson()) } })
        client.upsertRows(SupabaseSchemaTables.MATCHES, JSONArray().apply { matches.forEach { put(it.toSupabaseJson()) } })
        client.upsertRows(SupabaseSchemaTables.EVENTS, JSONArray().apply { events.forEach { put(it.toSupabaseJson()) } })
    }

    // --- Mutations (Local-first + Remote Supabase sync when connected) ---

    suspend fun saveTeam(
        existingId: String?,
        name: String,
        shortName: String,
        primaryHex: String,
        secondaryHex: String,
        crestImageKey: String,
        groupCode: String = "A"
    ): Result<Unit> {
        val localRes = localCache.saveTeam(existingId, name, shortName, primaryHex, secondaryHex, crestImageKey, groupCode)
        if (localRes.isFailure) return localRes
        val savedTeam = if (existingId.isNullOrBlank()) {
            localCache.currentState().teams.lastOrNull()
        } else {
            localCache.currentState().teams.find { it.id == existingId }
        }
        if (savedTeam != null) {
            pushIfConnected { client.upsertRow(SupabaseSchemaTables.TEAMS, savedTeam.toSupabaseJson()) }
        }
        return Result.success(Unit)
    }

    suspend fun assignTeamGroup(teamId: String, groupCode: String): Result<Unit> {
        val localRes = localCache.assignTeamGroup(teamId, groupCode)
        if (localRes.isFailure) return localRes
        val cleanGroup = if (groupCode.equals("B", ignoreCase = true)) "B" else "A"
        pushIfConnected {
            client.patchRows(
                table = SupabaseSchemaTables.TEAMS,
                eqFilters = mapOf("id" to teamId),
                payload = JSONObject().put("group_code", cleanGroup)
            )
        }
        return Result.success(Unit)
    }

    suspend fun randomizeTeamGroups(): Result<Unit> {
        val localRes = localCache.randomizeTeamGroups()
        if (localRes.isFailure) return localRes
        val updatedTeams = localCache.currentState().teams
        pushIfConnected {
            client.upsertRows(
                SupabaseSchemaTables.TEAMS,
                JSONArray().apply { updatedTeams.forEach { put(it.toSupabaseJson()) } }
            )
        }
        return Result.success(Unit)
    }

    suspend fun savePlayer(
        existingPlayer: PlayerDoc?,
        name: String,
        teamId: String?,
        starter: Boolean,
        category: String,
        jerseyNumber: Int,
        photoUri: String?
    ): Result<Unit> {
        val localRes = localCache.savePlayer(existingPlayer, name, teamId, starter, category, jerseyNumber, photoUri)
        if (localRes.isFailure) return localRes
        val savedPlayer = if (existingPlayer == null) {
            localCache.currentState().players.lastOrNull()
        } else {
            localCache.currentState().players.find { it.id == existingPlayer.id }
        }
        if (savedPlayer != null) {
            pushIfConnected { client.upsertRow(SupabaseSchemaTables.PLAYERS, savedPlayer.toSupabaseJson()) }
        }
        return Result.success(Unit)
    }

    suspend fun claimPlayerSlot(playerId: String, uid: String): Result<Unit> {
        val localRes = localCache.claimPlayerSlot(playerId, uid)
        if (localRes.isFailure) return localRes
        pushIfConnected {
            client.patchRows(
                table = SupabaseSchemaTables.PLAYERS,
                eqFilters = mapOf("id" to playerId),
                payload = JSONObject().put("claimed_by_uid", uid)
            )
        }
        return Result.success(Unit)
    }

    suspend fun disconnectPlayerSlot(playerId: String): Result<Unit> {
        val localRes = localCache.disconnectPlayerSlot(playerId)
        if (localRes.isFailure) return localRes
        pushIfConnected {
            client.patchRows(
                table = SupabaseSchemaTables.PLAYERS,
                eqFilters = mapOf("id" to playerId),
                payload = JSONObject().put("claimed_by_uid", JSONObject.NULL)
            )
        }
        return Result.success(Unit)
    }

    suspend fun replacePlayerInSlot(
        oldPlayer: PlayerDoc,
        newName: String,
        newCategory: String,
        newPhotoUri: String?,
        newJerseyNumber: Int
    ): Result<Unit> {
        val localRes = localCache.replacePlayerInSlot(oldPlayer, newName, newCategory, newPhotoUri, newJerseyNumber)
        if (localRes.isFailure) return localRes
        val updatedPlayer = localCache.currentState().players.find { it.id == oldPlayer.id }
        pushIfConnected {
            client.patchRows(
                table = SupabaseSchemaTables.EVENTS,
                eqFilters = mapOf("player_id" to oldPlayer.id),
                payload = JSONObject().put("player_id", JSONObject.NULL)
            )
            client.patchRows(
                table = SupabaseSchemaTables.EVENTS,
                eqFilters = mapOf("assist_player_id" to oldPlayer.id),
                payload = JSONObject().put("assist_player_id", JSONObject.NULL)
            )
            if (updatedPlayer != null) {
                client.upsertRow(SupabaseSchemaTables.PLAYERS, updatedPlayer.toSupabaseJson())
            }
        }
        return Result.success(Unit)
    }

    suspend fun createRound(
        number: Int,
        title: String,
        dateLabel: String,
        stage: String = "GROUP",
        turnNumber: Int = 1
    ): Result<String> {
        val localRes = localCache.createRound(number, title, dateLabel, stage, turnNumber)
        if (localRes.isFailure) return localRes
        val createdId = localRes.getOrThrow()
        val round = localCache.currentState().rounds.find { it.id == createdId }
        if (round != null) {
            pushIfConnected { client.upsertRow(SupabaseSchemaTables.ROUNDS, round.toSupabaseJson()) }
        }
        return Result.success(createdId)
    }

    suspend fun updateRoundDate(roundId: String, dateLabel: String): Result<Unit> {
        val localRes = localCache.updateRoundDate(roundId, dateLabel)
        if (localRes.isFailure) return localRes
        val cleanDate = dateLabel.trim().take(80).ifBlank { "Data a definir" }
        pushIfConnected {
            client.patchRows(
                table = SupabaseSchemaTables.ROUNDS,
                eqFilters = mapOf("id" to roundId),
                payload = JSONObject().put("date_label", cleanDate)
            )
        }
        return Result.success(Unit)
    }

    suspend fun addMatch(
        roundId: String,
        homeTeamId: String,
        awayTeamId: String,
        scheduledTime: String,
        playoffSlot: String? = null
    ): Result<Unit> {
        val localRes = localCache.addMatch(roundId, homeTeamId, awayTeamId, scheduledTime, playoffSlot)
        if (localRes.isFailure) return localRes
        val match = localCache.currentState().matches.lastOrNull()
        if (match != null) {
            pushIfConnected { client.upsertRow(SupabaseSchemaTables.MATCHES, match.toSupabaseJson()) }
        }
        return Result.success(Unit)
    }

    suspend fun generateDoubleRoundRobinCalendar(): Result<Unit> {
        val localRes = localCache.generateDoubleRoundRobinCalendar()
        if (localRes.isFailure) return localRes
        val state = localCache.currentState()
        val groupRounds = state.rounds.filter { !it.playoffStage }
        val groupRoundIds = groupRounds.map { it.id }.toSet()
        val groupMatches = state.matches.filter { it.roundId in groupRoundIds }
        pushIfConnected {
            client.deleteRows(
                SupabaseSchemaTables.ROUNDS,
                mapOf("league_id" to LEAGUE_ID, "stage" to "GROUP")
            )
            client.upsertRows(
                SupabaseSchemaTables.ROUNDS,
                JSONArray().apply { groupRounds.forEach { put(it.toSupabaseJson()) } }
            )
            client.upsertRows(
                SupabaseSchemaTables.MATCHES,
                JSONArray().apply { groupMatches.forEach { put(it.toSupabaseJson()) } }
            )
        }
        return Result.success(Unit)
    }

    suspend fun generatePlayoffSemifinals(
        sf1Home: TeamDoc,
        sf1Away: TeamDoc,
        sf2Home: TeamDoc,
        sf2Away: TeamDoc
    ): Result<String> {
        val localRes = localCache.generatePlayoffSemifinals(sf1Home, sf1Away, sf2Home, sf2Away)
        if (localRes.isFailure) return localRes
        val roundId = localRes.getOrThrow()
        val state = localCache.currentState()
        val round = state.rounds.find { it.id == roundId }
        val matches = state.matches.filter { it.roundId == roundId }
        pushIfConnected {
            if (round != null) client.upsertRow(SupabaseSchemaTables.ROUNDS, round.toSupabaseJson())
            client.upsertRows(
                SupabaseSchemaTables.MATCHES,
                JSONArray().apply { matches.forEach { put(it.toSupabaseJson()) } }
            )
        }
        return Result.success(roundId)
    }

    suspend fun generatePlayoffFinal(
        finalHome: TeamDoc,
        finalAway: TeamDoc
    ): Result<String> {
        val localRes = localCache.generatePlayoffFinal(finalHome, finalAway)
        if (localRes.isFailure) return localRes
        val roundId = localRes.getOrThrow()
        val state = localCache.currentState()
        val round = state.rounds.find { it.id == roundId }
        val matches = state.matches.filter { it.roundId == roundId }
        pushIfConnected {
            if (round != null) client.upsertRow(SupabaseSchemaTables.ROUNDS, round.toSupabaseJson())
            client.upsertRows(
                SupabaseSchemaTables.MATCHES,
                JSONArray().apply { matches.forEach { put(it.toSupabaseJson()) } }
            )
        }
        return Result.success(roundId)
    }

    suspend fun addMatchEvent(
        matchId: String,
        teamId: String,
        player: PlayerDoc,
        assistPlayer: PlayerDoc?,
        type: MatchEventType,
        converted: Boolean,
        minuteLabel: String
    ): Result<Unit> {
        val localRes = localCache.addMatchEvent(matchId, teamId, player, assistPlayer, type, converted, minuteLabel)
        if (localRes.isFailure) return localRes
        val ev = localCache.currentState().events.lastOrNull()
        if (ev != null) {
            pushIfConnected { client.upsertRow(SupabaseSchemaTables.EVENTS, ev.toSupabaseJson()) }
        }
        return Result.success(Unit)
    }

    suspend fun removeMatchEvent(eventId: String): Result<Unit> {
        val localRes = localCache.removeMatchEvent(eventId)
        if (localRes.isFailure) return localRes
        pushIfConnected {
            client.deleteRows(SupabaseSchemaTables.EVENTS, mapOf("id" to eventId))
        }
        return Result.success(Unit)
    }

    suspend fun saveMatchDraft(matchId: String): Result<Unit> {
        val localRes = localCache.saveMatchDraft(matchId)
        if (localRes.isFailure) return localRes
        pushIfConnected {
            client.patchRows(
                table = SupabaseSchemaTables.MATCHES,
                eqFilters = mapOf("id" to matchId),
                payload = JSONObject().put("completed", true)
            )
        }
        return Result.success(Unit)
    }

    suspend fun publishRound(round: RoundDoc, matches: List<MatchDoc>): Result<Unit> {
        val localRes = localCache.publishRound(round, matches)
        if (localRes.isFailure) return localRes
        pushIfConnected {
            client.patchRows(
                table = SupabaseSchemaTables.ROUNDS,
                eqFilters = mapOf("id" to round.id),
                payload = JSONObject().put("published", true)
            )
            client.patchRows(
                table = SupabaseSchemaTables.MATCHES,
                eqFilters = mapOf("round_id" to round.id),
                payload = JSONObject().put("completed", true)
            )
        }
        return Result.success(Unit)
    }

    suspend fun updateMasterCode(newCode: String): Result<Unit> {
        val clean = newCode.trim()
        _masterCode.value = clean
        pushIfConnected {
            client.upsertRow(
                SupabaseSchemaTables.CONFIG,
                JSONObject().apply {
                    put("id", LEAGUE_ID)
                    put("league_name", "Kings League Sabadou")
                    put("season_number", localCache.currentState().seasonNumber)
                    put("master_code", clean)
                    put("custom_poster_url", _customPosterUrl.value ?: JSONObject.NULL)
                }
            )
        }
        return Result.success(Unit)
    }

    suspend fun updateCustomPosterUrl(url: String?): Result<Unit> {
        _customPosterUrl.value = url
        pushIfConnected {
            client.upsertRow(
                SupabaseSchemaTables.CONFIG,
                JSONObject().apply {
                    put("id", LEAGUE_ID)
                    put("league_name", "Kings League Sabadou")
                    put("season_number", localCache.currentState().seasonNumber)
                    put("master_code", _masterCode.value ?: "123456")
                    put("custom_poster_url", url ?: JSONObject.NULL)
                }
            )
        }
        return Result.success(Unit)
    }

    suspend fun resetTournamentSeason(currentSeason: Long): Result<Unit> {
        val localRes = localCache.resetTournamentSeason(currentSeason)
        if (localRes.isFailure) return localRes
        val nextSeason = currentSeason + 1L
        pushIfConnected {
            val filter = mapOf("league_id" to LEAGUE_ID)
            client.deleteRows(SupabaseSchemaTables.EVENTS, filter)
            client.deleteRows(SupabaseSchemaTables.MATCHES, filter)
            client.deleteRows(SupabaseSchemaTables.ROUNDS, filter)
            client.patchRows(
                table = SupabaseSchemaTables.PLAYERS,
                eqFilters = filter,
                payload = JSONObject().apply {
                    put("team_id", JSONObject.NULL)
                    put("claimed_by_uid", JSONObject.NULL)
                }
            )
            client.upsertRow(
                SupabaseSchemaTables.CONFIG,
                JSONObject().apply {
                    put("id", LEAGUE_ID)
                    put("league_name", "Kings League Sabadou")
                    put("season_number", nextSeason)
                    put("master_code", _masterCode.value ?: "123456")
                    put("custom_poster_url", _customPosterUrl.value ?: JSONObject.NULL)
                }
            )
        }
        return Result.success(Unit)
    }

    suspend fun persistPickedImage(uri: Uri, prefix: String): String? = withContext(Dispatchers.IO) {
        if (isRemoteConnected() && client.isConfigured()) {
            val uploaded = runCatching {
                val resolver = context.applicationContext.contentResolver
                val mime = resolver.getType(uri)?.takeIf { it.startsWith("image/") } ?: "image/jpeg"
                val ext = if (mime.contains("png", ignoreCase = true)) "png" else "jpg"
                val bytes = resolver.openInputStream(uri)?.use { it.readBytes() }
                    ?: return@runCatching null
                val cleanPrefix = prefix.replace(Regex("[^a-zA-Z0-9_-]"), "_").take(24).ifBlank { "img" }
                val objectPath = "$cleanPrefix/${cleanPrefix}_${UUID.randomUUID()}.$ext"
                client.uploadImage(objectPath, bytes, mime)
            }.getOrNull()
            if (!uploaded.isNullOrBlank()) return@withContext uploaded
        }
        localCache.persistPickedImage(uri, prefix)
    }

    private suspend fun pushIfConnected(block: suspend () -> Unit) {
        if (!isRemoteConnected() || !client.isConfigured()) return
        try {
            block()
        } catch (_: SupabaseTablesMissingException) {
            _syncStatus.value = SupabaseSyncStatus.TABLES_MISSING
            _syncNote.value = "Tabelas kings_* ausentes no Supabase. Execute o script SQL."
        } catch (_: Exception) {
            _syncStatus.value = SupabaseSyncStatus.OFFLINE_FALLBACK
            _syncNote.value = "Alteração salva localmente; toque em Sincronizar quando voltar online."
        }
    }

    // --- JSON Mappers for kings_* PostgreSQL schema ---

    private fun TeamDoc.toSupabaseJson() = JSONObject().apply {
        put("id", id)
        put("league_id", leagueId)
        put("name", name)
        put("short_name", shortName)
        put("primary_color_hex", primaryColorHex)
        put("secondary_color_hex", secondaryColorHex)
        put("crest_image_key", crestImageKey)
        put("group_code", groupCode)
    }

    private fun PlayerDoc.toSupabaseJson() = JSONObject().apply {
        put("id", id)
        put("league_id", leagueId)
        put("name", name)
        put("team_id", teamId ?: JSONObject.NULL)
        put("is_starter", starter)
        put("category", category)
        put("jersey_number", jerseyInt)
        put("photo_uri", photoUri ?: JSONObject.NULL)
        put("claimed_by_uid", claimedByUid ?: JSONObject.NULL)
    }

    private fun RoundDoc.toSupabaseJson() = JSONObject().apply {
        put("id", id)
        put("league_id", leagueId)
        put("round_number", numberInt)
        put("title", title)
        put("date_label", dateLabel)
        put("published", published)
        put("stage", stage)
        put("turn_number", turnInt)
    }

    private fun MatchDoc.toSupabaseJson() = JSONObject().apply {
        put("id", id)
        put("league_id", leagueId)
        put("round_id", roundId)
        put("home_team_id", homeTeamId)
        put("away_team_id", awayTeamId)
        put("scheduled_time", scheduledTime)
        put("completed", completed)
        put("playoff_slot", playoffSlot ?: JSONObject.NULL)
    }

    private fun MatchEventDoc.toSupabaseJson() = JSONObject().apply {
        put("id", id)
        put("league_id", leagueId)
        put("match_id", matchId)
        put("team_id", teamId)
        put("player_id", playerId ?: JSONObject.NULL)
        put("player_name_snapshot", playerNameSnapshot)
        put("assist_player_id", assistPlayerId ?: JSONObject.NULL)
        put("assist_name_snapshot", assistNameSnapshot ?: JSONObject.NULL)
        put("event_type", type)
        put("converted", converted)
        put("minute_label", minuteLabel)
    }

    private fun parseTeams(arr: JSONArray): List<TeamDoc> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        TeamDoc(
            id = o.getString("id"),
            leagueId = o.optString("league_id", LEAGUE_ID),
            name = o.getString("name"),
            shortName = o.getString("short_name"),
            primaryColorHex = o.optString("primary_color_hex", "#132054"),
            secondaryColorHex = o.optString("secondary_color_hex", "#E11D2E"),
            crestImageKey = o.optString("crest_image_key", "drawable:crest_sabadou"),
            groupCode = o.optString("group_code", "A").trim().ifBlank { "A" }
        )
    }

    private fun parsePlayers(arr: JSONArray): List<PlayerDoc> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        PlayerDoc(
            id = o.getString("id"),
            leagueId = o.optString("league_id", LEAGUE_ID),
            name = o.getString("name"),
            teamId = o.optStringOrNull("team_id"),
            starter = o.optBoolean("is_starter", true),
            category = o.optString("category", "Mensalista"),
            jerseyNumber = o.optLong("jersey_number", 10L),
            photoUri = o.optStringOrNull("photo_uri"),
            claimedByUid = o.optStringOrNull("claimed_by_uid")
        )
    }

    private fun parseRounds(arr: JSONArray): List<RoundDoc> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        RoundDoc(
            id = o.getString("id"),
            leagueId = o.optString("league_id", LEAGUE_ID),
            number = o.optLong("round_number", 1L),
            title = o.getString("title")
                .replace(" (Ida)", "")
                .replace(" (Volta)", ""),
            dateLabel = o.optString("date_label", "Data a definir"),
            published = o.optBoolean("published", false),
            stage = o.optString("stage", "GROUP").ifBlank { "GROUP" },
            turnNumber = o.optLong("turn_number", 1L)
        )
    }

    private fun parseMatches(arr: JSONArray): List<MatchDoc> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        MatchDoc(
            id = o.getString("id"),
            leagueId = o.optString("league_id", LEAGUE_ID),
            roundId = o.getString("round_id"),
            homeTeamId = o.getString("home_team_id"),
            awayTeamId = o.getString("away_team_id"),
            scheduledTime = o.optString("scheduled_time", "17:00"),
            completed = o.optBoolean("completed", false),
            playoffSlot = o.optStringOrNull("playoff_slot")
        )
    }

    private fun parseEvents(arr: JSONArray): List<MatchEventDoc> = (0 until arr.length()).map { i ->
        val o = arr.getJSONObject(i)
        MatchEventDoc(
            id = o.getString("id"),
            leagueId = o.optString("league_id", LEAGUE_ID),
            matchId = o.getString("match_id"),
            teamId = o.getString("team_id"),
            playerId = o.optStringOrNull("player_id"),
            playerNameSnapshot = o.optString("player_name_snapshot", ""),
            assistPlayerId = o.optStringOrNull("assist_player_id"),
            assistNameSnapshot = o.optStringOrNull("assist_name_snapshot"),
            type = o.getString("event_type"),
            converted = o.optBoolean("converted", true),
            minuteLabel = o.optString("minute_label", "")
        )
    }

    private fun JSONObject.optStringOrNull(key: String): String? {
        if (!has(key) || isNull(key)) return null
        return optString(key).takeIf { it.isNotBlank() && it != "null" }
    }
}
