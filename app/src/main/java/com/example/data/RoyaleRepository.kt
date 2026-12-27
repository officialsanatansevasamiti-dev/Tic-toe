package com.example.data

import android.content.Context
import com.example.R
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.FirebaseUser
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class RoyaleRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun currentUser(): FirebaseUser =
        auth.currentUser
            ?: throw IllegalStateException("Please sign in with Google to continue.")

    private fun generateCode(length: Int): String {
        val alphabet = "ABCDEFGHJKLMNPQRSTUVWXYZ23456789"
        return (1..length).map { alphabet[Random.nextInt(alphabet.length)] }.joinToString("")
    }

    private fun sortedPairId(a: String, b: String): String =
        if (a < b) "${a}_${b}" else "${b}_${a}"

    private fun sanitizeUsername(raw: String): String =
        raw.replace(Regex("[^a-zA-Z0-9_\\- ]"), "").trim().take(24).ifBlank { "RoyalePlayer" }

    // --- 1. USER INIT & PROFILE ---
    suspend fun ensureUserInitialized(user: FirebaseUser): Result<PlayerProfile> = try {
        val uid = user.uid
        val privateRef = db.collection("users").document(uid)
        val profileRef = db.collection("profiles").document(uid)

        val existingProfile = profileRef.get().await()
        if (!existingProfile.exists()) {
            val baseName = sanitizeUsername(user.displayName ?: "Player")
            val code = "DG${generateCode(5)}"
            val profilePayload = mapOf(
                "ownerId" to uid,
                "username" to baseName,
                "usernameLower" to baseName.lowercase(),
                "playerCode" to code,
                "photoUrl" to user.photoUrl?.toString(),
                "totalMatches" to 0L,
                "wins" to 0L,
                "losses" to 0L,
                "draws" to 0L,
                "winStreak" to 0L,
                "points" to 0L,
                "level" to 1L,
                "favoriteThemeId" to BuiltInThemes.defaultTheme.id,
                "profileVisibility" to "public",
                "statusState" to "online",
                "lastActiveAt" to FieldValue.serverTimestamp(),
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            profileRef.set(profilePayload).await()
        } else {
            profileRef.update(
                mapOf(
                    "statusState" to "online",
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        val existingPrivate = privateRef.get().await()
        if (!existingPrivate.exists()) {
            val privPayload = mapOf(
                "userId" to uid,
                "email" to user.email,
                "appearanceMode" to "DARK",
                "soundEnabled" to true,
                "hapticsEnabled" to true,
                "muteChatByDefault" to false,
                "notificationsEnabled" to true,
                "profileVisibility" to "public",
                "activeThemeId" to BuiltInThemes.defaultTheme.id,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }
            privateRef.set(privPayload).await()
        }

        val loaded = profileRef.get().await()
            .toObject(PlayerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: PlayerProfile(ownerId = uid, username = sanitizeUsername(user.displayName ?: "Player"))
        Result.success(loaded)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "profiles/${user.uid}")
        Result.failure(e)
    }

    fun observeMyProfile(uid: String): Flow<PlayerProfile?> =
        db.collection("profiles").document(uid)
            .snapshots()
            .map { it.toObject(PlayerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                logIfStillSignedIn(error, uid, OperationType.GET, "profiles/$uid")
                throw error
            }

    fun observeMySettings(uid: String): Flow<UserPrivateSettings?> =
        db.collection("users").document(uid)
            .snapshots()
            .map { it.toObject(UserPrivateSettings::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                logIfStillSignedIn(error, uid, OperationType.GET, "users/$uid")
                throw error
            }

    suspend fun checkUsernameAvailable(username: String, myUid: String): Result<Boolean> = try {
        val lower = sanitizeUsername(username).lowercase()
        if (lower.length < 2) return Result.failure(IllegalArgumentException("Username must be at least 2 characters."))
        val snap = db.collection("profiles")
            .whereEqualTo("profileVisibility", "public")
            .whereEqualTo("usernameLower", lower)
            .get()
            .await()
        val takenByOther = snap.documents.any { it.id != myUid }
        Result.success(!takenByOther)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "profiles")
        Result.failure(e)
    }

    suspend fun updateProfile(
        username: String,
        visibility: String,
        favoriteThemeId: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        return try {
            val realUid = requireUserId()
            val cleanName = sanitizeUsername(username)
            require(cleanName.length in 2..28) { "Username must be 2 to 28 characters." }
            val safeVis = if (visibility == "private") "private" else "public"
            val payload = mutableMapOf<String, Any>(
                "username" to cleanName,
                "usernameLower" to cleanName.lowercase(),
                "profileVisibility" to safeVis,
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (!favoriteThemeId.isNullOrBlank()) {
                payload["favoriteThemeId"] = favoriteThemeId.take(128)
            }
            db.collection("profiles").document(realUid).update(payload).await()
            db.collection("users").document(realUid).update(
                mapOf(
                    "profileVisibility" to safeVis,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "profiles/$uid")
            Result.failure(e)
        }
    }

    suspend fun updateSettings(
        appearanceMode: String? = null,
        soundEnabled: Boolean? = null,
        hapticsEnabled: Boolean? = null,
        muteChatByDefault: Boolean? = null,
        notificationsEnabled: Boolean? = null,
        activeThemeId: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        return try {
            val realUid = requireUserId()
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            appearanceMode?.let { updates["appearanceMode"] = if (it == "LIGHT") "LIGHT" else "DARK" }
            soundEnabled?.let { updates["soundEnabled"] = it }
            hapticsEnabled?.let { updates["hapticsEnabled"] = it }
            muteChatByDefault?.let { updates["muteChatByDefault"] = it }
            notificationsEnabled?.let { updates["notificationsEnabled"] = it }
            activeThemeId?.let { updates["activeThemeId"] = it.take(128) }
            db.collection("users").document(realUid).update(updates).await()
            activeThemeId?.let {
                db.collection("profiles").document(realUid).update(
                    mapOf("favoriteThemeId" to it.take(128), "updatedAt" to FieldValue.serverTimestamp())
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "users/$uid")
            Result.failure(e)
        }
    }

    suspend fun setOnlineStatus(statusState: String): Result<Unit> = try {
        val uid = requireUserId()
        val safe = if (statusState in listOf("online", "playing", "offline")) statusState else "online"
        db.collection("profiles").document(uid).update(
            mapOf(
                "statusState" to safe,
                "lastActiveAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        Result.failure(e)
    }

    // --- 2. MATCHES & STATS ---
    fun observeMyMatches(uid: String): Flow<List<MatchRecord>> =
        db.collection("matches")
            .whereEqualTo("userId", uid)
            .limit(40)
            .snapshots()
            .map { snap ->
                snap.toObjects(MatchRecord::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logIfStillSignedIn(error, uid, OperationType.LIST, "matches")
                throw error
            }

    suspend fun recordMatchResult(
        opponentName: String,
        opponentUid: String? = null,
        mode: GameMode,
        playType: PlayType,
        difficulty: AiDifficulty? = null,
        result: MatchResult,
        playerSymbol: String,
        movesCount: Int,
        roomId: String? = null
    ): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        return try {
            val realUid = requireUserId()
            val pointsDelta = when (result) {
                MatchResult.WIN -> when (playType) {
                    PlayType.COMPUTER -> difficulty?.pointsOnWin ?: 18
                    PlayType.ONLINE -> 30
                    PlayType.LOCAL -> 5
                }
                MatchResult.DRAW -> 6
                MatchResult.LOSS -> if (playType == PlayType.ONLINE) -10 else 0
            }

            val matchPayload = mapOf(
                "userId" to realUid,
                "opponentName" to opponentName.take(40).ifBlank { "Opponent" },
                "opponentUid" to opponentUid?.take(128),
                "mode" to mode.name,
                "playType" to playType.name,
                "difficulty" to difficulty?.name,
                "result" to result.name,
                "playerSymbol" to if (playerSymbol == "O") "O" else "X",
                "movesCount" to movesCount.coerceIn(0, 81).toLong(),
                "pointsDelta" to pointsDelta.toLong(),
                "roomId" to roomId?.take(128),
                "createdAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null }

            db.collection("matches").document().set(matchPayload).await()

            // Bounded single-match stat update via transaction
            val profileRef = db.collection("profiles").document(realUid)
            db.runTransaction { tx ->
                val snap = tx.get(profileRef)
                val total = (snap.getLong("totalMatches") ?: 0L) + 1L
                val wins = (snap.getLong("wins") ?: 0L) + if (result == MatchResult.WIN) 1L else 0L
                val losses = (snap.getLong("losses") ?: 0L) + if (result == MatchResult.LOSS) 1L else 0L
                val draws = (snap.getLong("draws") ?: 0L) + if (result == MatchResult.DRAW) 1L else 0L
                val streak = if (result == MatchResult.WIN) (snap.getLong("winStreak") ?: 0L) + 1L else 0L
                val oldPts = snap.getLong("points") ?: 0L
                val newPts = (oldPts + pointsDelta.toLong()).coerceAtLeast(0L)
                val oldLvl = snap.getLong("level") ?: 1L
                val targetLvl = (1L + newPts / 120L).coerceAtMost(oldLvl + 1L)
                tx.update(
                    profileRef,
                    mapOf(
                        "totalMatches" to total,
                        "wins" to wins,
                        "losses" to losses,
                        "draws" to draws,
                        "winStreak" to streak,
                        "points" to newPts,
                        "level" to targetLvl,
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, "matches/$uid")
            Result.failure(e)
        }
    }

    /**
     * Grants a bounded bonus reward (e.g., 2x Victory Reward ad or +50 DG Snakes install reward).
     * Strictly enforced by Firestore security rules (<= +60 points per transaction).
     */
    suspend fun grantBonusPoints(amount: Long): Result<Long> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        val safeAmount = amount.coerceIn(1L, 60L)
        return try {
            val realUid = requireUserId()
            val profileRef = db.collection("profiles").document(realUid)
            var updatedPoints = 0L
            db.runTransaction { tx ->
                val snap = tx.get(profileRef)
                val oldPts = snap.getLong("points") ?: 0L
                val newPts = oldPts + safeAmount
                val oldLvl = snap.getLong("level") ?: 1L
                val targetLvl = (1L + newPts / 120L).coerceAtMost(oldLvl + 1L)
                updatedPoints = newPts
                tx.update(
                    profileRef,
                    mapOf(
                        "points" to newPts,
                        "level" to targetLvl,
                        "lastActiveAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }.await()
            Result.success(updatedPoints)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "profiles/$uid")
            Result.failure(e)
        }
    }

    // --- 3. LEADERBOARD & USER SEARCH ---
    fun observePublicLeaderboard(uid: String): Flow<List<PlayerProfile>> =
        db.collection("profiles")
            .whereEqualTo("profileVisibility", "public")
            .limit(100)
            .snapshots()
            .map { snap ->
                snap.toObjects(PlayerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedWith(compareByDescending<PlayerProfile> { it.points }.thenByDescending { it.wins })
            }
            .catch { error ->
                logIfStillSignedIn(error, uid, OperationType.LIST, "profiles")
                throw error
            }

    suspend fun searchPublicPlayers(query: String): Result<List<PlayerProfile>> = try {
        val uid = requireUserId()
        val q = query.trim().lowercase()
        val snap = db.collection("profiles")
            .whereEqualTo("profileVisibility", "public")
            .limit(100)
            .get()
            .await()
        val all = snap.toObjects(PlayerProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            .filter { it.ownerId != uid }
        val filtered = if (q.isEmpty()) all else all.filter {
            it.usernameLower.contains(q) || it.playerCode.lowercase().contains(q)
        }
        Result.success(filtered)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "profiles")
        Result.failure(e)
    }

    // --- 4. FRIENDS & BLOCKING ---
    fun observeFriendRequests(uid: String): Flow<List<FriendRequest>> =
        db.collection("friend_requests")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(FriendRequest::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .catch { error ->
                logIfStillSignedIn(error, uid, OperationType.LIST, "friend_requests")
                throw error
            }

    fun observeFriends(uid: String): Flow<List<Friendship>> =
        db.collection("friends")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(Friendship::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logIfStillSignedIn(error, uid, OperationType.LIST, "friends")
                throw error
            }

    fun observeBlockedUsers(uid: String): Flow<List<BlockedUser>> =
        db.collection("blocked_users").document(uid).collection("list")
            .snapshots()
            .map { snap ->
                snap.toObjects(BlockedUser::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            }
            .catch { error ->
                logIfStillSignedIn(error, uid, OperationType.LIST, "blocked_users/$uid/list")
                throw error
            }

    suspend fun sendFriendRequest(target: PlayerProfile, myUsername: String): Result<Unit> = try {
        val uid = requireUserId()
        require(target.ownerId != uid) { "You cannot add yourself as a friend." }
        val reqId = sortedPairId(uid, target.ownerId)
        val payload = mapOf(
            "fromUid" to uid,
            "toUid" to target.ownerId,
            "fromUsername" to sanitizeUsername(myUsername),
            "toUsername" to sanitizeUsername(target.username),
            "memberUids" to listOf(uid, target.ownerId).sorted(),
            "status" to "pending",
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        db.collection("friend_requests").document(reqId).set(payload).await()
        sendNotification(
            toUid = target.ownerId,
            senderName = myUsername,
            type = "FRIEND_REQUEST",
            title = "New Friend Request",
            body = "$myUsername wants to connect on DG Tic Tac Toe Royale."
        )
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "friend_requests")
        Result.failure(e)
    }

    suspend fun respondFriendRequest(request: FriendRequest, accept: Boolean): Result<Unit> = try {
        val uid = requireUserId()
        require(request.toUid == uid) { "Only the recipient can respond." }
        val reqRef = db.collection("friend_requests").document(request.id)
        reqRef.update(
            mapOf(
                "status" to if (accept) "accepted" else "rejected",
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        if (accept) {
            val pairId = sortedPairId(request.fromUid, request.toUid)
            val aFirst = request.fromUid < request.toUid
            val friendshipPayload = mapOf(
                "memberUids" to listOf(request.fromUid, request.toUid).sorted(),
                "userA" to if (aFirst) request.fromUid else request.toUid,
                "userB" to if (aFirst) request.toUid else request.fromUid,
                "nameA" to if (aFirst) sanitizeUsername(request.fromUsername) else sanitizeUsername(request.toUsername),
                "nameB" to if (aFirst) sanitizeUsername(request.toUsername) else sanitizeUsername(request.fromUsername),
                "createdAt" to FieldValue.serverTimestamp()
            )
            db.collection("friends").document(pairId).set(friendshipPayload).await()
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "friend_requests/${request.id}")
        Result.failure(e)
    }

    suspend fun removeFriend(friendshipId: String): Result<Unit> = try {
        requireUserId()
        db.collection("friends").document(friendshipId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "friends/$friendshipId")
        Result.failure(e)
    }

    suspend fun blockUser(blockedUid: String, blockedUsername: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("blocked_users").document(uid).collection("list").document(blockedUid)
            .set(
                mapOf(
                    "blockedUid" to blockedUid,
                    "blockedUsername" to sanitizeUsername(blockedUsername),
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.WRITE, "blocked_users/$blockedUid")
        Result.failure(e)
    }

    suspend fun unblockUser(blockedUid: String): Result<Unit> = try {
        val uid = requireUserId()
        db.collection("blocked_users").document(uid).collection("list").document(blockedUid).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "blocked_users/$blockedUid")
        Result.failure(e)
    }

    suspend fun reportPlayer(reportedUid: String, reason: String, roomId: String? = null): Result<Unit> = try {
        val uid = requireUserId()
        val cleanReason = reason.trim().take(400)
        require(cleanReason.length >= 3) { "Please provide a brief reason." }
        val payload = mapOf(
            "reporterUid" to uid,
            "reportedUid" to reportedUid.take(128),
            "roomId" to roomId?.take(128),
            "reason" to cleanReason,
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        db.collection("reports").document().set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "reports")
        Result.failure(e)
    }

    // --- 5. ONLINE MULTIPLAYER ROOMS ---
    fun observeRoom(roomId: String, uid: String): Flow<GameRoom?> =
        db.collection("game_rooms").document(roomId)
            .snapshots()
            .map { it.toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .catch { error ->
                logIfStillSignedIn(error, uid, OperationType.GET, "game_rooms/$roomId")
                throw error
            }

    fun observePublicWaitingRooms(uid: String): Flow<List<GameRoom>> =
        db.collection("game_rooms")
            .whereEqualTo("status", "waiting")
            .whereEqualTo("visibility", "public")
            .limit(20)
            .snapshots()
            .map { snap ->
                snap.toObjects(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logIfStillSignedIn(error, uid, OperationType.LIST, "game_rooms")
                throw error
            }

    fun observeMyActiveRooms(uid: String): Flow<List<GameRoom>> =
        db.collection("game_rooms")
            .whereArrayContains("memberUids", uid)
            .limit(15)
            .snapshots()
            .map { snap ->
                snap.toObjects(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .filter { it.status == "waiting" || it.status == "playing" }
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .catch { error ->
                logIfStillSignedIn(error, uid, OperationType.LIST, "game_rooms")
                throw error
            }

    suspend fun createRoom(
        mode: GameMode,
        hostName: String,
        visibility: String
    ): Result<GameRoom> = try {
        val uid = requireUserId()
        val roomCode = generateCode(6)
        val docRef = db.collection("game_rooms").document()
        val board = GameEngine.emptyBoard(mode)
        val safeVis = if (visibility == "private") "private" else "public"
        val payload = mutableMapOf<String, Any>(
            "roomCode" to roomCode,
            "mode" to mode.name,
            "hostUid" to uid,
            "hostName" to sanitizeUsername(hostName),
            "memberUids" to listOf(uid),
            "visibility" to safeVis,
            "status" to "waiting",
            "board" to board,
            "turn" to "X",
            "winner" to "",
            "winningLine" to emptyList<Long>(),
            "moveCount" to 0L,
            "rematchBy" to emptyList<String>(),
            "lastActiveAt" to FieldValue.serverTimestamp(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        if (mode == GameMode.ULTIMATE) {
            payload["macroBoard"] = GameEngine.emptyMacroBoard()
            payload["activeSubBoard"] = -1L
        }
        docRef.set(payload).await()
        val created = docRef.get().await()
            .toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: GameRoom(id = docRef.id, roomCode = roomCode, mode = mode.name, hostUid = uid, hostName = hostName)
        Result.success(created)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "game_rooms")
        Result.failure(e)
    }

    suspend fun joinRoomByCode(code: String, guestName: String): Result<GameRoom> = try {
        val uid = requireUserId()
        val normalized = code.trim().uppercase()
        require(normalized.length == 6) { "Enter a valid 6-character room code." }
        val snap = db.collection("game_rooms")
            .whereEqualTo("status", "waiting")
            .whereEqualTo("roomCode", normalized)
            .limit(5)
            .get()
            .await()
        val doc = snap.documents.firstOrNull()
            ?: return Result.failure(IllegalStateException("No open room found for code $normalized."))
        joinRoom(doc.id, guestName)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "game_rooms")
        Result.failure(e)
    }

    suspend fun findOrCreateQuickMatch(mode: GameMode, myName: String): Result<GameRoom> = try {
        val uid = requireUserId()
        val snap = db.collection("game_rooms")
            .whereEqualTo("status", "waiting")
            .whereEqualTo("visibility", "public")
            .limit(20)
            .get()
            .await()
        val open = snap.documents
            .mapNotNull { it.toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
            .firstOrNull { it.hostUid != uid && it.mode == mode.name }
        if (open != null) {
            joinRoom(open.id, myName)
        } else {
            createRoom(mode, myName, "public")
        }
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.LIST, "game_rooms")
        Result.failure(e)
    }

    suspend fun joinRoom(roomId: String, guestName: String): Result<GameRoom> = try {
        val uid = requireUserId()
        val ref = db.collection("game_rooms").document(roomId)
        db.runTransaction { tx ->
            val snap = tx.get(ref)
            val status = snap.getString("status") ?: ""
            val hostUid = snap.getString("hostUid") ?: ""
            if (status != "waiting") throw IllegalStateException("Room is no longer available.")
            if (hostUid == uid) return@runTransaction
            tx.update(
                ref,
                mapOf(
                    "guestUid" to uid,
                    "guestName" to sanitizeUsername(guestName),
                    "memberUids" to listOf(hostUid, uid),
                    "status" to "playing",
                    "lastActiveAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            )
        }.await()
        val room = ref.get().await()
            .toObject(GameRoom::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
            ?: throw IllegalStateException("Room not found after joining.")
        Result.success(room)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "game_rooms/$roomId")
        Result.failure(e)
    }

    suspend fun submitOnlineMove(room: GameRoom, cellIndex: Int): Result<GameRoom> = try {
        val uid = requireUserId()
        val mode = GameMode.fromRaw(room.mode)
        val mySymbol = room.mySymbol(uid)
        val ref = db.collection("game_rooms").document(room.id)
        val updatedMoveNum = (room.moveCount + 1L)

        var newBoard: List<String> = room.board
        var newMacro: List<String> = room.macroBoard ?: GameEngine.emptyMacroBoard()
        var newActiveSub = (room.activeSubBoard ?: -1L).toInt()
        var winner = ""
        var winLine: List<Long> = emptyList()
        var nextStatus = "playing"

        db.runTransaction { tx ->
            val snap = tx.get(ref)
            val currentStatus = snap.getString("status") ?: ""
            val currentTurn = snap.getString("turn") ?: "X"
            val hostUid = snap.getString("hostUid") ?: ""
            val guestUid = snap.getString("guestUid") ?: ""
            val expectedPlayer = if (currentTurn == "X") hostUid else guestUid
            if (currentStatus != "playing") throw IllegalStateException("Match is not active.")
            if (expectedPlayer != uid) throw IllegalStateException("It's your opponent's turn.")

            val rawBoard = (snap.get("board") as? List<*>)?.map { it as? String ?: "" }
                ?: GameEngine.emptyBoard(mode)
            val rawMacro = (snap.get("macroBoard") as? List<*>)?.map { it as? String ?: "" }
                ?: GameEngine.emptyMacroBoard()
            val rawActiveSub = (snap.getLong("activeSubBoard") ?: -1L).toInt()

            if (!GameEngine.isMoveValid(mode, rawBoard, rawMacro, rawActiveSub, cellIndex)) {
                throw IllegalStateException("Invalid move.")
            }

            val outcome = GameEngine.applyMove(mode, rawBoard, rawMacro, rawActiveSub, cellIndex, mySymbol)
            newBoard = outcome.board
            newMacro = outcome.macroBoard
            newActiveSub = outcome.activeSubBoard
            winner = outcome.evaluation.winner
            winLine = outcome.evaluation.winningLine.map { it.toLong() }
            nextStatus = if (winner.isNotEmpty()) "finished" else "playing"
            val moveCount = (snap.getLong("moveCount") ?: 0L) + 1L
            val nextTurn = if (currentTurn == "X") "O" else "X"

            val updates = mutableMapOf<String, Any>(
                "board" to newBoard,
                "turn" to nextTurn,
                "winner" to winner,
                "winningLine" to winLine,
                "moveCount" to moveCount,
                "lastMoveBy" to uid,
                "status" to nextStatus,
                "lastActiveAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            if (mode == GameMode.ULTIMATE) {
                updates["macroBoard"] = newMacro
                updates["activeSubBoard"] = newActiveSub.toLong()
            }
            tx.update(ref, updates)
        }.await()

        // Append move history record
        if (room.memberUids.size == 2) {
            ref.collection("moves").document().set(
                mapOf(
                    "roomId" to room.id,
                    "playerUid" to uid,
                    "symbol" to mySymbol,
                    "cellIndex" to cellIndex.toLong(),
                    "moveNumber" to updatedMoveNum,
                    "memberUids" to room.memberUids,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
        }

        Result.success(
            room.copy(
                board = newBoard,
                macroBoard = if (mode == GameMode.ULTIMATE) newMacro else null,
                activeSubBoard = if (mode == GameMode.ULTIMATE) newActiveSub.toLong() else null,
                winner = winner,
                winningLine = winLine,
                status = nextStatus
            )
        )
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "game_rooms/${room.id}")
        Result.failure(e)
    }

    suspend fun abandonRoom(room: GameRoom): Result<Unit> = try {
        val uid = requireUserId()
        val winnerSymbol = if (room.status == "playing") {
            if (room.hostUid == uid) "O" else "X"
        } else ""
        db.collection("game_rooms").document(room.id).update(
            mapOf(
                "status" to "abandoned",
                "winner" to winnerSymbol,
                "lastActiveAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "game_rooms/${room.id}")
        Result.failure(e)
    }

    suspend fun requestRematch(room: GameRoom, myName: String): Result<Unit> = try {
        val uid = requireUserId()
        val next = (room.rematchBy + uid).distinct().take(2)
        db.collection("game_rooms").document(room.id).update(
            mapOf(
                "rematchBy" to next,
                "lastActiveAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        room.opponentUidFor(uid)?.let { oppUid ->
            sendNotification(
                toUid = oppUid,
                senderName = myName,
                type = "REMATCH",
                title = "Rematch Request",
                body = "$myName requested a rematch in room ${room.roomCode}.",
                roomId = room.id,
                roomCode = room.roomCode
            )
        }
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "game_rooms/${room.id}")
        Result.failure(e)
    }

    suspend fun inviteFriendToRoom(
        friendUid: String,
        senderName: String,
        room: GameRoom
    ): Result<Unit> = sendNotification(
        toUid = friendUid,
        senderName = senderName,
        type = "GAME_INVITE",
        title = "Match Invitation",
        body = "$senderName invited you to ${GameMode.fromRaw(room.mode).label} (Code: ${room.roomCode}).",
        roomId = room.id,
        roomCode = room.roomCode
    )

    // --- 6. REAL-TIME MATCH CHAT ---
    fun observeRoomChat(roomId: String, uid: String): Flow<List<ChatMessage>> =
        db.collection("chat_messages").document(roomId).collection("messages")
            .whereArrayContains("memberUids", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedBy { it.createdAt?.seconds ?: Long.MAX_VALUE }
            }
            .catch { error ->
                logIfStillSignedIn(error, uid, OperationType.LIST, "chat_messages/$roomId/messages")
                throw error
            }

    suspend fun sendChatMessage(
        room: GameRoom,
        senderName: String,
        text: String,
        messageType: String = "text"
    ): Result<Unit> = try {
        val uid = requireUserId()
        val clean = text.trim().take(300)
        require(clean.isNotEmpty()) { "Message cannot be empty." }
        val safeType = if (messageType in listOf("text", "quick", "emoji")) messageType else "text"
        val docRef = db.collection("chat_messages").document(room.id).collection("messages").document()
        val payload = mapOf(
            "roomId" to room.id,
            "senderUid" to uid,
            "senderName" to sanitizeUsername(senderName),
            "text" to clean,
            "messageType" to safeType,
            "deliveryStatus" to "delivered",
            "memberUids" to room.memberUids,
            "createdAt" to FieldValue.serverTimestamp()
        )
        docRef.set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "chat_messages/${room.id}/messages")
        Result.failure(e)
    }

    // --- 7. SAVED THEMES & COMMUNITY GALLERY ---
    fun observeSavedThemes(uid: String): Flow<List<SavedTheme>> =
        db.collection("themes")
            .whereEqualTo("userId", uid)
            .snapshots()
            .map { snap ->
                snap.toObjects(SavedTheme::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.updatedAt?.seconds ?: 0L }
            }
            .catch { error ->
                logIfStillSignedIn(error, uid, OperationType.LIST, "themes")
                throw error
            }

    fun observeCommunityThemes(uid: String): Flow<List<SharedTheme>> =
        db.collection("shared_themes")
            .whereEqualTo("visibility", "public")
            .limit(60)
            .snapshots()
            .map { snap ->
                snap.toObjects(SharedTheme::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.likesCount }
            }
            .catch { error ->
                logIfStillSignedIn(error, uid, OperationType.LIST, "shared_themes")
                throw error
            }

    suspend fun saveTheme(
        name: String,
        description: String,
        prompt: String,
        source: String,
        config: ThemeConfig
    ): Result<String> = try {
        val uid = requireUserId()
        val ref = db.collection("themes").document()
        val safeSource = if (source in listOf("builtin", "gemini", "custom", "community")) source else "custom"
        val payload = mapOf(
            "userId" to uid,
            "name" to name.trim().take(50).ifBlank { "Custom Theme" },
            "description" to description.trim().take(220),
            "prompt" to prompt.trim().take(400),
            "source" to safeSource,
            "config" to config.toMap(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        ref.set(payload).await()
        Result.success(ref.id)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "themes")
        Result.failure(e)
    }

    suspend fun renameTheme(themeId: String, newName: String): Result<Unit> = try {
        requireUserId()
        val clean = newName.trim().take(50)
        require(clean.isNotEmpty()) { "Theme name cannot be empty." }
        db.collection("themes").document(themeId).update(
            mapOf("name" to clean, "updatedAt" to FieldValue.serverTimestamp())
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "themes/$themeId")
        Result.failure(e)
    }

    suspend fun deleteTheme(themeId: String): Result<Unit> = try {
        requireUserId()
        db.collection("themes").document(themeId).delete().await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "themes/$themeId")
        Result.failure(e)
    }

    suspend fun shareThemeToCommunity(theme: SavedTheme, authorName: String): Result<String> = try {
        val uid = requireUserId()
        val shareCode = "TH${generateCode(6)}"
        val ref = db.collection("shared_themes").document()
        val payload = mapOf(
            "authorUid" to uid,
            "authorName" to sanitizeUsername(authorName),
            "name" to theme.name.trim().take(50).ifBlank { "Shared Theme" },
            "description" to theme.description.trim().take(220),
            "shareCode" to shareCode,
            "visibility" to "public",
            "likesCount" to 0L,
            "config" to theme.config.toMap(),
            "createdAt" to FieldValue.serverTimestamp(),
            "updatedAt" to FieldValue.serverTimestamp()
        )
        ref.set(payload).await()
        Result.success(shareCode)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "shared_themes")
        Result.failure(e)
    }

    suspend fun likeSharedTheme(themeId: String): Result<Unit> = try {
        requireUserId()
        db.collection("shared_themes").document(themeId).update(
            mapOf(
                "likesCount" to FieldValue.increment(1L),
                "updatedAt" to FieldValue.serverTimestamp()
            )
        ).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.UPDATE, "shared_themes/$themeId")
        Result.failure(e)
    }

    // --- 8. NOTIFICATIONS ---
    fun observeNotifications(uid: String): Flow<List<AppNotification>> =
        db.collection("notifications").document(uid).collection("items")
            .snapshots()
            .map { snap ->
                snap.toObjects(AppNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    .sortedByDescending { it.createdAt?.seconds ?: 0L }
            }
            .catch { error ->
                logIfStillSignedIn(error, uid, OperationType.LIST, "notifications/$uid/items")
                throw error
            }

    suspend fun sendNotification(
        toUid: String,
        senderName: String,
        type: String,
        title: String,
        body: String,
        roomId: String? = null,
        roomCode: String? = null
    ): Result<Unit> = try {
        val uid = requireUserId()
        val payload = mapOf(
            "senderUid" to uid,
            "senderName" to sanitizeUsername(senderName),
            "type" to type,
            "title" to title.take(80),
            "body" to body.take(240),
            "roomId" to roomId?.take(128),
            "roomCode" to roomCode?.take(12),
            "readFlag" to false,
            "createdAt" to FieldValue.serverTimestamp()
        ).filterValues { it != null }
        db.collection("notifications").document(toUid).collection("items").document().set(payload).await()
        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.CREATE, "notifications/$toUid/items")
        Result.failure(e)
    }

    suspend fun markNotificationRead(notificationId: String): Result<Unit> {
        val uid = auth.currentUser?.uid ?: "unauthenticated"
        return try {
            val realUid = requireUserId()
            db.collection("notifications").document(realUid).collection("items").document(notificationId)
                .update(mapOf("readFlag" to true)).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, "notifications/$uid/items/$notificationId")
            Result.failure(e)
        }
    }

    // --- 9. GENUINE ACCOUNT DELETION ---
    suspend fun deleteAccountAndData(reason: String): Result<Unit> = try {
        val user = currentUser()
        val uid = user.uid

        // Record deletion request audit entry first
        val reqRef = db.collection("account_deletion_requests").document(uid)
        reqRef.set(
            mapOf(
                "userId" to uid,
                "reason" to reason.trim().take(400).ifBlank { "User requested account deletion" },
                "status" to "requested",
                "createdAt" to FieldValue.serverTimestamp()
            )
        ).await()

        // Purge user-owned collections
        suspend fun deleteCollection(query: Query) {
            val docs = query.get().await().documents
            docs.chunked(400).forEach { batchDocs ->
                val batch = db.batch()
                batchDocs.forEach { batch.delete(it.reference) }
                batch.commit().await()
            }
        }

        deleteCollection(db.collection("themes").whereEqualTo("userId", uid))
        deleteCollection(db.collection("shared_themes").whereEqualTo("visibility", "public").whereEqualTo("authorUid", uid))
        deleteCollection(db.collection("matches").whereEqualTo("userId", uid))
        deleteCollection(db.collection("friend_requests").whereArrayContains("memberUids", uid))
        deleteCollection(db.collection("friends").whereArrayContains("memberUids", uid))
        deleteCollection(db.collection("blocked_users").document(uid).collection("list"))
        deleteCollection(db.collection("notifications").document(uid).collection("items"))

        db.collection("profiles").document(uid).delete().await()
        db.collection("users").document(uid).delete().await()

        // Mark completed then attempt Firebase Auth deletion
        reqRef.update(mapOf("status" to "completed")).await()
        user.delete().await()

        Result.success(Unit)
    } catch (e: CancellationException) {
        throw e
    } catch (e: Exception) {
        handleFirestoreError(e, OperationType.DELETE, "account_deletion")
        Result.failure(e)
    }

    private fun logIfStillSignedIn(
        error: Throwable,
        expectedUid: String,
        op: OperationType,
        path: String
    ) {
        val fsErr = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (fsErr == null && error is CancellationException) return
        val ex = fsErr ?: (error as? Exception)
        if (ex != null && auth.currentUser?.uid == expectedUid) {
            handleFirestoreError(ex, op, path)
        }
    }
}
