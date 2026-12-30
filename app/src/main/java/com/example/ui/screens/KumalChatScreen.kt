package com.example.ui.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.graphics.Bitmap
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ExperimentalLayoutApi
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.imePadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Bolt
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Psychology
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.BuildConfig
import com.example.app.EverniaStrings
import com.example.app.LocalIsCheckingNetwork
import com.example.app.LocalIsOnline
import com.example.app.LocalRetryNetwork
import com.example.app.OfflineNoticeCard
import com.example.app.SmartLinkOpener
import com.example.app.getAppCheckDiagnostics
import com.example.app.getLocalDebugAppCheckToken
import com.example.data.AiStreamState
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.UiState
import com.example.ui.components.FormattedMessageText
import com.example.ui.components.KumalChatLogoMark
import com.example.ui.components.decodeScaledBitmapAsync
import com.example.ui.components.latexToCleanNotebookText
import com.example.ui.theme.everniaCardBorder
import com.example.ui.viewmodel.EverniaViewModel
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.util.Locale

private val IN_CHAT_IMG_REGEX = Regex("^\\[\\[EVERNIA_IMG:([^\\]]+)\\]\\]\\s*(.*)$", RegexOption.DOT_MATCHES_ALL)

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun KumalChatScreen(
    viewModel: EverniaViewModel,
    strings: EverniaStrings,
    initialPrompt: String?,
    onInitialPromptConsumed: () -> Unit,
    isGuest: Boolean,
) {
    val context = LocalContext.current
    val isOnline = LocalIsOnline.current
    val isCheckingNetwork = LocalIsCheckingNetwork.current
    val onRetryNetwork = LocalRetryNetwork.current
    val scope = rememberCoroutineScope()
    val messages by viewModel.localMessages.collectAsStateWithLifecycle()
    val aiState by viewModel.chatAiState.collectAsStateWithLifecycle()
    val deepMode by viewModel.chatDeepMode.collectAsStateWithLifecycle()
    val lastPrompt by viewModel.lastChatPrompt.collectAsStateWithLifecycle()
    val isFetchingWeb by viewModel.isFetchingWebSummary.collectAsStateWithLifecycle()
    val convState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeConvId.collectAsStateWithLifecycle()
    val conversations = (convState as? UiState.Success<List<Conversation>>)?.data.orEmpty()

    var inputText by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var pendingOfflinePrompt by remember { mutableStateOf<String?>(null) }
    var pendingOfflineImage by remember { mutableStateOf<Bitmap?>(null) }
    var chatStatusNote by remember { mutableStateOf<String?>(null) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Conversation?>(null) }
    var renameDraft by remember { mutableStateOf("") }

    // Auto-send queued offline message the moment Wi-Fi / mobile data comes back
    LaunchedEffect(isOnline, pendingOfflinePrompt, pendingOfflineImage) {
        if (isOnline && (pendingOfflinePrompt != null || pendingOfflineImage != null)) {
            val prompt = pendingOfflinePrompt.orEmpty()
            val img = pendingOfflineImage
            pendingOfflinePrompt = null
            pendingOfflineImage = null
            viewModel.sendChatMessage(prompt, img)
        }
    }

    LaunchedEffect(chatStatusNote) {
        if (chatStatusNote != null) {
            delay(2400L)
            chatStatusNote = null
        }
    }

    val listState = rememberLazyListState()

    // Android Text-to-Speech for Read Aloud on AI replies
    var tts by remember { mutableStateOf<TextToSpeech?>(null) }
    DisposableEffect(context) {
        val engine = TextToSpeech(context) { status ->
            if (status == TextToSpeech.SUCCESS) {
                tts?.language = Locale.getDefault()
            }
        }
        tts = engine
        onDispose {
            engine.stop()
            engine.shutdown()
        }
    }

    // Consume deep-link prompt from Home command bar / Book Assistant
    LaunchedEffect(initialPrompt) {
        if (!initialPrompt.isNullOrBlank()) {
            viewModel.sendChatMessage(initialPrompt)
            onInitialPromptConsumed()
        }
    }

    val isStreaming = aiState is AiStreamState.Streaming
    val isLoading = aiState is AiStreamState.Loading
    val isError = aiState is AiStreamState.Error

    LaunchedEffect(messages.size, isLoading, isError) {
        val total = messages.size + (if (isStreaming || isLoading || isError) 1 else 0)
        if (total > 0) listState.animateScrollToItem(total - 1)
    }

    LaunchedEffect(isStreaming) {
        while (isStreaming) {
            val total = messages.size + 1
            if (total > 0) listState.scrollToItem(total - 1)
            delay(260L)
        }
    }

    val photoPicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
        if (uri != null) {
            scope.launch {
                val decoded = decodeScaledBitmapAsync(context, uri, maxSide = 768)
                if (decoded != null) attachedBitmap = decoded
            }
        }
    }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background)
            .imePadding(),
    ) {
        // Header
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 1.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 12.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                KumalChatLogoMark(size = 40.dp)
                Spacer(Modifier.width(10.dp))
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        "Kumal Chat",
                        style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.onSurface,
                    )
                    Text(
                        text = when {
                            deepMode -> "Think Harder • Deep reasoning"
                            isGuest -> "Fast Thinking • Sign in to save"
                            else -> "Fast Thinking • Instant replies"
                        },
                        style = MaterialTheme.typography.bodySmall,
                        color = if (deepMode) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = { showHistorySheet = true }, modifier = Modifier.testTag("chat_history_button")) {
                    Icon(Icons.Filled.History, contentDescription = "Conversation history")
                }
                IconButton(onClick = { viewModel.startNewChat() }, modifier = Modifier.testTag("chat_new_button")) {
                    Icon(Icons.Filled.AddComment, contentDescription = strings.newChat)
                }
            }
        }

        // Two explicit AI thinking mode options: Fast Thinking vs Think Harder
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .background(MaterialTheme.colorScheme.surface)
                .padding(horizontal = 12.dp, vertical = 6.dp),
            horizontalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            FilterChip(
                selected = !deepMode,
                onClick = { viewModel.setChatDeepMode(false) },
                label = {
                    Text(
                        text = "Fast Thinking",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Bolt,
                        contentDescription = "Fast Thinking mode",
                        modifier = Modifier.size(18.dp),
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_mode_fast_thinking"),
            )
            FilterChip(
                selected = deepMode,
                onClick = { viewModel.setChatDeepMode(true) },
                label = {
                    Text(
                        text = "Think Harder",
                        style = MaterialTheme.typography.labelLarge,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                },
                leadingIcon = {
                    Icon(
                        imageVector = Icons.Filled.Psychology,
                        contentDescription = "Think Harder mode",
                        modifier = Modifier.size(18.dp),
                    )
                },
                modifier = Modifier
                    .weight(1f)
                    .testTag("chat_mode_think_harder"),
            )
        }

        // Message List
        LazyColumn(
            state = listState,
            modifier = Modifier
                .weight(1f)
                .fillMaxWidth(),
            contentPadding = PaddingValues(16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            if (!isOnline && pendingOfflinePrompt == null && pendingOfflineImage == null) {
                item(key = "kumal_offline_notice") {
                    OfflineNoticeCard(
                        featureName = "Kumal AI",
                        isChecking = isCheckingNetwork,
                        onRetry = onRetryNetwork,
                    )
                }
            }
            if (messages.isEmpty() && aiState is AiStreamState.Idle) {
                item {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(vertical = 24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.spacedBy(14.dp),
                    ) {
                        KumalChatLogoMark(size = 76.dp)
                        Text(
                            "How can Kumal Chat help you?",
                            style = MaterialTheme.typography.headlineMedium,
                            color = MaterialTheme.colorScheme.onBackground,
                        )
                        Text(
                            text = "Ask anything in English, नेपाली, हिन्दी, or 14+ global languages — writing, coding, history, math, translation, or analyze an image.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                        ) {
                            listOf(
                                "Summarize Licchavi period in Nepal",
                                "Write a clean Kotlin LazyColumn example",
                                "Explain Compound Interest with an example",
                                "Translate 'Welcome to EVERNIA WORLD' to Nepali",
                            ).forEach { starter ->
                                AssistChip(
                                    onClick = {
                                        if (!isOnline) {
                                            pendingOfflinePrompt = starter
                                            pendingOfflineImage = null
                                            onRetryNetwork()
                                        } else {
                                            viewModel.sendChatMessage(starter)
                                        }
                                    },
                                    label = { Text(starter, style = MaterialTheme.typography.labelMedium) },
                                )
                            }
                        }
                    }
                }
            }

            items(messages, key = { it.id.ifBlank { "${it.role}_${it.hashCode()}" } }) { msg ->
                val imgMatch = IN_CHAT_IMG_REGEX.matchEntire(msg.text)
                val cleanDisplayMsg = if (imgMatch != null) {
                    msg.copy(text = imgMatch.groupValues[2].trim())
                } else msg

                ChatBubbleItem(
                    message = cleanDisplayMsg,
                    onCopy = {
                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                        cm.setPrimaryClip(ClipData.newPlainText("Kumal Chat", latexToCleanNotebookText(cleanDisplayMsg.text)))
                        chatStatusNote = "Copied reply to clipboard!"
                    },
                    onSpeak = {
                        tts?.speak(latexToCleanNotebookText(cleanDisplayMsg.text).take(3500), TextToSpeech.QUEUE_FLUSH, null, "kumal_tts")
                    },
                    onRegenerate = { viewModel.regenerateLastChat() },
                )
            }

            when (val st = aiState) {
                is AiStreamState.Loading -> {
                    item(key = "ai_loading") {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                            modifier = Modifier.padding(vertical = 8.dp),
                        ) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            Text(
                                "Kumal Chat is thinking…",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                    }
                }
                is AiStreamState.Streaming -> {
                    item(key = "ai_streaming") {
                        ChatBubbleItem(
                            message = ChatMessage(role = "model", text = st.text),
                            onCopy = {},
                            onSpeak = {},
                            onRegenerate = {},
                            isStreaming = true,
                        )
                    }
                }
                is AiStreamState.Error -> {
                    item(key = "ai_error") {
                        val isAppCheckIssue = remember(st.message) {
                            st.message.contains("App Check", ignoreCase = true) ||
                                st.message.contains("403", ignoreCase = true) ||
                                st.message.contains("reCAPTCHA", ignoreCase = true)
                        }
                        val debugToken = remember(st.message, isAppCheckIssue) {
                            if (BuildConfig.DEBUG && isAppCheckIssue) {
                                getLocalDebugAppCheckToken(context)
                            } else null
                        }
                        val queryToAsk = lastPrompt.trim()
                        val encodedQ = remember(queryToAsk) {
                            if (queryToAsk.isNotBlank()) URLEncoder.encode(queryToAsk, "UTF-8") else ""
                        }
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.12f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text("AI Service Notice", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                                Text(st.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                FlowRow(
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                    verticalArrangement = Arrangement.spacedBy(4.dp),
                                ) {
                                    TextButton(
                                        onClick = { viewModel.regenerateLastChat() },
                                        modifier = Modifier.testTag("chat_retry_ai_button"),
                                    ) {
                                        Icon(Icons.Filled.Refresh, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Retry")
                                    }
                                    if (queryToAsk.isNotBlank()) {
                                        TextButton(
                                            onClick = { viewModel.fetchWebSummaryForLastPrompt() },
                                            enabled = !isFetchingWeb,
                                            modifier = Modifier.testTag("chat_web_summary_button"),
                                        ) {
                                            if (isFetchingWeb) {
                                                CircularProgressIndicator(modifier = Modifier.size(14.dp), strokeWidth = 2.dp)
                                            } else {
                                                Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(16.dp))
                                            }
                                            Spacer(Modifier.width(4.dp))
                                            Text(if (isFetchingWeb) "Searching…" else "Web Summary")
                                        }
                                    }
                                    if (!debugToken.isNullOrBlank()) {
                                        TextButton(
                                            onClick = {
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("App Check Debug Token", debugToken))
                                                chatStatusNote = "Debug token copied! Add it in Firebase Console → App Check."
                                            },
                                            modifier = Modifier.testTag("copy_appcheck_debug_token_button"),
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Copy Token")
                                        }
                                    }
                                    if (isAppCheckIssue) {
                                        TextButton(
                                            onClick = {
                                                val report = getAppCheckDiagnostics(context, st.message)
                                                val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                cm.setPrimaryClip(ClipData.newPlainText("Evernia AI Diagnostics", report))
                                                chatStatusNote = "Copied SHA-1 / SHA-256 diagnostics!"
                                            },
                                            modifier = Modifier.testTag("copy_appcheck_sha_button"),
                                        ) {
                                            Icon(Icons.Filled.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(Modifier.width(4.dp))
                                            Text("Copy SHA / Info")
                                        }
                                    }
                                }
                                if (encodedQ.isNotBlank()) {
                                    Text(
                                        "Or ask directly in another app / web:",
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                    FlowRow(
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                        verticalArrangement = Arrangement.spacedBy(4.dp),
                                    ) {
                                        listOf(
                                            "ChatGPT" to "https://chatgpt.com/?q=$encodedQ",
                                            "Gemini" to "https://gemini.google.com/app",
                                            "Claude" to "https://claude.ai/new?q=$encodedQ",
                                            "Google" to "https://www.google.com/search?q=$encodedQ",
                                        ).forEach { (label, url) ->
                                            AssistChip(
                                                onClick = {
                                                    if (label == "Gemini") {
                                                        val cm = context.getSystemService(Context.CLIPBOARD_SERVICE) as ClipboardManager
                                                        cm.setPrimaryClip(ClipData.newPlainText("Prompt", queryToAsk))
                                                        chatStatusNote = "Prompt copied — paste in Gemini!"
                                                    }
                                                    SmartLinkOpener.openPreferNativeApp(context, url)
                                                },
                                                label = { Text(label, style = MaterialTheme.typography.labelMedium) },
                                                trailingIcon = {
                                                    Icon(
                                                        Icons.AutoMirrored.Filled.OpenInNew,
                                                        contentDescription = "Open $label",
                                                        modifier = Modifier.size(14.dp),
                                                    )
                                                },
                                                modifier = Modifier.testTag("ask_elsewhere_${label.lowercase()}"),
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                else -> Unit
            }

            if (pendingOfflinePrompt != null || pendingOfflineImage != null) {
                item(key = "offline_pending_retry_card") {
                    Surface(
                        color = MaterialTheme.colorScheme.surfaceContainerHigh,
                        shape = MaterialTheme.shapes.medium,
                        border = everniaCardBorder(1.dp),
                        modifier = Modifier.fillMaxWidth().testTag("chat_offline_retry_card"),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(
                                text = pendingOfflinePrompt?.takeIf { it.isNotBlank() } ?: "[Image attached]",
                                style = MaterialTheme.typography.bodyMedium,
                                fontWeight = FontWeight.SemiBold,
                                color = MaterialTheme.colorScheme.onSurface,
                                maxLines = 3,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "Couldn't reach Kumal AI — no internet connection. Turn on Wi-Fi or mobile data and tap Try Again.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.error,
                            )
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                TextButton(
                                    onClick = { onRetryNetwork() },
                                    enabled = !isCheckingNetwork,
                                    modifier = Modifier.testTag("chat_offline_try_again_button"),
                                ) {
                                    Text(if (isCheckingNetwork) "Checking…" else "Try Again")
                                }
                                TextButton(
                                    onClick = {
                                        pendingOfflinePrompt = null
                                        pendingOfflineImage = null
                                    },
                                ) {
                                    Text("Cancel")
                                }
                            }
                        }
                    }
                }
            }
        }

        // Transient status pill (Copied / Saved)
        chatStatusNote?.let { note ->
            Surface(
                color = MaterialTheme.colorScheme.primaryContainer,
                modifier = Modifier.fillMaxWidth(),
            ) {
                Text(
                    text = note,
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 6.dp),
                )
            }
        }

        // Attached image preview
        if (attachedBitmap != null) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
                    .padding(horizontal = 16.dp, vertical = 8.dp),
                verticalAlignment = Alignment.CenterVertically,
            ) {
                Image(
                    bitmap = attachedBitmap!!.asImageBitmap(),
                    contentDescription = "Attached image",
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .size(56.dp)
                        .clip(RoundedCornerShape(10.dp)),
                )
                Spacer(Modifier.width(10.dp))
                Text("Image attached for analysis", style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                IconButton(onClick = { attachedBitmap = null }) {
                    Icon(Icons.Filled.Close, contentDescription = "Remove image")
                }
            }
        }

        // Clean Composer (Attach Image + Text Field + Send)
        Surface(
            color = MaterialTheme.colorScheme.surface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth(),
        ) {
            Row(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 8.dp, vertical = 8.dp),
                verticalAlignment = Alignment.Bottom,
            ) {
                IconButton(
                    onClick = { photoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                    modifier = Modifier.testTag("chat_attach_image"),
                ) {
                    Icon(Icons.Filled.Image, contentDescription = "Attach image")
                }
                OutlinedTextField(
                    value = inputText,
                    onValueChange = { inputText = it },
                    placeholder = {
                        Text(
                            text = if (attachedBitmap != null) "Ask about this photo…" else "Ask Kumal Chat…",
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                        )
                    },
                    maxLines = 4,
                    shape = MaterialTheme.shapes.large,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("chat_input_field"),
                )
                Spacer(Modifier.width(6.dp))
                val canSend = (inputText.isNotBlank() || attachedBitmap != null) &&
                    aiState !is AiStreamState.Loading &&
                    aiState !is AiStreamState.Streaming
                IconButton(
                    onClick = {
                        val msg = inputText.trim()
                        val img = attachedBitmap
                        if (msg.isNotBlank() || img != null) {
                            if (!isOnline) {
                                pendingOfflinePrompt = msg
                                pendingOfflineImage = img
                                inputText = ""
                                attachedBitmap = null
                                onRetryNetwork()
                            } else {
                                viewModel.sendChatMessage(msg, img)
                                inputText = ""
                                attachedBitmap = null
                            }
                        }
                    },
                    enabled = canSend,
                    modifier = Modifier.testTag("chat_send_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = strings.send,
                        tint = if (canSend) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.4f),
                    )
                }
            }
        }
    }

    // Conversation History Sheet
    if (showHistorySheet) {
        ModalBottomSheet(onDismissRequest = { showHistorySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text("Conversation History", style = MaterialTheme.typography.titleLarge)
                if (isGuest) {
                    Text(
                        "Sign in with Google to save, rename, and sync your Kumal Chat conversations across devices.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else if (conversations.isEmpty()) {
                    Text(
                        "No saved conversations yet.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                } else {
                    conversations.forEach { conv ->
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (conv.id == activeConvId) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .clickable {
                                    viewModel.selectConversation(conv.id)
                                    showHistorySheet = false
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(conv.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                    Text(
                                        conv.lastMessage.ifBlank { "No messages" },
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis,
                                    )
                                }
                                IconButton(onClick = { viewModel.toggleSaveConversation(conv) }) {
                                    Icon(
                                        if (conv.saved) Icons.Filled.Bookmark else Icons.Filled.BookmarkBorder,
                                        contentDescription = "Save conversation",
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                                IconButton(onClick = {
                                    renameTarget = conv
                                    renameDraft = conv.title
                                }) {
                                    Icon(Icons.Filled.Edit, contentDescription = "Rename chat", modifier = Modifier.size(18.dp))
                                }
                                IconButton(onClick = { viewModel.deleteConversation(conv.id) }) {
                                    Icon(
                                        Icons.Filled.Delete,
                                        contentDescription = "Delete chat",
                                        tint = MaterialTheme.colorScheme.error,
                                        modifier = Modifier.size(18.dp),
                                    )
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }

    renameTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { renameTarget = null },
            title = { Text("Rename Conversation") },
            text = {
                OutlinedTextField(
                    value = renameDraft,
                    onValueChange = { renameDraft = it.take(100) },
                    label = { Text("Title") },
                    singleLine = true,
                )
            },
            confirmButton = {
                TextButton(onClick = {
                    viewModel.renameConversation(target.id, renameDraft)
                    renameTarget = null
                }) { Text("Save") }
            },
            dismissButton = {
                TextButton(onClick = { renameTarget = null }) { Text("Cancel") }
            },
        )
    }
}

@Composable
private fun ChatBubbleItem(
    message: ChatMessage,
    onCopy: () -> Unit,
    onSpeak: () -> Unit,
    onRegenerate: () -> Unit,
    isStreaming: Boolean = false,
) {
    val isUser = message.role == "user"
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = if (isUser) Arrangement.End else Arrangement.Start,
        verticalAlignment = Alignment.Top,
    ) {
        if (!isUser) {
            KumalChatLogoMark(size = 28.dp, modifier = Modifier.padding(top = 4.dp))
            Spacer(Modifier.width(8.dp))
        }
        Column(
            horizontalAlignment = if (isUser) Alignment.End else Alignment.Start,
            modifier = if (isUser) Modifier else Modifier.weight(1f, fill = false),
        ) {
            Surface(
                shape = RoundedCornerShape(
                    topStart = 18.dp,
                    topEnd = 18.dp,
                    bottomStart = if (isUser) 18.dp else 4.dp,
                    bottomEnd = if (isUser) 4.dp else 18.dp,
                ),
                color = if (isUser) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.surfaceContainer,
                border = if (isUser) null else everniaCardBorder(1.dp),
                modifier = if (isUser) Modifier.widthIn(max = 310.dp) else Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    if (message.hasImage && isUser) {
                        Text(
                            "[Image attached]",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f),
                        )
                    }
                    if (isUser) {
                        Text(message.text, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onPrimary)
                    } else if (message.text.isNotBlank()) {
                        FormattedMessageText(text = message.text, textColor = MaterialTheme.colorScheme.onSurface)
                    }
                }
            }
            if (!isUser && !isStreaming) {
                Row(horizontalArrangement = Arrangement.spacedBy(2.dp)) {
                    IconButton(onClick = onCopy) {
                        Icon(
                            Icons.Filled.ContentCopy,
                            contentDescription = "Copy response",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onSpeak) {
                        Icon(
                            Icons.Filled.VolumeUp,
                            contentDescription = "Read aloud",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    IconButton(onClick = onRegenerate) {
                        Icon(
                            Icons.Filled.Refresh,
                            contentDescription = "Regenerate response",
                            modifier = Modifier.size(16.dp),
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}
