package com.example.ui.screens

import android.Manifest
import android.content.ClipData
import android.content.ClipboardManager
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.graphics.Bitmap
import android.os.Bundle
import android.speech.RecognitionListener
import android.speech.RecognizerIntent
import android.speech.SpeechRecognizer
import android.speech.tts.TextToSpeech
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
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
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.filled.AddComment
import androidx.compose.material.icons.filled.Bookmark
import androidx.compose.material.icons.filled.BookmarkBorder
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.ContentCopy
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.History
import androidx.compose.material.icons.filled.Image
import androidx.compose.material.icons.filled.Mic
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.app.EverniaStrings
import com.example.data.AiStreamState
import com.example.data.ChatMessage
import com.example.data.Conversation
import com.example.data.UiState
import com.example.ui.components.FormattedMessageText
import com.example.ui.components.KumalChatLogoMark
import com.example.ui.components.decodeScaledBitmapAsync
import com.example.ui.components.saveBitmapPngToGallery
import com.example.ui.components.shareBitmapImage
import com.example.ui.theme.EverniaSuccess
import com.example.ui.theme.everniaCardBorder
import com.example.ui.viewmodel.EverniaViewModel
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import java.util.Locale

private val IN_CHAT_IMG_REGEX = Regex("^\\[\\[EVERNIA_IMG:([^\\]]+)\\]\\]\\s*(.*)$", RegexOption.DOT_MATCHES_ALL)

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun KumalChatScreen(
    viewModel: EverniaViewModel,
    strings: EverniaStrings,
    initialPrompt: String?,
    onInitialPromptConsumed: () -> Unit,
    isGuest: Boolean,
) {
    val context = LocalContext.current
    val scope = androidx.compose.runtime.rememberCoroutineScope()
    val messages by viewModel.localMessages.collectAsStateWithLifecycle()
    val aiState by viewModel.chatAiState.collectAsStateWithLifecycle()
    val convState by viewModel.conversationsState.collectAsStateWithLifecycle()
    val activeConvId by viewModel.activeConvId.collectAsStateWithLifecycle()
    val conversations = (convState as? UiState.Success<List<Conversation>>)?.data.orEmpty()

    var inputText by remember { mutableStateOf("") }
    var attachedBitmap by remember { mutableStateOf<Bitmap?>(null) }
    var chatStatusNote by remember { mutableStateOf<String?>(null) }
    var showHistorySheet by remember { mutableStateOf(false) }
    var renameTarget by remember { mutableStateOf<Conversation?>(null) }
    var renameDraft by remember { mutableStateOf("") }
    var voiceFeedback by remember { mutableStateOf<String?>(null) }

    // Custom in-app SpeechRecognizer state (NO Google popup dialog!)
    val speechAvailable = remember(context) { SpeechRecognizer.isRecognitionAvailable(context) }
    var isListening by remember { mutableStateOf(false) }
    var voicePartial by remember { mutableStateOf("") }
    var voiceRms by remember { mutableFloatStateOf(0f) }
    var speechRecognizer by remember { mutableStateOf<SpeechRecognizer?>(null) }

    LaunchedEffect(chatStatusNote) {
        if (chatStatusNote != null) {
            delay(2200L)
            chatStatusNote = null
        }
    }

    val listState = rememberLazyListState()

    // Android Text-to-Speech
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

    DisposableEffect(Unit) {
        onDispose {
            runCatching {
                speechRecognizer?.cancel()
                speechRecognizer?.destroy()
            }
            speechRecognizer = null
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

    LaunchedEffect(messages.size, isLoading) {
        val total = messages.size + (if (isStreaming || isLoading) 1 else 0)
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

    val stopVoice = {
        runCatching { speechRecognizer?.stopListening() }
        runCatching { speechRecognizer?.cancel() }
        isListening = false
        voiceRms = 0f
    }

    val startInAppVoice = {
        if (!speechAvailable) {
            voiceFeedback = "Voice input is unavailable on this device."
        } else {
            runCatching {
                speechRecognizer?.destroy()
                val sr = SpeechRecognizer.createSpeechRecognizer(context)
                sr.setRecognitionListener(object : RecognitionListener {
                    override fun onReadyForSpeech(params: Bundle?) {
                        isListening = true
                        voicePartial = ""
                        voiceFeedback = null
                    }
                    override fun onBeginningOfSpeech() { isListening = true }
                    override fun onRmsChanged(rmsdB: Float) {
                        voiceRms = ((rmsdB + 2f) / 12f).coerceIn(0f, 1f)
                    }
                    override fun onBufferReceived(buffer: ByteArray?) {}
                    override fun onEndOfSpeech() { voiceRms = 0.08f }
                    override fun onError(error: Int) {
                        isListening = false
                        voiceRms = 0f
                        val msg = when (error) {
                            SpeechRecognizer.ERROR_NO_MATCH -> "Didn't catch that. Tap mic to try again."
                            SpeechRecognizer.ERROR_SPEECH_TIMEOUT -> "Listening timed out. Tap mic to try again."
                            SpeechRecognizer.ERROR_AUDIO -> "Audio recording issue."
                            SpeechRecognizer.ERROR_NETWORK, SpeechRecognizer.ERROR_NETWORK_TIMEOUT -> "Network needed for speech recognition."
                            SpeechRecognizer.ERROR_INSUFFICIENT_PERMISSIONS -> "Microphone permission required."
                            else -> "Voice input stopped."
                        }
                        if (voicePartial.isBlank()) voiceFeedback = msg
                    }
                    override fun onResults(results: Bundle?) {
                        val spoken = results?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
                        isListening = false
                        voiceRms = 0f
                        if (spoken.isNotBlank()) {
                            voicePartial = spoken
                            inputText = if (inputText.isBlank()) spoken else "$inputText $spoken"
                            voicePartial = ""
                        }
                    }
                    override fun onPartialResults(partialResults: Bundle?) {
                        val partial = partialResults?.getStringArrayList(SpeechRecognizer.RESULTS_RECOGNITION)?.firstOrNull().orEmpty().trim()
                        if (partial.isNotBlank()) voicePartial = partial
                    }
                    override fun onEvent(eventType: Int, params: Bundle?) {}
                })
                speechRecognizer = sr
                val intent = Intent(RecognizerIntent.ACTION_RECOGNIZE_SPEECH).apply {
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE_MODEL, RecognizerIntent.LANGUAGE_MODEL_FREE_FORM)
                    putExtra(RecognizerIntent.EXTRA_PARTIAL_RESULTS, true)
                    putExtra(RecognizerIntent.EXTRA_LANGUAGE, Locale.getDefault())
                }
                sr.startListening(intent)
                isListening = true
            }.onFailure {
                isListening = false
                voiceFeedback = "Could not start in-app voice input."
            }
        }
    }

    val micPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        if (granted) startInAppVoice() else voiceFeedback = "Microphone permission is needed for voice input."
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
                    Text("Kumal Chat", style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.onSurface)
                    Text(
                        text = if (isGuest) "Session mode • Sign in to save history" else "EVERNIA WORLD Central AI",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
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

        if (!voiceFeedback.isNullOrBlank()) {
            Surface(color = MaterialTheme.colorScheme.secondaryContainer, modifier = Modifier.fillMaxWidth()) {
                Row(
                    modifier = Modifier.padding(horizontal = 14.dp, vertical = 6.dp),
                    verticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(voiceFeedback!!, style = MaterialTheme.typography.bodySmall, modifier = Modifier.weight(1f))
                    IconButton(onClick = { voiceFeedback = null }) {
                        Icon(Icons.Filled.Close, contentDescription = "Dismiss", modifier = Modifier.size(16.dp))
                    }
                }
            }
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
                        Text("How can Kumal Chat help you?", style = MaterialTheme.typography.headlineMedium, color = MaterialTheme.colorScheme.onBackground)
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
                                    onClick = { viewModel.sendChatMessage(starter) },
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
                        cm.setPrimaryClip(ClipData.newPlainText("Kumal Chat", cleanDisplayMsg.text))
                        chatStatusNote = "Copied reply to clipboard!"
                    },
                    onSpeak = {
                        tts?.speak(cleanDisplayMsg.text.take(3500), TextToSpeech.QUEUE_FLUSH, null, "kumal_tts")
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
                            Text("Kumal Chat is thinking…", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                        Surface(
                            color = MaterialTheme.colorScheme.error.copy(alpha = 0.14f),
                            shape = MaterialTheme.shapes.medium,
                            modifier = Modifier.fillMaxWidth(),
                        ) {
                            Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                                Text("AI Service Notice", style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.error)
                                Text(st.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurface)
                                TextButton(onClick = { viewModel.regenerateLastChat() }) {
                                    Text("Retry")
                                }
                            }
                        }
                    }
                }
                else -> Unit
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

        // Custom In-App ChatGPT-Style Voice Waveform Overlay (NO Google Popup!)
        if (isListening) {
            VoiceWaveformBar(
                rmsLevel = voiceRms,
                partialText = voicePartial,
                onCancel = {
                    voicePartial = ""
                    stopVoice()
                },
                onUseText = {
                    val captured = voicePartial.trim()
                    stopVoice()
                    if (captured.isNotBlank()) {
                        inputText = if (inputText.isBlank()) captured else "$inputText $captured"
                    }
                    voicePartial = ""
                },
                onSendNow = {
                    val captured = voicePartial.trim()
                    stopVoice()
                    voicePartial = ""
                    val combined = listOf(inputText.trim(), captured).filter { it.isNotBlank() }.joinToString(" ")
                    if (combined.isNotBlank()) {
                        viewModel.sendChatMessage(combined, attachedBitmap)
                        inputText = ""
                        attachedBitmap = null
                    }
                },
            )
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

        // Composer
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
                if (speechAvailable) {
                    IconButton(
                        onClick = {
                            if (isListening) {
                                stopVoice()
                            } else {
                                val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.RECORD_AUDIO) == PackageManager.PERMISSION_GRANTED
                                if (granted) startInAppVoice() else micPermLauncher.launch(Manifest.permission.RECORD_AUDIO)
                            }
                        },
                        modifier = Modifier.testTag("chat_voice_input"),
                    ) {
                        Icon(
                            Icons.Filled.Mic,
                            contentDescription = "Voice input",
                            tint = if (isListening) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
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
                Spacer(Modifier.width(4.dp))
                IconButton(
                    onClick = {
                        val msg = inputText.trim()
                        val img = attachedBitmap
                        if (msg.isNotBlank() || img != null) {
                            viewModel.sendChatMessage(msg, img)
                            inputText = ""
                            attachedBitmap = null
                        }
                    },
                    enabled = (inputText.isNotBlank() || attachedBitmap != null) &&
                        aiState !is AiStreamState.Loading &&
                        aiState !is AiStreamState.Streaming,
                    modifier = Modifier.testTag("chat_send_button"),
                ) {
                    Icon(
                        Icons.AutoMirrored.Filled.Send,
                        contentDescription = strings.send,
                        tint = MaterialTheme.colorScheme.primary,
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
                    Text("No saved conversations yet.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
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
                                    Text(conv.lastMessage.ifBlank { "No messages" }, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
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
                                    Icon(Icons.Filled.Delete, contentDescription = "Delete chat", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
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
private fun VoiceWaveformBar(
    rmsLevel: Float,
    partialText: String,
    onCancel: () -> Unit,
    onUseText: () -> Unit,
    onSendNow: () -> Unit,
) {
    var phase by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(Unit) {
        while (true) {
            phase += 0.35f
            delay(55L)
        }
    }
    val primary = MaterialTheme.colorScheme.primary
    Surface(
        color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.94f),
        shape = RoundedCornerShape(topStart = 20.dp, topEnd = 20.dp),
        tonalElevation = 4.dp,
        modifier = Modifier.fillMaxWidth().testTag("voice_waveform_overlay"),
    ) {
        Column(
            modifier = Modifier.padding(horizontal = 16.dp, vertical = 14.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(
                    modifier = Modifier
                        .size(10.dp)
                        .clip(CircleShape)
                        .background(MaterialTheme.colorScheme.error),
                )
                Text(
                    text = "Listening…",
                    style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                    color = MaterialTheme.colorScheme.onPrimaryContainer,
                )
            }

            // Live animated voice waveform bars driven by microphone RMS
            Canvas(
                modifier = Modifier
                    .fillMaxWidth()
                    .height(44.dp),
            ) {
                val barCount = 24
                val slot = size.width / barCount
                val barWidth = slot * 0.48f
                val midY = size.height / 2f
                val baseAmp = (0.18f + rmsLevel * 0.82f).coerceIn(0.15f, 1f)
                for (i in 0 until barCount) {
                    val distFromCenter = kotlin.math.abs(i - (barCount - 1) / 2f) / (barCount / 2f)
                    val envelope = 1f - distFromCenter * 0.55f
                    val wave = (0.55f + 0.45f * kotlin.math.sin((phase + i * 0.65f).toDouble()).toFloat())
                    val barH = (size.height * baseAmp * envelope * wave).coerceAtLeast(6.dp.toPx())
                    val x = i * slot + (slot - barWidth) / 2f
                    drawRoundRect(
                        color = primary.copy(alpha = 0.65f + 0.35f * wave),
                        topLeft = Offset(x, midY - barH / 2f),
                        size = Size(barWidth, barH),
                        cornerRadius = CornerRadius(barWidth / 2f, barWidth / 2f),
                    )
                }
            }

            Text(
                text = partialText.ifBlank { "Speak naturally in English, नेपाली, or Hindi…" },
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onPrimaryContainer,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis,
            )

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                TextButton(
                    onClick = onCancel,
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.Filled.Close, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Cancel")
                }
                OutlinedButton(
                    onClick = onUseText,
                    modifier = Modifier.weight(1f),
                ) {
                    Text("Use Text")
                }
                Button(
                    onClick = onSendNow,
                    enabled = partialText.isNotBlank(),
                    modifier = Modifier.weight(1f),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Send, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(4.dp))
                    Text("Send")
                }
            }
        }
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
                        Text("[Image attached]", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onPrimary.copy(alpha = 0.8f))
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
                        Icon(Icons.Filled.ContentCopy, contentDescription = "Copy response", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onSpeak) {
                        Icon(Icons.Filled.VolumeUp, contentDescription = "Read aloud", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                    IconButton(onClick = onRegenerate) {
                        Icon(Icons.Filled.Refresh, contentDescription = "Regenerate response", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
        }
    }
}
