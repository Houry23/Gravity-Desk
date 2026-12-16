package com.example.data

import android.content.Context
import com.example.R
import com.example.firebase.OperationType
import com.example.firebase.handleFirestoreError
import com.google.firebase.Firebase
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

class GravityDeskRepository(
    private val db: FirebaseFirestore
) {
    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String {
        val uid = auth.currentUser?.uid
        if (uid.isNullOrBlank()) {
            throw IllegalStateException("Debes iniciar sesión con Google para sincronizar datos.")
        }
        return uid
    }

    private fun validateOptionalHttpsUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isEmpty()) return ""
        require(trimmed.startsWith("https://")) {
            "La URL de sesión debe comenzar con https://"
        }
        require(trimmed.length <= 500) {
            "La URL de sesión no puede superar 500 caracteres."
        }
        return trimmed
    }

    // --- WORKSPACES ---

    fun observeWorkspaces(): Flow<List<Workspace>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/workspaces"
        emitAll(
            db.collection("users").document(uid).collection("workspaces")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        Workspace::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveWorkspace(
        existingId: String?,
        name: String,
        machineLabel: String,
        mode: WorkspaceMode,
        sessionUrl: String,
        branchOrNotes: String,
        status: WorkspaceStatus
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workspaces"
        return try {
            val uid = requireUserId()
            val cleanName = name.trim()
            val cleanMachine = machineLabel.trim()
            val cleanUrl = validateOptionalHttpsUrl(sessionUrl)
            val cleanNotes = branchOrNotes.trim()

            require(cleanName.length in 1..80) { "El nombre debe tener entre 1 y 80 caracteres." }
            require(cleanMachine.length <= 80) { "La etiqueta de máquina admite hasta 80 caracteres." }
            require(cleanNotes.length <= 300) { "Las notas admiten hasta 300 caracteres." }

            val col = db.collection("users").document(uid).collection("workspaces")
            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                docPath = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "name" to cleanName,
                    "machineLabel" to cleanMachine,
                    "mode" to mode.name,
                    "sessionUrl" to cleanUrl,
                    "branchOrNotes" to cleanNotes,
                    "status" to status.name,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val docRef = col.document(existingId)
                docPath = docRef.path
                val payload = mapOf(
                    "name" to cleanName,
                    "machineLabel" to cleanMachine,
                    "mode" to mode.name,
                    "sessionUrl" to cleanUrl,
                    "branchOrNotes" to cleanNotes,
                    "status" to status.name,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun updateWorkspaceStatus(workspaceId: String, status: WorkspaceStatus): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workspaces/$workspaceId"
        return try {
            val uid = requireUserId()
            require(workspaceId.isNotBlank()) { "ID de workspace inválido." }
            val docRef = db.collection("users").document(uid)
                .collection("workspaces").document(workspaceId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to status.name,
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

    suspend fun deleteWorkspace(workspaceId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/workspaces/$workspaceId"
        return try {
            val uid = requireUserId()
            require(workspaceId.isNotBlank()) { "ID de workspace inválido." }
            val docRef = db.collection("users").document(uid)
                .collection("workspaces").document(workspaceId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- TEMPLATES ---

    fun observeTemplates(): Flow<List<PromptTemplate>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/templates"
        emitAll(
            db.collection("users").document(uid).collection("templates")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PromptTemplate::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun saveTemplate(
        existingId: String?,
        title: String,
        category: TemplateCategory,
        slashCommand: String,
        body: String,
        favorite: Boolean
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/templates"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanSlash = slashCommand.trim()
            val cleanBody = body.trim()

            require(cleanTitle.length in 1..80) { "El título debe tener entre 1 y 80 caracteres." }
            require(cleanSlash.length <= 32) { "El comando slash admite hasta 32 caracteres." }
            require(cleanBody.length in 1..4000) { "El contenido debe tener entre 1 y 4000 caracteres." }

            val col = db.collection("users").document(uid).collection("templates")
            if (existingId.isNullOrBlank()) {
                val docRef = col.document()
                docPath = docRef.path
                val payload = mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "category" to category.name,
                    "slashCommand" to cleanSlash,
                    "body" to cleanBody,
                    "favorite" to favorite,
                    "usageCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            } else {
                val docRef = col.document(existingId)
                docPath = docRef.path
                val payload = mapOf(
                    "title" to cleanTitle,
                    "category" to category.name,
                    "slashCommand" to cleanSlash,
                    "body" to cleanBody,
                    "favorite" to favorite,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.update(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(
                e,
                if (existingId.isNullOrBlank()) OperationType.CREATE else OperationType.UPDATE,
                docPath
            )
            Result.failure(e)
        }
    }

    suspend fun toggleTemplateFavorite(templateId: String, favorite: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/templates/$templateId"
        return try {
            val uid = requireUserId()
            require(templateId.isNotBlank()) { "ID de plantilla inválido." }
            val docRef = db.collection("users").document(uid)
                .collection("templates").document(templateId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "favorite" to favorite,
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

    suspend fun incrementTemplateUsage(templateId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/templates/$templateId"
        return try {
            val uid = requireUserId()
            require(templateId.isNotBlank()) { "ID de plantilla inválido." }
            val docRef = db.collection("users").document(uid)
                .collection("templates").document(templateId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "usageCount" to FieldValue.increment(1L),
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

    suspend fun deleteTemplate(templateId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/templates/$templateId"
        return try {
            val uid = requireUserId()
            require(templateId.isNotBlank()) { "ID de plantilla inválido." }
            val docRef = db.collection("users").document(uid)
                .collection("templates").document(templateId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    suspend fun seedStarterTemplates(): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/templates"
        return try {
            val uid = requireUserId()
            val col = db.collection("users").document(uid).collection("templates")
            docPath = col.path
            val batch = db.batch()
            StarterTemplatePack.forEach { seed ->
                val docRef = col.document()
                batch.set(
                    docRef,
                    mapOf(
                        "userId" to uid,
                        "title" to seed.title,
                        "category" to seed.category.name,
                        "slashCommand" to seed.slashCommand,
                        "body" to seed.body,
                        "favorite" to false,
                        "usageCount" to 0L,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                )
            }
            batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    // --- PROMPT HISTORY ---

    fun observePromptHistory(): Flow<List<PromptHistoryEntry>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/promptHistory"
        emitAll(
            db.collection("users").document(uid).collection("promptHistory")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .limit(20)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        PromptHistoryEntry::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun addPromptHistory(
        rawInput: String,
        enhancedPrompt: String,
        mode: PromptEnhanceMode,
        workspaceName: String
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/promptHistory"
        return try {
            val uid = requireUserId()
            val cleanRaw = rawInput.trim().take(4000)
            val cleanEnhanced = enhancedPrompt.trim().take(6000)
            val cleanWs = workspaceName.trim().take(80)
            require(cleanRaw.isNotEmpty() && cleanEnhanced.isNotEmpty()) {
                "El prompt no puede estar vacío."
            }
            val docRef = db.collection("users").document(uid)
                .collection("promptHistory").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "rawInput" to cleanRaw,
                    "enhancedPrompt" to cleanEnhanced,
                    "enhanceMode" to mode.name,
                    "workspaceName" to cleanWs,
                    "createdAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deletePromptHistory(entryId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/promptHistory/$entryId"
        return try {
            val uid = requireUserId()
            require(entryId.isNotBlank()) { "ID de historial inválido." }
            val docRef = db.collection("users").document(uid)
                .collection("promptHistory").document(entryId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    // --- REMINDERS ---

    fun observeReminders(): Flow<List<AgentReminder>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/reminders"
        emitAll(
            db.collection("users").document(uid).collection("reminders")
                .orderBy("targetEpochMillis", Query.Direction.ASCENDING)
                .snapshots()
                .map { snapshot ->
                    snapshot.toObjects(
                        AgentReminder::class.java,
                        DocumentSnapshot.ServerTimestampBehavior.ESTIMATE
                    )
                }
                .catch { error ->
                    logStreamErrorIfActive(error, uid, OperationType.LIST, path)
                    throw error
                }
        )
    }

    suspend fun createReminder(
        title: String,
        workspaceName: String,
        sessionUrl: String,
        durationMinutes: Int,
        targetEpochMillis: Long
    ): Result<String> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reminders"
        return try {
            val uid = requireUserId()
            val cleanTitle = title.trim()
            val cleanWs = workspaceName.trim().take(80)
            val cleanUrl = validateOptionalHttpsUrl(sessionUrl)
            require(cleanTitle.length in 1..120) { "El título debe tener entre 1 y 120 caracteres." }
            require(durationMinutes in 1..1440) { "La duración debe estar entre 1 y 1440 minutos." }
            require(targetEpochMillis > 0L) { "Marca de tiempo inválida." }

            val docRef = db.collection("users").document(uid).collection("reminders").document()
            docPath = docRef.path
            docRef.set(
                mapOf(
                    "userId" to uid,
                    "title" to cleanTitle,
                    "workspaceName" to cleanWs,
                    "sessionUrl" to cleanUrl,
                    "durationMinutes" to durationMinutes.toLong(),
                    "targetEpochMillis" to targetEpochMillis,
                    "completed" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun setReminderCompleted(reminderId: String, completed: Boolean): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reminders/$reminderId"
        return try {
            val uid = requireUserId()
            require(reminderId.isNotBlank()) { "ID de recordatorio inválido." }
            val docRef = db.collection("users").document(uid)
                .collection("reminders").document(reminderId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "completed" to completed,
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

    suspend fun rescheduleReminder(
        reminderId: String,
        durationMinutes: Int,
        targetEpochMillis: Long
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reminders/$reminderId"
        return try {
            val uid = requireUserId()
            require(reminderId.isNotBlank()) { "ID de recordatorio inválido." }
            require(durationMinutes in 1..1440) { "La duración debe estar entre 1 y 1440 minutos." }
            require(targetEpochMillis > 0L) { "Marca de tiempo inválida." }
            val docRef = db.collection("users").document(uid)
                .collection("reminders").document(reminderId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "durationMinutes" to durationMinutes.toLong(),
                    "targetEpochMillis" to targetEpochMillis,
                    "completed" to false,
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

    suspend fun deleteReminder(reminderId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/reminders/$reminderId"
        return try {
            val uid = requireUserId()
            require(reminderId.isNotBlank()) { "ID de recordatorio inválido." }
            val docRef = db.collection("users").document(uid)
                .collection("reminders").document(reminderId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
        }
    }

    private fun logStreamErrorIfActive(
        error: Throwable,
        uid: String,
        op: OperationType,
        path: String
    ) {
        val firestoreError = generateSequence(error) { it.cause }
            .filterIsInstance<FirebaseFirestoreException>()
            .firstOrNull()
        if (firestoreError == null && error is CancellationException) return
        val exceptionToLog = firestoreError ?: (error as? Exception)
        if (exceptionToLog != null && auth.currentUser?.uid == uid) {
            handleFirestoreError(exceptionToLog, op, path)
        }
    }
}
