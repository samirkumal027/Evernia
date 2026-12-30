package com.example.data

import android.content.Context
import com.example.R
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

class EverniaRepository(private val db: FirebaseFirestore) {

    constructor(context: Context) : this(
        FirebaseFirestore.getInstance(
            context.applicationContext.getString(R.string.firestore_database_id)
        )
    )

    private val auth = Firebase.auth

    private fun requireUserId(): String =
        auth.currentUser?.uid
            ?: throw IllegalStateException("Please sign in with Google to use cloud sync.")

    private fun <T> Flow<T>.handleFirestoreStream(uid: String?, path: String, op: OperationType): Flow<T> =
        catch { error ->
            val firestoreError = generateSequence(error) { it.cause }
                .filterIsInstance<FirebaseFirestoreException>()
                .firstOrNull()
            if (firestoreError == null && error is CancellationException) throw error
            val toLog = firestoreError ?: (error as? Exception)
            if (toLog != null && uid != null && auth.currentUser?.uid == uid) {
                handleFirestoreError(toLog, op, path)
            }
            throw error
        }

    // --- User Profile ---
    suspend fun ensureUserProfile(displayName: String, email: String, photoUrl: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            val existing = docRef.get().await()
            if (!existing.exists()) {
                val payload = mapOf(
                    "userId" to uid,
                    "displayName" to displayName.trim().ifBlank { "Evernia World User" }.take(80),
                    "email" to email.take(160),
                    "photoUrl" to photoUrl.take(600),
                    "language" to "en",
                    "themeMode" to "dark",
                    "accentKey" to "aurora",
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                ).filterValues { it != null && it != "" || it is FieldValue }
                    .toMutableMap()
                payload["userId"] = uid
                payload["displayName"] = displayName.trim().ifBlank { "Evernia World User" }.take(80)
                payload["language"] = "en"
                payload["themeMode"] = "dark"
                payload["accentKey"] = "aurora"
                payload["createdAt"] = FieldValue.serverTimestamp()
                payload["updatedAt"] = FieldValue.serverTimestamp()
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun updateProfilePreferences(
        displayName: String,
        language: String,
        themeMode: String,
        accentKey: String,
    ): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val docRef = db.collection("users").document(uid)
            path = docRef.path
            docRef.update(
                mapOf(
                    "displayName" to displayName.trim().ifBlank { "Evernia World User" }.take(80),
                    "language" to language.take(4),
                    "themeMode" to themeMode.take(16),
                    "accentKey" to accentKey.take(16),
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    /**
     * Checks whether [rawUsername] is available case-insensitively in `usernames/{key}`.
     * Returns true if unclaimed or already owned by the current signed-in user.
     */
    suspend fun checkUsernameAvailability(rawUsername: String): Result<Boolean> {
        val key = UsernameRules.normalizeKey(rawUsername)
        val path = "usernames/$key"
        return try {
            val uid = requireUserId()
            if (key.length < 3) return Result.success(false)
            val snap = db.collection("usernames").document(key).get().await()
            val ownerId = snap.getString("userId")
            Result.success(!snap.exists() || ownerId == uid)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.GET, path)
            Result.failure(e)
        }
    }

    suspend fun findAvailableUsernameSuggestions(rawUsername: String, localTaken: Set<String>): List<String> {
        val candidates = UsernameRules.generateSuggestions(rawUsername, localTaken, limit = 8)
        val uid = auth.currentUser?.uid ?: return candidates.take(5)
        val available = mutableListOf<String>()
        for (cand in candidates) {
            if (available.size >= 5) break
            val key = UsernameRules.normalizeKey(cand)
            val ok = runCatching {
                val snap = db.collection("usernames").document(key).get().await()
                !snap.exists() || snap.getString("userId") == uid
            }.getOrDefault(false)
            if (ok) available.add(cand)
        }
        return if (available.isNotEmpty()) available else candidates.take(4)
    }

    /**
     * Atomically reserves `usernames/{normalizedKey}` and updates `users/{uid}.displayName`.
     */
    suspend fun claimUniqueUsername(rawUsername: String, previousRaw: String = ""): Result<String> {
        val validationError = UsernameRules.validate(rawUsername)
        if (validationError != null) return Result.failure(IllegalArgumentException(validationError))
        val cleanDisplay = rawUsername.trim().take(36)
        val newKey = UsernameRules.normalizeKey(cleanDisplay)
        val oldKey = UsernameRules.normalizeKey(previousRaw)
        var path = "usernames/$newKey"
        return try {
            val uid = requireUserId()
            val newRef = db.collection("usernames").document(newKey)
            val userRef = db.collection("users").document(uid)
            db.runTransaction { tx ->
                val existing = tx.get(newRef)
                if (existing.exists() && existing.getString("userId") != uid) {
                    throw IllegalStateException("USERNAME_TAKEN")
                }
                if (oldKey.isNotBlank() && oldKey != newKey) {
                    val oldRef = db.collection("usernames").document(oldKey)
                    val oldSnap = tx.get(oldRef)
                    if (oldSnap.exists() && oldSnap.getString("userId") == uid) {
                        tx.delete(oldRef)
                    }
                }
                if (!existing.exists()) {
                    tx.set(
                        newRef,
                        mapOf(
                            "userId" to uid,
                            "username" to newKey,
                            "displayName" to cleanDisplay,
                            "createdAt" to FieldValue.serverTimestamp(),
                        )
                    )
                }
                tx.update(
                    userRef,
                    mapOf(
                        "displayName" to cleanDisplay,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                )
            }.await()
            Result.success(cleanDisplay)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            if (e.message == "USERNAME_TAKEN") {
                return Result.failure(e)
            }
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteUserAccountData(): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val userRef = db.collection("users").document(uid)
            path = userRef.path
            for (sub in listOf("notes", "tasks", "expenses", "bookmarks", "readingProgress", "notifications")) {
                val snap = userRef.collection(sub).get().await()
                for (doc in snap.documents) doc.reference.delete().await()
            }
            val convSnap = userRef.collection("conversations").get().await()
            for (conv in convSnap.documents) {
                val msgs = conv.reference.collection("messages").get().await()
                for (m in msgs.documents) m.reference.delete().await()
                conv.reference.delete().await()
            }
            userRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Kumal Chat Conversations ---
    fun observeConversations(): Flow<List<Conversation>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/conversations"
        emitAll(
            db.collection("users").document(uid).collection("conversations")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(Conversation::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStream(uid, path, OperationType.LIST)
        )
    }

    fun observeMessages(convId: String): Flow<List<ChatMessage>> = flow {
        val uid = requireUserId()
        require(convId.isNotBlank())
        val path = "users/$uid/conversations/$convId/messages"
        emitAll(
            db.collection("users").document(uid)
                .collection("conversations").document(convId)
                .collection("messages")
                .orderBy("createdAt", Query.Direction.ASCENDING)
                .snapshots()
                .map { it.toObjects(ChatMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStream(uid, path, OperationType.LIST)
        )
    }

    suspend fun createConversation(title: String, departmentTag: String = "Kumal AI"): Result<String> {
        var path = "users/conversations"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("conversations").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().ifBlank { "New Conversation" }.take(120),
                    "departmentTag" to departmentTag.take(60),
                    "lastMessage" to "",
                    "saved" to false,
                    "messageCount" to 0L,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(ref.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun appendMessage(convId: String, role: String, text: String, hasImage: Boolean): Result<Unit> {
        var path = "users/conversations/$convId/messages"
        return try {
            val uid = requireUserId()
            val convRef = db.collection("users").document(uid).collection("conversations").document(convId)
            val msgRef = convRef.collection("messages").document()
            path = msgRef.path
            val safeText = text.trim().take(15900).ifBlank { "(empty)" }
            msgRef.set(
                mapOf(
                    "userId" to uid,
                    "role" to if (role == "model") "model" else "user",
                    "text" to safeText,
                    "hasImage" to hasImage,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            convRef.update(
                mapOf(
                    "lastMessage" to safeText.take(280),
                    "messageCount" to FieldValue.increment(1L),
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun updateConversationMeta(convId: String, title: String? = null, saved: Boolean? = null): Result<Unit> {
        var path = "users/conversations/$convId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("conversations").document(convId)
            path = ref.path
            val updates = mutableMapOf<String, Any>("updatedAt" to FieldValue.serverTimestamp())
            if (title != null) updates["title"] = title.trim().ifBlank { "Untitled Chat" }.take(120)
            if (saved != null) updates["saved"] = saved
            ref.update(updates).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun deleteConversation(convId: String): Result<Unit> {
        var path = "users/conversations/$convId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("conversations").document(convId)
            path = ref.path
            val msgs = ref.collection("messages").get().await()
            for (m in msgs.documents) m.reference.delete().await()
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Notes ---
    fun observeNotes(): Flow<List<WorkspaceNote>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/notes"
        emitAll(
            db.collection("users").document(uid).collection("notes")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(WorkspaceNote::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStream(uid, path, OperationType.LIST)
        )
    }

    suspend fun addNote(title: String, body: String, category: String): Result<Unit> {
        var path = "users/notes"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("notes").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().ifBlank { "Untitled Note" }.take(140),
                    "body" to body.take(9900),
                    "category" to category.take(60).ifBlank { "Personal" },
                    "pinned" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun deleteNote(noteId: String): Result<Unit> {
        var path = "users/notes/$noteId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("notes").document(noteId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Tasks / Habits / Goals / Reminders / Shopping / Jobs ---
    fun observeTasks(): Flow<List<WorkspaceTask>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/tasks"
        emitAll(
            db.collection("users").document(uid).collection("tasks")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(WorkspaceTask::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStream(uid, path, OperationType.LIST)
        )
    }

    suspend fun addTask(
        title: String,
        category: String = "General",
        kind: String = "task",
        dueDate: String = "",
    ): Result<Unit> {
        var path = "users/tasks"
        return try {
            val uid = requireUserId()
            val safeKind = if (kind in listOf("task", "habit", "goal", "reminder", "shopping", "job")) kind else "task"
            val ref = db.collection("users").document(uid).collection("tasks").document()
            path = ref.path
            val payload = mutableMapOf<String, Any>(
                "userId" to uid,
                "title" to title.trim().ifBlank { "New Item" }.take(160),
                "category" to category.take(60).ifBlank { "General" },
                "kind" to safeKind,
                "completed" to false,
                "streakCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            if (dueDate.isNotBlank()) payload["dueDate"] = dueDate.take(40)
            ref.set(payload).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun toggleTask(task: WorkspaceTask): Result<Unit> {
        var path = "users/tasks/${task.id}"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("tasks").document(task.id)
            path = ref.path
            val nextDone = !task.completed
            val nextStreak = if (task.kind == "habit" && nextDone) task.streakCount + 1L else task.streakCount
            ref.update(
                mapOf(
                    "completed" to nextDone,
                    "streakCount" to nextStreak,
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun deleteTask(taskId: String): Result<Unit> {
        var path = "users/tasks/$taskId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("tasks").document(taskId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Money & Planning ---
    fun observeExpenses(): Flow<List<ExpenseEntry>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/expenses"
        emitAll(
            db.collection("users").document(uid).collection("expenses")
                .orderBy("updatedAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(ExpenseEntry::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStream(uid, path, OperationType.LIST)
        )
    }

    suspend fun addExpense(
        title: String,
        amount: Double,
        entryType: String,
        category: String,
        dateLabel: String,
    ): Result<Unit> {
        var path = "users/expenses"
        return try {
            val uid = requireUserId()
            val safeType = if (entryType in listOf("expense", "income", "savings")) entryType else "expense"
            val ref = db.collection("users").document(uid).collection("expenses").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "title" to title.trim().ifBlank { "Entry" }.take(120),
                    "amount" to amount.coerceIn(0.0, 999999999.0),
                    "entryType" to safeType,
                    "category" to category.take(60).ifBlank { "General" },
                    "dateLabel" to dateLabel.take(40).ifBlank { "Today" },
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun deleteExpense(expenseId: String): Result<Unit> {
        var path = "users/expenses/$expenseId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("expenses").document(expenseId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Bookmarks & Reading Progress ---
    fun observeBookmarks(): Flow<List<BookmarkItem>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/bookmarks"
        emitAll(
            db.collection("users").document(uid).collection("bookmarks")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { it.toObjects(BookmarkItem::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStream(uid, path, OperationType.LIST)
        )
    }

    suspend fun addBookmark(targetId: String, targetType: String, title: String, subtitle: String): Result<Unit> {
        var path = "users/bookmarks"
        return try {
            val uid = requireUserId()
            val safeId = targetId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
            val safeType = if (targetType in listOf("book", "tool", "resource")) targetType else "book"
            val ref = db.collection("users").document(uid).collection("bookmarks").document(safeId)
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "targetId" to safeId,
                    "targetType" to safeType,
                    "title" to title.take(140),
                    "subtitle" to subtitle.take(200),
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

    suspend fun removeBookmark(bookmarkId: String): Result<Unit> {
        var path = "users/bookmarks/$bookmarkId"
        return try {
            val uid = requireUserId()
            val ref = db.collection("users").document(uid).collection("bookmarks").document(bookmarkId)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeReadingProgress(): Flow<List<ReadingProgress>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/readingProgress"
        emitAll(
            db.collection("users").document(uid).collection("readingProgress")
                .snapshots()
                .map { it.toObjects(ReadingProgress::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStream(uid, path, OperationType.LIST)
        )
    }

    suspend fun saveReadingProgress(bookId: String, bookTitle: String, chapterIndex: Int, totalChapters: Int): Result<Unit> {
        var path = "users/readingProgress/$bookId"
        return try {
            val uid = requireUserId()
            val safeId = bookId.replace(Regex("[^a-zA-Z0-9_\\-]"), "_").take(120)
            val pct = if (totalChapters > 0) (((chapterIndex + 1) * 100) / totalChapters).coerceIn(0, 100) else 100
            val ref = db.collection("users").document(uid).collection("readingProgress").document(safeId)
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "bookTitle" to bookTitle.take(160),
                    "currentChapter" to chapterIndex.toLong(),
                    "progressPercent" to pct.toLong(),
                    "updatedAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }

    // --- Public Authenticated Feeds (Strict Query Alignment!) ---
    fun observePublishedBooks(): Flow<List<LibraryBookDoc>> = flow {
        val uid = requireUserId()
        val path = "books"
        emitAll(
            db.collection("books")
                .whereEqualTo("published", true)
                .snapshots()
                .map { it.toObjects(LibraryBookDoc::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStream(uid, path, OperationType.LIST)
        )
    }

    fun observeAnnouncements(): Flow<List<Announcement>> = flow {
        val uid = auth.currentUser?.uid
        val path = "announcements"
        emitAll(
            db.collection("announcements")
                .whereEqualTo("active", true)
                .snapshots()
                .map {
                    it.toObjects(Announcement::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { a -> a.createdAt?.toDate()?.time ?: 0L }
                }
                .handleFirestoreStream(uid, path, OperationType.LIST)
        )
    }

    fun observeCommunityPosts(): Flow<List<CommunityPost>> = flow {
        val uid = auth.currentUser?.uid
        val path = "communityPosts"
        emitAll(
            db.collection("communityPosts")
                .whereEqualTo("status", "approved")
                .snapshots()
                .map {
                    it.toObjects(CommunityPost::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { p -> p.createdAt?.toDate()?.time ?: 0L }
                }
                .handleFirestoreStream(uid, path, OperationType.LIST)
        )
    }

    suspend fun createCommunityPost(
        authorName: String,
        topic: String,
        title: String,
        body: String,
        mediaUrl: String = "",
        mediaType: String = "",
    ): Result<Unit> {
        var path = "communityPosts"
        return try {
            val uid = requireUserId()
            val ref = db.collection("communityPosts").document()
            path = ref.path
            val data = mutableMapOf<String, Any>(
                "userId" to uid,
                "authorName" to authorName.trim().ifBlank { "Member" }.take(80),
                "topic" to topic.take(60).ifBlank { "General" },
                "title" to title.trim().take(140),
                "body" to body.trim().take(3900),
                "status" to "approved",
                "reportCount" to 0L,
                "viewCount" to 0L,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp(),
            )
            val isHttps = mediaUrl.startsWith("https://") && mediaType in listOf("image", "video")
            val isInlineJpeg = mediaUrl.startsWith("data:image/jpeg;base64,") && mediaType == "image" && mediaUrl.length <= 450_000
            val isInlineVideo = Regex("^data:video/(mp4|webm|3gpp);base64,[A-Za-z0-9+/=]+$").matches(mediaUrl) &&
                mediaType == "video" && mediaUrl.length <= 450_000
            if (isHttps) {
                data["mediaUrl"] = mediaUrl.take(1200)
                data["mediaType"] = mediaType
            } else if (isInlineJpeg) {
                data["mediaUrl"] = mediaUrl
                data["mediaType"] = "image"
            } else if (isInlineVideo) {
                data["mediaUrl"] = mediaUrl
                data["mediaType"] = "video"
            }
            ref.set(data).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    suspend fun updateCommunityPost(postId: String, topic: String, title: String, body: String): Result<Unit> {
        val path = "communityPosts/$postId"
        return try {
            requireUserId()
            db.collection("communityPosts").document(postId)
                .update(
                    mapOf(
                        "topic" to topic.take(60).ifBlank { "General" },
                        "title" to title.trim().take(140),
                        "body" to body.trim().take(3900),
                        "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun deleteCommunityPost(postId: String): Result<Unit> {
        val path = "communityPosts/$postId"
        return try {
            requireUserId()
            db.collection("communityPosts").document(postId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun reportCommunityPost(postId: String, reason: String): Result<Unit> {
        var path = "communityReports"
        return try {
            val uid = requireUserId()
            val ref = db.collection("communityReports").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "targetPostId" to postId.take(128),
                    "reason" to reason.trim().ifBlank { "Needs review" }.take(500),
                    "status" to "open",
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

    fun observePostLikes(postId: String): Flow<Set<String>> = flow {
        val uid = auth.currentUser?.uid
        val path = "communityPosts/$postId/likes"
        emitAll(
            db.collection("communityPosts").document(postId).collection("likes")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .handleFirestoreStream(uid, path, OperationType.LIST)
        )
    }

    suspend fun togglePostLike(postId: String, currentlyLiked: Boolean): Result<Unit> {
        val uid = requireUserId()
        val path = "communityPosts/$postId/likes/$uid"
        return try {
            val ref = db.collection("communityPosts").document(postId).collection("likes").document(uid)
            if (currentlyLiked) {
                ref.delete().await()
            } else {
                ref.set(
                    mapOf(
                        "userId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (currentlyLiked) OperationType.DELETE else OperationType.CREATE, path)
            Result.failure(e)
        }
    }

    fun observePostComments(postId: String): Flow<List<CommunityComment>> = flow {
        val uid = auth.currentUser?.uid
        val path = "communityPosts/$postId/comments"
        emitAll(
            db.collection("communityPosts").document(postId).collection("comments")
                .snapshots()
                .map { snap ->
                    snap.toObjects(CommunityComment::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .handleFirestoreStream(uid, path, OperationType.LIST)
        )
    }

    suspend fun addPostComment(postId: String, authorName: String, text: String): Result<Unit> {
        var path = "communityPosts/$postId/comments"
        return try {
            val uid = requireUserId()
            val ref = db.collection("communityPosts").document(postId).collection("comments").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "authorName" to authorName.trim().ifBlank { "Member" }.take(80),
                    "text" to text.trim().take(1000),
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

    suspend fun deletePostComment(postId: String, commentId: String): Result<Unit> {
        val path = "communityPosts/$postId/comments/$commentId"
        return try {
            requireUserId()
            db.collection("communityPosts").document(postId).collection("comments").document(commentId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Community Post Views & Real-Time Notifications ---
    suspend fun incrementPostViewCount(postId: String): Result<Long> {
        val path = "communityPosts/$postId"
        return try {
            requireUserId()
            val ref = db.collection("communityPosts").document(postId)
            val newCount = db.runTransaction { tx ->
                val snap = tx.get(ref)
                if (!snap.exists()) return@runTransaction 0L
                val current = (snap.get("viewCount") as? Number)?.toLong() ?: 0L
                val next = current + 1L
                tx.update(ref, "viewCount", next)
                next
            }.await()
            Result.success(newCount)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    fun observeNotifications(): Flow<List<CommunityNotification>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/notifications"
        emitAll(
            db.collection("users").document(uid).collection("notifications")
                .orderBy("createdAt", Query.Direction.DESCENDING)
                .snapshots()
                .map { snap ->
                    snap.toObjects(CommunityNotification::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .take(50)
                }
                .handleFirestoreStream(uid, path, OperationType.LIST)
        )
    }

    suspend fun createNotification(
        targetUserId: String,
        actorName: String,
        type: String,
        postId: String,
        postTitle: String,
        message: String,
    ): Result<Unit> {
        val safeTarget = targetUserId.trim()
        val safeType = if (type in listOf("like", "comment", "views")) type else "like"
        var path = "users/$safeTarget/notifications"
        return try {
            val uid = requireUserId()
            if (safeTarget.isBlank() || safeTarget == uid) return Result.success(Unit)
            val ref = db.collection("users").document(safeTarget).collection("notifications").document()
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to safeTarget,
                    "actorId" to uid,
                    "actorName" to actorName.trim().ifBlank { "Member" }.take(80),
                    "type" to safeType,
                    "postId" to postId.take(128),
                    "postTitle" to postTitle.take(140),
                    "message" to message.trim().ifBlank { "New activity on your post." }.take(300),
                    "read" to false,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            // Non-blocking best effort: don't fail likes/comments if notification write fails
            Result.failure(e)
        }
    }

    suspend fun markNotificationRead(notifId: String): Result<Unit> {
        val path = "users/notifications/$notifId"
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("notifications").document(notifId)
                .update("read", true)
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun markAllNotificationsRead(notifIds: List<String>): Result<Unit> {
        return try {
            val uid = requireUserId()
            val batch = db.batch()
            notifIds.take(40).forEach { id ->
                val ref = db.collection("users").document(uid).collection("notifications").document(id)
                batch.update(ref, "read", true)
            }
            if (notifIds.isNotEmpty()) batch.commit().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteNotification(notifId: String): Result<Unit> {
        val path = "users/notifications/$notifId"
        return try {
            val uid = requireUserId()
            db.collection("users").document(uid).collection("notifications").document(notifId)
                .delete()
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    // --- Admin Actions (Protected by Firestore Rules isAdmin()) ---
    suspend fun adminAddBook(
        title: String,
        author: String,
        category: String,
        description: String,
        coverKey: String,
        chapterTitle: String,
        chapterContent: String,
    ): Result<Unit> {
        var path = "books"
        return try {
            requireUserId()
            val ref = db.collection("books").document()
            path = ref.path
            ref.set(
                mapOf(
                    "title" to title.trim().take(160),
                    "author" to author.trim().ifBlank { "Evernia World Editorial" }.take(120),
                    "category" to category.take(60),
                    "description" to description.take(1200),
                    "coverKey" to coverKey.take(40),
                    "chapterTitle" to chapterTitle.take(160),
                    "chapterContent" to chapterContent.take(29000),
                    "published" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun adminDeleteBook(bookId: String): Result<Unit> {
        var path = "books/$bookId"
        return try {
            requireUserId()
            db.collection("books").document(bookId).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    suspend fun adminAddAnnouncement(title: String, body: String, category: String): Result<Unit> {
        var path = "announcements"
        return try {
            requireUserId()
            val ref = db.collection("announcements").document()
            path = ref.path
            ref.set(
                mapOf(
                    "title" to title.trim().take(140),
                    "body" to body.trim().take(2000),
                    "category" to category.take(60).ifBlank { "Update" },
                    "active" to true,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp(),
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

    suspend fun adminDeleteAnnouncement(id: String): Result<Unit> {
        var path = "announcements/$id"
        return try {
            requireUserId()
            db.collection("announcements").document(id).delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeAdminReports(): Flow<List<CommunityReport>> = flow {
        val uid = requireUserId()
        val path = "communityReports"
        emitAll(
            db.collection("communityReports")
                .snapshots()
                .map { it.toObjects(CommunityReport::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE) }
                .handleFirestoreStream(uid, path, OperationType.LIST)
        )
    }

    suspend fun adminHidePost(postId: String): Result<Unit> {
        var path = "communityPosts/$postId"
        return try {
            requireUserId()
            db.collection("communityPosts").document(postId)
                .update(mapOf("status" to "hidden", "updatedAt" to FieldValue.serverTimestamp()))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    suspend fun adminResolveReport(reportId: String): Result<Unit> {
        var path = "communityReports/$reportId"
        return try {
            requireUserId()
            db.collection("communityReports").document(reportId)
                .update(mapOf("status" to "reviewed"))
                .await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, path)
            Result.failure(e)
        }
    }

    // --- Community Follow & 1-to-1 Direct Messages ---
    fun directChatId(uidA: String, uidB: String): String =
        listOf(uidA.trim(), uidB.trim()).sorted().joinToString("__")

    fun observeFollowing(): Flow<Set<String>> = flow {
        val uid = requireUserId()
        val path = "users/$uid/following"
        emitAll(
            db.collection("users").document(uid).collection("following")
                .snapshots()
                .map { snap -> snap.documents.map { it.id }.toSet() }
                .handleFirestoreStream(uid, path, OperationType.LIST)
        )
    }

    suspend fun followUser(targetUserId: String, targetName: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val cleanTarget = targetUserId.trim()
            if (cleanTarget.isBlank() || cleanTarget == uid) {
                return Result.failure(Exception("Cannot follow yourself."))
            }
            val ref = db.collection("users").document(uid).collection("following").document(cleanTarget)
            path = ref.path
            ref.set(
                mapOf(
                    "userId" to uid,
                    "targetUserId" to cleanTarget,
                    "targetName" to targetName.trim().ifBlank { "Member" }.take(80),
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

    suspend fun unfollowUser(targetUserId: String): Result<Unit> {
        var path = "users"
        return try {
            val uid = requireUserId()
            val cleanTarget = targetUserId.trim()
            val ref = db.collection("users").document(uid).collection("following").document(cleanTarget)
            path = ref.path
            ref.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, path)
            Result.failure(e)
        }
    }

    fun observeDirectChats(): Flow<List<DirectChat>> = flow {
        val uid = requireUserId()
        val path = "directChats"
        emitAll(
            db.collection("directChats")
                .whereArrayContains("participants", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DirectChat::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedByDescending { it.updatedAt?.toDate()?.time ?: 0L }
                }
                .handleFirestoreStream(uid, path, OperationType.LIST)
        )
    }

    fun observeDirectMessages(peerUserId: String): Flow<List<DirectMessage>> = flow {
        val uid = requireUserId()
        val cleanPeer = peerUserId.trim()
        if (cleanPeer.isBlank() || cleanPeer == uid) {
            emit(emptyList())
            return@flow
        }
        val chatId = directChatId(uid, cleanPeer)
        val path = "directChats/$chatId/messages"
        emitAll(
            db.collection("directChats").document(chatId).collection("messages")
                .whereArrayContains("participants", uid)
                .snapshots()
                .map { snap ->
                    snap.toObjects(DirectMessage::class.java, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                        .sortedBy { it.createdAt?.toDate()?.time ?: 0L }
                }
                .handleFirestoreStream(uid, path, OperationType.LIST)
        )
    }

    suspend fun sendDirectMessage(
        peerUserId: String,
        peerName: String,
        myName: String,
        text: String,
    ): Result<Unit> {
        var path = "directChats"
        return try {
            val uid = requireUserId()
            val cleanPeer = peerUserId.trim()
            val cleanText = text.trim().take(2000)
            if (cleanPeer.isBlank() || cleanPeer == uid) {
                return Result.failure(Exception("Cannot send a message to yourself."))
            }
            if (cleanText.isBlank()) {
                return Result.failure(Exception("Message cannot be empty."))
            }
            val sorted = listOf(uid, cleanPeer).sorted()
            val chatId = sorted.joinToString("__")
            val chatRef = db.collection("directChats").document(chatId)
            val msgRef = chatRef.collection("messages").document()
            path = chatRef.path

            val myCleanName = myName.trim().ifBlank { "Member" }.take(80)
            val peerCleanName = peerName.trim().ifBlank { "Member" }.take(80)
            val peerAName = if (sorted[0] == uid) myCleanName else peerCleanName
            val peerBName = if (sorted[1] == uid) myCleanName else peerCleanName

            val existing = chatRef.get().await()
            if (!existing.exists()) {
                chatRef.set(
                    mapOf(
                        "participants" to sorted,
                        "peerAName" to peerAName,
                        "peerBName" to peerBName,
                        "lastMessage" to cleanText.take(500),
                        "lastSenderId" to uid,
                        "createdAt" to FieldValue.serverTimestamp(),
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            } else {
                chatRef.update(
                    mapOf(
                        "peerAName" to peerAName,
                        "peerBName" to peerBName,
                        "lastMessage" to cleanText.take(500),
                        "lastSenderId" to uid,
                        "updatedAt" to FieldValue.serverTimestamp(),
                    )
                ).await()
            }
            path = msgRef.path
            msgRef.set(
                mapOf(
                    "participants" to sorted,
                    "senderId" to uid,
                    "senderName" to myCleanName,
                    "text" to cleanText,
                    "createdAt" to FieldValue.serverTimestamp(),
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, path)
            Result.failure(e)
        }
    }
}
