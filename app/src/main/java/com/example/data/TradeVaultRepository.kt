package com.example.data

import android.content.Context
import com.example.R
import com.example.model.Currency
import com.example.model.CustomTag
import com.example.model.CustomTagKind
import com.example.model.Market
import com.example.model.Trade
import com.example.model.UserProfile
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await

class TradeVaultRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth,
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private fun requireUserId(expectedUid: String? = null): String {
        val uid = auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google before syncing data.")
        if (expectedUid != null && uid != expectedUid) {
            throw IllegalStateException("Signed-in account changed; refusing cross-user operation.")
        }
        return uid
    }

    fun observeProfile(userId: String): Flow<UserProfile?> = flow {
        val path = "users/$userId"
        emitAll(
            db.collection("users").document(userId)
                .snapshots()
                .map { snapshot ->
                    if (snapshot.exists()) {
                        snapshot.toObject(UserProfile::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                    } else {
                        null
                    }
                }
                .catch { error ->
                    val fsError = error.findFirestoreException()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.GET, path)
                    }
                    throw error
                }
        )
    }

    suspend fun ensureProfile(userId: String, displayName: String?): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val docRef = db.collection("users").document(uid)
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val profile = UserProfile(
                    userId = uid,
                    displayName = displayName?.trim()?.ifEmpty { "Trader" } ?: "Trader",
                    defaultCurrency = Currency.USD.name,
                    startingBalance = 10000.0,
                    preferredMarkets = Market.entries.map { it.name },
                )
                docRef.set(profile.toCreateMap(uid)).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfile(
        userId: String,
        displayName: String,
        defaultCurrency: Currency,
        startingBalance: Double,
    ): Result<Unit> {
        val path = "users/$userId"
        return try {
            val uid = requireUserId(userId)
            val cleanName = displayName.trim().ifEmpty { "Trader" }.take(100)
            val cleanBalance = startingBalance.coerceIn(0.0, 100_000_000_000.0)
            val docRef = db.collection("users").document(uid)
            val snap = docRef.get().await()
            if (!snap.exists()) {
                val profile = UserProfile(
                    userId = uid,
                    displayName = cleanName,
                    defaultCurrency = defaultCurrency.name,
                    startingBalance = cleanBalance,
                    preferredMarkets = Market.entries.map { it.name },
                )
                docRef.set(profile.toCreateMap(uid)).await()
            } else {
                docRef.update(
                    mapOf(
                        "displayName" to cleanName,
                        "defaultCurrency" to defaultCurrency.name,
                        "startingBalance" to cleanBalance,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    fun observeTrades(userId: String): Flow<List<Trade>> = flow {
        val path = "users/$userId/trades"
        emitAll(
            db.collection("users").document(userId).collection("trades")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(Trade::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.tradeDateMillis }
                }
                .catch { error ->
                    val fsError = error.findFirestoreException()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addTrade(userId: String, trade: Trade): Result<String> {
        var path = "users/$userId/trades"
        return try {
            val uid = requireUserId(userId)
            validateTradeBounds(trade)
            val docRef = db.collection("users").document(uid).collection("trades").document()
            path = docRef.path
            docRef.set(trade.toCreateMap(uid)).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun addTradesBatch(userId: String, trades: List<Trade>): Result<Int> {
        val path = "users/$userId/trades"
        return try {
            val uid = requireUserId(userId)
            if (trades.isEmpty()) return Result.success(0)
            val colRef = db.collection("users").document(uid).collection("trades")
            val validTrades = trades.mapNotNull { t ->
                try {
                    validateTradeBounds(t)
                    t
                } catch (_: IllegalArgumentException) {
                    null
                }
            }
            if (validTrades.isEmpty()) {
                return Result.failure(IllegalArgumentException("No valid trades met field constraints."))
            }
            validTrades.chunked(400).forEach { chunk ->
                val batch = db.batch()
                chunk.forEach { trade ->
                    val docRef = colRef.document()
                    batch.set(docRef, trade.toCreateMap(uid))
                }
                batch.commit().await()
            }
            Result.success(validTrades.size)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateTrade(userId: String, tradeId: String, trade: Trade): Result<Unit> {
        var path = "users/$userId/trades/$tradeId"
        return try {
            val uid = requireUserId(userId)
            require(tradeId.isNotBlank()) { "Trade ID cannot be blank" }
            validateTradeBounds(trade)
            val docRef = db.collection("users").document(uid).collection("trades").document(tradeId)
            path = docRef.path
            docRef.update(trade.toUpdateMap()).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteTrade(userId: String, tradeId: String): Result<Unit> {
        val path = "users/$userId/trades/$tradeId"
        return try {
            val uid = requireUserId(userId)
            require(tradeId.isNotBlank()) { "Trade ID cannot be blank" }
            db.collection("users").document(uid).collection("trades").document(tradeId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeCustomTags(userId: String): Flow<List<CustomTag>> = flow {
        val path = "users/$userId/customTags"
        emitAll(
            db.collection("users").document(userId).collection("customTags")
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(CustomTag::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.label.lowercase() }
                }
                .catch { error ->
                    val fsError = error.findFirestoreException()
                    if (fsError == null && error is CancellationException) throw error
                    if (auth.currentUser?.uid == userId) {
                        handleFirestoreError(fsError ?: error, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    suspend fun addCustomTag(userId: String, kind: CustomTagKind, label: String): Result<Unit> {
        var path = "users/$userId/customTags"
        return try {
            val uid = requireUserId(userId)
            val clean = label.trim()
            require(clean.length in 1..40) { "Label must be between 1 and 40 characters" }
            val docRef = db.collection("users").document(uid).collection("customTags").document()
            path = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "kind" to kind.name,
                    "label" to clean,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteCustomTag(userId: String, tagId: String): Result<Unit> {
        val path = "users/$userId/customTags/$tagId"
        return try {
            val uid = requireUserId(userId)
            require(tagId.isNotBlank()) { "Tag ID cannot be blank" }
            db.collection("users").document(uid).collection("customTags").document(tagId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    private fun validateTradeBounds(trade: Trade) {
        require(trade.symbol.trim().length in 1..30) { "Symbol must be 1–30 characters" }
        require(trade.entryPrice > 0.0 && trade.entryPrice <= 1_000_000_000.0) { "Entry price must be greater than 0" }
        require(trade.exitPrice > 0.0 && trade.exitPrice <= 1_000_000_000.0) { "Exit price must be greater than 0" }
        require(trade.quantity > 0.0 && trade.quantity <= 1_000_000_000.0) { "Quantity must be greater than 0" }
        require(trade.fees >= 0.0 && trade.fees <= 1_000_000_000.0) { "Fees cannot be negative" }
        require(trade.psychology.trim().length in 1..60) { "Psychology tag is required" }
        require(trade.setup.trim().length in 1..60) { "Setup tag is required" }
        require(trade.exitDateMillis >= trade.tradeDateMillis) { "Exit time must be after entry time" }
    }
}

fun Throwable.findFirestoreException(): FirebaseFirestoreException? =
    generateSequence(this) { it.cause }
        .filterIsInstance<FirebaseFirestoreException>()
        .firstOrNull()
