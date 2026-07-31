package com.example.nirapod.data.repository

import android.net.Uri
import com.example.nirapod.data.model.AppUser
import com.example.nirapod.data.model.ApprovalStatus
import com.example.nirapod.data.model.AuthorityType
import com.example.nirapod.data.model.UserRole
import com.example.nirapod.data.model.HazardReport
import com.example.nirapod.data.model.SosAlert
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.Query
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.tasks.await
import java.util.UUID

class FirebaseAuthRepository(
    private val auth: FirebaseAuth,
    private val firestore: FirebaseFirestore
) : AuthRepository {
    override suspend fun login(email: String, password: String): Result<AppUser> = runCatching {
        val result = auth.signInWithEmailAndPassword(email.trim(), password).await()
        val uid = result.user?.uid ?: error("Authentication succeeded without a user")
        firestore.collection("users").document(uid).get().await().toObject(AppUser::class.java)
            ?: AppUser(uid = uid, email = email.trim())
    }

    override suspend fun register(
        name: String,
        email: String,
        password: String,
        role: String,
        authorityType: String
    ): Result<AppUser> = runCatching {
        require(name.isNotBlank()) { "Full name is required" }
        require(password.length >= 6) { "Password must contain at least 6 characters" }

        val selectedRole = runCatching { UserRole.valueOf(role) }
            .getOrDefault(UserRole.CITIZEN)

        val selectedAuthorityType = if (selectedRole == UserRole.AUTHORITY) {
            runCatching { AuthorityType.valueOf(authorityType) }
                .getOrDefault(AuthorityType.NONE)
        } else {
            AuthorityType.NONE
        }

        require(selectedRole != UserRole.AUTHORITY || selectedAuthorityType != AuthorityType.NONE) {
            "Authority type is required"
        }

        val approvalStatus = if (selectedRole == UserRole.CITIZEN) {
            ApprovalStatus.APPROVED
        } else {
            ApprovalStatus.PENDING
        }

        val result = auth.createUserWithEmailAndPassword(email.trim(), password).await()
        val uid = result.user?.uid ?: error("Registration succeeded without a user")

        val user = AppUser(
            uid = uid,
            name = name.trim(),
            email = email.trim(),
            role = selectedRole.name,
            authorityType = selectedAuthorityType.name,
            approvalStatus = approvalStatus.name
        )

        firestore.collection("users").document(uid).set(user).await()
        user
    }

    override suspend fun currentUser(): AppUser? {
        val uid = auth.currentUser?.uid ?: return null
        return firestore.collection("users").document(uid).get().await().toObject(AppUser::class.java)
            ?: AppUser(uid = uid, email = auth.currentUser?.email.orEmpty())
    }

    override suspend fun saveFcmToken(token: String) {
        val uid = auth.currentUser?.uid ?: return
        firestore.collection("users").document(uid).update("fcmToken", token).await()
    }

    override fun logout() = auth.signOut()
}

class FirestoreReportRepository(
    private val firestore: FirebaseFirestore,
    private val imageStorage: ImageStorageRepository
) : ReportRepository {
    private val collection get() = firestore.collection("reports")

    override fun observeReports(): Flow<List<HazardReport>> = callbackFlow {
        val listener = collection.orderBy("createdAt", Query.Direction.DESCENDING)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                trySend(snapshot?.documents.orEmpty().mapNotNull { doc ->
                    doc.toObject(HazardReport::class.java)?.copy(id = doc.id)
                })
            }
        awaitClose { listener.remove() }
    }

    override fun observeMyReports(userId: String): Flow<List<HazardReport>> = callbackFlow {
        val listener = collection.whereEqualTo("reporterId", userId)
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val reports = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    doc.toObject(HazardReport::class.java)?.copy(id = doc.id)
                }.sortedByDescending { it.createdAt }
                trySend(reports)
            }
        awaitClose { listener.remove() }
    }

    override suspend fun getReport(reportId: String): Result<HazardReport> = runCatching {
        val doc = collection.document(reportId).get().await()
        doc.toObject(HazardReport::class.java)?.copy(id = doc.id) ?: error("Report not found")
    }

    override suspend fun submitReport(report: HazardReport, imageUri: Uri?): Result<String> = runCatching {
        val id = collection.document().id.ifBlank { UUID.randomUUID().toString() }
        val imageUrl = if (imageUri != null) {
            imageStorage.uploadImage(imageUri, report.reporterId).getOrThrow()
        } else ""
        val saved = report.copy(
            id = id,
            imageUrl = imageUrl,
            createdAt = System.currentTimeMillis(),
            updatedAt = System.currentTimeMillis()
        )
        collection.document(id).set(saved).await()
        id
    }

    override suspend fun updateStatus(reportId: String, status: String, authorityId: String): Result<Unit> = runCatching {
        collection.document(reportId).update(
            mapOf(
                "status" to status,
                "assignedAuthority" to authorityId,
                "updatedAt" to System.currentTimeMillis()
            )
        ).await()
        Unit
    }

    override suspend fun confirmReport(reportId: String, userId: String): Result<Unit> = runCatching {
        val reportRef = collection.document(reportId)
        val confirmationRef = reportRef.collection("confirmations").document(userId)
        firestore.runTransaction { transaction ->
            if (!transaction.get(confirmationRef).exists()) {
                transaction.set(confirmationRef, mapOf("userId" to userId, "createdAt" to System.currentTimeMillis()))
                transaction.update(reportRef, "confirmations", FieldValue.increment(1))
            }
        }.await()
        Unit
    }
}

class FirestoreSosRepository(
    private val firestore: FirebaseFirestore
) : SosRepository {
    private val collection get() = firestore.collection("sos_alerts")

    override fun observeActiveSos(): Flow<List<SosAlert>> = callbackFlow {
        val listener = collection.whereEqualTo("status", "ACTIVE")
            .addSnapshotListener { snapshot, error ->
                if (error != null) {
                    close(error)
                    return@addSnapshotListener
                }
                val list = snapshot?.documents.orEmpty().mapNotNull { doc ->
                    doc.toObject(SosAlert::class.java)?.copy(id = doc.id)
                }.sortedByDescending { it.createdAt }
                trySend(list)
            }
        awaitClose { listener.remove() }
    }

    override suspend fun sendSos(alert: SosAlert): Result<String> = runCatching {
        val id = collection.document().id
        collection.document(id).set(alert.copy(id = id)).await()
        id
    }

    override suspend fun resolveSos(id: String): Result<Unit> = runCatching {
        collection.document(id).update("status", "RESOLVED").await()
        Unit
    }
}
