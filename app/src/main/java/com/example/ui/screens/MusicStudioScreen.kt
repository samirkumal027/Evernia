package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import android.provider.OpenableColumns
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.AudioFile
import androidx.compose.material.icons.filled.Bedtime
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.Download
import androidx.compose.material.icons.filled.Favorite
import androidx.compose.material.icons.filled.FavoriteBorder
import androidx.compose.material.icons.filled.GraphicEq
import androidx.compose.material.icons.filled.LibraryMusic
import androidx.compose.material.icons.filled.MusicNote
import androidx.compose.material.icons.filled.Pause
import androidx.compose.material.icons.filled.PlayArrow
import androidx.compose.material.icons.filled.Repeat
import androidx.compose.material.icons.filled.RepeatOne
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Shuffle
import androidx.compose.material.icons.filled.SkipNext
import androidx.compose.material.icons.filled.SkipPrevious
import androidx.compose.material.icons.filled.Stop
import androidx.compose.material.icons.filled.VolumeUp
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Slider
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.app.SmartLinkOpener
import com.example.data.AlarmStorage
import com.example.data.DeviceSong
import com.example.data.MusicCatalogService
import com.example.data.MusicPlayerController
import com.example.data.MusicRepeatMode
import com.example.data.MusicTrack
import com.example.data.WakeUpAudioSynth
import com.example.ui.theme.EverniaSuccess
import com.example.ui.theme.everniaCardBorder
import kotlinx.coroutines.launch
import java.net.URLEncoder
import java.util.Locale

@Composable
fun MusicStudioTool() {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    LaunchedEffect(Unit) {
        MusicPlayerController.ensurePrefsLoaded(context)
    }

    val playback by MusicPlayerController.state.collectAsStateWithLifecycle()

    var selectedTab by remember { mutableIntStateOf(0) } // 0 = Discover, 1 = Library, 2 = Originals
    var searchQuery by remember { mutableStateOf("") }
    var onlineTracks by remember { mutableStateOf<List<MusicTrack>>(emptyList()) }
    var isSearching by remember { mutableStateOf(false) }
    var didLoadTrending by remember { mutableStateOf(false) }
    var statusMessage by remember { mutableStateOf<String?>(null) }
    var errorMessage by remember { mutableStateOf<String?>(null) }

    var offlineTracks by remember { mutableStateOf(MusicCatalogService.loadOfflineTracks(context)) }
    var deviceSongs by remember { mutableStateOf(AlarmStorage.loadDeviceSongs(context)) }
    var downloadProgressMap by remember { mutableStateOf<Map<String, Triple<Int, Long, Long>>>(emptyMap()) }
    var showAudioTweaks by remember { mutableStateOf(false) }

    val notifPermLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { /* Playback runs even if notification permission is declined */ }

    fun requestNotifPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
            val granted = ContextCompat.checkSelfPermission(context, Manifest.permission.POST_NOTIFICATIONS) == PackageManager.PERMISSION_GRANTED
            if (!granted) {
                notifPermLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
            }
        }
    }

    fun playWithQueue(track: MusicTrack, queue: List<MusicTrack>) {
        requestNotifPermissionIfNeeded()
        errorMessage = null
        MusicPlayerController.playFromQueue(context, track, queue)
    }

    LaunchedEffect(Unit) {
        if (!didLoadTrending && onlineTracks.isEmpty()) {
            didLoadTrending = true
            isSearching = true
            val res = MusicCatalogService.loadTrendingFullMusic(limit = 25)
            isSearching = false
            res.onSuccess { onlineTracks = it }
        }
    }

    fun runSearch(q: String) {
        val clean = q.trim()
        searchQuery = clean
        errorMessage = null
        statusMessage = null
        isSearching = true
        scope.launch {
            val res = MusicCatalogService.searchOnlineMusic(clean, limit = 30)
            isSearching = false
            res.onSuccess { list ->
                onlineTracks = list
                if (list.isEmpty()) statusMessage = "No matching full tracks found. Try another keyword or tap YT Music."
            }.onFailure { err ->
                errorMessage = err.message ?: "Music search unavailable offline."
            }
        }
    }

    val openYtMusic: (String) -> Unit = { query ->
        val encoded = URLEncoder.encode(query.trim().ifBlank { "Nepali music" }, "UTF-8")
        val url = "https://music.youtube.com/search?q=$encoded"
        SmartLinkOpener.openPreferNativeApp(context, url)
    }

    val deviceAudioPicker = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.OpenDocument(),
    ) { uri: Uri? ->
        if (uri != null) {
            runCatching {
                context.contentResolver.takePersistableUriPermission(uri, Intent.FLAG_GRANT_READ_URI_PERMISSION)
            }
            val title = queryMusicDisplayName(context, uri)
            val newSong = DeviceSong("dev_${System.currentTimeMillis()}", title, uri.toString())
            val updated = listOf(newSong) + deviceSongs.filterNot { it.uri == uri.toString() }
            deviceSongs = updated
            AlarmStorage.saveDeviceSongs(context, updated)
            statusMessage = "Imported \"$title\" to your Library!"
        }
    }

    val builtInAsMusicTracks = remember {
        WakeUpAudioSynth.builtInTracks.map {
            MusicTrack(
                id = it.id,
                title = it.title,
                artist = "EVERNIA • ${it.category.label}",
                album = it.subtitle,
                source = "builtin",
                isFullTrack = true,
            )
        }
    }

    val deviceAsMusicTracks = remember(deviceSongs) {
        deviceSongs.map {
            MusicTrack(
                id = it.id,
                title = it.title,
                artist = "Device Song",
                localPath = it.uri,
                source = "device",
                isFullTrack = true,
            )
        }
    }

    val favIds = remember(playback.favoriteTracks) { playback.favoriteTracks.map { it.id }.toSet() }

    Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        // Persistent Background Now Playing Card (keeps playing even when pressing Back!)
        playback.currentTrack?.let { active ->
            val isFav = active.id in favIds
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.88f),
                border = BorderStroke(1.dp, MaterialTheme.colorScheme.primary.copy(alpha = 0.5f)),
                modifier = Modifier.fillMaxWidth().testTag("music_now_playing_card"),
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        if (active.artworkUrl.isNotBlank()) {
                            AsyncImage(
                                model = active.artworkUrl,
                                contentDescription = active.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)),
                            )
                        } else {
                            Box(
                                modifier = Modifier.size(52.dp).clip(RoundedCornerShape(12.dp)).background(MaterialTheme.colorScheme.primary),
                                contentAlignment = Alignment.Center,
                            ) {
                                Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary)
                            }
                        }
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                active.title,
                                style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                if (playback.isBuffering) "Loading full song…" else "${active.artist} • Plays in background",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }
                        IconButton(onClick = { MusicPlayerController.toggleFavorite(context, active) }) {
                            Icon(
                                if (isFav) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                                contentDescription = if (isFav) "Remove favorite" else "Like song",
                                tint = if (isFav) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onPrimaryContainer,
                            )
                        }
                    }

                    Slider(
                        value = playback.positionMs.toFloat().coerceIn(0f, playback.durationMs.toFloat().coerceAtLeast(1f)),
                        onValueChange = { seek -> MusicPlayerController.seekTo(context, seek.toInt()) },
                        valueRange = 0f..playback.durationMs.toFloat().coerceAtLeast(1f),
                    )
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
                        Text(formatMusicMs(playback.positionMs.toLong()), style = MaterialTheme.typography.labelSmall)
                        if (playback.sleepRemainingSec > 0) {
                            Text(
                                "Sleep: ${formatMusicMs(playback.sleepRemainingSec * 1000L)}",
                                style = MaterialTheme.typography.labelSmall,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                        }
                        Text(formatMusicMs(playback.durationMs.toLong()), style = MaterialTheme.typography.labelSmall)
                    }

                    // Full Transport Controls: Shuffle / Prev / Play-Pause / Next / Repeat / Stop
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        IconButton(onClick = { MusicPlayerController.toggleShuffle(context) }, modifier = Modifier.testTag("music_shuffle_button")) {
                            Icon(
                                Icons.Filled.Shuffle,
                                contentDescription = if (playback.isShuffle) "Auto-shuffle ON" else "Auto-shuffle OFF",
                                tint = if (playback.isShuffle) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.65f),
                            )
                        }
                        IconButton(onClick = { MusicPlayerController.skipPrevious(context) }, modifier = Modifier.testTag("music_prev_button")) {
                            Icon(Icons.Filled.SkipPrevious, contentDescription = "Previous track")
                        }
                        Surface(
                            shape = CircleShape,
                            color = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(48.dp).clickable { MusicPlayerController.togglePlayPause(context) }.testTag("music_play_pause_button"),
                        ) {
                            Box(contentAlignment = Alignment.Center) {
                                if (playback.isBuffering) {
                                    CircularProgressIndicator(modifier = Modifier.size(20.dp), color = MaterialTheme.colorScheme.onPrimary, strokeWidth = 2.dp)
                                } else {
                                    Icon(
                                        if (playback.isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                        contentDescription = if (playback.isPlaying) "Pause" else "Play",
                                        tint = MaterialTheme.colorScheme.onPrimary,
                                    )
                                }
                            }
                        }
                        IconButton(onClick = { MusicPlayerController.skipNext(context) }, modifier = Modifier.testTag("music_next_button")) {
                            Icon(Icons.Filled.SkipNext, contentDescription = "Next track")
                        }
                        IconButton(onClick = { MusicPlayerController.cycleRepeatMode() }, modifier = Modifier.testTag("music_repeat_button")) {
                            Icon(
                                if (playback.repeatMode == MusicRepeatMode.ONE) Icons.Filled.RepeatOne else Icons.Filled.Repeat,
                                contentDescription = "Repeat: ${playback.repeatMode.label}",
                                tint = if (playback.repeatMode != MusicRepeatMode.OFF) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.65f),
                            )
                        }
                        IconButton(onClick = { MusicPlayerController.stop(context) }, modifier = Modifier.testTag("music_stop_button")) {
                            Icon(Icons.Filled.Stop, contentDescription = "Stop")
                        }
                    }

                    // Expandable Sound Boost & Sleep Timer
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                        verticalAlignment = Alignment.CenterVertically,
                    ) {
                        AssistChip(
                            onClick = { showAudioTweaks = !showAudioTweaks },
                            label = { Text(if (playback.boostGainMb > 0) "Boost +${playback.boostGainMb / 100}dB" else "Boost Off") },
                            leadingIcon = { Icon(Icons.Filled.VolumeUp, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        )
                        AssistChip(
                            onClick = { showAudioTweaks = !showAudioTweaks },
                            label = { Text(if (playback.sleepMinutesSelected > 0) "Sleep ${playback.sleepMinutesSelected}m" else "Sleep Timer") },
                            leadingIcon = { Icon(Icons.Filled.Bedtime, contentDescription = null, modifier = Modifier.size(16.dp)) },
                        )
                    }

                    if (showAudioTweaks) {
                        Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Volume:", style = MaterialTheme.typography.labelSmall)
                                listOf(0 to "Normal", 600 to "Loud +6dB", 1000 to "Max +10dB").forEach { (gainMb, label) ->
                                    FilterChip(
                                        selected = playback.boostGainMb == gainMb,
                                        onClick = { MusicPlayerController.setBoostGainMb(context, gainMb) },
                                        label = { Text(label, maxLines = 1) },
                                        modifier = Modifier.testTag("music_boost_$gainMb"),
                                    )
                                }
                            }
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(6.dp),
                                verticalAlignment = Alignment.CenterVertically,
                            ) {
                                Text("Sleep:", style = MaterialTheme.typography.labelSmall)
                                listOf(0 to "Off", 15 to "15m", 30 to "30m", 45 to "45m", 60 to "60m").forEach { (mins, label) ->
                                    FilterChip(
                                        selected = playback.sleepMinutesSelected == mins,
                                        onClick = { MusicPlayerController.setSleepTimer(context, mins) },
                                        label = { Text(label, maxLines = 1) },
                                        modifier = Modifier.testTag("music_sleep_$mins"),
                                    )
                                }
                            }
                        }
                    }

                    playback.volumeHint?.let { hint ->
                        Text(hint, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                    playback.errorMessage?.let { err ->
                        Text(err, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.error)
                    }
                }
            }
        }

        // Clean 3-Tab Switcher
        PrimaryTabRow(selectedTabIndex = selectedTab) {
            Tab(
                selected = selectedTab == 0,
                onClick = { selectedTab = 0 },
                text = { Text("Discover", maxLines = 1) },
                icon = { Icon(Icons.Filled.Search, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("music_tab_search"),
            )
            Tab(
                selected = selectedTab == 1,
                onClick = { selectedTab = 1 },
                text = { Text("Library", maxLines = 1) },
                icon = { Icon(Icons.Filled.LibraryMusic, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("music_tab_offline"),
            )
            Tab(
                selected = selectedTab == 2,
                onClick = { selectedTab = 2 },
                text = { Text("Originals", maxLines = 1) },
                icon = { Icon(Icons.Filled.GraphicEq, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("music_tab_originals"),
            )
        }

        statusMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = EverniaSuccess) }
        errorMessage?.let { Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error) }

        when (selectedTab) {
            // ==================== DISCOVER (FULL ONLINE SONGS) ====================
            0 -> {
                OutlinedTextField(
                    value = searchQuery,
                    onValueChange = { searchQuery = it },
                    label = { Text("Search full songs, artists, or mood…") },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { runSearch(searchQuery) }),
                    trailingIcon = {
                        IconButton(onClick = { runSearch(searchQuery) }) {
                            Icon(Icons.Filled.Search, contentDescription = "Search music")
                        }
                    },
                    modifier = Modifier.fillMaxWidth().testTag("music_search_input"),
                )
                Row(horizontalArrangement = Arrangement.spacedBy(8.dp), modifier = Modifier.fillMaxWidth()) {
                    Button(
                        onClick = { runSearch(searchQuery) },
                        enabled = !isSearching,
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("music_search_button"),
                    ) {
                        Text(if (isSearching) "Searching…" else if (searchQuery.isBlank()) "Trending" else "Search")
                    }
                    OutlinedButton(
                        onClick = { openYtMusic(searchQuery) },
                        modifier = Modifier.weight(1f).heightIn(min = 48.dp).testTag("music_open_ytmusic_button"),
                    ) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                        Spacer(Modifier.width(4.dp))
                        Text("YT Music", maxLines = 1)
                    }
                }

                Row(
                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    listOf("Nepali", "Lo-Fi", "Hindi", "Pop", "Electronic", "Hip-Hop", "Workout", "Chill").forEach { chip ->
                        AssistChip(onClick = { runSearch(chip) }, label = { Text(chip) })
                    }
                }

                if (isSearching) {
                    Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                        CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                        Text("Loading full tracks…", style = MaterialTheme.typography.bodySmall)
                    }
                }

                onlineTracks.forEach { track ->
                    val isDownloaded = offlineTracks.any { it.id == track.id }
                    val isThisActive = playback.currentTrack?.id == track.id
                    val prog = downloadProgressMap[track.id]
                    MusicTrackCard(
                        track = track,
                        isActive = isThisActive,
                        isPlaying = isThisActive && playback.isPlaying,
                        isFavorite = track.id in favIds,
                        isDownloaded = isDownloaded,
                        downloadProgress = prog,
                        onPlayPause = { playWithQueue(track, onlineTracks) },
                        onToggleFavorite = { MusicPlayerController.toggleFavorite(context, track) },
                        onDownloadOffline = {
                            if (!isDownloaded && prog == null) {
                                requestNotifPermissionIfNeeded()
                                scope.launch {
                                    downloadProgressMap = downloadProgressMap + (track.id to Triple(0, 0L, -1L))
                                    val res = MusicCatalogService.downloadTrackForOffline(
                                        context = context,
                                        track = track,
                                        onProgress = { pct, read, total ->
                                            downloadProgressMap = downloadProgressMap + (track.id to Triple(pct, read, total))
                                        },
                                    )
                                    downloadProgressMap = downloadProgressMap - track.id
                                    res.onSuccess {
                                        offlineTracks = MusicCatalogService.loadOfflineTracks(context)
                                        statusMessage = "Downloaded 100% — \"${track.title}\" saved offline!"
                                    }.onFailure { err -> errorMessage = err.message }
                                }
                            }
                        },
                        onOpenYtMusic = { openYtMusic("${track.title} ${track.artist}") },
                    )
                }
                if (onlineTracks.isEmpty() && !isSearching) {
                    Text(
                        "All songs here play in FULL length and keep playing when you press Back. For label-exclusive hits, tap YT Music above.",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // ==================== LIBRARY (FAVORITES + OFFLINE + DEVICE) ====================
            1 -> {
                Button(
                    onClick = { deviceAudioPicker.launch(arrayOf("audio/*")) },
                    modifier = Modifier.fillMaxWidth().heightIn(min = 50.dp).testTag("music_import_device_button"),
                ) {
                    Icon(Icons.Filled.AudioFile, contentDescription = null, modifier = Modifier.size(18.dp))
                    Spacer(Modifier.width(8.dp))
                    Text("Import Full Songs from Device")
                }

                if (playback.favoriteTracks.isNotEmpty()) {
                    Text("Liked Songs (${playback.favoriteTracks.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    playback.favoriteTracks.forEach { track ->
                        val isThisActive = playback.currentTrack?.id == track.id
                        MusicTrackCard(
                            track = track,
                            isActive = isThisActive,
                            isPlaying = isThisActive && playback.isPlaying,
                            isFavorite = true,
                            isDownloaded = offlineTracks.any { it.id == track.id } || track.source == "device" || track.source == "builtin",
                            isDownloading = false,
                            onPlayPause = { playWithQueue(track, playback.favoriteTracks) },
                            onToggleFavorite = { MusicPlayerController.toggleFavorite(context, track) },
                        )
                    }
                }

                if (offlineTracks.isNotEmpty()) {
                    Text("Downloaded Offline (${offlineTracks.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    offlineTracks.forEach { track ->
                        val isThisActive = playback.currentTrack?.id == track.id
                        MusicTrackCard(
                            track = track,
                            isActive = isThisActive,
                            isPlaying = isThisActive && playback.isPlaying,
                            isFavorite = track.id in favIds,
                            isDownloaded = true,
                            isDownloading = false,
                            onPlayPause = { playWithQueue(track, offlineTracks) },
                            onToggleFavorite = { MusicPlayerController.toggleFavorite(context, track) },
                            onDelete = {
                                if (isThisActive) MusicPlayerController.stop(context)
                                MusicCatalogService.removeOfflineTrack(context, track.id)
                                offlineTracks = MusicCatalogService.loadOfflineTracks(context)
                            },
                        )
                    }
                }

                if (deviceAsMusicTracks.isNotEmpty()) {
                    Text("Device Songs (${deviceAsMusicTracks.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    deviceAsMusicTracks.forEach { track ->
                        val isThisActive = playback.currentTrack?.id == track.id
                        MusicTrackCard(
                            track = track,
                            isActive = isThisActive,
                            isPlaying = isThisActive && playback.isPlaying,
                            isFavorite = track.id in favIds,
                            isDownloaded = true,
                            isDownloading = false,
                            onPlayPause = { playWithQueue(track, deviceAsMusicTracks) },
                            onToggleFavorite = { MusicPlayerController.toggleFavorite(context, track) },
                            onDelete = {
                                if (isThisActive) MusicPlayerController.stop(context)
                                val updated = deviceSongs.filterNot { it.id == track.id }
                                deviceSongs = updated
                                AlarmStorage.saveDeviceSongs(context, updated)
                            },
                        )
                    }
                }

                if (playback.favoriteTracks.isEmpty() && offlineTracks.isEmpty() && deviceAsMusicTracks.isEmpty()) {
                    Text(
                        "Tap the heart icon to save songs here, download full songs from Discover, or import MP3 files from your phone.",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }

            // ==================== ORIGINALS (BUILT-IN) ====================
            2 -> {
                Text("EVERNIA Originals (${builtInAsMusicTracks.size})", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                builtInAsMusicTracks.forEach { track ->
                    val isThisActive = playback.currentTrack?.id == track.id
                    MusicTrackCard(
                        track = track,
                        isActive = isThisActive,
                        isPlaying = isThisActive && playback.isPlaying,
                        isFavorite = track.id in favIds,
                        isDownloaded = true,
                        isDownloading = false,
                        onPlayPause = { playWithQueue(track, builtInAsMusicTracks) },
                        onToggleFavorite = { MusicPlayerController.toggleFavorite(context, track) },
                    )
                }
            }
        }
    }
}

@Composable
private fun MusicTrackCard(
    track: MusicTrack,
    isActive: Boolean,
    isPlaying: Boolean,
    isFavorite: Boolean,
    isDownloaded: Boolean,
    isDownloading: Boolean = false,
    downloadProgress: Triple<Int, Long, Long>? = null,
    onPlayPause: () -> Unit,
    onToggleFavorite: () -> Unit,
    onDownloadOffline: (() -> Unit)? = null,
    onOpenYtMusic: (() -> Unit)? = null,
    onDelete: (() -> Unit)? = null,
) {
    val activeDownloading = isDownloading || downloadProgress != null
    val dlPercent = downloadProgress?.first ?: -1
    val dlReadBytes = downloadProgress?.second ?: 0L
    val dlTotalBytes = downloadProgress?.third ?: -1L

    Surface(
        shape = MaterialTheme.shapes.large,
        color = if (isActive) MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f) else MaterialTheme.colorScheme.surfaceContainer,
        border = everniaCardBorder(1.dp),
        modifier = Modifier.fillMaxWidth().clickable { onPlayPause() },
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
            Row(
                modifier = Modifier.padding(10.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Box(contentAlignment = Alignment.Center) {
                    if (track.artworkUrl.isNotBlank()) {
                        AsyncImage(
                            model = track.artworkUrl,
                            contentDescription = track.title,
                            contentScale = ContentScale.Crop,
                            modifier = Modifier.size(50.dp).clip(RoundedCornerShape(10.dp)),
                        )
                    } else {
                        Box(
                            modifier = Modifier.size(50.dp).clip(RoundedCornerShape(10.dp)).background(MaterialTheme.colorScheme.primaryContainer),
                            contentAlignment = Alignment.Center,
                        ) {
                            Icon(Icons.Filled.MusicNote, contentDescription = null, tint = MaterialTheme.colorScheme.primary)
                        }
                    }
                    Surface(
                        shape = CircleShape,
                        color = MaterialTheme.colorScheme.surface.copy(alpha = 0.8f),
                        modifier = Modifier.size(28.dp),
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Icon(
                                if (isPlaying) Icons.Filled.Pause else Icons.Filled.PlayArrow,
                                contentDescription = if (isPlaying) "Pause" else "Play",
                                modifier = Modifier.size(18.dp),
                                tint = MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    Text(track.title, style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.Bold), maxLines = 1, overflow = TextOverflow.Ellipsis)
                    Text(track.artist, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    val badgeText = when {
                        activeDownloading && dlPercent >= 0 -> "Downloading… $dlPercent%"
                        activeDownloading -> "Downloading…"
                        isDownloaded && track.source != "device" -> "FULL • Saved Offline"
                        track.source == "device" -> "FULL • Device Song"
                        track.durationMs > 0L -> "FULL • ${formatMusicMs(track.durationMs)}"
                        else -> "FULL SONG"
                    }
                    Text(
                        text = badgeText,
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.SemiBold),
                        color = if (activeDownloading) MaterialTheme.colorScheme.primary else EverniaSuccess,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                IconButton(onClick = onToggleFavorite) {
                    Icon(
                        if (isFavorite) Icons.Filled.Favorite else Icons.Filled.FavoriteBorder,
                        contentDescription = if (isFavorite) "Unlike" else "Like",
                        tint = if (isFavorite) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.onSurfaceVariant,
                        modifier = Modifier.size(20.dp),
                    )
                }
                if (onDownloadOffline != null) {
                    IconButton(onClick = onDownloadOffline) {
                        when {
                            activeDownloading && dlPercent >= 0 -> {
                                Box(contentAlignment = Alignment.Center, modifier = Modifier.size(28.dp)) {
                                    CircularProgressIndicator(
                                        progress = { (dlPercent / 100f).coerceIn(0f, 1f) },
                                        modifier = Modifier.size(26.dp),
                                        strokeWidth = 2.5.dp,
                                    )
                                    Text(
                                        text = "$dlPercent",
                                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                                        fontSize = androidx.compose.ui.unit.TextUnit(8.5f, androidx.compose.ui.unit.TextUnitType.Sp),
                                        color = MaterialTheme.colorScheme.primary,
                                        maxLines = 1,
                                    )
                                }
                            }
                            activeDownloading -> CircularProgressIndicator(modifier = Modifier.size(20.dp), strokeWidth = 2.dp)
                            isDownloaded -> Icon(Icons.Filled.CheckCircle, contentDescription = "Saved offline", tint = EverniaSuccess, modifier = Modifier.size(20.dp))
                            else -> Icon(Icons.Filled.Download, contentDescription = "Download full song", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(20.dp))
                        }
                    }
                }
                if (onOpenYtMusic != null) {
                    IconButton(onClick = onOpenYtMusic) {
                        Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = "Open on YT Music", modifier = Modifier.size(18.dp))
                    }
                }
                if (onDelete != null) {
                    IconButton(onClick = onDelete) {
                        Icon(Icons.Filled.Delete, contentDescription = "Remove song", tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
                    }
                }
            }
            if (activeDownloading) {
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 12.dp, end = 12.dp, bottom = 10.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                ) {
                    if (dlPercent >= 0) {
                        LinearProgressIndicator(
                            progress = { (dlPercent / 100f).coerceIn(0f, 1f) },
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                        )
                    } else {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth().clip(RoundedCornerShape(4.dp)),
                        )
                    }
                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        val sizeText = when {
                            dlTotalBytes > 0L -> String.format(
                                Locale.US,
                                "%.1f / %.1f MB",
                                dlReadBytes / (1024.0 * 1024.0),
                                dlTotalBytes / (1024.0 * 1024.0),
                            )
                            dlReadBytes > 0L -> String.format(
                                Locale.US,
                                "%.1f MB downloaded",
                                dlReadBytes / (1024.0 * 1024.0),
                            )
                            else -> "Starting download…"
                        }
                        Text(
                            text = sizeText,
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                        Text(
                            text = if (dlPercent >= 0) "$dlPercent%" else "…",
                            style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }
    }
}

private fun formatMusicMs(ms: Long): String {
    val totalSec = (ms / 1000L).coerceAtLeast(0L)
    return String.format(Locale.US, "%d:%02d", totalSec / 60L, totalSec % 60L)
}

private fun queryMusicDisplayName(context: android.content.Context, uri: Uri): String {
    runCatching {
        context.contentResolver.query(uri, arrayOf(OpenableColumns.DISPLAY_NAME), null, null, null)?.use { c ->
            if (c.moveToFirst()) {
                val i = c.getColumnIndex(OpenableColumns.DISPLAY_NAME)
                if (i >= 0) {
                    val s = c.getString(i)
                    if (!s.isNullOrBlank()) return s.substringBeforeLast('.')
                }
            }
        }
    }
    return "Imported Song"
}
