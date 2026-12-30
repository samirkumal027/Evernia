package com.example.ui.viewmodel

import android.graphics.Bitmap
import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.app.PreferencesManager
import com.example.app.UserPrefs
import com.example.data.AiStreamState
import com.example.data.Announcement
import com.example.data.BookmarkItem
import com.example.data.ChatMessage
import com.example.data.CommunityPost
import com.example.data.CommunityReport
import com.example.data.Conversation
import com.example.data.EverniaRepository
import com.example.data.ExpenseEntry
import com.example.data.Flashcard
import com.example.BuildConfig
import com.example.data.KumalAiRepository
import com.example.data.LibraryBookDoc
import com.example.data.LiveWebSummaryService
import com.example.data.NetworkServices
import com.example.data.QuizQuestion
import com.example.data.ReadingProgress
import com.example.data.UiState
import com.example.data.WeatherData
import com.example.data.WorkspaceNote
import com.example.data.WorkspaceTask
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Job
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

private const val TAG = "EverniaViewModel"

class EverniaViewModel(
    private val repository: EverniaRepository,
    private val aiRepository: KumalAiRepository,
    private val prefsManager: PreferencesManager,
    val signedInUid: String?,
    val userEmail: String?,
    val isEmailVerified: Boolean,
    val userDisplayName: String,
    val userPhotoUrl: String,
    val isAdmin: Boolean,
) : ViewModel() {

    val prefs: StateFlow<UserPrefs> = prefsManager.prefsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UserPrefs())

    private val _statusBanner = MutableStateFlow<String?>(null)
    val statusBanner: StateFlow<String?> = _statusBanner.asStateFlow()

    private val _activeDisplayName = MutableStateFlow(userDisplayName)
    val activeDisplayName: StateFlow<String> = _activeDisplayName.asStateFlow()

    private val _usernameCheckState = MutableStateFlow<String?>(null)
    val usernameCheckState: StateFlow<String?> = _usernameCheckState.asStateFlow()

    private val _usernameSuggestions = MutableStateFlow<List<String>>(emptyList())
    val usernameSuggestions: StateFlow<List<String>> = _usernameSuggestions.asStateFlow()

    private val _isUsernameSaving = MutableStateFlow(false)
    val isUsernameSaving: StateFlow<Boolean> = _isUsernameSaving.asStateFlow()

    fun clearUsernameFeedback() {
        _usernameCheckState.value = null
        _usernameSuggestions.value = emptyList()
    }

    fun claimUniqueUsername(raw: String, isGuestSession: Boolean, onSuccess: () -> Unit = {}) {
        val validationError = com.example.data.UsernameRules.validate(raw)
        if (validationError != null) {
            _usernameCheckState.value = validationError
            _usernameSuggestions.value = emptyList()
            return
        }
        val clean = raw.trim()
        val key = com.example.data.UsernameRules.normalizeKey(clean)
        val localTaken = prefs.value.claimedUsernames.map { com.example.data.UsernameRules.normalizeKey(it) }.toSet()

        if (isGuestSession || signedInUid.isNullOrBlank()) {
            val currentKey = com.example.data.UsernameRules.normalizeKey(prefs.value.guestName)
            if (key in localTaken && key != currentKey) {
                _usernameCheckState.value = "Username \"$clean\" is unavailable. Choose another below:"
                _usernameSuggestions.value = com.example.data.UsernameRules.generateSuggestions(clean, localTaken)
                return
            }
            viewModelScope.launch {
                prefsManager.updateGuestName(clean)
                _activeDisplayName.value = clean
                _usernameCheckState.value = null
                _usernameSuggestions.value = emptyList()
                showBanner("Username updated to \"$clean\".")
                onSuccess()
            }
            return
        }

        viewModelScope.launch {
            _isUsernameSaving.value = true
            val res = repository.claimUniqueUsername(clean, _activeDisplayName.value)
            res.onSuccess { confirmed ->
                prefsManager.registerClaimedUsernameLocal(confirmed)
                _activeDisplayName.value = confirmed
                _usernameCheckState.value = null
                _usernameSuggestions.value = emptyList()
                showBanner("Username \"$confirmed\" is now uniquely yours!")
                onSuccess()
            }.onFailure { err ->
                if (err.message == "USERNAME_TAKEN") {
                    _usernameCheckState.value = "Username \"$clean\" is unavailable (already taken, case-insensitive)."
                    _usernameSuggestions.value = repository.findAvailableUsernameSuggestions(clean, localTaken + key)
                } else {
                    _usernameCheckState.value = err.message ?: "Could not check username right now."
                }
            }
            _isUsernameSaving.value = false
        }
    }

    fun clearBanner() {
        _statusBanner.value = null
    }

    fun showBanner(msg: String) {
        _statusBanner.value = msg
    }

    // --- Firestore Streams (Strictly Authenticated Only!) ---
    private fun <T> observeOrEmpty(
        enabled: Boolean,
        source: () -> kotlinx.coroutines.flow.Flow<List<T>>,
        fallbackLabel: String,
    ): StateFlow<UiState<List<T>>> {
        if (!enabled || signedInUid.isNullOrBlank()) {
            return MutableStateFlow<UiState<List<T>>>(UiState.Success(emptyList())).asStateFlow()
        }
        return source()
            .map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(UiState.Error(root.message ?: "Failed to load $fallbackLabel"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    }

    val conversationsState: StateFlow<UiState<List<Conversation>>> =
        observeOrEmpty(true, { repository.observeConversations() }, "conversations")

    val notesState: StateFlow<UiState<List<WorkspaceNote>>> =
        observeOrEmpty(true, { repository.observeNotes() }, "notes")

    val tasksState: StateFlow<UiState<List<WorkspaceTask>>> =
        observeOrEmpty(true, { repository.observeTasks() }, "tasks")

    val expensesState: StateFlow<UiState<List<ExpenseEntry>>> =
        observeOrEmpty(true, { repository.observeExpenses() }, "expenses")

    val bookmarksState: StateFlow<UiState<List<BookmarkItem>>> =
        observeOrEmpty(true, { repository.observeBookmarks() }, "bookmarks")

    val readingProgressState: StateFlow<UiState<List<ReadingProgress>>> =
        observeOrEmpty(true, { repository.observeReadingProgress() }, "reading progress")

    val remoteBooksState: StateFlow<UiState<List<LibraryBookDoc>>> =
        observeOrEmpty(true, { repository.observePublishedBooks() }, "library books")

    // --- Public Read-Only Streams (Available to Guests & Signed-in Users; Writes Stay Auth-Gated) ---
    private fun <T> observePublicOrEmpty(
        source: () -> kotlinx.coroutines.flow.Flow<List<T>>,
        fallbackLabel: String,
    ): StateFlow<UiState<List<T>>> {
        return source()
            .map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val root = firestoreError ?: error
                emit(UiState.Error(root.message ?: "Failed to load $fallbackLabel"))
            }
            .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000L), UiState.Loading)
    }

    val announcementsState: StateFlow<UiState<List<Announcement>>> =
        observePublicOrEmpty({ repository.observeAnnouncements() }, "announcements")

    val communityPostsState: StateFlow<UiState<List<CommunityPost>>> =
        observePublicOrEmpty({ repository.observeCommunityPosts() }, "community posts")

    val notificationsState: StateFlow<UiState<List<com.example.data.CommunityNotification>>> =
        observeOrEmpty(true, { repository.observeNotifications() }, "notifications")

    private val seenPostViews = mutableSetOf<String>()
    private val viralMilestones = setOf(10L, 50L, 100L, 500L, 1_000L, 5_000L, 10_000L)

    val adminReportsState: StateFlow<UiState<List<CommunityReport>>> =
        observeOrEmpty(isAdmin, { repository.observeAdminReports() }, "moderation reports")

    init {
        if (!signedInUid.isNullOrBlank()) {
            viewModelScope.launch {
                repository.ensureUserProfile(
                    displayName = userDisplayName,
                    email = userEmail.orEmpty(),
                    photoUrl = userPhotoUrl,
                )
            }
        }
    }

    // --- Kumal Chat State (works in both signed-in & guest session; persists to Firestore when signed in) ---
    private val _activeConvId = MutableStateFlow<String?>(null)
    val activeConvId: StateFlow<String?> = _activeConvId.asStateFlow()

    private val _localMessages = MutableStateFlow<List<ChatMessage>>(emptyList())
    val localMessages: StateFlow<List<ChatMessage>> = _localMessages.asStateFlow()

    private val _chatAiState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val chatAiState: StateFlow<AiStreamState> = _chatAiState.asStateFlow()

    private val _toolAiState = MutableStateFlow<AiStreamState>(AiStreamState.Idle)
    val toolAiState: StateFlow<AiStreamState> = _toolAiState.asStateFlow()

    private val _lastChatPrompt = MutableStateFlow("")
    val lastChatPrompt: StateFlow<String> = _lastChatPrompt.asStateFlow()

    private val _isFetchingWebSummary = MutableStateFlow(false)
    val isFetchingWebSummary: StateFlow<Boolean> = _isFetchingWebSummary.asStateFlow()

    private var messagesJob: Job? = null
    private var lastUserPrompt: String = ""

    fun selectConversation(convId: String?, resetAiState: Boolean = true) {
        _activeConvId.value = convId
        if (resetAiState) {
            _chatAiState.value = AiStreamState.Idle
        }
        messagesJob?.cancel()
        if (convId == null || signedInUid.isNullOrBlank()) {
            _localMessages.value = emptyList()
            return
        }
        messagesJob = viewModelScope.launch {
            repository.observeMessages(convId)
                .catch { error ->
                    val fe = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (fe == null && error is CancellationException) throw error
                    Log.e(TAG, "Error observing chat messages", error)
                }
                .collect { msgs -> _localMessages.value = msgs }
        }
    }

    fun startNewChat() {
        selectConversation(null)
    }

    private fun formatAiErrorMessage(e: Exception, fallback: String): String {
        val raw = e.localizedMessage?.takeIf { it.isNotBlank() } ?: fallback
        val causeChain = generateSequence<Throwable>(e) { it.cause }
            .joinToString(" ") { "${it::class.java.simpleName}: ${it.message.orEmpty()}" }
            .lowercase()
        return when {
            "unknownhost" in causeChain ||
                "connectexception" in causeChain ||
                "unable to resolve host" in causeChain ||
                "no address associated" in causeChain ||
                "failed to connect" in causeChain ||
                "network is unreachable" in causeChain ||
                "networkerror" in causeChain ->
                "Offline — Could not reach AI server. Check Wi-Fi or mobile data and tap Retry."
            "app check" in causeChain || "attestation" in causeChain || "recaptcha" in causeChain || Regex("\\b403\\b").containsMatchIn(causeChain) -> {
                if (BuildConfig.DEBUG) {
                    "App Check rejected this Debug APK ($raw). Tap 'Copy Debug Token' below and register it in Firebase Console → App Check → Apps → com.aistudio.everniaworld.kvrxmp → Manage debug tokens."
                } else {
                    "Firebase App Check rejected this Release APK ($raw). Register this APK's SHA-1 / SHA-256 (tap 'Copy SHA / Info' below) in Firebase Console → Project Settings & Google Cloud reCAPTCHA Enterprise, then retry."
                }
            }
            "quota" in causeChain || "resource_exhausted" in causeChain || Regex("\\b429\\b").containsMatchIn(causeChain) ->
                "AI service is temporarily busy (rate limit). Please retry in a few seconds. ($raw)"
            else -> raw
        }
    }

    private val _chatDeepMode = MutableStateFlow(false)
    val chatDeepMode: StateFlow<Boolean> = _chatDeepMode.asStateFlow()

    fun setChatDeepMode(enabled: Boolean) {
        _chatDeepMode.value = enabled
    }

    fun sendChatMessage(
        text: String,
        image: Bitmap? = null,
        appendUserMessage: Boolean = true,
    ) {
        val clean = text.trim()
        if (clean.isBlank() && image == null) return
        lastUserPrompt = clean.ifBlank { "Please describe and analyze this image." }
        _lastChatPrompt.value = lastUserPrompt
        val userEntry = ChatMessage(role = "user", text = lastUserPrompt, hasImage = image != null)

        val currentHistory = _localMessages.value.map { it.role to it.text }
        val initialConvId = _activeConvId.value
        val showLocallyFirst = signedInUid.isNullOrBlank() || initialConvId == null
        if (appendUserMessage && showLocallyFirst) {
            _localMessages.value = _localMessages.value + userEntry
        }

        viewModelScope.launch {
            _chatAiState.value = AiStreamState.Loading
            var convId = initialConvId
            if (appendUserMessage && !signedInUid.isNullOrBlank()) {
                try {
                    if (convId == null) {
                        val created = repository.createConversation(
                            title = lastUserPrompt.take(48),
                            departmentTag = "Kumal AI",
                        )
                        created.onSuccess { id ->
                            convId = id
                            _activeConvId.value = id
                            selectConversation(id, resetAiState = false)
                        }.onFailure { err ->
                            Log.w(TAG, "Firestore createConversation failed; continuing locally", err)
                        }
                    }
                    convId?.let { id ->
                        repository.appendMessage(id, "user", lastUserPrompt, image != null)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Firestore chat sync failed; continuing AI request", e)
                }
            }

            try {
                val fullReply = aiRepository.streamChat(
                    history = currentHistory,
                    userPrompt = lastUserPrompt,
                    attachedImage = image,
                    thinkHarder = _chatDeepMode.value,
                    onChunk = { partial ->
                        _chatAiState.value = AiStreamState.Streaming(partial)
                    },
                )
                if (fullReply.isNotBlank()) {
                    _chatAiState.value = AiStreamState.Idle
                    if (signedInUid.isNullOrBlank() || convId == null) {
                        _localMessages.value = _localMessages.value + ChatMessage(role = "model", text = fullReply)
                    } else {
                        val appendRes = repository.appendMessage(convId!!, "model", fullReply, false)
                        if (appendRes.isFailure) {
                            _localMessages.value = _localMessages.value + ChatMessage(role = "model", text = fullReply)
                        }
                    }
                } else {
                    _chatAiState.value = AiStreamState.Error("Kumal Chat returned an empty response. Please try again.")
                }
            } catch (e: TimeoutCancellationException) {
                Log.e(TAG, "Kumal Chat timed out", e)
                _chatAiState.value = AiStreamState.Error("Response timed out. Check your internet connection and tap Retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Kumal Chat failed", e)
                _chatAiState.value = AiStreamState.Error(formatAiErrorMessage(e, "Kumal Chat could not respond right now."))
            }
        }
    }

    fun regenerateLastChat() {
        if (lastUserPrompt.isNotBlank()) sendChatMessage(lastUserPrompt, appendUserMessage = false)
    }

    fun fetchWebSummaryForLastPrompt() {
        val query = lastUserPrompt.trim()
        if (query.isBlank() || _isFetchingWebSummary.value) return
        viewModelScope.launch {
            _isFetchingWebSummary.value = true
            try {
                val res = LiveWebSummaryService.searchSummary(query)
                if (res != null) {
                    val relatedBlock = if (res.relatedLinks.isNotEmpty()) {
                        "\n\n**Related:**\n" + res.relatedLinks.joinToString("\n") { (t, _) -> "• $t" }
                    } else ""
                    val formatted = buildString {
                        append("**${res.title}**\n")
                        append("_Live Web Reference • ${res.sourceName}_\n\n")
                        append(res.summary)
                        append(relatedBlock)
                        append("\n\nSource: ${res.sourceUrl}")
                    }
                    _chatAiState.value = AiStreamState.Idle
                    val msg = ChatMessage(role = "model", text = formatted)
                    val convId = _activeConvId.value
                    if (signedInUid.isNullOrBlank() || convId == null) {
                        _localMessages.value = _localMessages.value + msg
                    } else {
                        val saveRes = repository.appendMessage(convId, "model", formatted, false)
                        if (saveRes.isFailure) {
                            _localMessages.value = _localMessages.value + msg
                        }
                    }
                } else {
                    _chatAiState.value = AiStreamState.Error(
                        "No instant web summary found for \"$query\". Try tapping Google, ChatGPT, Gemini, or Claude below."
                    )
                }
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.w(TAG, "Web summary lookup failed", e)
                _chatAiState.value = AiStreamState.Error(
                    "Could not reach web reference right now. Check internet or try Google/ChatGPT/Gemini below."
                )
            } finally {
                _isFetchingWebSummary.value = false
            }
        }
    }

    // --- In-Chat AI Image Generation (gemini-nano-banana-2.1) ---
    private val _chatGeneratedImages = MutableStateFlow<Map<String, Bitmap>>(emptyMap())
    val chatGeneratedImages: StateFlow<Map<String, Bitmap>> = _chatGeneratedImages.asStateFlow()

    private val _chatImageLoading = MutableStateFlow(false)
    val chatImageLoading: StateFlow<Boolean> = _chatImageLoading.asStateFlow()

    private val _chatImageError = MutableStateFlow<String?>(null)
    val chatImageError: StateFlow<String?> = _chatImageError.asStateFlow()

    fun clearChatImageError() {
        _chatImageError.value = null
    }

    fun sendChatImageMessage(
        prompt: String,
        referenceImage: Bitmap? = null,
        aspectRatioKey: String = "1:1",
    ) {
        val clean = prompt.trim()
        if (clean.isBlank() && referenceImage == null) return
        val effectivePrompt = clean.ifBlank { "Enhance and creatively restyle this image." }
        val userLabel = if (referenceImage != null) "Edit image: $effectivePrompt" else "Generate image: $effectivePrompt"
        val userEntry = ChatMessage(role = "user", text = userLabel, hasImage = referenceImage != null)

        val initialConvId = _activeConvId.value
        if (signedInUid.isNullOrBlank() || initialConvId == null) {
            _localMessages.value = _localMessages.value + userEntry
        }

        viewModelScope.launch {
            _chatImageLoading.value = true
            _chatImageError.value = null
            var convId = initialConvId
            if (!signedInUid.isNullOrBlank()) {
                try {
                    if (convId == null) {
                        val created = repository.createConversation(
                            title = userLabel.take(48),
                            departmentTag = "Kumal AI",
                        )
                        created.onSuccess { id ->
                            convId = id
                            _activeConvId.value = id
                            selectConversation(id)
                        }
                    }
                    convId?.let { id ->
                        repository.appendMessage(id, "user", userLabel, referenceImage != null)
                    }
                } catch (e: CancellationException) {
                    throw e
                } catch (e: Exception) {
                    Log.w(TAG, "Firestore image chat sync failed; continuing AI generation", e)
                }
            }

            try {
                val bitmap = aiRepository.generateAiImage(effectivePrompt, referenceImage, aspectRatioKey)
                if (bitmap != null) {
                    val imgTag = "img_${System.currentTimeMillis()}"
                    _chatGeneratedImages.value = _chatGeneratedImages.value + (imgTag to bitmap)
                    val markerText = "[[EVERNIA_IMG:$imgTag]] $effectivePrompt"
                    if (signedInUid.isNullOrBlank() || convId == null) {
                        _localMessages.value = _localMessages.value + ChatMessage(
                            id = imgTag,
                            role = "model",
                            text = markerText,
                            hasImage = true,
                        )
                    } else {
                        val appendRes = repository.appendMessage(convId!!, "model", markerText, true)
                        if (appendRes.isFailure) {
                            _localMessages.value = _localMessages.value + ChatMessage(
                                id = imgTag,
                                role = "model",
                                text = markerText,
                                hasImage = true,
                            )
                        }
                    }
                } else {
                    _chatImageError.value = "No image was returned by the model. Please try a different prompt."
                }
            } catch (e: TimeoutCancellationException) {
                _chatImageError.value = "Image generation timed out after 60 seconds. Please try again."
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "In-chat AI image generation failed", e)
                _chatImageError.value = formatAiErrorMessage(e, "AI image generation failed. Check quota or billing plan.")
            } finally {
                _chatImageLoading.value = false
            }
        }
    }

    fun renameConversation(convId: String, title: String) {
        viewModelScope.launch {
            repository.updateConversationMeta(convId, title = title)
                .onFailure { showBanner(it.message ?: "Failed to rename chat.") }
        }
    }

    fun toggleSaveConversation(conv: Conversation) {
        viewModelScope.launch {
            repository.updateConversationMeta(conv.id, saved = !conv.saved)
                .onSuccess { showBanner(if (!conv.saved) "Conversation saved." else "Removed from saved.") }
                .onFailure { showBanner(it.message ?: "Failed to update chat.") }
        }
    }

    fun deleteConversation(convId: String) {
        viewModelScope.launch {
            repository.deleteConversation(convId)
                .onSuccess {
                    if (_activeConvId.value == convId) startNewChat()
                    showBanner("Conversation deleted.")
                }
                .onFailure { showBanner(it.message ?: "Failed to delete chat.") }
        }
    }

    // --- Tool / Library AI Helper ---
    fun runToolAiPrompt(prompt: String, attachedImage: Bitmap? = null) {
        if (prompt.isBlank() && attachedImage == null) return
        viewModelScope.launch {
            _toolAiState.value = AiStreamState.Loading
            try {
                val reply = aiRepository.streamSinglePrompt(prompt, attachedImage) { partial ->
                    _toolAiState.value = AiStreamState.Streaming(partial)
                }
                if (reply.isNotBlank()) {
                    _toolAiState.value = AiStreamState.Done(reply)
                } else {
                    _toolAiState.value = AiStreamState.Error("Model returned an empty response.")
                }
            } catch (e: TimeoutCancellationException) {
                _toolAiState.value = AiStreamState.Error("Request timed out. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Tool AI failed", e)
                _toolAiState.value = AiStreamState.Error(formatAiErrorMessage(e, "AI service error."))
            }
        }
    }

    fun resetToolAi() {
        _toolAiState.value = AiStreamState.Idle
    }

    // --- AI Image Generation (gemini-nano-banana-2.1 via Firebase AI Logic) ---
    private val _aiImageState = MutableStateFlow<UiState<Bitmap>>(UiState.Idle)
    val aiImageState: StateFlow<UiState<Bitmap>> = _aiImageState.asStateFlow()

    fun generateCreativeImage(
        prompt: String,
        referenceImage: Bitmap? = null,
        aspectRatioKey: String = "1:1",
    ) {
        val clean = prompt.trim()
        if (clean.isBlank() && referenceImage == null) return
        viewModelScope.launch {
            _aiImageState.value = UiState.Loading
            try {
                val bitmap = aiRepository.generateAiImage(clean, referenceImage, aspectRatioKey)
                if (bitmap != null) {
                    _aiImageState.value = UiState.Success(bitmap)
                } else {
                    _aiImageState.value = UiState.Error("No image was returned by the model. Try adjusting your prompt.")
                }
            } catch (e: TimeoutCancellationException) {
                _aiImageState.value = UiState.Error("Image generation timed out after 60 seconds. Please retry.")
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                Log.e(TAG, "Creative image generation failed", e)
                _aiImageState.value = UiState.Error(
                    e.localizedMessage ?: "Image generation failed. Please check quota or billing plan."
                )
            }
        }
    }

    fun resetAiImage() {
        _aiImageState.value = UiState.Idle
    }

    // --- AI Quiz & Flashcards (with anti-repetition history & custom count!) ---
    private val _quizState = MutableStateFlow<UiState<List<QuizQuestion>>>(UiState.Idle)
    val quizState: StateFlow<UiState<List<QuizQuestion>>> = _quizState.asStateFlow()
    private val seenQuizHistory = mutableMapOf<String, MutableList<String>>()

    fun generateQuiz(topic: String, attachedImage: Bitmap? = null, count: Int = 15) {
        val key = topic.trim().lowercase().ifBlank { "_photo_quiz" }
        val seen = seenQuizHistory.getOrPut(key) { mutableListOf() }
        viewModelScope.launch {
            _quizState.value = UiState.Loading
            try {
                val questions = aiRepository.generateQuiz(
                    topic = topic,
                    attachedImage = attachedImage,
                    count = count,
                    excludeQuestions = seen.toList(),
                )
                questions.forEach { q ->
                    if (seen.none { it.equals(q.question, ignoreCase = true) }) {
                        seen.add(q.question)
                    }
                }
                if (seen.size > 120) {
                    val trimmed = seen.takeLast(90)
                    seen.clear()
                    seen.addAll(trimmed)
                }
                _quizState.value = UiState.Success(questions)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _quizState.value = UiState.Error(e.localizedMessage ?: "Failed to generate quiz.")
            }
        }
    }

    private val _flashcardState = MutableStateFlow<UiState<List<Flashcard>>>(UiState.Idle)
    val flashcardState: StateFlow<UiState<List<Flashcard>>> = _flashcardState.asStateFlow()
    private val seenFlashcardHistory = mutableMapOf<String, MutableList<String>>()

    fun generateFlashcards(topic: String, attachedImage: Bitmap? = null, count: Int = 15) {
        val key = topic.trim().lowercase().ifBlank { "_photo_cards" }
        val seen = seenFlashcardHistory.getOrPut(key) { mutableListOf() }
        viewModelScope.launch {
            _flashcardState.value = UiState.Loading
            try {
                val cards = aiRepository.generateFlashcards(
                    topic = topic,
                    attachedImage = attachedImage,
                    count = count,
                    excludeFronts = seen.toList(),
                )
                cards.forEach { c ->
                    if (seen.none { it.equals(c.front, ignoreCase = true) }) {
                        seen.add(c.front)
                    }
                }
                if (seen.size > 120) {
                    val trimmed = seen.takeLast(90)
                    seen.clear()
                    seen.addAll(trimmed)
                }
                _flashcardState.value = UiState.Success(cards)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                _flashcardState.value = UiState.Error(e.localizedMessage ?: "Failed to generate flashcards.")
            }
        }
    }

    // --- Live Network Utilities (Weather, Currency & E-Commerce Product Search) ---
    private val _weatherState = MutableStateFlow<UiState<WeatherData>>(UiState.Idle)
    val weatherState: StateFlow<UiState<WeatherData>> = _weatherState.asStateFlow()

    fun searchWeather(city: String) {
        if (city.isBlank()) return
        viewModelScope.launch {
            _weatherState.value = UiState.Loading
            NetworkServices.fetchWeather(city)
                .onSuccess { _weatherState.value = UiState.Success(it) }
                .onFailure { _weatherState.value = UiState.Error(it.message ?: "Weather unavailable.") }
        }
    }

    fun searchWeatherByCoords(lat: Double, lon: Double, cityLabel: String? = null) {
        viewModelScope.launch {
            _weatherState.value = UiState.Loading
            NetworkServices.fetchWeatherByCoords(lat, lon, cityLabel)
                .onSuccess { _weatherState.value = UiState.Success(it) }
                .onFailure { _weatherState.value = UiState.Error(it.message ?: "Weather unavailable.") }
        }
    }

    private val _currencyState = MutableStateFlow<UiState<Pair<Double, String>>>(UiState.Idle)
    val currencyState: StateFlow<UiState<Pair<Double, String>>> = _currencyState.asStateFlow()

    fun convertCurrency(amount: Double, from: String, to: String) {
        viewModelScope.launch {
            _currencyState.value = UiState.Loading
            NetworkServices.convertCurrency(amount, from, to)
                .onSuccess { _currencyState.value = UiState.Success(it) }
                .onFailure { _currencyState.value = UiState.Error(it.message ?: "Currency rate unavailable.") }
        }
    }

    private val _marketProductsState = MutableStateFlow<UiState<List<com.example.data.MarketProduct>>>(UiState.Idle)
    val marketProductsState: StateFlow<UiState<List<com.example.data.MarketProduct>>> = _marketProductsState.asStateFlow()

    private val _marketCompareState = MutableStateFlow<UiState<List<com.example.data.MarketProduct>>>(UiState.Idle)
    val marketCompareState: StateFlow<UiState<List<com.example.data.MarketProduct>>> = _marketCompareState.asStateFlow()

    private val _isUploadingMedia = MutableStateFlow(false)
    val isUploadingMedia: StateFlow<Boolean> = _isUploadingMedia.asStateFlow()

    fun searchMarketProducts(
        query: String,
        shuffleRefresh: Boolean = false,
        categoryFilter: String = "all",
    ) {
        viewModelScope.launch {
            _marketProductsState.value = UiState.Loading
            NetworkServices.searchEcommerceProducts(query, shuffleRefresh, categoryFilter)
                .onSuccess { _marketProductsState.value = UiState.Success(it) }
                .onFailure { _marketProductsState.value = UiState.Error(it.message ?: "Product search unavailable.") }
        }
    }

    fun loadMarketComparisons(category: String, excludeId: String) {
        viewModelScope.launch {
            _marketCompareState.value = UiState.Loading
            NetworkServices.fetchProductsForComparison(category, excludeId)
                .onSuccess { _marketCompareState.value = UiState.Success(it) }
                .onFailure { _marketCompareState.value = UiState.Error(it.message ?: "Comparison unavailable.") }
        }
    }

    // --- Preferences ---
    fun setThemeMode(mode: String) {
        viewModelScope.launch {
            prefsManager.setThemeMode(mode)
            if (!signedInUid.isNullOrBlank()) {
                val p = prefs.value
                repository.updateProfilePreferences(userDisplayName, p.language, mode, p.accentKey)
            }
        }
    }

    fun setAccentKey(key: String) {
        viewModelScope.launch {
            prefsManager.setAccentKey(key)
            if (!signedInUid.isNullOrBlank()) {
                val p = prefs.value
                repository.updateProfilePreferences(userDisplayName, p.language, p.themeMode, key)
            }
        }
    }

    fun setLanguage(lang: String) {
        viewModelScope.launch {
            prefsManager.setLanguage(lang)
            if (!signedInUid.isNullOrBlank()) {
                val p = prefs.value
                repository.updateProfilePreferences(userDisplayName, lang, p.themeMode, p.accentKey)
            }
        }
    }

    fun setFontKey(fontKey: String) {
        viewModelScope.launch { prefsManager.setFontKey(fontKey) }
    }

    fun setFontScaleKey(scaleKey: String) {
        viewModelScope.launch { prefsManager.setFontScaleKey(scaleKey) }
    }

    fun setReducedMotion(enabled: Boolean) {
        viewModelScope.launch { prefsManager.setReducedMotion(enabled) }
    }

    fun updateGuestName(name: String) {
        viewModelScope.launch { prefsManager.updateGuestName(name) }
    }

    fun updateGuestPhoto(photoUri: String) {
        viewModelScope.launch { prefsManager.updateGuestPhoto(photoUri) }
    }

    fun addCustomTool(
        name: String,
        description: String,
        deptId: String,
        actionType: String,
        targetValue: String,
    ) {
        val cleanName = name.trim().take(80)
        if (cleanName.isBlank()) return
        val cleanTarget = when (actionType) {
            "url" -> {
                val raw = targetValue.trim()
                if (raw.isBlank()) ""
                else if (raw.startsWith("http://", true) || raw.startsWith("https://", true)) raw
                else "https://$raw"
            }
            else -> targetValue.trim().take(1200)
        }
        val entry = com.example.data.CustomToolEntry(
            id = "custom_${System.currentTimeMillis()}",
            name = cleanName,
            description = description.trim().take(200),
            deptId = deptId.ifBlank { "everyday_tools" },
            actionType = actionType,
            targetValue = cleanTarget,
        )
        viewModelScope.launch {
            prefsManager.addCustomTool(entry)
            showBanner("Added \"$cleanName\" to your Tools.")
        }
    }

    fun deleteCustomTool(toolId: String) {
        viewModelScope.launch {
            prefsManager.deleteCustomTool(toolId)
            showBanner("Custom tool removed.")
        }
    }

    fun recordRecentTool(toolId: String) {
        viewModelScope.launch { prefsManager.recordRecentTool(toolId) }
    }

    fun recordRecentSearch(query: String) {
        viewModelScope.launch { prefsManager.recordRecentSearch(query) }
    }

    fun setReaderPreferences(fontSizeSp: Int, darkMode: Boolean) {
        viewModelScope.launch { prefsManager.setReaderPreferences(fontSizeSp, darkMode) }
    }

    // --- Workspace CRUD ---
    fun addNote(title: String, body: String, category: String) {
        if (signedInUid.isNullOrBlank()) { showBanner("Sign in with Google to save notes to cloud."); return }
        viewModelScope.launch {
            repository.addNote(title, body, category)
                .onSuccess { showBanner("Note saved.") }
                .onFailure { showBanner(it.message ?: "Failed to save note.") }
        }
    }

    fun deleteNote(id: String) {
        viewModelScope.launch {
            repository.deleteNote(id).onFailure { showBanner(it.message ?: "Delete failed.") }
        }
    }

    fun addTask(title: String, category: String, kind: String, dueDate: String = "") {
        if (signedInUid.isNullOrBlank()) { showBanner("Sign in with Google to sync tasks."); return }
        viewModelScope.launch {
            repository.addTask(title, category, kind, dueDate)
                .onSuccess { showBanner("Added to your organizer.") }
                .onFailure { showBanner(it.message ?: "Failed to add item.") }
        }
    }

    fun toggleTask(task: WorkspaceTask) {
        viewModelScope.launch {
            repository.toggleTask(task).onFailure { showBanner(it.message ?: "Update failed.") }
        }
    }

    fun deleteTask(id: String) {
        viewModelScope.launch {
            repository.deleteTask(id).onFailure { showBanner(it.message ?: "Delete failed.") }
        }
    }

    fun addExpense(title: String, amount: Double, type: String, category: String, dateLabel: String) {
        if (signedInUid.isNullOrBlank()) { showBanner("Sign in with Google to save money logs."); return }
        viewModelScope.launch {
            repository.addExpense(title, amount, type, category, dateLabel)
                .onSuccess { showBanner("Record saved.") }
                .onFailure { showBanner(it.message ?: "Save failed.") }
        }
    }

    fun deleteExpense(id: String) {
        viewModelScope.launch {
            repository.deleteExpense(id).onFailure { showBanner(it.message ?: "Delete failed.") }
        }
    }

    fun toggleBookmark(targetId: String, targetType: String, title: String, subtitle: String, isBookmarked: Boolean) {
        if (signedInUid.isNullOrBlank()) { showBanner("Sign in with Google to save bookmarks."); return }
        viewModelScope.launch {
            if (isBookmarked) {
                repository.removeBookmark(targetId).onSuccess { showBanner("Bookmark removed.") }
            } else {
                repository.addBookmark(targetId, targetType, title, subtitle).onSuccess { showBanner("Saved to bookmarks.") }
            }
        }
    }

    fun saveReadingProgress(bookId: String, bookTitle: String, chapterIndex: Int, totalChapters: Int) {
        if (signedInUid.isNullOrBlank()) return
        viewModelScope.launch {
            repository.saveReadingProgress(bookId, bookTitle, chapterIndex, totalChapters)
        }
    }

    fun createCommunityPost(topic: String, title: String, body: String) {
        if (signedInUid.isNullOrBlank()) { showBanner("Sign in with Google to post in EVERNIA WORLD Community."); return }
        viewModelScope.launch {
            repository.createCommunityPost(userDisplayName, topic, title, body)
                .onSuccess { showBanner("Post published!") }
                .onFailure { showBanner(it.message ?: "Post failed.") }
        }
    }

    fun createCommunityPostWithMedia(
        context: android.content.Context,
        topic: String,
        title: String,
        body: String,
        mediaUri: android.net.Uri?,
        externalVideoUrl: String = "",
        onDone: (Boolean, String?) -> Unit = { _, _ -> },
    ) {
        if (signedInUid.isNullOrBlank()) {
            val msg = "Sign in with Google to upload media and post."
            showBanner(msg)
            onDone(false, msg)
            return
        }
        viewModelScope.launch {
            val cleanLink = externalVideoUrl.trim()
            if (cleanLink.isNotBlank() && !cleanLink.startsWith("https://", ignoreCase = true)) {
                val msg = "Please enter a valid https:// link."
                showBanner(msg)
                onDone(false, msg)
                return@launch
            }
            val isLocalVideo = mediaUri != null &&
                context.contentResolver.getType(mediaUri).orEmpty().startsWith("video/")

            // Automated sexual / NSFW content moderation check (local keywords + Gemini vision/text)
            _isUploadingMedia.value = true
            val safety = com.example.data.ContentSafetyModerator.verifyPostSafety(
                context = context.applicationContext,
                title = title,
                body = body,
                mediaUri = mediaUri,
                isVideo = isLocalVideo,
                externalVideoUrl = cleanLink,
            )
            if (!safety.allowed) {
                _isUploadingMedia.value = false
                val msg = safety.reason.ifBlank { "Blocked: Sexual or inappropriate content is not allowed." }
                showBanner(msg)
                onDone(false, msg)
                return@launch
            }

            var mediaUrl = ""
            var mediaType = ""
            if (mediaUri != null) {
                val upload = com.example.data.FirebaseMediaStorage.uploadMedia(context.applicationContext, mediaUri)
                if (upload.isFailure) {
                    _isUploadingMedia.value = false
                    val msg = upload.exceptionOrNull()?.message ?: "Media upload failed."
                    showBanner(msg)
                    onDone(false, msg)
                    return@launch
                }
                val uploaded = upload.getOrNull()
                if (uploaded == null) {
                    _isUploadingMedia.value = false
                    val msg = "Media upload returned empty result."
                    showBanner(msg)
                    onDone(false, msg)
                    return@launch
                }
                mediaUrl = uploaded.downloadUrl
                mediaType = uploaded.mediaType
            } else if (cleanLink.isNotBlank()) {
                mediaUrl = cleanLink
                mediaType = "video"
            }
            _isUploadingMedia.value = false

            val activeName = _activeDisplayName.value.ifBlank { userDisplayName }
            repository.createCommunityPost(activeName, topic, title, body, mediaUrl, mediaType)
                .onSuccess {
                    showBanner(
                        when {
                            mediaType == "video" -> "Video post published!"
                            mediaUrl.isNotBlank() -> "Published with photo!"
                            else -> "Post published!"
                        }
                    )
                    onDone(true, null)
                }
                .onFailure {
                    val msg = it.message ?: "Post failed. Please check your connection."
                    showBanner(msg)
                    onDone(false, msg)
                }
        }
    }

    fun updateCommunityPost(
        postId: String,
        topic: String,
        title: String,
        body: String,
        onDone: (Boolean, String?) -> Unit = { _, _ -> },
    ) {
        if (signedInUid.isNullOrBlank()) {
            onDone(false, "Sign in with Google to edit posts.")
            return
        }
        viewModelScope.launch {
            repository.updateCommunityPost(postId, topic, title, body)
                .onSuccess {
                    showBanner("Post updated.")
                    onDone(true, null)
                }
                .onFailure {
                    val msg = it.message ?: "Update failed."
                    showBanner(msg)
                    onDone(false, msg)
                }
        }
    }

    fun deleteCommunityPost(postId: String) {
        if (signedInUid.isNullOrBlank()) return
        viewModelScope.launch {
            repository.deleteCommunityPost(postId)
                .onSuccess { showBanner("Post deleted.") }
                .onFailure { showBanner(it.message ?: "Delete failed.") }
        }
    }

    fun submitFeedbackOrSuggestion(
        category: String,
        message: String,
        onDone: (Boolean, String?) -> Unit = { _, _ -> },
    ) {
        if (signedInUid.isNullOrBlank()) {
            val msg = "Sign in with Google to send feedback directly to the admin."
            showBanner(msg)
            onDone(false, msg)
            return
        }
        val cleanCategory = category.trim().lowercase().replace(Regex("[^a-z0-9]+"), "_").trim('_').ifBlank { "feedback" }
        viewModelScope.launch {
            repository.reportCommunityPost("evernia_$cleanCategory", "[$category] ${message.trim()}")
                .onSuccess {
                    showBanner("Thank you! Your $category has been sent to Admin.")
                    onDone(true, null)
                }
                .onFailure {
                    val msg = it.message ?: "Could not submit $category."
                    showBanner(msg)
                    onDone(false, msg)
                }
        }
    }

    fun reportPost(postId: String, reason: String) {
        if (signedInUid.isNullOrBlank()) { showBanner("Sign in with Google to report content."); return }
        viewModelScope.launch {
            repository.reportCommunityPost(postId, reason)
                .onSuccess { showBanner("Report submitted for admin review.") }
                .onFailure { showBanner(it.message ?: "Report failed.") }
        }
    }

    fun observePostLikes(postId: String): kotlinx.coroutines.flow.Flow<Set<String>> {
        if (postId.isBlank()) {
            return kotlinx.coroutines.flow.flowOf(emptySet())
        }
        return repository.observePostLikes(postId).catch { emit(emptySet()) }
    }

    fun togglePostLike(post: CommunityPost, currentlyLiked: Boolean) {
        if (signedInUid.isNullOrBlank()) {
            showBanner("Sign in with Google to like posts.")
            return
        }
        val activeName = _activeDisplayName.value.ifBlank { userDisplayName }
        viewModelScope.launch {
            repository.togglePostLike(post.id, currentlyLiked)
                .onSuccess {
                    if (!currentlyLiked && post.userId.isNotBlank() && post.userId != signedInUid) {
                        repository.createNotification(
                            targetUserId = post.userId,
                            actorName = activeName,
                            type = "like",
                            postId = post.id,
                            postTitle = post.title,
                            message = "$activeName liked your post \"${post.title.take(60)}\".",
                        )
                    }
                }
                .onFailure { showBanner(it.message ?: "Could not update like.") }
        }
    }

    fun recordPostView(post: CommunityPost) {
        val uid = signedInUid ?: return
        if (post.id.isBlank() || post.userId == uid || !seenPostViews.add(post.id)) return
        val activeName = _activeDisplayName.value.ifBlank { userDisplayName }
        viewModelScope.launch {
            repository.incrementPostViewCount(post.id).onSuccess { newViews ->
                if (newViews in viralMilestones && post.userId.isNotBlank() && post.userId != uid) {
                    val label = if (newViews >= 100L) "Viral!" else "Trending!"
                    repository.createNotification(
                        targetUserId = post.userId,
                        actorName = activeName,
                        type = "views",
                        postId = post.id,
                        postTitle = post.title,
                        message = "$label Your post \"${post.title.take(60)}\" reached $newViews views!",
                    )
                }
            }
        }
    }

    fun observePostComments(postId: String): kotlinx.coroutines.flow.Flow<List<com.example.data.CommunityComment>> {
        if (postId.isBlank()) {
            return kotlinx.coroutines.flow.flowOf(emptyList())
        }
        return repository.observePostComments(postId).catch { emit(emptyList()) }
    }

    fun addPostComment(
        post: CommunityPost,
        text: String,
        onDone: (Boolean, String?) -> Unit = { _, _ -> },
    ) {
        if (signedInUid.isNullOrBlank()) {
            val msg = "Sign in with Google to comment."
            showBanner(msg)
            onDone(false, msg)
            return
        }
        val clean = text.trim()
        if (clean.isBlank()) {
            onDone(false, "Write a comment first.")
            return
        }
        val activeName = _activeDisplayName.value.ifBlank { userDisplayName }
        viewModelScope.launch {
            val safety = com.example.data.ContentSafetyModerator.verifyCommentSafety(clean)
            if (!safety.allowed) {
                showBanner(safety.reason)
                onDone(false, safety.reason)
                return@launch
            }
            repository.addPostComment(post.id, activeName, clean)
                .onSuccess {
                    if (post.userId.isNotBlank() && post.userId != signedInUid) {
                        repository.createNotification(
                            targetUserId = post.userId,
                            actorName = activeName,
                            type = "comment",
                            postId = post.id,
                            postTitle = post.title,
                            message = "$activeName commented on \"${post.title.take(50)}\": ${clean.take(80)}",
                        )
                    }
                    onDone(true, null)
                }
                .onFailure {
                    val msg = it.message ?: "Could not post comment."
                    showBanner(msg)
                    onDone(false, msg)
                }
        }
    }

    fun deletePostComment(postId: String, commentId: String) {
        if (signedInUid.isNullOrBlank()) return
        viewModelScope.launch {
            repository.deletePostComment(postId, commentId)
                .onSuccess { showBanner("Comment deleted.") }
                .onFailure { showBanner(it.message ?: "Delete failed.") }
        }
    }

    fun markNotificationRead(notifId: String) {
        if (signedInUid.isNullOrBlank()) return
        viewModelScope.launch { repository.markNotificationRead(notifId) }
    }

    fun markAllNotificationsRead(notifIds: List<String>) {
        if (signedInUid.isNullOrBlank() || notifIds.isEmpty()) return
        viewModelScope.launch {
            repository.markAllNotificationsRead(notifIds)
                .onSuccess { showBanner("All notifications marked as read.") }
        }
    }

    fun deleteNotification(notifId: String) {
        if (signedInUid.isNullOrBlank()) return
        viewModelScope.launch { repository.deleteNotification(notifId) }
    }

    // --- Follow & 1-to-1 Direct Messages ---
    fun observeFollowing(): kotlinx.coroutines.flow.Flow<Set<String>> =
        if (signedInUid.isNullOrBlank()) kotlinx.coroutines.flow.flowOf(emptySet())
        else repository.observeFollowing()

    fun observeDirectChats(): kotlinx.coroutines.flow.Flow<List<com.example.data.DirectChat>> =
        if (signedInUid.isNullOrBlank()) kotlinx.coroutines.flow.flowOf(emptyList())
        else repository.observeDirectChats()

    fun observeDirectMessages(peerUserId: String): kotlinx.coroutines.flow.Flow<List<com.example.data.DirectMessage>> =
        if (signedInUid.isNullOrBlank()) kotlinx.coroutines.flow.flowOf(emptyList())
        else repository.observeDirectMessages(peerUserId)

    fun toggleFollowUser(targetUserId: String, targetName: String, currentlyFollowing: Boolean) {
        if (signedInUid.isNullOrBlank()) {
            showBanner("Sign in with Google to follow creators.")
            return
        }
        val myName = userDisplayName.ifBlank { "Member" }
        viewModelScope.launch {
            if (currentlyFollowing) {
                repository.unfollowUser(targetUserId)
                    .onSuccess { showBanner("Unfollowed $targetName") }
                    .onFailure { showBanner(it.message ?: "Could not unfollow.") }
            } else {
                repository.followUser(targetUserId, targetName)
                    .onSuccess {
                        showBanner("Following $targetName!")
                        repository.createNotification(
                            targetUserId = targetUserId,
                            actorName = myName,
                            type = "follow",
                            postId = "profile_${signedInUid.orEmpty().take(24)}",
                            postTitle = "New Follower",
                            message = "$myName started following you!",
                        )
                    }
                    .onFailure { showBanner(it.message ?: "Could not follow user.") }
            }
        }
    }

    fun sendDirectMessage(
        peerUserId: String,
        peerName: String,
        text: String,
        onDone: (Boolean, String?) -> Unit = { _, _ -> },
    ) {
        if (signedInUid.isNullOrBlank()) {
            val msg = "Sign in with Google to send direct messages."
            showBanner(msg)
            onDone(false, msg)
            return
        }
        val clean = text.trim()
        if (clean.isBlank()) {
            onDone(false, "Write a message first.")
            return
        }
        val myName = userDisplayName.ifBlank { "Member" }
        viewModelScope.launch {
            val safety = com.example.data.ContentSafetyModerator.verifyCommentSafety(clean)
            if (!safety.allowed) {
                showBanner(safety.reason)
                onDone(false, safety.reason)
                return@launch
            }
            repository.sendDirectMessage(
                peerUserId = peerUserId,
                peerName = peerName,
                myName = myName,
                text = clean,
            ).onSuccess {
                repository.createNotification(
                    targetUserId = peerUserId,
                    actorName = myName,
                    type = "message",
                    postId = "dm_${signedInUid.orEmpty().take(24)}",
                    postTitle = "Direct Message",
                    message = "$myName sent you a message: ${clean.take(80)}",
                )
                onDone(true, null)
            }.onFailure { err ->
                val msg = err.message ?: "Could not send message."
                showBanner(msg)
                onDone(false, msg)
            }
        }
    }

    fun downloadCommunityMedia(
        context: android.content.Context,
        mediaUrl: String,
        title: String,
        isVideo: Boolean,
    ) {
        viewModelScope.launch {
            com.example.data.FirebaseMediaStorage.downloadMediaToDevice(
                context = context.applicationContext,
                mediaUrl = mediaUrl,
                title = title,
                isVideo = isVideo,
            ).onSuccess { msg -> showBanner(msg) }
                .onFailure { err -> showBanner(err.message ?: "Download failed.") }
        }
    }

    fun deleteAccountData(onDone: () -> Unit) {
        if (signedInUid.isNullOrBlank()) { onDone(); return }
        viewModelScope.launch {
            repository.deleteUserAccountData()
                .onSuccess {
                    showBanner("Your cloud data has been deleted.")
                    onDone()
                }
                .onFailure { showBanner(it.message ?: "Failed to delete account data.") }
        }
    }

    // --- Admin Actions ---
    fun adminAddBook(title: String, author: String, category: String, description: String, coverKey: String, chapterTitle: String, chapterContent: String) {
        viewModelScope.launch {
            repository.adminAddBook(title, author, category, description, coverKey, chapterTitle, chapterContent)
                .onSuccess { showBanner("Book published to Knowledge Library.") }
                .onFailure { showBanner(it.message ?: "Admin access required.") }
        }
    }

    fun adminDeleteBook(id: String) {
        viewModelScope.launch {
            repository.adminDeleteBook(id)
                .onSuccess { showBanner("Book removed.") }
                .onFailure { showBanner(it.message ?: "Delete failed.") }
        }
    }

    fun adminAddAnnouncement(title: String, body: String, category: String) {
        viewModelScope.launch {
            repository.adminAddAnnouncement(title, body, category)
                .onSuccess { showBanner("Announcement published.") }
                .onFailure { showBanner(it.message ?: "Publish failed.") }
        }
    }

    fun adminDeleteAnnouncement(id: String) {
        viewModelScope.launch {
            repository.adminDeleteAnnouncement(id)
                .onSuccess { showBanner("Announcement deleted.") }
                .onFailure { showBanner(it.message ?: "Delete failed.") }
        }
    }

    fun adminHidePost(postId: String) {
        viewModelScope.launch {
            repository.adminHidePost(postId)
                .onSuccess { showBanner("Post hidden from feed.") }
                .onFailure { showBanner(it.message ?: "Action failed.") }
        }
    }

    fun adminResolveReport(reportId: String) {
        viewModelScope.launch {
            repository.adminResolveReport(reportId)
                .onSuccess { showBanner("Report marked reviewed.") }
                .onFailure { showBanner(it.message ?: "Action failed.") }
        }
    }
}
