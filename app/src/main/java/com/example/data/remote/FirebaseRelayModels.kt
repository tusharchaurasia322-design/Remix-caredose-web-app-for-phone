package com.example.data.remote

import androidx.annotation.Keep
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp

@Keep
@IgnoreExtraProperties
data class ProfileDirectoryDoc(
    @DocumentId val id: String = "",
    val ownerUid: String = "",
    val pk: String = "",
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PairRequestDoc(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val recipientUid: String = "",
    val memberUids: List<String> = emptyList(),
    val targetProfileId: String = "",
    val guardianPublicKey: String = "",
    val iv: String = "",
    val ciphertext: String = "",
    val status: String = "PENDING",
    val patientConfirmed: Boolean = false,
    val guardianConfirmed: Boolean = false,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class PairingChannelDoc(
    @DocumentId val id: String = "",
    val patientUid: String = "",
    val guardianUid: String = "",
    val memberUids: List<String> = emptyList(),
    val patientPublicKey: String = "",
    val guardianPublicKey: String = "",
    val status: String = "PAIRED",
    val revokedByUid: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class RelayMessageDoc(
    @DocumentId val id: String = "",
    val senderUid: String = "",
    val memberUids: List<String> = emptyList(),
    val iv: String = "",
    val ciphertext: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)
