package com.example.data

import android.content.Context
import com.example.R
import com.example.model.CarCatalog
import com.example.model.LeaderboardEntry
import com.example.model.PlayerProfile
import com.example.model.RaceRun
import com.example.model.RunSummary
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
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

class GameRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(): String =
        auth.currentUser?.uid?.takeIf { it.isNotBlank() }
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")

    private fun sanitizeDriverName(raw: String?): String =
        raw?.trim()?.take(40)?.ifBlank { "Apex Driver" } ?: "Apex Driver"

    fun observePlayerProfile(userId: String): Flow<PlayerProfile?> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(
                            PlayerProfile::class.java,
                            DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                        )
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    fun observeRecentRuns(userId: String): Flow<List<RaceRun>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Authenticated user mismatch." }
        val path = "users/$userId/runs"
        emitAll(
            db.collection("users").document(userId).collection("runs")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(10)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RaceRun::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeLeaderboard(): Flow<List<LeaderboardEntry>> = flow {
        val uid = requireUserId()
        val path = "leaderboard"
        emitAll(
            db.collection("leaderboard")
                .whereGreaterThanOrEqualTo("highScore", 0L)
                .orderBy("highScore", Query.Direction.DESCENDING)
                .limit(25)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        LeaderboardEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensurePlayerProfile(userId: String, rawDisplayName: String?): Result<PlayerProfile> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Authenticated user mismatch." }
            val docRef = db.collection("users").document(uid)
            val snapshot = docRef.get().await()
            if (snapshot.exists()) {
                val existing = snapshot.toObject(
                    PlayerProfile::class.java,
                    DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                ) ?: PlayerProfile(id = uid, userId = uid, displayName = sanitizeDriverName(rawDisplayName))
                Result.success(existing)
            } else {
                val name = sanitizeDriverName(rawDisplayName)
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to name,
                    "highScore" to 0L,
                    "bestDistanceMeters" to 0L,
                    "totalCoins" to 0L,
                    "totalRuns" to 0L,
                    "selectedCarId" to "apex_gt",
                    "unlockedCarIds" to listOf("apex_gt"),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(
                    PlayerProfile(
                        id = uid,
                        userId = uid,
                        displayName = name
                    )
                )
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun recordCompletedRun(
        userId: String,
        rawDisplayName: String?,
        summary: RunSummary
    ): Result<Unit> {
        val runDocPath = "users/$userId/runs"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Authenticated user mismatch." }
            val safeScore = summary.score.coerceIn(0L, 100_000_000L)
            val safeDistance = summary.distanceMeters.coerceIn(0L, 10_000_000L)
            val safeCoins = summary.coinsCollected.coerceIn(0L, 100_000L)
            val safeTopSpeed = summary.topSpeedKmh.coerceIn(0L, 500L)
            val safeNearMisses = summary.nearMisses.coerceIn(0L, 10_000L)
            val validCarId = CarCatalog.byId(summary.carId).id
            val driverName = sanitizeDriverName(rawDisplayName)

            val userRef = db.collection("users").document(uid)
            val runRef = userRef.collection("runs").document()
            val runPayload = mapOf(
                "score" to safeScore,
                "distanceMeters" to safeDistance,
                "coinsCollected" to safeCoins,
                "topSpeedKmh" to safeTopSpeed,
                "nearMisses" to safeNearMisses,
                "carId" to validCarId,
                "trackTheme" to summary.trackTheme.name,
                "createdAt" to FieldValue.serverTimestamp()
            )
            runRef.set(runPayload).await()

            val userSnap = userRef.get().await()
            val newHighScore: Long
            val newBestDistance: Long

            if (!userSnap.exists()) {
                newHighScore = safeScore
                newBestDistance = safeDistance
                val createProfile = mapOf(
                    "userId" to uid,
                    "displayName" to driverName,
                    "highScore" to newHighScore,
                    "bestDistanceMeters" to newBestDistance,
                    "totalCoins" to safeCoins,
                    "totalRuns" to 1L,
                    "selectedCarId" to validCarId,
                    "unlockedCarIds" to listOf("apex_gt"),
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                userRef.set(createProfile).await()
            } else {
                val prevScore = userSnap.getLong("highScore") ?: 0L
                val prevDistance = userSnap.getLong("bestDistanceMeters") ?: 0L
                val prevCoins = userSnap.getLong("totalCoins") ?: 0L
                val prevRuns = userSnap.getLong("totalRuns") ?: 0L

                newHighScore = maxOf(prevScore, safeScore)
                newBestDistance = maxOf(prevDistance, safeDistance)
                val updatedCoins = (prevCoins + safeCoins).coerceAtMost(100_000_000L)
                val updatedRuns = (prevRuns + 1L).coerceAtMost(1_000_000L)

                userRef.update(
                    mapOf(
                        "displayName" to driverName,
                        "highScore" to newHighScore,
                        "bestDistanceMeters" to newBestDistance,
                        "totalCoins" to updatedCoins,
                        "totalRuns" to updatedRuns,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            val lbRef = db.collection("leaderboard").document(uid)
            val lbSnap = lbRef.get().await()
            if (!lbSnap.exists()) {
                lbRef.set(
                    mapOf(
                        "userId" to uid,
                        "driverName" to driverName,
                        "highScore" to newHighScore,
                        "bestDistanceMeters" to newBestDistance,
                        "carId" to validCarId,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val lbPrevScore = lbSnap.getLong("highScore") ?: 0L
                val lbPrevDist = lbSnap.getLong("bestDistanceMeters") ?: 0L
                lbRef.update(
                    mapOf(
                        "driverName" to driverName,
                        "highScore" to maxOf(lbPrevScore, newHighScore),
                        "bestDistanceMeters" to maxOf(lbPrevDist, newBestDistance),
                        "carId" to validCarId,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }

            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, runDocPath)
            Result.failure(e)
        }
    }

    suspend fun equipCar(userId: String, carId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Authenticated user mismatch." }
            val spec = CarCatalog.byId(carId)
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val unlocked = (snap.get("unlockedCarIds") as? List<*>)
                ?.filterIsInstance<String>()
                ?: listOf("apex_gt")
            require(spec.id in unlocked) { "Car must be unlocked before equipping." }

            userRef.update(
                mapOf(
                    "selectedCarId" to spec.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun unlockAndEquipCar(userId: String, carId: String): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId()
            check(uid == userId) { "Authenticated user mismatch." }
            val spec = CarCatalog.byId(carId)
            val userRef = db.collection("users").document(uid)
            val snap = userRef.get().await()
            val currentCoins = snap.getLong("totalCoins") ?: 0L
            val currentUnlocked = ((snap.get("unlockedCarIds") as? List<*>)
                ?.filterIsInstance<String>()
                ?: listOf("apex_gt")).toMutableList()
            if ("apex_gt" !in currentUnlocked) currentUnlocked.add(0, "apex_gt")

            if (spec.id in currentUnlocked) {
                userRef.update(
                    mapOf(
                        "selectedCarId" to spec.id,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
                return Result.success(Unit)
            }

            if (currentCoins < spec.costCoins) {
                return Result.failure(IllegalStateException("Need ${spec.costCoins - currentCoins} more credits to unlock ${spec.name}."))
            }

            currentUnlocked.add(spec.id)
            userRef.update(
                mapOf(
                    "totalCoins" to (currentCoins - spec.costCoins).coerceAtLeast(0L),
                    "unlockedCarIds" to currentUnlocked.distinct().take(10),
                    "selectedCarId" to spec.id,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }
}
