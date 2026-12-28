package com.example.ui.screens

import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowBack
import androidx.compose.material.icons.automirrored.filled.Logout
import androidx.compose.material.icons.filled.AddAPhoto
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Language
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.TextFields
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.example.app.AppLanguage
import com.example.app.EverniaStrings
import com.example.app.GoogleSignInButton
import com.example.data.Announcement
import com.example.data.BookmarkItem
import com.example.data.CommunityReport
import com.example.data.Conversation
import com.example.data.UiState
import com.example.data.WorkspaceNote
import com.example.data.WorkspaceTask
import com.example.ui.components.EverniaAvatar
import com.example.ui.components.EverniaFooter
import com.example.ui.components.OtherProjectsSection
import com.example.ui.theme.EverniaAccent
import com.example.ui.theme.EverniaFontOption
import com.example.ui.theme.EverniaSuccess
import com.example.ui.theme.everniaCardBorder
import com.example.ui.viewmodel.EverniaViewModel

@OptIn(ExperimentalMaterial3Api::class, ExperimentalLayoutApi::class)
@Composable
fun PortalsScreen(
    viewModel: EverniaViewModel,
    strings: EverniaStrings,
    isGuest: Boolean,
    onGoogleSuccess: () -> Unit,
    onSignOut: () -> Unit,
    onBack: (() -> Unit)? = null,
) {
    val prefs by viewModel.prefs.collectAsStateWithLifecycle()
    val activeDisplayName by viewModel.activeDisplayName.collectAsStateWithLifecycle()
    val usernameCheckState by viewModel.usernameCheckState.collectAsStateWithLifecycle()
    val usernameSuggestions by viewModel.usernameSuggestions.collectAsStateWithLifecycle()
    val isUsernameSaving by viewModel.isUsernameSaving.collectAsStateWithLifecycle()
    val convs = (viewModel.conversationsState.collectAsStateWithLifecycle().value as? UiState.Success<List<Conversation>>)?.data.orEmpty()
    val notes = (viewModel.notesState.collectAsStateWithLifecycle().value as? UiState.Success<List<WorkspaceNote>>)?.data.orEmpty()
    val tasks = (viewModel.tasksState.collectAsStateWithLifecycle().value as? UiState.Success<List<WorkspaceTask>>)?.data.orEmpty()
    val bookmarks = (viewModel.bookmarksState.collectAsStateWithLifecycle().value as? UiState.Success<List<BookmarkItem>>)?.data.orEmpty()

    var showAdminView by remember { mutableStateOf(false) }
    var showDeleteConfirm by remember { mutableStateOf(false) }
    var showLanguagesSheet by remember { mutableStateOf(false) }
    var showFontSheet by remember { mutableStateOf(false) }
    var authErr by remember { mutableStateOf<String?>(null) }

    val currentName = if (isGuest) prefs.guestName else activeDisplayName.ifBlank { viewModel.userDisplayName }
    var draftUsername by remember { mutableStateOf(currentName) }
    LaunchedEffect(currentName) {
        if (draftUsername.isBlank() && currentName.isNotBlank()) {
            draftUsername = currentName
        }
    }

    val guestPhotoPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.PickVisualMedia()
    ) { uri -> if (uri != null) viewModel.updateGuestPhoto(uri.toString()) }

    if (showAdminView && viewModel.isAdmin) {
        AdminPortalScreen(viewModel = viewModel, strings = strings, onBackToCustomer = { showAdminView = false })
        return
    }

    val activeLanguage = AppLanguage.fromCode(prefs.language)
    val activeFont = EverniaFontOption.fromKey(prefs.fontKey)

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
    ) {
        item {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (onBack != null) {
                    IconButton(onClick = onBack, modifier = Modifier.testTag("account_back_button")) {
                        Icon(Icons.AutoMirrored.Filled.ArrowBack, contentDescription = "Back")
                    }
                }
                Text(
                    strings.accountTitle,
                    style = MaterialTheme.typography.headlineLarge,
                    color = MaterialTheme.colorScheme.onBackground,
                )
            }
        }

        // Identity Card
        item {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = everniaCardBorder(1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(14.dp)) {
                        EverniaAvatar(
                            photoUrl = if (isGuest) prefs.guestPhotoUri else viewModel.userPhotoUrl,
                            displayName = currentName,
                            size = 64.dp,
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = currentName.ifBlank { "Member" },
                                style = MaterialTheme.typography.titleLarge,
                            )
                            Text(
                                text = if (isGuest) "Guest Session (Local Mode)" else viewModel.userEmail.orEmpty(),
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                            if (viewModel.isAdmin) {
                                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                    Icon(Icons.Filled.Shield, contentDescription = null, tint = EverniaSuccess, modifier = Modifier.size(14.dp))
                                    Text("Authorized Administrator", style = MaterialTheme.typography.labelSmall, color = EverniaSuccess)
                                }
                            }
                        }
                    }

                    // Mandatory unique case-insensitive username editor for both Guest & Google accounts
                    OutlinedTextField(
                        value = draftUsername,
                        onValueChange = {
                            draftUsername = it.take(40)
                            viewModel.clearUsernameFeedback()
                        },
                        label = { Text("Unique Display Name / Username") },
                        placeholder = { Text("e.g., Samir_NP, Priya01") },
                        singleLine = true,
                        isError = usernameCheckState != null && !usernameCheckState.orEmpty().startsWith("Saved", ignoreCase = true),
                        supportingText = {
                            Text(
                                text = usernameCheckState ?: "Unique & case-insensitive (SAMIR and samir are treated as the same).",
                                color = when {
                                    usernameCheckState == null -> MaterialTheme.colorScheme.onSurfaceVariant
                                    usernameCheckState.orEmpty().startsWith("Saved", ignoreCase = true) -> EverniaSuccess
                                    else -> MaterialTheme.colorScheme.error
                                },
                            )
                        },
                        modifier = Modifier.fillMaxWidth().testTag("portal_guest_name_input"),
                    )
                    if (usernameSuggestions.isNotEmpty()) {
                        Text(
                            text = "Try an available username:",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        FlowRow(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalArrangement = Arrangement.spacedBy(6.dp),
                        ) {
                            usernameSuggestions.forEach { suggestion ->
                                FilterChip(
                                    selected = false,
                                    onClick = {
                                        draftUsername = suggestion
                                        viewModel.clearUsernameFeedback()
                                    },
                                    label = { Text(suggestion) },
                                )
                            }
                        }
                    }
                    Button(
                        onClick = { viewModel.claimUniqueUsername(draftUsername, isGuest) },
                        enabled = !isUsernameSaving && draftUsername.trim().length >= 3,
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("portal_save_username_button"),
                    ) {
                        if (isUsernameSaving) {
                            CircularProgressIndicator(modifier = Modifier.size(18.dp), strokeWidth = 2.dp, color = MaterialTheme.colorScheme.onPrimary)
                            Spacer(Modifier.width(8.dp))
                        }
                        Text(if (isUsernameSaving) "Checking availability..." else "Save Unique Username")
                    }

                    if (isGuest) {
                        OutlinedButton(
                            onClick = { guestPhotoPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Filled.AddAPhoto, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(8.dp))
                            Text(if (prefs.guestPhotoUri.isBlank()) "Upload Profile Photo" else "Change Profile Photo")
                        }
                        if (prefs.guestPhotoUri.isNotBlank()) {
                            TextButton(onClick = { viewModel.updateGuestPhoto("") }) {
                                Text("Use Initial Avatar Instead")
                            }
                        }
                        Text(strings.guestModeBanner, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                        GoogleSignInButton(
                            label = "Upgrade with Google Sign-In",
                            onAuthSuccess = onGoogleSuccess,
                            onAuthError = { authErr = it },
                        )
                        authErr?.let { Text(it, color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall) }
                    } else {
                        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            StatPill("Chats", convs.size.toString(), Modifier.weight(1f))
                            StatPill("Notes", notes.size.toString(), Modifier.weight(1f))
                            StatPill("Tasks", tasks.size.toString(), Modifier.weight(1f))
                            StatPill("Saved", bookmarks.size.toString(), Modifier.weight(1f))
                        }
                    }
                }
            }
        }

        // Protected Admin Portal Entry (STRICTLY authorized single admin only)
        if (viewModel.isAdmin) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer,
                    border = everniaCardBorder(1.25.dp),
                    modifier = Modifier
                        .fillMaxWidth()
                        .clickable { showAdminView = true }
                        .testTag("open_admin_portal_button"),
                ) {
                    Row(modifier = Modifier.padding(16.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                        Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                        Column(modifier = Modifier.weight(1f)) {
                            Text(strings.adminPortal, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold))
                            Text("Manage announcements, community moderation & service health.", style = MaterialTheme.typography.bodySmall)
                        }
                    }
                }
            }
        }

        // Appearance: Light / Dark / System / RGB + Reduced Motion
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = everniaCardBorder(1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text(strings.settings, style = MaterialTheme.typography.titleLarge)

                    Text(strings.appearanceLabel, style = MaterialTheme.typography.labelLarge)
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        listOf(
                            "light" to strings.lightMode,
                            "dark" to strings.darkMode,
                            "system" to strings.systemMode,
                            "rgb" to strings.rgbMode,
                        ).forEach { (mode, label) ->
                            FilterChip(
                                selected = prefs.themeMode == mode,
                                onClick = { viewModel.setThemeMode(mode) },
                                label = { Text(label) },
                                modifier = Modifier.testTag("theme_chip_$mode"),
                            )
                        }
                    }

                    if (prefs.themeMode == "rgb") {
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween,
                        ) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text("Reduced Motion (RGB)", style = MaterialTheme.typography.labelLarge)
                                Text("Pause RGB gradient animation for comfort.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            Switch(
                                checked = prefs.reducedMotion,
                                onCheckedChange = { viewModel.setReducedMotion(it) },
                            )
                        }
                    }

                    Text(strings.accentLabel, style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        EverniaAccent.entries.forEach { accent ->
                            FilterChip(selected = prefs.accentKey == accent.key, onClick = { viewModel.setAccentKey(accent.key) }, label = { Text(accent.label) })
                        }
                    }

                    // Font Family & Font Size
                    Text(strings.fontFamily, style = MaterialTheme.typography.labelLarge)
                    OutlinedButton(
                        onClick = { showFontSheet = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("open_font_picker_button"),
                    ) {
                        Icon(Icons.Filled.TextFields, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("${activeFont.label} — Change Font")
                    }
                    if (prefs.language == "ne" || prefs.language == "hi") {
                        Text(
                            "Nepali & Hindi automatically use Noto Sans Devanagari for crisp script rendering.",
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }

                    Text(strings.textSizeLabel, style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf("small" to "Small", "normal" to "Normal", "large" to "Large", "xlarge" to "XL").forEach { (key, label) ->
                            FilterChip(selected = prefs.fontScaleKey == key, onClick = { viewModel.setFontScaleKey(key) }, label = { Text(label) })
                        }
                    }

                    // Global Language Selector (Primary 3 + More Languages!)
                    Text("${strings.language} (${activeLanguage.nativeName})", style = MaterialTheme.typography.labelLarge)
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        listOf(AppLanguage.EN, AppLanguage.NE, AppLanguage.HI).forEach { lang ->
                            FilterChip(
                                selected = prefs.language == lang.code,
                                onClick = { viewModel.setLanguage(lang.code) },
                                label = { Text(lang.nativeName) },
                            )
                        }
                    }
                    OutlinedButton(
                        onClick = { showLanguagesSheet = true },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("more_languages_button"),
                    ) {
                        Icon(Icons.Filled.Language, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("${strings.moreLanguages} (${AppLanguage.entries.size})")
                    }
                }
            }
        }

        // Account Security & Sign Out
        item {
            Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                OutlinedButton(
                    onClick = onSignOut,
                    modifier = Modifier.fillMaxWidth().height(50.dp).testTag("sign_out_button"),
                ) {
                    Icon(Icons.AutoMirrored.Filled.Logout, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text(if (isGuest) "Exit Guest Mode" else strings.signOut)
                }
                if (!isGuest) {
                    TextButton(
                        onClick = { showDeleteConfirm = true },
                        modifier = Modifier.fillMaxWidth(),
                        colors = ButtonDefaults.textButtonColors(contentColor = MaterialTheme.colorScheme.error),
                    ) {
                        Text("Delete My Cloud Data")
                    }
                }
            }
        }

        item { OtherProjectsSection(strings = strings) }
        item { EverniaFooter(strings = strings) }
    }

    if (showLanguagesSheet) {
        ModalBottomSheet(onDismissRequest = { showLanguagesSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                Text("${strings.language} • ${AppLanguage.entries.size} Languages", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(AppLanguage.entries) { lang ->
                        val selected = prefs.language == lang.code
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable {
                                    viewModel.setLanguage(lang.code)
                                    showLanguagesSheet = false
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(lang.nativeName, style = MaterialTheme.typography.titleSmall)
                                    Text(
                                        text = if (lang.isRtl) "${lang.label} • RTL" else lang.label,
                                        style = MaterialTheme.typography.bodySmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (selected) {
                                    Icon(Icons.Filled.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showFontSheet) {
        ModalBottomSheet(onDismissRequest = { showFontSheet = false }) {
            Column(modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp)) {
                Text("${strings.fontFamily} (${EverniaFontOption.entries.size} Fonts)", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(10.dp))
                LazyColumn(modifier = Modifier.heightIn(max = 420.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                    items(EverniaFontOption.entries) { font ->
                        val selected = prefs.fontKey == font.key
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (selected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 56.dp)
                                .clickable {
                                    viewModel.setFontKey(font.key)
                                    showFontSheet = false
                                },
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(font.label, fontFamily = font.family, style = MaterialTheme.typography.titleMedium)
                                    Text(font.sample, fontFamily = font.family, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                                if (selected) {
                                    Icon(Icons.Filled.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(20.dp))
            }
        }
    }

    if (showDeleteConfirm) {
        AlertDialog(
            onDismissRequest = { showDeleteConfirm = false },
            title = { Text("Delete Cloud Data?") },
            text = { Text("This permanently deletes your saved conversations, notes, tasks, expenses, bookmarks, and profile in Firestore.") },
            confirmButton = {
                TextButton(onClick = {
                    showDeleteConfirm = false
                    viewModel.deleteAccountData { onSignOut() }
                }) { Text("Delete", color = MaterialTheme.colorScheme.error) }
            },
            dismissButton = { TextButton(onClick = { showDeleteConfirm = false }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun StatPill(label: String, value: String, modifier: Modifier = Modifier) {
    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainerHigh, modifier = modifier) {
        Column(modifier = Modifier.padding(vertical = 10.dp), horizontalAlignment = Alignment.CenterHorizontally) {
            Text(value, style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold), color = MaterialTheme.colorScheme.primary)
            Text(label, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
        }
    }
}

@Composable
private fun AdminPortalScreen(
    viewModel: EverniaViewModel,
    strings: EverniaStrings,
    onBackToCustomer: () -> Unit,
) {
    val announcements = (viewModel.announcementsState.collectAsStateWithLifecycle().value as? UiState.Success<List<Announcement>>)?.data.orEmpty()
    val reports = (viewModel.adminReportsState.collectAsStateWithLifecycle().value as? UiState.Success<List<CommunityReport>>)?.data.orEmpty()

    var tab by remember { mutableStateOf("Announcements") }
    var annTitle by remember { mutableStateOf("") }
    var annBody by remember { mutableStateOf("") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        item {
            Row(modifier = Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween) {
                Text(strings.adminPortal, style = MaterialTheme.typography.headlineLarge)
                TextButton(onClick = onBackToCustomer) { Text(strings.accountTitle) }
            }
            val prefs by viewModel.prefs.collectAsStateWithLifecycle()
            Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                StatPill("Custom", prefs.customTools.size.toString(), Modifier.weight(1f))
                StatPill("Notices", announcements.size.toString(), Modifier.weight(1f))
                StatPill("Reports", reports.count { it.status == "open" }.toString(), Modifier.weight(1f))
            }
            Spacer(Modifier.height(8.dp))
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                listOf("Announcements", "Moderation").forEach { t ->
                    FilterChip(selected = tab == t, onClick = { tab = t }, label = { Text(t) })
                }
            }
        }

        when (tab) {
            "Announcements" -> {
                item {
                    OutlinedTextField(annTitle, { annTitle = it }, label = { Text("Announcement Title") }, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(6.dp))
                    OutlinedTextField(annBody, { annBody = it }, label = { Text("Message") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                    Spacer(Modifier.height(8.dp))
                    Button(
                        onClick = { viewModel.adminAddAnnouncement(annTitle, annBody, "Ecosystem"); annTitle = ""; annBody = "" },
                        enabled = annTitle.isNotBlank() && annBody.isNotBlank(),
                        modifier = Modifier.fillMaxWidth().height(48.dp),
                    ) { Text("Publish Announcement") }
                }
                items(announcements, key = { it.id }) { a ->
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Row(modifier = Modifier.padding(14.dp), verticalAlignment = Alignment.CenterVertically) {
                            Column(modifier = Modifier.weight(1f)) {
                                Text(a.title, style = MaterialTheme.typography.titleSmall)
                                Text(a.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                            IconButton(onClick = { viewModel.adminDeleteAnnouncement(a.id) }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete notice", tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
            "Moderation" -> {
                if (reports.isEmpty()) {
                    item { Text("No community reports right now. Everything is healthy.", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant) }
                }
                items(reports, key = { it.id }) { r ->
                    Surface(shape = MaterialTheme.shapes.medium, color = MaterialTheme.colorScheme.surfaceContainer, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Text("Post ID: ${r.targetPostId} • ${r.status.uppercase()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                            Text(r.reason, style = MaterialTheme.typography.bodyMedium)
                            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                OutlinedButton(onClick = { viewModel.adminHidePost(r.targetPostId) }) { Text("Hide Post") }
                                Button(onClick = { viewModel.adminResolveReport(r.id) }) { Text("Mark Reviewed") }
                            }
                        }
                    }
                }
            }
        }
    }
}
