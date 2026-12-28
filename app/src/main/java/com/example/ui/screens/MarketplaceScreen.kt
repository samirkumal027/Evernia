package com.example.ui.screens

import android.Manifest
import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.location.Geocoder
import android.location.LocationManager
import android.net.Uri
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.PickVisualMediaRequest
import androidx.activity.result.contract.ActivityResultContracts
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
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.automirrored.filled.ArrowForward
import androidx.compose.material.icons.automirrored.filled.OpenInNew
import androidx.compose.material.icons.filled.Add
import androidx.compose.material.icons.filled.ArrowDropDown
import androidx.compose.material.icons.filled.Check
import androidx.compose.material.icons.filled.Close
import androidx.compose.material.icons.filled.Delete
import androidx.compose.material.icons.filled.DirectionsBus
import androidx.compose.material.icons.filled.Flight
import androidx.compose.material.icons.filled.Inventory2
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.PhotoLibrary
import androidx.compose.material.icons.filled.PlayCircle
import androidx.compose.material.icons.filled.Refresh
import androidx.compose.material.icons.filled.Restaurant
import androidx.compose.material.icons.filled.Schedule
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Star
import androidx.compose.material.icons.filled.Storefront
import androidx.compose.material.icons.filled.TwoWheeler
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.AssistChip
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.PrimaryTabRow
import androidx.compose.material3.Surface
import androidx.compose.material3.Tab
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.pulltorefresh.PullToRefreshBox
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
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
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.core.content.ContextCompat
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import coil.compose.AsyncImage
import com.example.app.EverniaStrings
import com.example.data.CommunityPost
import com.example.data.CountryMarketCatalog
import com.example.data.MarketProduct
import com.example.data.UiState
import com.example.data.WorldCountries
import com.example.ui.components.EverniaAvatar
import com.example.ui.theme.EverniaSuccess
import com.example.ui.theme.everniaCardBorder
import com.example.ui.viewmodel.EverniaViewModel
import java.net.URLEncoder
import java.util.Locale

private val SHOP_CATEGORIES = listOf(
    "all" to "All",
    "groceries" to "Groceries",
    "electronics" to "Electronics",
    "fashion" to "Fashion",
    "home" to "Home",
)

private val FOOD_TAGS = listOf("Pizza", "Burger", "Biryani", "Pasta", "Chicken", "Curry", "Salad", "Soup")

private enum class MarketSort(val label: String) {
    FEATURED("Fresh"),
    LOW_TO_HIGH("Cheapest"),
    HIGH_TO_LOW("Highest"),
    TOP_RATED("Top Rated"),
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun MarketplaceScreen(
    viewModel: EverniaViewModel,
    strings: EverniaStrings,
    isGuest: Boolean,
) {
    val context = LocalContext.current
    val productsState by viewModel.marketProductsState.collectAsStateWithLifecycle()
    val compareState by viewModel.marketCompareState.collectAsStateWithLifecycle()
    val isUploading by viewModel.isUploadingMedia.collectAsStateWithLifecycle()
    val postsState by viewModel.communityPostsState.collectAsStateWithLifecycle()
    val allPosts = (postsState as? UiState.Success<List<CommunityPost>>)?.data.orEmpty()
    val marketListings = remember(allPosts) {
        allPosts.filter { it.topic.equals("Market", ignoreCase = true) }
    }

    var query by remember { mutableStateOf("") }
    // 0 = Shop, 1 = Food, 2 = Travel, 3 = Local (Community Buy/Sell)
    var activeTab by remember { mutableIntStateOf(0) }
    var selectedCategory by remember { mutableStateOf("all") }
    var sortMode by remember { mutableStateOf(MarketSort.FEATURED) }
    var selectedProduct by remember { mutableStateOf<MarketProduct?>(null) }
    var showSellDialog by remember { mutableStateOf(false) }
    var deleteTarget by remember { mutableStateOf<CommunityPost?>(null) }
    var detectedLat by remember { mutableStateOf<Double?>(null) }
    var detectedLon by remember { mutableStateOf<Double?>(null) }
    var detectedPlace by remember { mutableStateOf<String?>(null) }
    var locationNote by remember { mutableStateOf<String?>(null) }
    var selectedCountry by remember {
        mutableStateOf(CountryMarketCatalog.countryFor(CountryMarketCatalog.getSelectedCountryCode(context)))
    }
    var showCountrySheet by remember { mutableStateOf(false) }
    var countrySearch by remember { mutableStateOf("") }
    val countryConfig = remember(selectedCountry.code) { CountryMarketCatalog.forCountry(selectedCountry.code) }
    val myUid = viewModel.signedInUid.orEmpty()

    @SuppressLint("MissingPermission")
    val fetchGpsLocation = {
        runCatching {
            val lm = context.getSystemService(Context.LOCATION_SERVICE) as LocationManager
            val providers = listOf(LocationManager.GPS_PROVIDER, LocationManager.NETWORK_PROVIDER, LocationManager.PASSIVE_PROVIDER)
            val best = providers.mapNotNull { p -> runCatching { lm.getLastKnownLocation(p) }.getOrNull() }
                .maxByOrNull { it.time }
            if (best != null) {
                detectedLat = best.latitude
                detectedLon = best.longitude
                val addr = runCatching {
                    @Suppress("DEPRECATION")
                    Geocoder(context, Locale.getDefault()).getFromLocation(best.latitude, best.longitude, 1)?.firstOrNull()
                }.getOrNull()
                detectedPlace = listOfNotNull(addr?.subLocality, addr?.locality, addr?.countryName)
                    .distinct()
                    .joinToString(", ")
                    .ifBlank { String.format(Locale.US, "%.4f, %.4f", best.latitude, best.longitude) }
                locationNote = null
            } else {
                locationNote = "Turn on device GPS to auto-detect your pickup spot."
            }
        }.onFailure {
            locationNote = "Could not read GPS location."
        }
    }

    val gpsPermLauncher = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { result ->
        val ok = result[Manifest.permission.ACCESS_FINE_LOCATION] == true || result[Manifest.permission.ACCESS_COARSE_LOCATION] == true
        if (ok) fetchGpsLocation() else locationNote = "Location permission needed to detect pickup spot."
    }

    LaunchedEffect(Unit) {
        if (productsState is UiState.Idle) {
            viewModel.searchMarketProducts("", shuffleRefresh = true, categoryFilter = "all")
        }
    }

    fun openUrl(url: String) {
        runCatching {
            context.startActivity(Intent(Intent.ACTION_VIEW, Uri.parse(url)))
        }
    }

    fun inspectProduct(product: MarketProduct) {
        selectedProduct = product
        viewModel.loadMarketComparisons(product.category, product.id)
    }

    fun runMarketSearch() {
        when (activeTab) {
            0 -> viewModel.searchMarketProducts(query, shuffleRefresh = false, categoryFilter = selectedCategory)
            1 -> viewModel.searchMarketProducts(query, shuffleRefresh = false, categoryFilter = "food")
            else -> Unit
        }
    }

    val isRefreshing = (activeTab == 0 || activeTab == 1) && productsState is UiState.Loading

    Column(
        modifier = Modifier
            .fillMaxSize()
            .background(MaterialTheme.colorScheme.background),
    ) {
        // 1. Clean Compact Header
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(horizontal = 16.dp, vertical = 10.dp),
            verticalArrangement = Arrangement.spacedBy(10.dp),
        ) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = strings.marketTitle,
                        style = MaterialTheme.typography.headlineMedium,
                        fontWeight = FontWeight.Bold,
                        color = MaterialTheme.colorScheme.onBackground,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                    Text(
                        text = "${selectedCountry.flag} ${selectedCountry.name}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }

                // Country Picker Pill
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                    border = everniaCardBorder(1.dp),
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable {
                            countrySearch = ""
                            showCountrySheet = true
                        }
                        .testTag("market_country_picker"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Text(selectedCountry.flag, style = MaterialTheme.typography.titleMedium)
                        Text(selectedCountry.code, style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold)
                        Icon(Icons.Filled.ArrowDropDown, contentDescription = "Select country", modifier = Modifier.size(18.dp))
                    }
                }

                // Compact Sell Button
                Surface(
                    shape = RoundedCornerShape(24.dp),
                    color = MaterialTheme.colorScheme.primary,
                    modifier = Modifier
                        .heightIn(min = 48.dp)
                        .clickable { showSellDialog = true }
                        .testTag("market_sell_button"),
                ) {
                    Row(
                        modifier = Modifier.padding(horizontal = 14.dp, vertical = 10.dp),
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(4.dp),
                    ) {
                        Icon(Icons.Filled.Add, contentDescription = null, tint = MaterialTheme.colorScheme.onPrimary, modifier = Modifier.size(18.dp))
                        Text("Sell", style = MaterialTheme.typography.labelLarge, fontWeight = FontWeight.Bold, color = MaterialTheme.colorScheme.onPrimary)
                    }
                }
            }

            // 2. Single Clean Search Bar (hidden on Travel tab)
            if (activeTab != 2) {
                val placeholderText = when (activeTab) {
                    1 -> "Search food & dishes…"
                    3 -> "Search local listings…"
                    else -> "Search products & stores…"
                }
                OutlinedTextField(
                    value = query,
                    onValueChange = { query = it },
                    placeholder = { Text(placeholderText, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    trailingIcon = {
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            if (query.isNotBlank()) {
                                IconButton(onClick = {
                                    query = ""
                                    if (activeTab == 0) {
                                        viewModel.searchMarketProducts("", shuffleRefresh = true, categoryFilter = selectedCategory)
                                    } else if (activeTab == 1) {
                                        viewModel.searchMarketProducts("", shuffleRefresh = true, categoryFilter = "food")
                                    }
                                }) {
                                    Icon(Icons.Filled.Close, contentDescription = "Clear search", modifier = Modifier.size(18.dp))
                                }
                            }
                            IconButton(
                                onClick = { runMarketSearch() },
                                modifier = Modifier.testTag("market_search_button"),
                            ) {
                                Icon(Icons.AutoMirrored.Filled.ArrowForward, contentDescription = strings.searchButton, tint = MaterialTheme.colorScheme.primary)
                            }
                        }
                    },
                    singleLine = true,
                    shape = RoundedCornerShape(28.dp),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
                    keyboardActions = KeyboardActions(onSearch = { runMarketSearch() }),
                    modifier = Modifier.fillMaxWidth().testTag("market_search_input"),
                )
            }
        }

        // 3. Clean 4-Tab Navigation Row
        PrimaryTabRow(selectedTabIndex = activeTab) {
            Tab(
                selected = activeTab == 0,
                onClick = {
                    activeTab = 0
                    viewModel.searchMarketProducts(query, shuffleRefresh = false, categoryFilter = selectedCategory)
                },
                text = { Text("Shop", maxLines = 1) },
                icon = { Icon(Icons.Filled.Storefront, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("market_tab_products"),
            )
            Tab(
                selected = activeTab == 1,
                onClick = {
                    activeTab = 1
                    viewModel.searchMarketProducts(query, shuffleRefresh = false, categoryFilter = "food")
                },
                text = { Text("Food", maxLines = 1) },
                icon = { Icon(Icons.Filled.Restaurant, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("market_tab_food"),
            )
            Tab(
                selected = activeTab == 2,
                onClick = { activeTab = 2 },
                text = { Text("Travel", maxLines = 1) },
                icon = { Icon(Icons.Filled.Flight, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("market_tab_travel"),
            )
            Tab(
                selected = activeTab == 3,
                onClick = { activeTab = 3 },
                text = { Text("Local", maxLines = 1) },
                icon = { Icon(Icons.Filled.Inventory2, contentDescription = null, modifier = Modifier.size(18.dp)) },
                modifier = Modifier.testTag("market_tab_community"),
            )
        }

        // 4. Spacious Tab Content (One calm screen at a time)
        PullToRefreshBox(
            isRefreshing = isRefreshing,
            onRefresh = {
                val cat = if (activeTab == 1) "food" else selectedCategory
                viewModel.searchMarketProducts(query, shuffleRefresh = true, categoryFilter = cat)
            },
            modifier = Modifier.weight(1f).fillMaxWidth(),
        ) {
            LazyColumn(
                modifier = Modifier.fillMaxSize(),
                contentPadding = PaddingValues(16.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                when (activeTab) {
                    // ==================== SHOP TAB ====================
                    0 -> {
                        // Category Chips
                        item {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                SHOP_CATEGORIES.forEach { (catKey, catLabel) ->
                                    FilterChip(
                                        selected = selectedCategory == catKey,
                                        onClick = {
                                            selectedCategory = catKey
                                            viewModel.searchMarketProducts(query, shuffleRefresh = false, categoryFilter = catKey)
                                        },
                                        label = { Text(catLabel, maxLines = 1) },
                                        modifier = Modifier.testTag("market_cat_$catKey"),
                                    )
                                }
                            }
                        }

                        // Country Shopping Stores
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Stores in ${selectedCountry.name}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    countryConfig.shoppingStores.forEach { store ->
                                        AssistChip(
                                            onClick = { openUrl(store.searchUrl(query)) },
                                            label = { Text(store.name, maxLines = 1) },
                                            trailingIcon = { Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                        )
                                    }
                                }
                            }
                        }

                        // Sort + Refresh Header
                        item {
                            Row(
                                modifier = Modifier.fillMaxWidth(),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.SpaceBetween,
                            ) {
                                Row(
                                    modifier = Modifier.weight(1f).horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                                ) {
                                    MarketSort.entries.forEach { mode ->
                                        FilterChip(
                                            selected = sortMode == mode,
                                            onClick = { sortMode = mode },
                                            label = { Text(mode.label, maxLines = 1) },
                                        )
                                    }
                                }
                                IconButton(
                                    onClick = { viewModel.searchMarketProducts(query, shuffleRefresh = true, categoryFilter = selectedCategory) },
                                    modifier = Modifier.testTag("market_refresh_button"),
                                ) {
                                    Icon(Icons.Filled.Refresh, contentDescription = "Refresh items")
                                }
                            }
                        }

                        // Clean Product Cards
                        when (val s = productsState) {
                            is UiState.Loading -> item {
                                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                            is UiState.Error -> item {
                                Surface(
                                    shape = MaterialTheme.shapes.large,
                                    color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.45f),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Text(s.message, color = MaterialTheme.colorScheme.onErrorContainer, style = MaterialTheme.typography.bodyMedium)
                                        OutlinedButton(onClick = { viewModel.searchMarketProducts(query, shuffleRefresh = true, categoryFilter = selectedCategory) }) {
                                            Text("Try Again")
                                        }
                                    }
                                }
                            }
                            is UiState.Success<List<MarketProduct>> -> {
                                val sorted = when (sortMode) {
                                    MarketSort.FEATURED -> s.data
                                    MarketSort.LOW_TO_HIGH -> s.data.sortedBy { it.priceUsd }
                                    MarketSort.HIGH_TO_LOW -> s.data.sortedByDescending { it.priceUsd }
                                    MarketSort.TOP_RATED -> s.data.sortedByDescending { it.rating }
                                }
                                if (sorted.isEmpty()) {
                                    item {
                                        EmptyMarketCard("No items found for \"$query\". Tap any store above to search live websites.")
                                    }
                                } else {
                                    items(sorted, key = { it.id }) { p ->
                                        CleanProductCard(product = p, onTap = { inspectProduct(p) })
                                    }
                                }
                            }
                            else -> Unit
                        }
                    }

                    // ==================== FOOD TAB ====================
                    1 -> {
                        item {
                            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                                Text(
                                    text = "Food Delivery • ${selectedCountry.name}",
                                    style = MaterialTheme.typography.titleSmall,
                                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                                )
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    countryConfig.foodDeliveryStores.forEach { store ->
                                        AssistChip(
                                            onClick = { openUrl(store.searchUrl(query)) },
                                            label = { Text(store.name, maxLines = 1) },
                                            leadingIcon = { Icon(Icons.Filled.Restaurant, contentDescription = null, modifier = Modifier.size(14.dp)) },
                                        )
                                    }
                                }
                            }
                        }

                        item {
                            Row(
                                modifier = Modifier.horizontalScroll(rememberScrollState()),
                                horizontalArrangement = Arrangement.spacedBy(8.dp),
                            ) {
                                FOOD_TAGS.forEach { tag ->
                                    FilterChip(
                                        selected = query.equals(tag, ignoreCase = true),
                                        onClick = {
                                            query = tag
                                            viewModel.searchMarketProducts(tag, shuffleRefresh = false, categoryFilter = "food")
                                        },
                                        label = { Text(tag, maxLines = 1) },
                                    )
                                }
                            }
                        }

                        when (val s = productsState) {
                            is UiState.Loading -> item {
                                Box(Modifier.fillMaxWidth().padding(40.dp), contentAlignment = Alignment.Center) {
                                    CircularProgressIndicator()
                                }
                            }
                            is UiState.Error -> item {
                                EmptyMarketCard(s.message)
                            }
                            is UiState.Success<List<MarketProduct>> -> {
                                val dishes = s.data
                                if (dishes.isEmpty()) {
                                    item { EmptyMarketCard("No dishes found. Tap a delivery platform above to order live.") }
                                } else {
                                    items(dishes, key = { it.id }) { p ->
                                        CleanProductCard(product = p, onTap = { inspectProduct(p) })
                                    }
                                }
                            }
                            else -> Unit
                        }
                    }

                    // ==================== TRAVEL TAB ====================
                    2 -> {
                        // Flights Card
                        item {
                            TravelSectionCard(
                                icon = { Icon(Icons.Filled.Flight, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                title = "Flights",
                                subtitle = "Book domestic & international flights",
                            ) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    countryConfig.flightStores.forEach { store ->
                                        OutlinedButton(
                                            onClick = { openUrl(store.searchUrl(query)) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text(store.name, maxLines = 1)
                                            Spacer(Modifier.width(4.dp))
                                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }

                        // Bus & Rail Card
                        item {
                            TravelSectionCard(
                                icon = { Icon(Icons.Filled.DirectionsBus, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                title = "Bus & Rail Tickets",
                                subtitle = "Intercity bus & train booking in ${selectedCountry.name}",
                            ) {
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    countryConfig.busStores.forEach { store ->
                                        OutlinedButton(
                                            onClick = { openUrl(store.searchUrl(query)) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text(store.name, maxLines = 1)
                                            Spacer(Modifier.width(4.dp))
                                            Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                                        }
                                    }
                                }
                            }
                        }

                        // GPS Rides Card
                        item {
                            val gpsQuery = if (detectedLat != null && detectedLon != null) {
                                "${detectedLat},${detectedLon}"
                            } else {
                                URLEncoder.encode(detectedPlace ?: countryConfig.defaultCityHint, "UTF-8")
                            }
                            TravelSectionCard(
                                icon = { Icon(Icons.Filled.TwoWheeler, contentDescription = null, tint = MaterialTheme.colorScheme.primary) },
                                title = "Rides Nearby",
                                subtitle = detectedPlace?.let { "Pickup: $it" } ?: "Tap GPS to detect your pickup location",
                                trailingAction = {
                                    OutlinedButton(
                                        onClick = {
                                            val fine = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                            val coarse = ContextCompat.checkSelfPermission(context, Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED
                                            if (fine || coarse) {
                                                fetchGpsLocation()
                                            } else {
                                                gpsPermLauncher.launch(arrayOf(Manifest.permission.ACCESS_FINE_LOCATION, Manifest.permission.ACCESS_COARSE_LOCATION))
                                            }
                                        },
                                        modifier = Modifier.heightIn(min = 48.dp).testTag("market_gps_locate_button"),
                                    ) {
                                        Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("GPS")
                                    }
                                },
                            ) {
                                locationNote?.let {
                                    Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                                Row(
                                    modifier = Modifier.horizontalScroll(rememberScrollState()),
                                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                                ) {
                                    countryConfig.ridePlatforms.forEach { ride ->
                                        OutlinedButton(
                                            onClick = { openUrl(ride.searchUrl(query)) },
                                            modifier = Modifier.heightIn(min = 48.dp),
                                        ) {
                                            Text(ride.name, maxLines = 1)
                                        }
                                    }
                                    Button(
                                        onClick = { openUrl("https://www.google.com/maps/search/rides+and+food/@$gpsQuery,15z") },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Icon(Icons.Filled.MyLocation, contentDescription = null, modifier = Modifier.size(16.dp))
                                        Spacer(Modifier.width(4.dp))
                                        Text("Maps Nearby")
                                    }
                                }
                            }
                        }
                    }

                    // ==================== LOCAL (COMMUNITY BUY/SELL) TAB ====================
                    3 -> {
                        item {
                            Surface(
                                shape = MaterialTheme.shapes.large,
                                color = MaterialTheme.colorScheme.primaryContainer.copy(alpha = 0.65f),
                                modifier = Modifier.fillMaxWidth(),
                            ) {
                                Row(
                                    modifier = Modifier.padding(16.dp),
                                    verticalAlignment = Alignment.CenterVertically,
                                    horizontalArrangement = Arrangement.spacedBy(12.dp),
                                ) {
                                    Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                                        Text("Buy & Sell Locally", style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(
                                            if (isGuest) "Sign in with Google to post your own items."
                                            else "List phones, bikes, laptops or furniture with photos.",
                                            style = MaterialTheme.typography.bodySmall,
                                            color = MaterialTheme.colorScheme.onPrimaryContainer.copy(alpha = 0.85f),
                                        )
                                    }
                                    Button(
                                        onClick = { showSellDialog = true },
                                        modifier = Modifier.heightIn(min = 48.dp),
                                    ) {
                                        Text("Post Item")
                                    }
                                }
                            }
                        }

                        val filteredListings = marketListings.filter {
                            query.isBlank() || it.title.contains(query, ignoreCase = true) || it.body.contains(query, ignoreCase = true)
                        }
                        if (filteredListings.isEmpty()) {
                            item {
                                EmptyMarketCard(
                                    if (isGuest) "Sign in with Google to browse or post local listings."
                                    else "No local listings yet. Tap 'Post Item' above to sell something!"
                                )
                            }
                        } else {
                            items(filteredListings, key = { it.id }) { post ->
                                val isOwner = myUid.isNotBlank() && post.userId == myUid
                                Surface(
                                    shape = MaterialTheme.shapes.large,
                                    color = MaterialTheme.colorScheme.surfaceContainer,
                                    border = everniaCardBorder(1.dp),
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                                            EverniaAvatar(displayName = post.authorName.ifBlank { "Seller" }, photoUrl = "", size = 36.dp)
                                            Column(modifier = Modifier.weight(1f)) {
                                                Text(post.authorName.ifBlank { "Seller" }, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                                Text("LOCAL LISTING", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                            }
                                            if (isOwner) {
                                                IconButton(onClick = { deleteTarget = post }) {
                                                    Icon(Icons.Filled.Delete, contentDescription = "Delete listing", tint = MaterialTheme.colorScheme.error)
                                                }
                                            }
                                        }
                                        if (post.mediaUrl.isNotBlank()) {
                                            if (post.mediaType == "video") {
                                                Surface(
                                                    shape = RoundedCornerShape(12.dp),
                                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .heightIn(min = 56.dp)
                                                        .clickable { openUrl(post.mediaUrl) },
                                                ) {
                                                    Row(
                                                        modifier = Modifier.padding(14.dp),
                                                        verticalAlignment = Alignment.CenterVertically,
                                                        horizontalArrangement = Arrangement.spacedBy(10.dp),
                                                    ) {
                                                        Icon(Icons.Filled.PlayCircle, contentDescription = "Play video", tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(28.dp))
                                                        Text("Tap to watch product video", style = MaterialTheme.typography.labelLarge)
                                                    }
                                                }
                                            } else {
                                                AsyncImage(
                                                    model = post.mediaUrl,
                                                    contentDescription = post.title,
                                                    contentScale = ContentScale.Crop,
                                                    modifier = Modifier
                                                        .fillMaxWidth()
                                                        .height(180.dp)
                                                        .clip(RoundedCornerShape(12.dp)),
                                                )
                                            }
                                        }
                                        Text(post.title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                                        Text(post.body, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                    }
                                }
                            }
                        }
                    }
                }
            }
        }
    }

    // ==================== PRODUCT DETAIL & PRICE COMPARISON SHEET ====================
    selectedProduct?.let { product ->
        ModalBottomSheet(onDismissRequest = { selectedProduct = null }) {
            val compared = (compareState as? UiState.Success<List<MarketProduct>>)?.data.orEmpty()
            val fullComparison = remember(product, compared) {
                val combined = (listOf(product) + compared).distinctBy { it.id }
                if (product.isFoodItem) combined.sortedBy { it.prepTimeMinutes }
                else combined.sortedBy { it.priceUsd }
            }
            LazyColumn(
                modifier = Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                contentPadding = PaddingValues(bottom = 28.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                item {
                    val gallery = (listOf(product.thumbnailUrl) + product.images).filter { it.isNotBlank() }.distinct()
                    if (gallery.isNotEmpty()) {
                        Row(
                            modifier = Modifier.horizontalScroll(rememberScrollState()),
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            gallery.forEach { imgUrl ->
                                AsyncImage(
                                    model = imgUrl,
                                    contentDescription = product.title,
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier
                                        .size(width = 230.dp, height = 170.dp)
                                        .clip(RoundedCornerShape(14.dp))
                                        .background(MaterialTheme.colorScheme.surfaceContainerHigh),
                                )
                            }
                        }
                    }
                }
                item {
                    Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                        Text(
                            text = listOf(product.brand, product.category).filter { it.isNotBlank() }.joinToString(" • ").uppercase(Locale.US),
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.primary,
                        )
                        Text(product.title, style = MaterialTheme.typography.headlineSmall, fontWeight = FontWeight.Bold)
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                            if (product.isFoodItem) {
                                Surface(shape = RoundedCornerShape(6.dp), color = MaterialTheme.colorScheme.primaryContainer) {
                                    Text(
                                        text = "${product.cuisine.ifBlank { "Food" }} • ${product.prepTimeMinutes} min",
                                        style = MaterialTheme.typography.labelMedium,
                                        color = MaterialTheme.colorScheme.onPrimaryContainer,
                                        modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp),
                                    )
                                }
                                if (product.calories > 0) {
                                    Text("${product.calories} kcal", style = MaterialTheme.typography.labelMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                                }
                            } else {
                                Text(
                                    text = String.format(Locale.US, "$%.2f", product.priceUsd),
                                    style = MaterialTheme.typography.headlineSmall,
                                    color = MaterialTheme.colorScheme.primary,
                                    fontWeight = FontWeight.Bold,
                                )
                                Text(
                                    text = if (product.stock > 0) "In Stock" else "Out of Stock",
                                    style = MaterialTheme.typography.labelMedium,
                                    color = if (product.stock > 0) EverniaSuccess else MaterialTheme.colorScheme.error,
                                )
                            }
                        }
                        Text(product.description, style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant)
                    }
                }

                // Store links cleanly inside bottom sheet
                item {
                    val storesList = if (product.isFoodItem) countryConfig.foodDeliveryStores else countryConfig.shoppingStores
                    Text(
                        text = if (product.isFoodItem) "Order in ${selectedCountry.name}" else "Compare Live in ${selectedCountry.name}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    Spacer(Modifier.height(6.dp))
                    Row(
                        modifier = Modifier.horizontalScroll(rememberScrollState()),
                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        storesList.forEach { store ->
                            OutlinedButton(
                                onClick = { openUrl(store.searchUrl(product.title)) },
                                modifier = Modifier.heightIn(min = 48.dp),
                            ) {
                                Text(store.name)
                                Spacer(Modifier.width(4.dp))
                                Icon(Icons.AutoMirrored.Filled.OpenInNew, contentDescription = null, modifier = Modifier.size(14.dp))
                            }
                        }
                    }
                }

                item {
                    Text(
                        text = if (product.isFoodItem) "Similar Dishes (Fastest First)" else "Price Range (Cheapest → Highest)",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.Bold,
                    )
                    if (compareState is UiState.Loading) {
                        Box(Modifier.fillMaxWidth().padding(16.dp), contentAlignment = Alignment.Center) {
                            CircularProgressIndicator(modifier = Modifier.size(28.dp))
                        }
                    }
                }

                items(fullComparison, key = { "cmp_${it.id}" }) { item ->
                    val isCurrent = item.id == product.id
                    val isFirst = item.id == fullComparison.firstOrNull()?.id
                    val isLast = fullComparison.size > 1 && item.id == fullComparison.lastOrNull()?.id
                    Surface(
                        shape = MaterialTheme.shapes.medium,
                        color = if (isCurrent) MaterialTheme.colorScheme.primaryContainer else MaterialTheme.colorScheme.surfaceContainer,
                        border = everniaCardBorder(if (isCurrent) 1.5.dp else 1.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { if (!isCurrent) inspectProduct(item) },
                    ) {
                        Row(
                            modifier = Modifier.padding(10.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(10.dp),
                        ) {
                            AsyncImage(
                                model = item.thumbnailUrl,
                                contentDescription = item.title,
                                contentScale = ContentScale.Crop,
                                modifier = Modifier.size(48.dp).clip(RoundedCornerShape(8.dp)),
                            )
                            Column(modifier = Modifier.weight(1f)) {
                                Text(item.title, style = MaterialTheme.typography.titleSmall, maxLines = 1, overflow = TextOverflow.Ellipsis)
                                Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
                                    if (isFirst) {
                                        Text(
                                            if (item.isFoodItem) "FASTEST" else "CHEAPEST",
                                            style = MaterialTheme.typography.labelSmall,
                                            fontWeight = FontWeight.Bold,
                                            color = EverniaSuccess,
                                        )
                                    } else if (isLast) {
                                        Text(
                                            if (item.isFoodItem) "LONGER" else "HIGHEST",
                                            style = MaterialTheme.typography.labelSmall,
                                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                                        )
                                    }
                                    if (isCurrent) {
                                        Text("• Selected", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.primary)
                                    }
                                }
                            }
                            Text(
                                text = if (item.isFoodItem) "${item.prepTimeMinutes} min" else String.format(Locale.US, "$%.2f", item.priceUsd),
                                style = MaterialTheme.typography.titleMedium,
                                fontWeight = FontWeight.Bold,
                                color = if (isFirst) EverniaSuccess else MaterialTheme.colorScheme.primary,
                            )
                        }
                    }
                }
            }
        }
    }

    // ==================== SELL ITEM DIALOG ====================
    if (showSellDialog) {
        var title by remember { mutableStateOf("") }
        var price by remember { mutableStateOf("") }
        var condition by remember { mutableStateOf("Used - Good") }
        var details by remember { mutableStateOf("") }
        var contact by remember { mutableStateOf("") }
        var mediaUri by remember { mutableStateOf<Uri?>(null) }
        var sellError by remember { mutableStateOf<String?>(null) }

        val mediaPicker = rememberLauncherForActivityResult(
            contract = ActivityResultContracts.PickVisualMedia(),
        ) { uri ->
            mediaUri = uri
            sellError = null
        }

        val isSelectedVideo = remember(mediaUri) {
            mediaUri?.let { context.contentResolver.getType(it)?.startsWith("video/") == true } == true
        }

        AlertDialog(
            onDismissRequest = { if (!isUploading) showSellDialog = false },
            title = { Text(strings.postForSale) },
            text = {
                if (isGuest) {
                    Text(strings.guestModeBanner, style = MaterialTheme.typography.bodyMedium)
                } else {
                    Column(
                        modifier = Modifier.verticalScroll(rememberScrollState()),
                        verticalArrangement = Arrangement.spacedBy(8.dp),
                    ) {
                        OutlinedTextField(title, { title = it.take(100); sellError = null }, label = { Text("Item Name") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(price, { price = it.take(30) }, label = { Text("Price (e.g., ${countryConfig.currencyHint})") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        Row(modifier = Modifier.horizontalScroll(rememberScrollState()), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            listOf("New", "Used - Like New", "Used - Good").forEach { c ->
                                FilterChip(selected = condition == c, onClick = { condition = c }, label = { Text(c) })
                            }
                        }
                        OutlinedTextField(details, { details = it.take(800); sellError = null }, label = { Text("Description & Specs") }, minLines = 2, modifier = Modifier.fillMaxWidth())
                        OutlinedTextField(contact, { contact = it.take(100) }, label = { Text("Contact / Location (${selectedCountry.name})") }, singleLine = true, modifier = Modifier.fillMaxWidth())
                        OutlinedButton(
                            onClick = { mediaPicker.launch(PickVisualMediaRequest(ActivityResultContracts.PickVisualMedia.ImageAndVideo)) },
                            enabled = !isUploading,
                            modifier = Modifier.fillMaxWidth().heightIn(min = 48.dp),
                        ) {
                            Icon(Icons.Filled.PhotoLibrary, contentDescription = null, modifier = Modifier.size(16.dp))
                            Spacer(Modifier.width(6.dp))
                            Text(if (mediaUri == null) "Attach Photo / Video" else "Change Media")
                        }
                        mediaUri?.let { uri ->
                            if (isSelectedVideo) {
                                Surface(
                                    shape = RoundedCornerShape(8.dp),
                                    color = MaterialTheme.colorScheme.surfaceContainerHigh,
                                    modifier = Modifier.fillMaxWidth(),
                                ) {
                                    Row(
                                        modifier = Modifier.padding(12.dp),
                                        verticalAlignment = Alignment.CenterVertically,
                                        horizontalArrangement = Arrangement.spacedBy(8.dp),
                                    ) {
                                        Icon(Icons.Filled.PlayCircle, contentDescription = "Video selected", tint = MaterialTheme.colorScheme.primary)
                                        Text("Video attached", style = MaterialTheme.typography.bodySmall)
                                    }
                                }
                            } else {
                                AsyncImage(
                                    model = uri,
                                    contentDescription = "Listing media preview",
                                    contentScale = ContentScale.Crop,
                                    modifier = Modifier.fillMaxWidth().height(90.dp).clip(RoundedCornerShape(8.dp)),
                                )
                            }
                        }
                        if (isUploading) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                CircularProgressIndicator(modifier = Modifier.size(18.dp))
                                Text("Uploading media…", style = MaterialTheme.typography.labelSmall)
                            }
                        }
                        sellError?.let { err ->
                            Text(err, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                        }
                    }
                }
            },
            confirmButton = {
                if (!isGuest) {
                    Button(
                        onClick = {
                            sellError = null
                            val formattedBody = buildString {
                                appendLine("Country: ${selectedCountry.name}")
                                if (price.isNotBlank()) appendLine("Price: $price")
                                appendLine("Condition: $condition")
                                if (contact.isNotBlank()) appendLine("Contact: $contact")
                                appendLine()
                                append(details.trim())
                            }
                            viewModel.createCommunityPostWithMedia(
                                context = context,
                                topic = "Market",
                                title = title.trim(),
                                body = formattedBody.trim(),
                                mediaUri = mediaUri,
                                onDone = { ok, err ->
                                    if (ok) {
                                        activeTab = 3
                                        showSellDialog = false
                                    } else {
                                        sellError = err ?: "Could not publish listing."
                                    }
                                },
                            )
                        },
                        enabled = !isUploading && title.isNotBlank() && details.isNotBlank(),
                    ) { Text(if (isUploading) "Uploading…" else "Post Listing") }
                }
            },
            dismissButton = {
                TextButton(onClick = { if (!isUploading) showSellDialog = false }) { Text("Close") }
            },
        )
    }

    // ==================== COUNTRY PICKER SHEET ====================
    if (showCountrySheet) {
        val matchingCountries = remember(countrySearch) {
            val q = countrySearch.trim()
            if (q.isBlank()) WorldCountries.all
            else WorldCountries.all.filter {
                it.name.contains(q, ignoreCase = true) || it.code.contains(q, ignoreCase = true)
            }
        }
        ModalBottomSheet(onDismissRequest = { showCountrySheet = false }) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Text("Select Country", style = MaterialTheme.typography.titleLarge, fontWeight = FontWeight.Bold)
                OutlinedTextField(
                    value = countrySearch,
                    onValueChange = { countrySearch = it },
                    leadingIcon = { Icon(Icons.Filled.Search, contentDescription = null) },
                    label = { Text("Search country…") },
                    singleLine = true,
                    shape = RoundedCornerShape(24.dp),
                    modifier = Modifier.fillMaxWidth().testTag("market_country_search"),
                )
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().height(420.dp),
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
                                    CountryMarketCatalog.setSelectedCountryCode(context, country.code)
                                    showCountrySheet = false
                                }
                                .testTag("market_country_item_${country.code}"),
                        ) {
                            Row(
                                modifier = Modifier.padding(horizontal = 14.dp, vertical = 12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp),
                            ) {
                                Text(country.flag, style = MaterialTheme.typography.headlineSmall)
                                Column(modifier = Modifier.weight(1f)) {
                                    Text(country.name, style = MaterialTheme.typography.titleSmall, fontWeight = FontWeight.SemiBold)
                                    Text(country.code, style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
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

    deleteTarget?.let { target ->
        AlertDialog(
            onDismissRequest = { deleteTarget = null },
            title = { Text("Remove Listing?") },
            text = { Text("Delete \"${target.title}\" from the marketplace?") },
            confirmButton = {
                Button(onClick = {
                    viewModel.deleteCommunityPost(target.id)
                    deleteTarget = null
                }) { Text("Delete") }
            },
            dismissButton = { TextButton(onClick = { deleteTarget = null }) { Text("Cancel") } },
        )
    }
}

@Composable
private fun CleanProductCard(
    product: MarketProduct,
    onTap: () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = everniaCardBorder(1.dp),
        modifier = Modifier
            .fillMaxWidth()
            .clickable { onTap() },
    ) {
        Row(
            modifier = Modifier.padding(12.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            AsyncImage(
                model = product.thumbnailUrl,
                contentDescription = product.title,
                contentScale = ContentScale.Crop,
                modifier = Modifier
                    .size(86.dp)
                    .clip(RoundedCornerShape(14.dp))
                    .background(MaterialTheme.colorScheme.surfaceContainerHigh),
            )
            Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Text(
                    text = listOf(product.brand, product.category).filter { it.isNotBlank() }.joinToString(" • ").uppercase(Locale.US),
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    text = product.title,
                    style = MaterialTheme.typography.titleMedium,
                    fontWeight = FontWeight.Bold,
                    maxLines = 2,
                    overflow = TextOverflow.Ellipsis,
                )
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween,
                ) {
                    if (product.isFoodItem) {
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            Icon(Icons.Filled.Schedule, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            Text(
                                text = "${product.prepTimeMinutes} min",
                                style = MaterialTheme.typography.labelLarge,
                                fontWeight = FontWeight.Bold,
                                color = MaterialTheme.colorScheme.primary,
                            )
                            if (product.calories > 0) {
                                Text("• ${product.calories} kcal", style = MaterialTheme.typography.labelSmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
                            }
                        }
                    } else {
                        Text(
                            text = String.format(Locale.US, "$%.2f", product.priceUsd),
                            style = MaterialTheme.typography.titleMedium,
                            color = MaterialTheme.colorScheme.primary,
                            fontWeight = FontWeight.Bold,
                        )
                    }
                    Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        if (product.rating > 0) {
                            Icon(Icons.Filled.Star, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(14.dp))
                            Text(String.format(Locale.US, "%.1f", product.rating), style = MaterialTheme.typography.labelMedium)
                        }
                        Icon(
                            Icons.AutoMirrored.Filled.ArrowForward,
                            contentDescription = "Open details",
                            tint = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.size(16.dp),
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun TravelSectionCard(
    icon: @Composable () -> Unit,
    title: String,
    subtitle: String,
    trailingAction: (@Composable () -> Unit)? = null,
    content: @Composable () -> Unit,
) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        border = everniaCardBorder(1.dp),
        modifier = Modifier.fillMaxWidth(),
    ) {
        Column(modifier = Modifier.padding(16.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(12.dp),
            ) {
                Surface(
                    shape = RoundedCornerShape(12.dp),
                    color = MaterialTheme.colorScheme.primaryContainer,
                    modifier = Modifier.size(44.dp),
                ) {
                    Box(contentAlignment = Alignment.Center) { icon() }
                }
                Column(modifier = Modifier.weight(1f)) {
                    Text(title, style = MaterialTheme.typography.titleMedium, fontWeight = FontWeight.Bold)
                    Text(
                        text = subtitle,
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis,
                    )
                }
                if (trailingAction != null) trailingAction()
            }
            content()
        }
    }
}

@Composable
private fun EmptyMarketCard(message: String) {
    Surface(
        shape = MaterialTheme.shapes.large,
        color = MaterialTheme.colorScheme.surfaceContainer,
        modifier = Modifier.fillMaxWidth(),
    ) {
        Text(
            text = message,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            modifier = Modifier.padding(20.dp),
        )
    }
}
