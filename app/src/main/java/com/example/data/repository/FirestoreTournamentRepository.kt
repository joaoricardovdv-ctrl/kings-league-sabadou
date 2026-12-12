package com.example.data.repository

import android.content.Context
import android.net.Uri
import com.example.R
import com.example.data.local.MatchEventType
import com.example.data.local.ThemePreference
import com.example.data.remote.LEAGUE_ID
import com.example.data.remote.LeagueConfigDoc
import com.example.data.remote.MatchDoc
import com.example.data.remote.MatchEventDoc
import com.example.data.remote.OperationType
import com.example.data.remote.PlayerDoc
import com.example.data.remote.RoundDoc
import com.example.data.remote.TeamDoc
import com.example.data.remote.UserSessionDoc
import com.example.data.remote.awaitTask
import com.example.data.remote.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.withContext
import java.io.File
import java.io.FileOutputStream
import java.util.UUID

class FirestoreTournamentRepository(
    private val context: Context,
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        context = context.applicationContext,
        db = FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Usuário deve estar autenticado com Google.")

    private fun unwrapFirestoreFlowError(
        error: Throwable,
        op: OperationType,
        path: String,
        expectedUid: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) throw error
        if (auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(firestoreError ?: error, op, path)
        }
    }

    fun observeUserSession(uid: String): Flow<UserSessionDoc?> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(null)
            return@flow
        }
        db.collection("users").document(uid)
            .snapshots()
            .map { snap ->
                if (snap.exists()) snap.toObject(UserSessionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                else null
            }
            .collect { emit(it) }
    }.catch { error ->
        unwrapFirestoreFlowError(error, OperationType.GET, "users/$uid", uid)
        if (auth.currentUser?.uid == uid) throw error
    }

    fun observeTournamentSnapshot(uid: String): Flow<TournamentSnapshot> = flow {
        if (uid.isBlank() || auth.currentUser?.uid != uid) {
            emit(TournamentSnapshot())
            return@flow
        }
        val teamsFlow = db.collection("teams")
            .whereEqualTo("leagueId", LEAGUE_ID)
            .snapshots()
            .map { it.toObjects(TeamDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        val playersFlow = db.collection("players")
            .whereEqualTo("leagueId", LEAGUE_ID)
            .snapshots()
            .map { it.toObjects(PlayerDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        val roundsFlow = db.collection("rounds")
            .whereEqualTo("leagueId", LEAGUE_ID)
            .snapshots()
            .map { it.toObjects(RoundDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        val matchesFlow = db.collection("matches")
            .whereEqualTo("leagueId", LEAGUE_ID)
            .snapshots()
            .map { it.toObjects(MatchDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
        val eventsFlow = db.collection("match_events")
            .whereEqualTo("leagueId", LEAGUE_ID)
            .snapshots()
            .map { it.toObjects(MatchEventDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }

        combine(teamsFlow, playersFlow, roundsFlow, matchesFlow, eventsFlow) { t, p, r, m, e ->
            TournamentCalculator.buildSnapshot(t, p, r, m, e)
        }.collect { emit(it) }
    }.catch { error ->
        unwrapFirestoreFlowError(error, OperationType.LIST, "tournament/$LEAGUE_ID", uid)
        if (auth.currentUser?.uid == uid) throw error
    }

    suspend fun ensureUserDocumentInitialized(): Result<UserSessionDoc> {
        val user = auth.currentUser ?: return Result.failure(IllegalStateException("Não autenticado"))
        val uid = user.uid
        val docRef = db.collection("users").document(uid)
        return try {
            val snap = docRef.get().awaitTask()
            if (snap.exists()) {
                val existing = snap.toObject(UserSessionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                if (existing != null) return Result.success(existing)
            }
            val email = user.email?.take(160) ?: ""
            val displayName = user.displayName?.take(100)?.ifBlank { "Atleta Sabadou" } ?: "Atleta Sabadou"
            val payload = mapOf(
                "userId" to uid,
                "email" to email,
                "displayName" to displayName,
                "role" to "none",
                "themePreference" to ThemePreference.CLUB_CHAMELEON.name,
                "notifyRoundUpdates" to true,
                "notifyPush" to true,
                "notifyEmail" to false,
                "notifyWhatsapp" to true,
                "whatsappPhone" to "",
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).awaitTask()
            val fresh = docRef.get().awaitTask()
                .toObject(UserSessionDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                ?: UserSessionDoc(id = uid, userId = uid, email = email, displayName = displayName)
            Result.success(fresh)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docRef.path)
            Result.failure(e)
        }
    }

    suspend fun ensureSeededInCloud(): Result<Unit> {
        val uid = try {
            requireUserId()
        } catch (e: Exception) {
            return Result.failure(e)
        }
        return try {
            val existingTeams = db.collection("teams")
                .whereEqualTo("leagueId", LEAGUE_ID)
                .limit(1)
                .get()
                .awaitTask()
            if (!existingTeams.isEmpty) {
                return Result.success(Unit)
            }

            val batch = db.batch()
            val teams = TournamentSeedData.teams()
            teams.forEach { t ->
                batch.set(
                    db.collection("teams").document(t.id),
                    mapOf(
                        "leagueId" to LEAGUE_ID,
                        "name" to t.name,
                        "shortName" to t.shortName,
                        "primaryColorHex" to t.primaryColorHex,
                        "secondaryColorHex" to t.secondaryColorHex,
                        "crestImageKey" to t.crestImageKey,
                        "groupCode" to t.groupCode,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val seedPlayers = TournamentSeedData.players()
            seedPlayers.forEach { p ->
                batch.set(
                    db.collection("players").document(p.id),
                    mapOf(
                        "leagueId" to LEAGUE_ID,
                        "name" to p.name,
                        "teamId" to p.teamId,
                        "starter" to p.starter,
                        "category" to p.category,
                        "jerseyNumber" to p.jerseyNumber,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val seedRounds = TournamentSeedData.rounds()
            seedRounds.forEach { r ->
                batch.set(
                    db.collection("rounds").document(r.id),
                    mapOf(
                        "leagueId" to LEAGUE_ID,
                        "number" to r.number,
                        "title" to r.title,
                        "dateLabel" to r.dateLabel,
                        "published" to r.published,
                        "stage" to r.stage,
                        "turnNumber" to r.turnNumber,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }

            val seedMatches = TournamentSeedData.matches()
            seedMatches.forEach { m ->
                val payload = mapOf(
                    "leagueId" to LEAGUE_ID,
                    "roundId" to m.roundId,
                    "homeTeamId" to m.homeTeamId,
                    "awayTeamId" to m.awayTeamId,
                    "scheduledTime" to m.scheduledTime,
                    "completed" to m.completed,
                    "playoffSlot" to m.playoffSlot,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(db.collection("matches").document(m.id), payload)
            }

            val seedEvents = TournamentSeedData.events()
            seedEvents.forEach { ev ->
                val payload = mapOf(
                    "leagueId" to LEAGUE_ID,
                    "matchId" to ev.matchId,
                    "teamId" to ev.teamId,
                    "playerId" to ev.playerId,
                    "playerNameSnapshot" to ev.playerNameSnapshot,
                    "assistPlayerId" to ev.assistPlayerId,
                    "assistNameSnapshot" to ev.assistNameSnapshot,
                    "type" to ev.type,
                    "converted" to ev.converted,
                    "minuteLabel" to ev.minuteLabel,
                    "createdAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                batch.set(db.collection("match_events").document(ev.id), payload)
            }

            // Lock bootstrap window by creating league_config/kings_sabadou last in the same batch
            batch.set(
                db.collection("league_config").document("kings_sabadou"),
                mapOf(
                    "leagueId" to LEAGUE_ID,
                    "masterCode" to "123456",
                    "seasonNumber" to 1L,
                    "ownerUid" to uid,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "seed/$LEAGUE_ID")
            Result.failure(e)
        }
    }

    suspend fun claimPlayerSlot(playerId: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            require(playerId.isNotBlank())
            db.collection("players").document(playerId)
                .update(
                    mapOf(
                        "claimedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitTask()

            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "role" to "player",
                        "playerId" to playerId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "players/$playerId")
            Result.failure(e)
        }
    }

    suspend fun enterDirectorMode(masterCode: String): Result<Unit> {
        return try {
            val uid = requireUserId()
            val cleanCode = masterCode.trim()
            require(cleanCode.length in 4..64) { "Senha inválida." }
            val adminRef = db.collection("admins").document(uid)
            // Clear any stale admin doc first so create rule executes cleanly
            runCatching { adminRef.delete().awaitTask() }
            adminRef.set(
                mapOf(
                    "userId" to uid,
                    "leagueId" to LEAGUE_ID,
                    "masterCode" to cleanCode,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).awaitTask()

            // Verify against league_config.masterCode even for bootstrap owner email
            val configSnap = db.collection("league_config").document("kings_sabadou").get().awaitTask()
            val configuredCode = configSnap.getString("masterCode")
            if (configuredCode != null && configuredCode != cleanCode) {
                runCatching { adminRef.delete().awaitTask() }
                return Result.failure(IllegalArgumentException("Senha Mestra incorreta."))
            }

            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "role" to "director",
                        "playerId" to null,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "admins")
            Result.failure(e)
        }
    }

    suspend fun readLeagueConfigForAdmin(): Result<LeagueConfigDoc?> {
        return try {
            requireUserId()
            val snap = db.collection("league_config").document("kings_sabadou").get().awaitTask()
            val doc = snap.toObject(LeagueConfigDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            Result.success(doc)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, "league_config/kings_sabadou")
            Result.failure(e)
        }
    }

    suspend fun clearActiveRoleOnSignOut(): Result<Unit> {
        return try {
            val uid = requireUserId()
            runCatching { db.collection("admins").document(uid).delete().awaitTask() }
            db.collection("users").document(uid)
                .update(
                    mapOf(
                        "role" to "none",
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users")
            Result.failure(e)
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
    ): Result<Unit> {
        return try {
            requireUserId()
            val cleanName = name.trim().take(60)
            require(cleanName.isNotEmpty()) { "Nome do clube obrigatório." }
            val cleanShort = shortName.trim().uppercase().take(5).ifBlank { cleanName.uppercase().take(3) }
            val cleanGroup = if (groupCode.equals("B", ignoreCase = true)) "B" else "A"
            if (existingId.isNullOrBlank()) {
                val docRef = db.collection("teams").document()
                docRef.set(
                    mapOf(
                        "leagueId" to LEAGUE_ID,
                        "name" to cleanName,
                        "shortName" to cleanShort,
                        "primaryColorHex" to primaryHex,
                        "secondaryColorHex" to secondaryHex,
                        "crestImageKey" to crestImageKey.take(300),
                        "groupCode" to cleanGroup,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitTask()
            } else {
                db.collection("teams").document(existingId)
                    .update(
                        mapOf(
                            "name" to cleanName,
                            "shortName" to cleanShort,
                            "primaryColorHex" to primaryHex,
                            "secondaryColorHex" to secondaryHex,
                            "crestImageKey" to crestImageKey.take(300),
                            "groupCode" to cleanGroup,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitTask()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "teams/${existingId ?: "new"}")
            Result.failure(e)
        }
    }

    suspend fun assignTeamGroup(teamId: String, groupCode: String): Result<Unit> {
        return try {
            requireUserId()
            val cleanGroup = if (groupCode.equals("B", ignoreCase = true)) "B" else "A"
            db.collection("teams").document(teamId)
                .update(
                    mapOf(
                        "groupCode" to cleanGroup,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "teams/$teamId")
            Result.failure(e)
        }
    }

    suspend fun randomizeTeamGroups(teams: List<TeamDoc>): Result<Unit> {
        return try {
            requireUserId()
            require(teams.size >= 2) { "Cadastre ao menos 2 times para sortear os grupos." }
            val shuffled = teams.shuffled()
            val half = (shuffled.size + 1) / 2
            val batch = db.batch()
            shuffled.forEachIndexed { idx, team ->
                val grp = if (idx < half) "A" else "B"
                batch.update(
                    db.collection("teams").document(team.id),
                    mapOf("groupCode" to grp, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.commit().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "teams/randomize")
            Result.failure(e)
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
    ): Result<Unit> {
        return try {
            requireUserId()
            val cleanName = name.trim().take(80)
            require(cleanName.isNotEmpty()) { "Nome obrigatório." }
            val jersey = jerseyNumber.coerceIn(0, 99).toLong()
            if (existingPlayer == null) {
                val docRef = db.collection("players").document()
                val payload = mapOf(
                    "leagueId" to LEAGUE_ID,
                    "name" to cleanName,
                    "teamId" to teamId,
                    "starter" to starter,
                    "category" to category,
                    "jerseyNumber" to jersey,
                    "photoUri" to photoUri?.take(300),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                ).filterValues { it != null }
                docRef.set(payload).awaitTask()
            } else {
                db.collection("players").document(existingPlayer.id)
                    .update(
                        mapOf(
                            "name" to cleanName,
                            "teamId" to teamId,
                            "starter" to starter,
                            "category" to category,
                            "jerseyNumber" to jersey,
                            "photoUri" to photoUri?.take(300),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).awaitTask()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "players/${existingPlayer?.id ?: "new"}")
            Result.failure(e)
        }
    }

    suspend fun disconnectPlayerSlot(playerId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("players").document(playerId)
                .update(
                    mapOf(
                        "claimedByUid" to null,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "players/$playerId")
            Result.failure(e)
        }
    }

    suspend fun replacePlayerInSlot(
        oldPlayer: PlayerDoc,
        newName: String,
        newCategory: String,
        newPhotoUri: String?,
        newJerseyNumber: Int
    ): Result<Unit> {
        return try {
            requireUserId()
            val cleanName = newName.trim().take(80)
            require(cleanName.isNotEmpty())

            // Detach playerId / assistPlayerId from existing match_events so the substitute starts at 0 stats
            val asScorer = db.collection("match_events")
                .whereEqualTo("leagueId", LEAGUE_ID)
                .whereEqualTo("playerId", oldPlayer.id)
                .get().awaitTask()
            val asAssist = db.collection("match_events")
                .whereEqualTo("leagueId", LEAGUE_ID)
                .whereEqualTo("assistPlayerId", oldPlayer.id)
                .get().awaitTask()

            val batch = db.batch()
            asScorer.documents.forEach { doc ->
                batch.update(doc.reference, "playerId", null)
            }
            asAssist.documents.forEach { doc ->
                batch.update(doc.reference, "assistPlayerId", null)
            }
            batch.update(
                db.collection("players").document(oldPlayer.id),
                mapOf(
                    "name" to cleanName,
                    "category" to newCategory,
                    "photoUri" to newPhotoUri?.take(300),
                    "jerseyNumber" to newJerseyNumber.coerceIn(0, 99).toLong(),
                    "claimedByUid" to null,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "players/${oldPlayer.id}")
            Result.failure(e)
        }
    }

    suspend fun createRound(
        number: Int,
        title: String,
        dateLabel: String,
        stage: String = "GROUP",
        turnNumber: Int = 1
    ): Result<String> {
        return try {
            requireUserId()
            val cleanStage = if (stage.equals("PLAYOFF", ignoreCase = true)) "PLAYOFF" else "GROUP"
            val cleanTurn = if (cleanStage == "PLAYOFF") 0L else turnNumber.coerceIn(1, 2).toLong()
            val docRef = db.collection("rounds").document()
            docRef.set(
                mapOf(
                    "leagueId" to LEAGUE_ID,
                    "number" to number.coerceIn(1, 100).toLong(),
                    "title" to title.trim().take(80),
                    "dateLabel" to dateLabel.trim().take(80),
                    "published" to false,
                    "stage" to cleanStage,
                    "turnNumber" to cleanTurn,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitTask()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "rounds")
            Result.failure(e)
        }
    }

    suspend fun updateRoundDate(roundId: String, dateLabel: String): Result<Unit> {
        return try {
            requireUserId()
            val cleanDate = dateLabel.trim().take(80).ifBlank { "Data a definir" }
            db.collection("rounds").document(roundId).update(
                mapOf(
                    "dateLabel" to cleanDate,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rounds/$roundId")
            Result.failure(e)
        }
    }

    suspend fun addMatch(
        roundId: String,
        homeTeamId: String,
        awayTeamId: String,
        scheduledTime: String,
        playoffSlot: String? = null
    ): Result<Unit> {
        return try {
            requireUserId()
            require(homeTeamId != awayTeamId)
            val docRef = db.collection("matches").document()
            val payload = mapOf(
                "leagueId" to LEAGUE_ID,
                "roundId" to roundId,
                "homeTeamId" to homeTeamId,
                "awayTeamId" to awayTeamId,
                "scheduledTime" to scheduledTime.trim().take(20).ifBlank { "17:00" },
                "completed" to false,
                "playoffSlot" to playoffSlot,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "matches")
            Result.failure(e)
        }
    }

    suspend fun generateDoubleRoundRobinCalendar(teams: List<TeamDoc>): Result<Unit> {
        return try {
            requireUserId()
            require(teams.size >= 2) { "Cadastre pelo menos 2 times." }
            val schedule = TournamentCalculator.generateDoubleRoundRobinSchedule(teams, publishedTurn1Count = 0)
            val suffix = UUID.randomUUID().toString().take(5)
            val roundIdMap = schedule.rounds.associate { it.id to "${it.id}_$suffix" }

            // Remove existing GROUP-stage rounds/matches/events before generating clean schedule
            val existingRounds = db.collection("rounds").whereEqualTo("leagueId", LEAGUE_ID).get().awaitTask()
            val groupRoundIds = existingRounds.documents
                .filter { (it.getString("stage") ?: "GROUP") != "PLAYOFF" }
                .map { it.id }
                .toSet()
            val existingMatches = db.collection("matches").whereEqualTo("leagueId", LEAGUE_ID).get().awaitTask()
            val groupMatchIds = existingMatches.documents
                .filter { it.getString("roundId") in groupRoundIds }
                .map { it.id }
                .toSet()
            val existingEvents = db.collection("match_events").whereEqualTo("leagueId", LEAGUE_ID).get().awaitTask()

            val batch = db.batch()
            existingEvents.documents.forEach { doc ->
                if (doc.getString("matchId") in groupMatchIds) batch.delete(doc.reference)
            }
            existingMatches.documents.forEach { doc ->
                if (doc.id in groupMatchIds) batch.delete(doc.reference)
            }
            existingRounds.documents.forEach { doc ->
                if (doc.id in groupRoundIds) batch.delete(doc.reference)
            }

            schedule.rounds.forEach { r ->
                val newId = roundIdMap.getValue(r.id)
                batch.set(
                    db.collection("rounds").document(newId),
                    mapOf(
                        "leagueId" to LEAGUE_ID,
                        "number" to r.number,
                        "title" to r.title,
                        "dateLabel" to r.dateLabel,
                        "published" to false,
                        "stage" to "GROUP",
                        "turnNumber" to r.turnNumber,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            schedule.matches.forEachIndexed { idx, m ->
                val newRoundId = roundIdMap.getValue(m.roundId)
                batch.set(
                    db.collection("matches").document("match_${suffix}_${idx + 1}"),
                    mapOf(
                        "leagueId" to LEAGUE_ID,
                        "roundId" to newRoundId,
                        "homeTeamId" to m.homeTeamId,
                        "awayTeamId" to m.awayTeamId,
                        "scheduledTime" to m.scheduledTime,
                        "completed" to false,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "rounds/schedule")
            Result.failure(e)
        }
    }

    suspend fun generatePlayoffSemifinals(
        nextRoundNumber: Int,
        sf1Home: TeamDoc,
        sf1Away: TeamDoc,
        sf2Home: TeamDoc,
        sf2Away: TeamDoc
    ): Result<String> {
        return try {
            requireUserId()
            val suffix = UUID.randomUUID().toString().take(6)
            val roundId = "round_sf_$suffix"
            val batch = db.batch()
            batch.set(
                db.collection("rounds").document(roundId),
                mapOf(
                    "leagueId" to LEAGUE_ID,
                    "number" to nextRoundNumber.coerceIn(1, 100).toLong(),
                    "title" to "Semifinais · Mata-Mata",
                    "dateLabel" to "Fase Final · Sabadou",
                    "published" to false,
                    "stage" to "PLAYOFF",
                    "turnNumber" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("matches").document("match_sf1_$suffix"),
                mapOf(
                    "leagueId" to LEAGUE_ID,
                    "roundId" to roundId,
                    "homeTeamId" to sf1Home.id,
                    "awayTeamId" to sf1Away.id,
                    "scheduledTime" to "16:30",
                    "completed" to false,
                    "playoffSlot" to "SF1",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("matches").document("match_sf2_$suffix"),
                mapOf(
                    "leagueId" to LEAGUE_ID,
                    "roundId" to roundId,
                    "homeTeamId" to sf2Home.id,
                    "awayTeamId" to sf2Away.id,
                    "scheduledTime" to "17:45",
                    "completed" to false,
                    "playoffSlot" to "SF2",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().awaitTask()
            Result.success(roundId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "rounds/playoffs")
            Result.failure(e)
        }
    }

    suspend fun generatePlayoffFinal(
        nextRoundNumber: Int,
        finalHome: TeamDoc,
        finalAway: TeamDoc
    ): Result<String> {
        return try {
            requireUserId()
            val suffix = UUID.randomUUID().toString().take(6)
            val roundId = "round_final_$suffix"
            val batch = db.batch()
            batch.set(
                db.collection("rounds").document(roundId),
                mapOf(
                    "leagueId" to LEAGUE_ID,
                    "number" to nextRoundNumber.coerceIn(1, 100).toLong(),
                    "title" to "Grande Final · Mata-Mata",
                    "dateLabel" to "Decisão do Título",
                    "published" to false,
                    "stage" to "PLAYOFF",
                    "turnNumber" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.set(
                db.collection("matches").document("match_final_$suffix"),
                mapOf(
                    "leagueId" to LEAGUE_ID,
                    "roundId" to roundId,
                    "homeTeamId" to finalHome.id,
                    "awayTeamId" to finalAway.id,
                    "scheduledTime" to "19:00",
                    "completed" to false,
                    "playoffSlot" to "FINAL",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().awaitTask()
            Result.success(roundId)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "rounds/final")
            Result.failure(e)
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
    ): Result<Unit> {
        return try {
            requireUserId()
            val docRef = db.collection("match_events").document()
            val payload = mapOf(
                "leagueId" to LEAGUE_ID,
                "matchId" to matchId,
                "teamId" to teamId,
                "playerId" to player.id,
                "playerNameSnapshot" to player.name.take(80),
                "assistPlayerId" to assistPlayer?.id,
                "assistNameSnapshot" to assistPlayer?.name?.take(80),
                "type" to type.name,
                "converted" to converted,
                "minuteLabel" to minuteLabel.trim().take(16),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            docRef.set(payload).awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, "match_events")
            Result.failure(e)
        }
    }

    suspend fun removeMatchEvent(eventId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("match_events").document(eventId).delete().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, "match_events/$eventId")
            Result.failure(e)
        }
    }

    suspend fun saveMatchDraft(matchId: String): Result<Unit> {
        return try {
            requireUserId()
            db.collection("matches").document(matchId)
                .update(
                    mapOf(
                        "completed" to true,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "matches/$matchId")
            Result.failure(e)
        }
    }

    suspend fun publishRound(round: RoundDoc, matches: List<MatchDoc>): Result<Unit> {
        return try {
            requireUserId()
            val batch = db.batch()
            matches.forEach { m ->
                batch.update(
                    db.collection("matches").document(m.id),
                    mapOf("completed" to true, "updatedAt" to FieldValue.serverTimestamp())
                )
            }
            batch.update(
                db.collection("rounds").document(round.id),
                mapOf("published" to true, "updatedAt" to FieldValue.serverTimestamp())
            )
            batch.commit().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "rounds/${round.id}")
            Result.failure(e)
        }
    }

    suspend fun updateUserPreferences(
        themePreference: ThemePreference? = null,
        notifyRoundUpdates: Boolean? = null,
        notifyPush: Boolean? = null,
        notifyEmail: Boolean? = null,
        notifyWhatsapp: Boolean? = null,
        whatsappPhone: String? = null
    ): Result<Unit> {
        return try {
            val uid = requireUserId()
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            themePreference?.let { updates["themePreference"] = it.name }
            notifyRoundUpdates?.let { updates["notifyRoundUpdates"] = it }
            notifyPush?.let { updates["notifyPush"] = it }
            notifyEmail?.let { updates["notifyEmail"] = it }
            notifyWhatsapp?.let { updates["notifyWhatsapp"] = it }
            whatsappPhone?.let { updates["whatsappPhone"] = it.take(20) }
            db.collection("users").document(uid).update(updates).awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users")
            Result.failure(e)
        }
    }

    suspend fun updateMasterCode(newMasterCode: String): Result<Unit> {
        return try {
            requireUserId()
            val clean = newMasterCode.trim()
            require(clean.length in 4..64)
            db.collection("league_config").document("kings_sabadou")
                .update(
                    mapOf(
                        "masterCode" to clean,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "league_config/kings_sabadou")
            Result.failure(e)
        }
    }

    suspend fun updateCustomPosterKey(key: String?): Result<Unit> {
        return try {
            requireUserId()
            db.collection("league_config").document("kings_sabadou")
                .update(
                    mapOf(
                        "customPosterKey" to key?.take(300),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "league_config/kings_sabadou")
            Result.failure(e)
        }
    }

    suspend fun resetTournamentSeason(currentSeason: Long): Result<Unit> {
        return try {
            requireUserId()
            val events = db.collection("match_events").whereEqualTo("leagueId", LEAGUE_ID).get().awaitTask()
            val matches = db.collection("matches").whereEqualTo("leagueId", LEAGUE_ID).get().awaitTask()
            val rounds = db.collection("rounds").whereEqualTo("leagueId", LEAGUE_ID).get().awaitTask()
            val players = db.collection("players").whereEqualTo("leagueId", LEAGUE_ID).get().awaitTask()

            val batch = db.batch()
            events.documents.forEach { batch.delete(it.reference) }
            matches.documents.forEach { batch.delete(it.reference) }
            rounds.documents.forEach { batch.delete(it.reference) }
            players.documents.forEach {
                batch.update(
                    it.reference,
                    mapOf(
                        "teamId" to null,
                        "claimedByUid" to null,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.update(
                db.collection("league_config").document("kings_sabadou"),
                mapOf(
                    "seasonNumber" to (currentSeason + 1L),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
            batch.commit().awaitTask()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "reset/$LEAGUE_ID")
            Result.failure(e)
        }
    }

    suspend fun persistPickedImage(uri: Uri, prefix: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val uploadsDir = File(context.filesDir, "uploads").apply { mkdirs() }
            val destFile = File(uploadsDir, "${prefix}_${UUID.randomUUID()}.jpg")
            context.contentResolver.openInputStream(uri)?.use { input ->
                FileOutputStream(destFile).use { output ->
                    input.copyTo(output)
                }
            }
            destFile.toURI().toString()
        }.getOrNull()
    }
}
