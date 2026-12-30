package com.example.ui.screens

import android.content.Intent
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import android.Manifest
import android.media.AudioAttributes
import android.media.MediaPlayer
import android.os.Build
import android.widget.MediaController
import android.widget.VideoView
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.Send
import androidx.compose.material.icons.automirrored.filled.VolumeOff
import androidx.compose.material.icons.automirrored.filled.VolumeUp
import androidx.compose.material.icons.filled.AdminPanelSettings
import androidx.compose.material.icons.filled.Campaign
import androidx.compose.material.icons.filled.ChatBubbleOutline
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.Feedback
import androidx.compose.material.icons.filled.Flag
import androidx.compose.material.icons.filled.Forum
import androidx.compose.material.icons.filled.Link
import androidx.compose.material.icons.filled.MailOutline
import androidx.compose.material.icons.filled.Notifications
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.PersonAdd
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.PostAdd
import androidx.compose.material.icons.filled.Share
import androidx.compose.material.icons.filled.Shield
import androidx.compose.material.icons.filled.Visibility
import androidx.compose.material.icons.filled.Whatshot
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Badge
import androidx.compose.material3.BadgedBox
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.HorizontalDivider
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
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.data.Announcement
import com.example.data.CommunityAlertHelper
import com.example.data.CommunityComment
import com.example.data.CommunityNotification
import com.example.data.CommunityPost
import com.example.data.DirectChat
import com.example.data.DirectMessage
import com.example.data.FirebaseMediaStorage
import com.example.data.MusicPlayerController
import com.example.data.UiState
import com.example.ui.components.EverniaAvatar
import com.example.ui.theme.everniaBounceClick
import com.example.ui.theme.everniaCardBorder
import com.example.ui.theme.everniaPopScale
import com.example.ui.viewmodel.EverniaViewModel

private val CommunityTopics = listOf("Post", "Feedback", "Suggestion", "Question", "Heritage", "Tech")
private val CommunityFilters = listOf("All") + CommunityTopics + listOf("Market")

private fun formatRelativeTime(epochMs: Long?): String {
    if (epochMs == null || epochMs <= 0L) return ""
    val diffSec = ((System.currentTimeMillis() - epochMs) / 1000L).coerceAtLeast(0L)
    return when {
        diffSec < 60L -> "Just now"
        diffSec < 3600L -> "${diffSec / 60L}m ago"
        diffSec < 86400L -> "${diffSec / 3600L}h ago"
        diffSec < 604800L -> "${diffSec / 86400L}d ago"
        else -> java.text.SimpleDateFormat("MMM d", java.util.Locale.US).format(java.util.Date(epochMs))
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun CommunityFeedTool(viewModel: EverniaViewModel, isGuest: Boolean) {
    val context = LocalContext.current
    val state by viewModel.communityPostsState.collectAsStateWithLifecycle()
    val announcementsState by viewModel.announcementsState.collectAsStateWithLifecycle()
    val notificationsState by viewModel.notificationsState.collectAsStateWithLifecycle()
    val isUploadingMedia by viewModel.isUploadingMedia.collectAsStateWithLifecycle()
    val posts = (state as? UiState.Success<List<CommunityPost>>)?.data.orEmpty()
    val announcements = (announcementsState as? UiState.Success<List<Announcement>>)?.data.orEmpty()
    val notifications = (notificationsState as? UiState.Success<List<CommunityNotification>>)?.data.orEmpty()
    val unreadCount = remember(notifications) { notifications.count { !it.read } }

    val isAdmin = viewModel.isAdmin
    val myUid = viewModel.signedInUid.orEmpty()
    val myName = viewModel.userDisplayName
    val myPhoto = viewModel.userPhotoUrl

    var activeFilter by remember { mutableStateOf("All") }
    var showComposerDialog by remember { mutableStateOf(false) }
    var showFeedbackDialog by remember { mutableStateOf(false) }
    var showAdminPostDialog by remember { mutableStateOf(false) }
    var showNotificationsSheet by remember { mutableStateOf(false) }
    var showInboxSheet by remember { mutableStateOf(false) }
    var activeChatPeer by remember { mutableStateOf<Pair<String, String>?>(null) }

    val followingFlow = remember(myUid, isGuest) { viewModel.observeFollowing() }
    val followingIds by followingFlow.collectAsStateWithLifecycle(initialValue = emptySet())
    val directChatsFlow = remember(myUid, isGuest) { viewModel.observeDirectChats() }
    val directChats by directChatsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

    var editingPost by remember { mutableStateOf<CommunityPost?>(null) }
    var deleteConfirmPost by remember { mutableStateOf<CommunityPost?>(null) }
    var reportTarget by remember { mutableStateOf<CommunityPost?>(null) }
    var reportReason by remember { mutableStateOf("") }
    var commentTarget by remember { mutableStateOf<CommunityPost?>(null) }
    var previewVideoPost by remember { mutableStateOf<CommunityPost?>(null) }
    var previewImagePost by remember { mutableStateOf<CommunityPost?>(null) }

    var hasNotifPerm by remember { mutableStateOf(CommunityAlertHelper.hasNotificationPermission(context)) }
    val notifPermissionLauncher = rememberLauncherForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        hasNotifPerm = granted
        if (granted) CommunityAlertHelper.ensureChannel(context)
    }

    // Local preview attachments keyed by post title for the current session
    var localAttachedUri by remember { mutableStateOf<Uri?>(null) }

    val filteredPosts = remember(posts, activeFilter) {
        when (activeFilter) {
            "All" -> posts.filterNot { it.topic.equals("Market", ignoreCase = true) }
            else -> posts.filter { it.topic.equals(activeFilter, ignoreCase = true) }
        }
    }

    LazyColumn(
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        // Header & Quick Feedback button
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = everniaCardBorder(1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column(modifier = Modifier.weight(1f)) {
                            Text("EVERNIA WORLD Community", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                            Text("Share photos, ideas, alerts & promo/sponsor links. Auto-protected against explicit content.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                        }
                        if (!isGuest) {
                            Row(verticalAlignment = Alignment.CenterVertically) {
                                IconButton(
                                    onClick = { showInboxSheet = true },
                                    modifier = Modifier.testTag("community_inbox_button"),
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (directChats.isNotEmpty()) {
                                                Badge { Text(if (directChats.size > 9) "9+" else "${directChats.size}") }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = Icons.Filled.Forum,
                                            contentDescription = "Direct messages inbox",
                                            tint = if (directChats.isNotEmpty()) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { showNotificationsSheet = true },
                                    modifier = Modifier.testTag("community_notifications_button"),
                                ) {
                                    BadgedBox(
                                        badge = {
                                            if (unreadCount > 0) {
                                                Badge { Text(if (unreadCount > 9) "9+" else "$unreadCount") }
                                            }
                                        }
                                    ) {
                                        Icon(
                                            imageVector = if (unreadCount > 0) Icons.Filled.NotificationsActive else Icons.Filled.Notifications,
                                            contentDescription = "Community notifications",
                                            tint = if (unreadCount > 0) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                }
                            }
                        }
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { showFeedbackDialog = true },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("community_feedback_button"),
                        ) {
                            Icon(Icons.Filled.Feedback, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Feedback / Report")
                        }
                        if (isAdmin) {
                            Button(
                                onClick = { showAdminPostDialog = true },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("community_admin_post_button"),
                            ) {
                                Icon(Icons.Filled.Campaign, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Official Post")
                            }
                        }
                    }
                }
            }
        }

        // Dedicated "Create Post" Composer Entry Box (Facebook/Messenger style)
        item {
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                border = everniaCardBorder(1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .clip(MaterialTheme.shapes.large)
                    .then(
                        if (!isGuest) Modifier.everniaBounceClick(pressedScale = 0.97f) { showComposerDialog = true }
                        else Modifier
                    )
                    .animateContentSize()
                    .testTag("community_create_post_bar"),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isGuest) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            Icon(
                                imageVector = Icons.Filled.Visibility,
                                contentDescription = null,
                                tint = MaterialTheme.colorScheme.primary,
                                modifier = Modifier.size(20.dp),
                            )
                            Text(
                                "Guest Mode (View Only) — Browse posts, photos & comments freely. Sign in with Google from Account / Settings to upload posts, like, comment, follow, or message.",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                    } else {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                            EverniaAvatar(displayName = myName, photoUrl = myPhoto, size = 42.dp)
                            Surface(
                                shape = RoundedCornerShape(24.dp),
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Box(contentAlignment = Alignment.CenterStart, modifier = Modifier.padding(horizontal = 16.dp)) {
                                    Text(
                                        "What's on your mind? Share a post…",
                                        style = MaterialTheme.typography.bodyMedium,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                            }
                        }
                        Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                            Button(
                                onClick = { showComposerDialog = true },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("community_open_composer_button"),
                            ) {
                                Icon(Icons.Filled.PostAdd, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Create Post")
                            }
                        }
                    }
                }
            }
        }

        // Latest Official Admin Announcements Box
        if (announcements.isNotEmpty()) {
            item {
                val latest = announcements.first()
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                    border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.45f)),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.AdminPanelSettings, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(16.dp))
                            Text("OFFICIAL • EVERNIA WORLD • ${latest.category.uppercase()}", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary, fontWeight = FontWeight.Bold)
                        }
                        Text(latest.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimaryContainer)
                        Text(latest.body, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.9f))
                    }
                }
            }
        }

        // Topic Filter Row
        item {
            Row(
                modifier = Modifier.fillMaxWidth().horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                CommunityFilters.forEach { topic ->
                    FilterChip(
                        selected = activeFilter == topic,
                        onClick = { activeFilter = topic },
                        label = { Text(topic) },
                    )
                }
            }
        }

        when (val s = state) {
            is UiState.Loading -> item {
                Box(modifier = Modifier.fillMaxWidth().padding(28.dp), contentAlignment = Alignment.Center) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        CircularProgressIndicator(modifier = Modifier.size(22.dp), strokeWidth = 2.dp)
                        Text("Loading community posts…", style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }
            }
            is UiState.Error -> item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.5f),
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("Could not load community feed", style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onErrorContainer)
                        Text(s.message, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onErrorContainer)
                    }
                }
            }
            else -> if (filteredPosts.isEmpty()) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.surfaceContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Text(
                            text = when {
                                isGuest && posts.isEmpty() -> "No community posts published yet. Check back soon or sign in with Google to share the first post!"
                                activeFilter == "All" -> "No posts yet. Be the first to share something helpful with EVERNIA WORLD!"
                                isGuest -> "No posts under \"$activeFilter\" yet."
                                else -> "No posts under \"$activeFilter\" yet. Tap 'Create Post' to start."
                            },
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(18.dp),
                        )
                    }
                }
            }
        }

        items(filteredPosts, key = { it.id }) { post ->
            LaunchedEffect(post.id, myUid) {
                viewModel.recordPostView(post)
            }
            val isOwner = myUid.isNotBlank() && post.userId == myUid
            val canDelete = isOwner || isAdmin
            val timeLabel = formatRelativeTime(post.createdAt?.toDate()?.time)
            val viewsLabel = if (post.viewCount > 0L) "${post.viewCount} views" else ""
            Surface(
                shape = MaterialTheme.shapes.large,
                color = MaterialTheme.colorScheme.surfaceContainer,
                border = everniaCardBorder(1.dp),
                modifier = Modifier
                    .fillMaxWidth()
                    .animateContentSize(),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        EverniaAvatar(displayName = post.authorName.ifBlank { "Member" }, photoUrl = "", size = 38.dp)
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = post.authorName.ifBlank { "EVERNIA WORLD Member" },
                                style = MaterialTheme.typography.titleSmall,
                                fontWeight = FontWeight.SemiBold,
                            )
                            Text(
                                text = listOf(post.topic.ifBlank { "Post" }, timeLabel, viewsLabel).filter { it.isNotBlank() }.joinToString(" • "),
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        if (isOwner) {
                            IconButton(onClick = { editingPost = post }) {
                                Icon(Icons.Filled.Edit, contentDescription = "Edit post", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                        if (canDelete) {
                            IconButton(onClick = { deleteConfirmPost = post }) {
                                Icon(Icons.Filled.Delete, contentDescription = "Delete post", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                            }
                        }
                        if (!isOwner) {
                            IconButton(onClick = { reportTarget = post }) {
                                Icon(Icons.Filled.Flag, contentDescription = "Report post", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    }
                    if (!isOwner && !isGuest && post.userId.isNotBlank()) {
                        val authorLabel = post.authorName.ifBlank { "Member" }
                        val isFollowing = post.userId in followingIds
                        Row(
                            horizontalArrangement = Arrangement.spacedBy(8.dp),
                            verticalAlignment = Alignment.CenterVertically,
                        ) {
                            if (isFollowing) {
                                OutlinedButton(
                                    onClick = { viewModel.toggleFollowUser(post.userId, authorLabel, true) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("post_follow_${post.id}"),
                                ) {
                                    Icon(Icons.Filled.Check, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Following", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                }
                            } else {
                                Button(
                                    onClick = { viewModel.toggleFollowUser(post.userId, authorLabel, false) },
                                    contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                    modifier = Modifier.heightIn(min = 48.dp).testTag("post_follow_${post.id}"),
                                ) {
                                    Icon(Icons.Filled.PersonAdd, contentDescription = null, modifier = Modifier.size(16.dp))
                                    Spacer(Modifier.width(6.dp))
                                    Text("Follow", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                                }
                            }
                            OutlinedButton(
                                onClick = { activeChatPeer = post.userId to authorLabel },
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                modifier = Modifier.heightIn(min = 48.dp).testTag("post_message_${post.id}"),
                            ) {
                                Icon(Icons.Filled.MailOutline, contentDescription = null, modifier = Modifier.size(16.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Message", style = MaterialTheme.typography.labelLarge, maxLines = 1)
                            }
                        }
                    }
                    if (post.mediaUrl.isNotBlank()) {
                        if (post.mediaType == "video") {
                            val isDirect = FirebaseMediaStorage.isDirectVideoStream(post.mediaUrl)
                            Surface(
                                shape = RoundedCornerShape(12.dp),
                                color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 68.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .everniaBounceClick(pressedScale = 0.96f) { previewVideoPost = post },
                            ) {
                                Row(
                                    modifier = Modifier.padding(14.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(
                                        imageVector = if (isDirect) Icons.Filled.PlayCircle else Icons.Filled.Link,
                                        contentDescription = if (isDirect) "Watch video with sound" else "Open ad or sponsor link",
                                        tint = MaterialTheme.colorScheme.primary,
                                        modifier = Modifier.size(36.dp),
                                    )
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(
                                            if (isDirect) "Tap to play video (with sound)" else "Tap to open ad / sponsor link",
                                            style = MaterialTheme.typography.labelLarge,
                                            fontWeight = FontWeight.SemiBold,
                                        )
                                        Text(
                                            if (isDirect) "In-app player • Download available" else "Sponsored / External link • Safe checked",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (isDirect) {
                                        IconButton(
                                            onClick = { viewModel.downloadCommunityMedia(context, post.mediaUrl, post.title, isVideo = true) },
                                        ) {
                                            Icon(Icons.Filled.Download, contentDescription = "Download video", tint = MaterialTheme.colorScheme.primary)
                                        }
                                    }
                                }
                            }
                        } else {
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 160.dp, max = 260.dp)
                                    .clip(RoundedCornerShape(12.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest)
                                    .everniaBounceClick(pressedScale = 0.97f) { previewImagePost = post },
                            ) {
                                AsyncImage(
                                    model = FirebaseMediaStorage.decodeMediaModel(post.mediaUrl),
                                    contentDescription = post.title,
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxWidth().heightIn(max = 260.dp),
                                )
                            }
                        }
                    }
                    Text(post.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(post.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurface.copy(alpha = 0.88f))

                    // Like • Comment • Share action row
                    val likesFlow = remember(post.id, myUid) { viewModel.observePostLikes(post.id) }
                    val likes by likesFlow.collectAsStateWithLifecycle(initialValue = emptySet())
                    val isLikedByMe = myUid.isNotBlank() && myUid in likes
                    val commentsFlow = remember(post.id, myUid) { viewModel.observePostComments(post.id) }
                    val comments by commentsFlow.collectAsStateWithLifecycle(initialValue = emptyList())

                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5f))
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceEvenly,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        TextButton(
                            onClick = { viewModel.togglePostLike(post, isLikedByMe) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("post_like_${post.id}"),
                        ) {
                            Icon(
                                if (isLikedByMe) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = if (isLikedByMe) "Unlike" else "Like",
                                tint = if (isLikedByMe) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(19.dp).everniaPopScale(isLikedByMe, activeScale = 1.24f),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (likes.isNotEmpty()) "${likes.size}" else "Like",
                                color = if (isLikedByMe) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        TextButton(
                            onClick = { commentTarget = post },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("post_comment_${post.id}"),
                        ) {
                            Icon(
                                Icons.Filled.ChatBubbleOutline,
                                contentDescription = "Comments",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text(
                                text = if (comments.isNotEmpty()) "${comments.size}" else "Comment",
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                                maxLines = 1,
                            )
                        }
                        TextButton(
                            onClick = {
                                val shareText = buildString {
                                    appendLine(post.title)
                                    appendLine()
                                    appendLine(post.body)
                                    if (post.mediaUrl.startsWith("https://")) {
                                        appendLine()
                                        appendLine(post.mediaUrl)
                                    }
                                    appendLine()
                                    append("— ${post.authorName.ifBlank { "Member" }} on EVERNIA WORLD")
                                }
                                val sendIntent = Intent(Intent.ACTION_SEND).apply {
                                    type = "text/plain"
                                    putExtra(Intent.EXTRA_SUBJECT, post.title)
                                    putExtra(Intent.EXTRA_TEXT, shareText)
                                }
                                runCatching { context.startActivity(Intent.createChooser(sendIntent, "Share post")) }
                            },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("post_share_${post.id}"),
                        ) {
                            Icon(
                                Icons.Filled.Share,
                                contentDescription = "Share post",
                                tint = MaterialTheme.colorScheme.onSurfaceVariant,
                                modifier = Modifier.size(18.dp),
                            )
                            Spacer(Modifier.width(6.dp))
                            Text("Share", color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1)
                        }
                    }
                }
            }
        }
    }

    // Create / Edit Post Composer Dialog
    if (showComposerDialog || editingPost != null) {
        val target = editingPost
        var draftTopic by remember(target?.id) { mutableStateOf(target?.topic?.takeIf { it in CommunityTopics } ?: "Post") }
        var draftTitle by remember(target?.id) { mutableStateOf(target?.title.orEmpty()) }
        var draftBody by remember(target?.id) { mutableStateOf(target?.body.orEmpty()) }
        var draftVideoLink by remember(target?.id) { mutableStateOf("") }
        var isSubmitting by remember(target?.id) { mutableStateOf(false) }
        var dialogError by remember(target?.id) { mutableStateOf<String?>(null) }
        val imagePicker = rememberLauncherForActivityResult(ActivityResultContracts.PickVisualMedia()) { uri ->
            localAttachedUri = uri
            if (uri != null) draftVideoLink = ""
            dialogError = null
        }

        AlertDialog(
            onDismissRequest = {
                if (!isUploadingMedia && !isSubmitting) {
                    showComposerDialog = false
                    editingPost = null
                    localAttachedUri = null
                }
            },
            title = { Text(if (target == null) "Create Post" else "Edit Post") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        CommunityTopics.forEach { t ->
                            FilterChip(selected = draftTopic == t, onClick = { draftTopic = t }, label = { Text(t) })
                        }
                    }
                    OutlinedTextField(
                        value = draftTitle,
                        onValueChange = { draftTitle = it.take(140); dialogError = null },
                        label = { Text("Post title") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth().testTag("post_title_input"),
                    )
                    OutlinedTextField(
                        value = draftBody,
                        onValueChange = { draftBody = it.take(3900); dialogError = null },
                        label = { Text("Write your thoughts…") },
                        minLines = 3,
                        modifier = Modifier.fillMaxWidth().testTag("post_body_input"),
                    )
                    if (target == null) {
                        OutlinedButton(
                            onClick = { imagePicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageOnly)) },
                            enabled = !isUploadingMedia && !isSubmitting,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp).testTag("post_attach_photo_button"),
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (localAttachedUri != null) "Change Photo" else "Attach Photo", maxLines = 1)
                        }
                        if (localAttachedUri == null) {
                            OutlinedTextField(
                                value = draftVideoLink,
                                onValueChange = { draftVideoLink = it.take(1000); dialogError = null },
                                label = { Text("Link (Only for Advertise / Sponsor / Etc.)") },
                                placeholder = { Text("https://… (ad, sponsor, promo, etc.)") },
                                leadingIcon = { Icon(Icons.Filled.Link, contentDescription = null, modifier = Modifier.size(18.dp)) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("post_video_link_input"),
                            )
                            Text(
                                "Use this link box only for advertise, sponsor, promotion, etc. (https://).",
                                style = MaterialTheme.typography.labelSmall,
                                color = MaterialTheme.colorScheme.onSurfaceVariant,
                            )
                        }
                        localAttachedUri?.let { uri ->
                            Box(
                                contentAlignment = Alignment.Center,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 100.dp, max = 200.dp)
                                    .clip(RoundedCornerShape(10.dp))
                                    .background(MaterialTheme.colorScheme.surfaceContainerLowest),
                            ) {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "Selected photo preview",
                                    contentScale = ContentScale.Fit,
                                    modifier = Modifier.fillMaxWidth().heightIn(max = 200.dp),
                                )
                                IconButton(
                                    onClick = { localAttachedUri = null },
                                    modifier = Modifier.align(Alignment.TopEnd),
                                ) {
                                    Icon(Icons.Filled.Close, contentDescription = "Remove attachment")
                                }
                            }
                        }
                        if (isUploadingMedia) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp))
                                Text("Checking safety & uploading…", style = MaterialTheme.typography.labelSmall)
                            }
                        } else {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                                Icon(Icons.Filled.Shield, contentDescription = null, modifier = Modifier.size(14.dp), tint = MaterialTheme.colorScheme.primary)
                                Text(
                                    "Auto-safety blocks sexual/explicit content automatically.",
                                    style = MaterialTheme.typography.labelSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                            }
                        }
                    }
                    dialogError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        dialogError = null
                        isSubmitting = true
                        if (target == null) {
                            viewModel.createCommunityPostWithMedia(
                                context = context,
                                topic = draftTopic,
                                title = draftTitle.trim(),
                                body = draftBody.trim(),
                                mediaUri = localAttachedUri,
                                externalVideoUrl = draftVideoLink.trim(),
                                onDone = { ok, err ->
                                    isSubmitting = false
                                    if (ok) {
                                        showComposerDialog = false
                                        editingPost = null
                                        localAttachedUri = null
                                        draftVideoLink = ""
                                    } else {
                                        dialogError = err ?: "Could not publish post."
                                    }
                                },
                            )
                        } else {
                            viewModel.updateCommunityPost(
                                postId = target.id,
                                topic = draftTopic,
                                title = draftTitle.trim(),
                                body = draftBody.trim(),
                                onDone = { ok, err ->
                                    isSubmitting = false
                                    if (ok) {
                                        showComposerDialog = false
                                        editingPost = null
                                        localAttachedUri = null
                                    } else {
                                        dialogError = err ?: "Could not update post."
                                    }
                                },
                            )
                        }
                    },
                    enabled = !isUploadingMedia && !isSubmitting && draftTitle.isNotBlank() && draftBody.isNotBlank(),
                    modifier = Modifier.testTag("post_publish_button"),
                ) { Text(if (isUploadingMedia) "Checking…" else if (isSubmitting) "Saving…" else if (target == null) "Publish" else "Save") }
            },
            dismissButton = {
                TextButton(onClick = {
                    if (!isUploadingMedia && !isSubmitting) {
                        showComposerDialog = false
                        editingPost = null
                        localAttachedUri = null
                    }
                }) { Text("Cancel") }
            },
        )
    }

    // Separate Admin Official Post Box Dialog
    if (showAdminPostDialog && isAdmin) {
        var annTitle by remember { mutableStateOf("") }
        var annBody by remember { mutableStateOf("") }
        var annCategory by remember { mutableStateOf("Update") }
        AlertDialog(
            onDismissRequest = { showAdminPostDialog = false },
            title = { Text("Publish Official Admin Post") },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                        listOf("Update", "Announcement", "Feature", "Notice").forEach { c ->
                            FilterChip(selected = annCategory == c, onClick = { annCategory = c }, label = { Text(c) })
                        }
                    }
                    OutlinedTextField(annTitle, { annTitle = it.take(120) }, label = { Text("Headline") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                    OutlinedTextField(annBody, { annBody = it.take(2000) }, label = { Text("Official message to all users") }, minLines = 3, modifier = Modifier.fillMaxWidth())
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        viewModel.adminAddAnnouncement(annTitle.trim(), annBody.trim(), annCategory)
                        showAdminPostDialog = false
                    },
                    enabled = annTitle.isNotBlank() && annBody.isNotBlank(),
                ) { Text("Post Officially") }
            },
            dismissButton = { TextButton(onClick = { showAdminPostDialog = false }) { Text("Cancel") } },
        )
    }

    // Feedback / Suggestion / Bug Report Dialog -> Goes straight to Admin Portal Moderation
    if (showFeedbackDialog) {
        var category by remember { mutableStateOf("Suggestion") }
        var message by remember { mutableStateOf("") }
        var isSendingFeedback by remember { mutableStateOf(false) }
        var feedbackError by remember { mutableStateOf<String?>(null) }
        AlertDialog(
            onDismissRequest = { if (!isSendingFeedback) showFeedbackDialog = false },
            title = { Text("Feedback & Suggestions") },
            text = {
                Column(
                    modifier = Modifier.verticalScroll(rememberScrollState()),
                    verticalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    if (isGuest) {
                        Text("Please sign in with Google in Account / Settings to submit feedback directly to the Admin.", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.primary)
                    } else {
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("Suggestion", "Feedback", "Bug Report").forEach { c ->
                                FilterChip(selected = category == c, onClick = { category = c }, label = { Text(c) })
                            }
                        }
                        OutlinedTextField(
                            value = message,
                            onValueChange = { message = it.take(480); feedbackError = null },
                            label = { Text("Share your suggestion, feedback or issue…") },
                            minLines = 3,
                            modifier = Modifier.fillMaxWidth().testTag("feedback_message_input"),
                        )
                        feedbackError?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                if (!isGuest) {
                    Button(
                        onClick = {
                            feedbackError = null
                            isSendingFeedback = true
                            viewModel.submitFeedbackOrSuggestion(category, message) { ok, err ->
                                isSendingFeedback = false
                                if (ok) {
                                    showFeedbackDialog = false
                                } else {
                                    feedbackError = err ?: "Could not submit feedback."
                                }
                            }
                        },
                        enabled = !isSendingFeedback && message.isNotBlank(),
                        modifier = Modifier.testTag("feedback_submit_button"),
                    ) { Text(if (isSendingFeedback) "Sending…" else "Send to Admin") }
                }
            },
            dismissButton = { TextButton(onClick = { if (!isSendingFeedback) showFeedbackDialog = false }) { Text("Close") } },
        )
    }

    // Delete Post Confirmation
    deleteConfirmPost?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteConfirmPost = null },
            title = { Text("Delete Post?") },
            text = { Text("This will permanently remove \"${target.title}\" from the community feed.") },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteCommunityPost(target.id)
                    deleteConfirmPost = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteConfirmPost = null }) { Text("Cancel") } },
        )
    }

    // Report Post Dialog
    reportTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { reportTarget = null },
            title = { Text("Report Discussion") },
            text = { OutlinedTextField(reportReason, { reportReason = it }, label = { Text("Reason for report") }, modifier = Modifier.fillMaxWidth()) },
            confirmButton = {
                TextButton(
                    onClick = {
                        viewModel.reportPost(target.id, reportReason.ifBlank { "Community policy concern" })
                        reportReason = ""
                        reportTarget = null
                    },
                ) { Text("Submit") }
            },
            dismissButton = { TextButton(onClick = { reportTarget = null }) { Text("Cancel") } },
        )
    }

    // Real-time Comments Bottom Sheet
    commentTarget?.let { target ->
        val commentsFlow = remember(target.id, myUid) { viewModel.observePostComments(target.id) }
        val comments by commentsFlow.collectAsStateWithLifecycle(initialValue = emptyList<CommunityComment>())
        var draftComment by remember(target.id) { mutableStateOf("") }
        var isSendingComment by remember(target.id) { mutableStateOf(false) }
        var commentError by remember(target.id) { mutableStateOf<String?>(null) }

        ModalBottomSheet(onDismissRequest = { commentTarget = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Text(
                    text = "Comments (${comments.size})",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                )
                Text(
                    text = target.title,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 1,
                )
                HorizontalDivider()
                if (comments.isEmpty()) {
                    Text(
                        text = if (isGuest) "No comments yet. Sign in with Google to start the conversation!" else "No comments yet. Start the conversation!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 16.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 320.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(comments, key = { it.id }) { c ->
                            val canDeleteComment = isAdmin || (myUid.isNotBlank() && c.userId == myUid)
                            val cTime = formatRelativeTime(c.createdAt?.toDate()?.time)
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(10.dp),
                                    verticalAlignment = Alignment.Top,
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    EverniaAvatar(displayName = c.authorName.ifBlank { "Member" }, photoUrl = "", size = 32.dp)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text(
                                            text = listOf(c.authorName.ifBlank { "Member" }, cTime).filter { it.isNotBlank() }.joinToString(" • "),
                                            style = MaterialTheme.typography.labelMedium,
                                            fontWeight = FontWeight.SemiBold,
                                            color = MaterialTheme.colorScheme.primary,
                                        )
                                        Text(c.text, style = MaterialTheme.typography.bodyMedium)
                                    }
                                    if (canDeleteComment) {
                                        IconButton(onClick = { viewModel.deletePostComment(target.id, c.id) }) {
                                            Icon(Icons.Filled.Delete, contentDescription = "Delete comment", modifier = Modifier.size(16.dp), tint = MaterialTheme.colorScheme.error)
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                if (!isGuest) {
                    commentError?.let { err ->
                        Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(
                            value = draftComment,
                            onValueChange = { draftComment = it.take(1000); commentError = null },
                            placeholder = { Text("Write a comment…") },
                            singleLine = true,
                            shape = RoundedCornerShape(24.dp),
                            modifier = Modifier.weight(1f).testTag("comment_input"),
                        )
                        IconButton(
                            onClick = {
                                if (draftComment.isNotBlank() && !isSendingComment) {
                                    isSendingComment = true
                                    viewModel.addPostComment(target, draftComment) { ok, err ->
                                        isSendingComment = false
                                        if (ok) draftComment = "" else commentError = err
                                    }
                                }
                            },
                            enabled = !isSendingComment && draftComment.isNotBlank(),
                            modifier = Modifier.testTag("comment_send_button"),
                        ) {
                            if (isSendingComment) {
                                CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            } else {
                                Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send comment", tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    }
                }
            }
        }
    }

    // Real-time Community Notifications Bottom Sheet (likes, comments, viral views)
    if (showNotificationsSheet) {
        ModalBottomSheet(onDismissRequest = { showNotificationsSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Notifications" + if (unreadCount > 0) " ($unreadCount)" else "",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    if (unreadCount > 0) {
                        TextButton(onClick = {
                            viewModel.markAllNotificationsRead(notifications.filter { !it.read }.map { it.id })
                        }) {
                            Text("Mark all read")
                        }
                    }
                }
                if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU && !hasNotifPerm) {
                    OutlinedButton(
                        onClick = { notifPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS) },
                        modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                    ) {
                        Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(18.dp))
                        Spacer(Modifier.width(8.dp))
                        Text("Enable Phone Alerts for Likes & Views")
                    }
                }
                HorizontalDivider()
                if (notifications.isEmpty()) {
                    Text(
                        "No notifications yet. You'll get alerts here when people like, comment, or push your posts viral!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 18.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(notifications, key = { it.id }) { notif ->
                            val nIcon = when (notif.type) {
                                "like" -> Icons.Filled.Favorite
                                "comment" -> Icons.Filled.ChatBubbleOutline
                                "views" -> Icons.Filled.Whatshot
                                "follow" -> Icons.Filled.PersonAdd
                                "message" -> Icons.Filled.MailOutline
                                else -> Icons.Filled.Notifications
                            }
                            val nTint = when (notif.type) {
                                "like" -> MaterialTheme.colorScheme.error
                                "views" -> MaterialTheme.colorScheme.tertiary
                                "follow" -> MaterialTheme.colorScheme.secondary
                                "message" -> MaterialTheme.colorScheme.primary
                                else -> MaterialTheme.colorScheme.primary
                            }
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = if (notif.read) MaterialTheme.colorScheme.surfaceContainer else MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.45f),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .clip(MaterialTheme.shapes.medium)
                                    .everniaBounceClick(pressedScale = 0.97f) { if (!notif.read) viewModel.markNotificationRead(notif.id) },
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                                ) {
                                    Icon(nIcon, contentDescription = notif.type, tint = nTint, modifier = Modifier.size(22.dp))
                                    Column(modifier = Modifier.weight(1f)) {
                                        Text(notif.message, style = MaterialTheme.typography.bodyMedium, fontWeight = if (notif.read) FontWeight.Normal else FontWeight.SemiBold)
                                        Text(formatRelativeTime(notif.createdAt?.toDate()?.time), style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                    IconButton(onClick = { viewModel.deleteNotification(notif.id) }) {
                                        Icon(Icons.Filled.Delete, contentDescription = "Delete notification", modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // In-app Video Player Dialog (Sound + Mute Toggle + Download + Delete)
    previewVideoPost?.let { post ->
        val url = post.mediaUrl
        val isDirect = FirebaseMediaStorage.isDirectVideoStream(url)
        val canDelete = isAdmin || (myUid.isNotBlank() && post.userId == myUid)
        var isMuted by remember(post.id) { mutableStateOf(false) }
        var playerRef by remember(post.id) { mutableStateOf<MediaPlayer?>(null) }

        LaunchedEffect(post.id, isMuted) {
            playerRef?.let { mp ->
                runCatching {
                    val v = if (isMuted) 0f else 1f
                    mp.setVolume(v, v)
                }
            }
        }
        LaunchedEffect(post.id) {
            if (isDirect) {
                runCatching { MusicPlayerController.pauseIfPlaying(context) }
            }
        }

        AlertDialog(
            onDismissRequest = { previewVideoPost = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text(post.title.ifBlank { "Video" }, modifier = Modifier.weight(1f), maxLines = 1)
                    if (isDirect) {
                        IconButton(onClick = { isMuted = !isMuted }) {
                            Icon(
                                if (isMuted) Icons.AutoMirrored.Filled.VolumeOff else Icons.AutoMirrored.Filled.VolumeUp,
                                contentDescription = if (isMuted) "Unmute video" else "Mute video",
                            )
                        }
                    }
                }
            },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    if (isDirect) {
                        AndroidView(
                            factory = { ctx ->
                                VideoView(ctx).apply {
                                    val mc = MediaController(ctx)
                                    mc.setAnchorView(this)
                                    setMediaController(mc)
                                    if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.O) {
                                        setAudioAttributes(
                                            AudioAttributes.Builder()
                                                .setUsage(AudioAttributes.USAGE_MEDIA)
                                                .setContentType(AudioAttributes.CONTENT_TYPE_MOVIE)
                                                .build()
                                        )
                                    }
                                    setVideoURI(FirebaseMediaStorage.resolvePlayableVideoUri(ctx, url))
                                    setOnPreparedListener { mp ->
                                        playerRef = mp
                                        mp.isLooping = false
                                        val v = if (isMuted) 0f else 1f
                                        mp.setVolume(v, v)
                                        start()
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(260.dp)
                                .clip(RoundedCornerShape(12.dp)),
                        )
                    } else {
                        Text(
                            "This is a sponsored / promotional external link. Tap 'Open Link' to view it safely in your browser.",
                            style = MaterialTheme.typography.bodyMedium,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        if (isDirect) {
                            OutlinedButton(
                                onClick = { viewModel.downloadCommunityMedia(context, url, post.title, isVideo = true) },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                                Spacer(Modifier.width(6.dp))
                                Text("Download")
                            }
                        }
                        if (canDelete) {
                            OutlinedButton(
                                onClick = {
                                    previewVideoPost = null
                                    deleteConfirmPost = post
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.width(6.dp))
                                Text("Delete", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = {
                    com.example.app.SmartLinkOpener.openPreferNativeApp(context, url)
                }) { Text(if (isDirect) "Open External" else "Open Link") }
            },
            dismissButton = {
                TextButton(onClick = { previewVideoPost = null }) { Text("Close") }
            },
        )
    }

    // Full Photo Preview Dialog (Download + Delete)
    previewImagePost?.let { post ->
        val canDelete = isAdmin || (myUid.isNotBlank() && post.userId == myUid)
        AlertDialog(
            onDismissRequest = { previewImagePost = null },
            text = {
                Column(verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    AsyncImage(
                        model = FirebaseMediaStorage.decodeMediaModel(post.mediaUrl),
                        contentDescription = "Full photo preview",
                        contentScale = ContentScale.Fit,
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 220.dp, max = 420.dp)
                            .clip(RoundedCornerShape(12.dp)),
                    )
                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                        OutlinedButton(
                            onClick = { viewModel.downloadCommunityMedia(context, post.mediaUrl, post.title, isVideo = false) },
                            modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Filled.Download, contentDescription = null, modifier = Modifier.size(18.dp))
                            Spacer(Modifier.width(6.dp))
                            Text("Download")
                        }
                        if (canDelete) {
                            OutlinedButton(
                                onClick = {
                                    previewImagePost = null
                                    deleteConfirmPost = post
                                },
                                modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                            ) {
                                Icon(Icons.Filled.Delete, contentDescription = null, modifier = Modifier.size(18.dp), tint = MaterialTheme.colorScheme.error)
                                Spacer(Modifier.width(6.dp))
                                Text("Delete", color = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            },
            confirmButton = {
                TextButton(onClick = { previewImagePost = null }) { Text("Close") }
            },
        )
    }

    // Direct Messages Inbox Bottom Sheet
    if (showInboxSheet && !isGuest) {
        ModalBottomSheet(onDismissRequest = { showInboxSheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    Text(
                        text = "Messages" + if (directChats.isNotEmpty()) " (${directChats.size})" else "",
                        style = MaterialTheme.typography.titleLarge,
                        fontWeight = FontWeight.Bold,
                    )
                    Text(
                        text = "Following: ${followingIds.size}",
                        style = MaterialTheme.typography.labelMedium,
                        color = MaterialTheme.colorScheme.primary,
                    )
                }
                HorizontalDivider()
                if (directChats.isEmpty()) {
                    Text(
                        text = "No messages yet. Tap 'Message' on any creator's post to start a direct chat!",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(max = 360.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(directChats, key = { it.id }) { chat: DirectChat ->
                            val peerUid = chat.otherUserId(myUid)
                            val peerName = chat.otherUserName(myUid)
                            val tLabel = formatRelativeTime(chat.updatedAt?.toDate()?.time ?: chat.createdAt?.toDate()?.time)
                            Surface(
                                shape = MaterialTheme.shapes.medium,
                                color = MaterialTheme.colorScheme.surfaceContainer,
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .heightIn(min = 60.dp)
                                    .clip(MaterialTheme.shapes.medium)
                                    .everniaBounceClick(enabled = peerUid.isNotBlank(), pressedScale = 0.97f) {
                                        showInboxSheet = false
                                        activeChatPeer = peerUid to peerName
                                    }
                                    .testTag("dm_thread_${chat.id}"),
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    EverniaAvatar(displayName = peerName, photoUrl = "", size = 40.dp)
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Row(
                                            modifier = Modifier.fillMaxWidth(),
                                            horizontalArrangement = Arrangement.SpaceBetween,
                                            verticalAlignment = Alignment.CenterVertically,
                                        ) {
                                            Text(peerName, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold, maxLines = 1)
                                            if (tLabel.isNotBlank()) {
                                                Text(tLabel, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                            }
                                        }
                                        Text(
                                            text = if (chat.lastSenderId == myUid) "You: ${chat.lastMessage}" else chat.lastMessage,
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                            maxLines = 1,
                                        )
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // 1-to-1 Direct Message Chat Bottom Sheet
    activeChatPeer?.let { (peerUid, peerName) ->
        val messagesFlow = remember(peerUid, myUid) { viewModel.observeDirectMessages(peerUid) }
        val messages by messagesFlow.collectAsStateWithLifecycle(initialValue = emptyList<DirectMessage>())
        var draftMsg by remember(peerUid) { mutableStateOf("") }
        var isSendingMsg by remember(peerUid) { mutableStateOf(false) }
        var chatError by remember(peerUid) { mutableStateOf<String?>(null) }
        val isFollowingPeer = peerUid in followingIds

        ModalBottomSheet(onDismissRequest = { activeChatPeer = null }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 16.dp)
                    .padding(bottom = 24.dp),
                verticalArrangement = Arrangement.spacedBy(10.dp),
            ) {
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(10.dp),
                ) {
                    EverniaAvatar(displayName = peerName, photoUrl = "", size = 38.dp)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(peerName, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold, maxLines = 1)
                        Text(
                            if (isFollowingPeer) "Following • Direct Message" else "Direct Message • Auto-moderated",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                    if (!isGuest && peerUid != myUid) {
                        TextButton(
                            onClick = { viewModel.toggleFollowUser(peerUid, peerName, isFollowingPeer) },
                            modifier = Modifier.heightIn(min = 48.dp).testTag("dm_follow_toggle"),
                        ) {
                            Text(if (isFollowingPeer) "Following" else "Follow")
                        }
                    }
                }
                HorizontalDivider()
                if (messages.isEmpty()) {
                    Text(
                        text = "Say hi to $peerName! Messages are private between both of you.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.padding(vertical = 20.dp),
                    )
                } else {
                    LazyColumn(
                        modifier = Modifier.fillMaxWidth().heightIn(min = 120.dp, max = 340.dp),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        items(messages, key = { it.id }) { msg ->
                            val isMine = msg.senderId == myUid
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalArrangement = if (isMine) Arrangement.End else Arrangement.Start,
                            ) {
                                Surface(
                                    shape = RoundedCornerShape(
                                        topStart = 16.dp,
                                        topEnd = 16.dp,
                                        bottomStart = if (isMine) 16.dp else 4.dp,
                                        bottomEnd = if (isMine) 4.dp else 16.dp,
                                    ),
                                    color = if (isMine) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.widthIn(max = 280.dp),
                                ) {
                                    Column(
                                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                                        verticalArrangement = Arrangement.spacedBy(2.dp),
                                    ) {
                                        Text(
                                            text = msg.text,
                                            style = MaterialTheme.typography.bodyMedium,
                                            color = if (isMine) MaterialTheme.colorScheme.onPrimaryContainer else MaterialTheme.colorScheme.onSurface,
                                        )
                                        val timeText = formatRelativeTime(msg.createdAt?.toDate()?.time)
                                        if (timeText.isNotBlank()) {
                                            Text(
                                                text = timeText,
                                                style = MaterialTheme.typography.labelSmall,
                                                color = if (isMine) MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.7f) else MaterialTheme.colorScheme.onSurfaceVariant,
                                            )
                                        }
                                    }
                                }
                            }
                        }
                    }
                }
                chatError?.let { err ->
                    Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                }
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    OutlinedTextField(
                        value = draftMsg,
                        onValueChange = { draftMsg = it.take(1000); chatError = null },
                        placeholder = { Text("Write a message to $peerName…") },
                        singleLine = true,
                        shape = RoundedCornerShape(24.dp),
                        modifier = Modifier.weight(1f).testTag("dm_message_input"),
                    )
                    IconButton(
                        onClick = {
                            if (draftMsg.isNotBlank() && !isSendingMsg) {
                                isSendingMsg = true
                                viewModel.sendDirectMessage(peerUid, peerName, draftMsg) { ok, err ->
                                    isSendingMsg = false
                                    if (ok) draftMsg = "" else chatError = err
                                }
                            }
                        },
                        enabled = !isSendingMsg && draftMsg.isNotBlank(),
                        modifier = Modifier.testTag("dm_send_button"),
                    ) {
                        if (isSendingMsg) {
                            CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        } else {
                            Icon(Icons.AutoMirrored.Filled.Send, contentDescription = "Send direct message", tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
