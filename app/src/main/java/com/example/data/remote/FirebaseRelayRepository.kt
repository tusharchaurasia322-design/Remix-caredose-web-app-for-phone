package com.example.data.remote

import android.content.Context
import com.example.services.GoogleAuthHelper
import com.example.services.OperationType
import com.example.services.RelayPayloadCodec
import com.example.services.handleFirestoreError
import com.google.firebase.Firebase
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.emptyFlow
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import com.google.firebase.firestore.snapshots

class FirebaseRelayRepository(context: Context) {
    private val appContext = context.applicationContext

    private val firestore: FirebaseFirestore? by lazy {
        val dbId = GoogleAuthHelper.resolveFirestoreDbId(appContext) ?: return@lazy null
        runCatching { FirebaseFirestore.getInstance(dbId) }.getOrNull()
    }

    val isConfigured: Boolean
        get() = GoogleAuthHelper.isConfigured(appContext) && firestore != null

    private fun requireDb(): FirebaseFirestore {
        return firestore
            ?: throw IllegalStateException("Live guardian relay is not configured on this device.")
    }

    private fun requireUserId(): String {
        return runCatching { Firebase.auth.currentUser?.uid }.getOrNull()
            ?: throw IllegalStateException("Google Sign-In required for live guardian relay.")
    }

    fun observePairRequests(uid: String): Flow<List<PairRequestDoc>> = flow {
        val db = firestore ?: run {
            emitAll(emptyFlow())
            return@flow
        }
        val path = "pair_requests"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PairRequestDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && runCatching { Firebase.auth.currentUser?.uid }.getOrNull() == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    fun observePairingChannels(uid: String): Flow<List<PairingChannelDoc>> = flow {
        val db = firestore ?: run {
            emitAll(emptyFlow())
            return@flow
        }
        val path = "pairings"
        emitAll(
            db.collection(path)
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PairingChannelDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && runCatching { Firebase.auth.currentUser?.uid }.getOrNull() == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    fun observeChannelMessages(pairingId: String, uid: String): Flow<List<RelayMessageDoc>> = flow {
        val db = firestore ?: run {
            emitAll(emptyFlow())
            return@flow
        }
        val safeId = RelayPayloadCodec.sanitizeFirestoreId(pairingId)
        val path = "pairings/$safeId/messages"
        emitAll(
            db.collection("pairings")
                .document(safeId)
                .collection("messages")
                .whereArrayContains("memberUids", uid)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        RelayMessageDoc::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && runCatching { Firebase.auth.currentUser?.uid }.getOrNull() == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    emit(emptyList())
                }
        )
    }

    suspend fun publishProfileDirectory(profileId: String, publicKeyBase64: String): Result<Unit> {
        val safeProfileId = RelayPayloadCodec.sanitizeFirestoreId(profileId)
        val docPath = "profile_directory/$safeProfileId"
        return try {
            val db = requireDb()
            val uid = requireUserId()
            require(publicKeyBase64.length in 10..512) { "Public key size out of bounds" }
            val ref = db.collection("profile_directory").document(safeProfileId)
            val snap = ref.get().await()
            if (snap.exists()) {
                val existingOwner = snap.getString("ownerUid")
                if (existingOwner == uid) {
                    ref.update(
                        mapOf(
                            "pk" to publicKeyBase64,
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    ).await()
                }
            } else {
                ref.set(
                    mapOf(
                        "ownerUid" to uid,
                        "pk" to publicKeyBase64,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun lookupProfileDirectory(profileId: String): Result<ProfileDirectoryDoc?> {
        val safeProfileId = RelayPayloadCodec.sanitizeFirestoreId(profileId)
        val docPath = "profile_directory/$safeProfileId"
        return try {
            val db = requireDb()
            requireUserId()
            val snap = db.collection("profile_directory").document(safeProfileId).get().await()
            val doc = snap.toObject(
                ProfileDirectoryDoc::class.java,
                DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
            )
            Result.success(doc)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendPairRequest(
        pairingId: String,
        recipientUid: String,
        targetProfileId: String,
        guardianPublicKey: String,
        ivBase64: String,
        cipherBase64: String
    ): Result<Unit> {
        val safePairingId = RelayPayloadCodec.sanitizeFirestoreId(pairingId)
        val docPath = "pair_requests/$safePairingId"
        return try {
            val db = requireDb()
            val uid = requireUserId()
            require(recipientUid.isNotBlank()) { "Patient UID missing" }
            require(targetProfileId.length in 3..128) { "Invalid targetProfileId" }
            require(guardianPublicKey.length in 10..512) { "Invalid public key length" }
            require(ivBase64.length in 8..64 && cipherBase64.length in 8..8192) { "Encrypted payload bounds error" }

            val memberUids = if (uid == recipientUid) listOf(uid, recipientUid) else listOf(uid, recipientUid)
            val payload = mapOf(
                "senderUid" to uid,
                "recipientUid" to recipientUid,
                "memberUids" to memberUids,
                "targetProfileId" to RelayPayloadCodec.sanitizeFirestoreId(targetProfileId),
                "guardianPublicKey" to guardianPublicKey,
                "iv" to ivBase64,
                "ciphertext" to cipherBase64,
                "status" to "PENDING",
                "patientConfirmed" to false,
                "guardianConfirmed" to false,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            db.collection("pair_requests").document(safePairingId).set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun confirmPairRequestAsPatient(
        pairingId: String,
        guardianAlreadyConfirmed: Boolean
    ): Result<Unit> {
        val safePairingId = RelayPayloadCodec.sanitizeFirestoreId(pairingId)
        val docPath = "pair_requests/$safePairingId"
        return try {
            val db = requireDb()
            requireUserId()
            db.collection("pair_requests").document(safePairingId).update(
                mapOf(
                    "patientConfirmed" to true,
                    "status" to if (guardianAlreadyConfirmed) "PAIRED" else "VERIFYING",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun confirmPairRequestAsGuardian(
        pairingId: String,
        patientAlreadyConfirmed: Boolean
    ): Result<Unit> {
        val safePairingId = RelayPayloadCodec.sanitizeFirestoreId(pairingId)
        val docPath = "pair_requests/$safePairingId"
        return try {
            val db = requireDb()
            requireUserId()
            db.collection("pair_requests").document(safePairingId).update(
                mapOf(
                    "guardianConfirmed" to true,
                    "status" to if (patientAlreadyConfirmed) "PAIRED" else "VERIFYING",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun declinePairRequest(pairingId: String): Result<Unit> {
        val safePairingId = RelayPayloadCodec.sanitizeFirestoreId(pairingId)
        val docPath = "pair_requests/$safePairingId"
        return try {
            val db = requireDb()
            requireUserId()
            db.collection("pair_requests").document(safePairingId).update(
                mapOf(
                    "patientConfirmed" to false,
                    "status" to "DECLINED",
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun ensureTrustedPairingChannel(
        pairingId: String,
        patientUid: String,
        guardianUid: String,
        patientPublicKey: String,
        guardianPublicKey: String
    ): Result<Unit> {
        val safePairingId = RelayPayloadCodec.sanitizeFirestoreId(pairingId)
        val docPath = "pairings/$safePairingId"
        return try {
            val db = requireDb()
            requireUserId()
            val ref = db.collection("pairings").document(safePairingId)
            val snap = ref.get().await()
            if (!snap.exists()) {
                val payload = mapOf(
                    "patientUid" to patientUid,
                    "guardianUid" to guardianUid,
                    "memberUids" to listOf(patientUid, guardianUid),
                    "patientPublicKey" to patientPublicKey,
                    "guardianPublicKey" to guardianPublicKey,
                    "status" to "PAIRED",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                ref.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun revokePairingChannel(pairingId: String): Result<Unit> {
        val safePairingId = RelayPayloadCodec.sanitizeFirestoreId(pairingId)
        val docPath = "pairings/$safePairingId"
        return try {
            val db = requireDb()
            val uid = requireUserId()
            val ref = db.collection("pairings").document(safePairingId)
            val snap = ref.get().await()
            if (snap.exists() && snap.getString("status") == "PAIRED") {
                ref.update(
                    mapOf(
                        "status" to "REVOKED",
                        "revokedByUid" to uid,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun sendEncryptedMessage(
        pairingId: String,
        messageId: String,
        memberUids: List<String>,
        ivBase64: String,
        cipherBase64: String
    ): Result<Unit> {
        val safePairingId = RelayPayloadCodec.sanitizeFirestoreId(pairingId)
        val safeMessageId = RelayPayloadCodec.sanitizeFirestoreId(messageId)
        val docPath = "pairings/$safePairingId/messages/$safeMessageId"
        return try {
            val db = requireDb()
            val uid = requireUserId()
            require(memberUids.size == 2 && uid in memberUids) { "Invalid memberUids for relay message" }
            require(ivBase64.length in 8..64 && cipherBase64.length in 8..16384) { "Ciphertext bounds invalid" }

            val msgRef = db.collection("pairings")
                .document(safePairingId)
                .collection("messages")
                .document(safeMessageId)

            if (!msgRef.get().await().exists()) {
                val payload = mapOf(
                    "senderUid" to uid,
                    "memberUids" to memberUids,
                    "iv" to ivBase64,
                    "ciphertext" to cipherBase64,
                    "createdAt" to FieldValue.serverTimestamp()
                )
                msgRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }
}
