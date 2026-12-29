package com.example.ui.screens

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.net.Uri
import android.os.Build
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.AutoAwesome
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Newspaper
import androidx.compose.material.icons.filled.NotificationsActive
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Search
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import coil.compose.AsyncImage
import com.example.app.LocalIsCheckingNetwork
import com.example.app.LocalIsOnline
import com.example.app.LocalRetryNetwork
import com.example.app.OfflineNoticeCard
import com.example.data.DailyNewspaperScheduler
import com.example.data.DailyNewspaperService
import com.example.data.NewsArticle
import com.example.data.NewspaperEdition
import com.example.data.WorldCountries
import com.example.data.WorldCountry
import com.example.ui.theme.everniaCardBorder
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

private val NewsCategories = listOf("All", "Top", "World", "Tech")

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun DailyNewspaperScreen(
    onAskKumalToSummarize: (String) -> Unit,
) {
    val context = LocalContext.current
    val isOnline = LocalIsOnline.current
    val isCheckingNetwork = LocalIsCheckingNetwork.current
    val onRetryNetwork = LocalRetryNetwork.current
    val scope = rememberCoroutineScope()

    var selectedCountry by remember {
        mutableStateOf(WorldCountries.byCode(DailyNewspaperService.getSelectedCountryCode(context)))
    }
    var showCountrySheet by remember { mutableStateOf(false) }
    var countrySearch by remember { mutableStateOf("") }

    var edition by remember(selectedCountry.code) {
        mutableStateOf<NewspaperEdition?>(DailyNewspaperService.loadCachedEdition(context, selectedCountry.code))
    }
    var isLoading by remember { mutableStateOf(false) }
    var errorMessage by remember { mutableStateOf<String?>(null) }
    var activeCategory by remember { mutableStateOf("All") }
    var autoFetchEnabled by remember { mutableStateOf(DailyNewspaperScheduler.isAutoFetchEnabled(context)) }
    var notifyEnabled by remember { mutableStateOf(DailyNewspaperScheduler.isNotifyEnabled(context)) }

    val notificationPermissionLauncher = rememberLauncherForActivityResult(
        contract = ActivityResultContracts.RequestPermission(),
    ) { granted ->
        notifyEnabled = granted
        DailyNewspaperScheduler.setNotifyEnabled(context, granted)
    }

    fun fetchForCountry(country: WorldCountry) {
        scope.launch {
            isLoading = true
            errorMessage = null
            DailyNewspaperService.fetchAndCacheDailyEdition(context, country.code)
                .onSuccess { edition = it }
                .onFailure { errorMessage = it.message ?: "Unable to fetch ${country.name} news." }
            isLoading = false
        }
    }

    LaunchedEffect(selectedCountry.code, isOnline) {
        if (autoFetchEnabled) {
            DailyNewspaperScheduler.scheduleDaily4Am(context)
        }
        val cached = DailyNewspaperService.loadCachedEdition(context, selectedCountry.code)
        edition = cached
        if (isOnline && (cached == null || cached.articles.isEmpty() || DailyNewspaperScheduler.shouldAutoRefresh(cached.fetchedAtMillis))) {
            fetchForCountry(selectedCountry)
        }
    }

    val filteredArticles = remember(edition, activeCategory) {
        val all = edition?.articles.orEmpty()
        when (activeCategory) {
            "All" -> all
            "Top" -> all.filter {
                it.category.equals("Top", ignoreCase = true) ||
                    it.category.equals("Nepal", ignoreCase = true)
            }
            else -> all.filter { it.category.equals(activeCategory, ignoreCase = true) }
        }
    }

    val lastUpdatedText = remember(edition?.fetchedAtMillis, isLoading) {
        val ts = edition?.fetchedAtMillis ?: 0L
        when {
            isLoading && ts > 0L -> "Updating…"
            isLoading -> "Loading…"
            ts <= 0L -> "Not updated yet"
            else -> {
                val mins = ((System.currentTimeMillis() - ts) / 60_000L).coerceAtLeast(0L)
                when {
                    mins < 1L -> "Updated just now"
                    mins < 60L -> "Updated ${mins}m ago"
                    else -> "Updated " + SimpleDateFormat("dd MMM, hh:mm a", Locale.getDefault()).format(Date(ts))
                }
            }
        }
    }

    LazyColumn(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
        contentPadding = PaddingValues(16.dp),
        verticalArrangement = Arrangement.spacedBy(14.dp),
    ) {
        // Masthead with top-right searchable Country Picker (default Nepal!)
        item {
            Surface(
                shape = MaterialTheme.shapes.extraLarge,
                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.72f),
                border = everniaCardBorder(1.dp),
                modifier = Modifier.fillMaxWidth(),
            ) {
                Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Icon(
                            Icons.Filled.Newspaper,
                            contentDescription = null,
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(28.dp),
                        )
                        Column(modifier = Modifier.weight(1f)) {
                            Text(
                                text = "DAILY NEWSPAPER",
                                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                                color = MaterialTheme.colorScheme.onPrimaryContainer,
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                            Text(
                                text = "${selectedCountry.flag} ${selectedCountry.name} • $lastUpdatedText",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.8f),
                                maxLines = 1,
                                overflow = TextOverflow.Ellipsis,
                            )
                        }

                        // Top-right Country Picker Button
                        Surface(
                            shape = RoundedCornerShape(24.dp),
                            color = MaterialTheme.colorScheme.surface,
                            border = everniaCardBorder(1.dp),
                            modifier = Modifier
                                .heightIn(min = 48.dp)
                                .clickable {
                                    countrySearch = ""
                                    showCountrySheet = true
                                }
                                .testTag("newspaper_country_picker"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 8.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(4.dp),
                            ) {
                                Text(selectedCountry.flag, style = MaterialTheme.typography.titleMedium)
                                Text(
                                    text = selectedCountry.code,
                                    style = MaterialTheme.typography.labelLarge.copy(fontWeight = FontWeight.Bold),
                                    color = MaterialTheme.colorScheme.onSurface,
                                )
                                Icon(
                                    Icons.Filled.ArrowDropDown,
                                    contentDescription = "Choose country",
                                    tint = MaterialTheme.colorScheme.primary,
                                    modifier = Modifier.size(18.dp),
                                )
                            }
                        }

                        IconButton(
                            onClick = { if (!isLoading) fetchForCountry(selectedCountry) },
                            modifier = Modifier.testTag("newspaper_refresh_button"),
                        ) {
                            Icon(Icons.Filled.Refresh, contentDescription = "Refresh news")
                        }
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Text("Auto-update news", style = MaterialTheme.typography.bodySmall)
                        Switch(
                            checked = autoFetchEnabled,
                            onCheckedChange = { enabled ->
                                autoFetchEnabled = enabled
                                DailyNewspaperScheduler.setAutoFetchEnabled(context, enabled)
                            },
                            modifier = Modifier.testTag("newspaper_auto_switch"),
                        )
                    }

                    Row(
                        modifier = Modifier.fillMaxWidth(),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.SpaceBetween,
                    ) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.NotificationsActive, contentDescription = null, modifier = Modifier.size(16.dp))
                            Text("Morning news alert", style = MaterialTheme.typography.bodySmall)
                        }
                        Switch(
                            checked = notifyEnabled,
                            onCheckedChange = { enabled ->
                                if (enabled && Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                                    val granted = ContextCompat.checkSelfPermission(
                                        context,
                                        Manifest.permission.POST_NOTIFICATIONS,
                                    ) == PackageManager.PERMISSION_GRANTED
                                    if (granted) {
                                        notifyEnabled = true
                                        DailyNewspaperScheduler.setNotifyEnabled(context, true)
                                    } else {
                                        notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
                                    }
                                } else {
                                    notifyEnabled = enabled
                                    DailyNewspaperScheduler.setNotifyEnabled(context, enabled)
                                }
                            },
                            modifier = Modifier.testTag("newspaper_notify_switch"),
                        )
                    }
                    if (isLoading && filteredArticles.isNotEmpty()) {
                        LinearProgressIndicator(
                            modifier = Modifier.fillMaxWidth(),
                            color = MaterialTheme.colorScheme.primary,
                        )
                    }
                }
            }
        }

        // Category Filter Chips
        item {
            Row(
                modifier = Modifier.horizontalScroll(rememberScrollState()),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                NewsCategories.forEach { cat ->
                    FilterChip(
                        selected = activeCategory == cat,
                        onClick = { activeCategory = cat },
                        label = { Text(if (cat == "Top") "${selectedCountry.flag} ${selectedCountry.name}" else cat) },
                    )
                }
            }
        }

        if (isLoading && filteredArticles.isEmpty()) {
            item {
                Box(Modifier.fillMaxWidth().padding(32.dp), contentAlignment = Alignment.Center) {
                    Column(horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.spacedBy(8.dp)) {
                        CircularProgressIndicator()
                        Text("Loading ${selectedCountry.name} headlines…", style = MaterialTheme.typography.bodySmall)
                    }
                }
            }
        }

        if (!isOnline) {
            item(key = "news_offline_card") {
                OfflineNoticeCard(
                    featureName = "Daily Newspaper",
                    isChecking = isCheckingNetwork,
                    onRetry = {
                        onRetryNetwork()
                        fetchForCountry(selectedCountry)
                    },
                )
            }
        }

        errorMessage?.let { err ->
            if (isOnline) {
                item {
                    Surface(
                        shape = MaterialTheme.shapes.large,
                        color = MaterialTheme.colorScheme.errorContainer,
                        modifier = Modifier.fillMaxWidth(),
                    ) {
                        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                            Text(err, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onErrorContainer)
                            OutlinedButton(onClick = { fetchForCountry(selectedCountry) }) { Text("Retry") }
                        }
                    }
                }
            }
        }

        if (!isLoading && filteredArticles.isEmpty() && errorMessage == null) {
            item {
                Surface(
                    shape = MaterialTheme.shapes.large,
                    color = MaterialTheme.colorScheme.surfaceContainer,
                    modifier = Modifier.fillMaxWidth(),
                ) {
                    Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                        Text("No stories loaded for this section yet.", style = MaterialTheme.typography.bodyMedium)
                        Button(onClick = { fetchForCountry(selectedCountry) }, modifier = Modifier.heightIn(min = 48.dp)) {
                            Text("Load ${selectedCountry.name} News")
                        }
                    }
                }
            }
        }

        items(filteredArticles, key = { it.id }) { article ->
            NewsArticleCard(
                article = article,
                onReadFull = {
                    runCatching { context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(article.link))) }
                },
                onSummarize = {
                    onAskKumalToSummarize("Summarize this news headline simply in Nepali and English:\n\n${article.title}\n${article.summary}\nSource: ${article.source}")
                },
            )
        }
    }

    // Searchable World Country Picker Sheet (All 195 Countries!)
    if (showCountrySheet) {
        val matchingCountries = remember(countrySearch) {
            val q = countrySearch.trim()
            if (q.isBlank()) WorldCountries.all
            else WorldCountries.all.filter {
                it.name.contains(q, ignoreCase = true) ||
                    it.code.contains(q, ignoreCase = true)
            }
        }
        ModalBottomSheet(onDismissRequest = { showCountrySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Select Country Edition", style = MaterialTheme.typography.titleLarge)
                OutlinedTextField(
                    value = countrySearch,
                    onValueChange = { countrySearch = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    label = { Text("Search any country (e.g. Nepal, India, USA, Japan)…") },
                    singleLine = true,
                    modifier = Modifier.fillMaxWidth().testTag("newspaper_country_search"),
                )
                LazyColumn(
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(420.dp),
                    verticalArrangement = Arrangement.spacedBy(6.dp),
                ) {
                    items(matchingCountries, key = { it.code }) { country ->
                        val isSelected = country.code.equals(selectedCountry.code, ignoreCase = true)
                        Surface(
                            shape = MaterialTheme.shapes.medium,
                            color = if (isSelected) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 52.dp)
                                .clickable {
                                    selectedCountry = country
                                    DailyNewspaperService.setSelectedCountryCode(context, country.code)
                                    activeCategory = "All"
                                    showCountrySheet = false
                                    fetchForCountry(country)
                                }
                                .testTag("country_item_${country.code}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(country.flag, style = MaterialTheme.typography.headlineSmall)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(
                                        text = country.name,
                                        style = MaterialTheme.typography.titleSmall.copy(fontWeight = FontWeight.SemiBold),
                                        color = MaterialTheme.colorScheme.onSurface,
                                    )
                                    Text(
                                        text = country.code,
                                        style = MaterialTheme.typography.labelSmall,
                                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                                    )
                                }
                                if (isSelected) {
                                    Icon(Icons.Filled.Check, contentDescription = "Selected", tint = MaterialTheme.colorScheme.primary)
                                }
                            }
                        }
                    }
                }
                Spacer(Modifier.height(16.dp))
            }
        }
    }
}

@Composable
private fun NewsArticleCard(
    article: NewsArticle,
    onReadFull: () -> Unit,
    onSummarize: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = everniaCardBorder(1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onReadFull() },
    ) {
        Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            if (article.imageUrl.isNotBlank()) {
                AsyncImage(
                    model = article.imageUrl,
                    contentDescription = article.title,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxWidth()
                        .height(155.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                )
            }
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                Surface(
                    shape = RoundedCornerShape(6.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                ) {
                    Text(
                        text = article.source,
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.primary,
                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 3.dp),
                    )
                }
                Text(
                    text = article.category,
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                Spacer(Modifier.weight(1f))
                if (article.publishedAt.isNotBlank()) {
                    Text(
                        text = article.publishedAt.take(16),
                        style = MaterialTheme.typography.labelSmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
            Text(
                text = article.title,
                style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold),
                color = MaterialTheme.colorScheme.onSurface,
            )
            if (article.summary.isNotBlank()) {
                Text(
                    text = article.summary,
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                OutlinedButton(
                    onClick = onReadFull,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("Read Full")
                }
                Button(
                    onClick = onSummarize,
                    modifier = Modifier.weight(1f).heightIn(min = 48.dp),
                ) {
                    Icon(Icons.Filled.AutoAwesome, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(Modifier.width(6.dp))
                    Text("AI Summary")
                }
            }
        }
    }
}
