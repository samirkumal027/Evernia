package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

object NetworkServices {
    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .build()

    private val peggedFallback: Map<String, Pair<String, Double>> = mapOf(
        "GGP" to ("GBP" to 1.0),
        "IMP" to ("GBP" to 1.0),
        "JEP" to ("GBP" to 1.0),
        "FKP" to ("GBP" to 1.0),
        "GIP" to ("GBP" to 1.0),
        "SHP" to ("GBP" to 1.0),
        "FOK" to ("DKK" to 1.0),
        "KID" to ("AUD" to 1.0),
        "TVD" to ("AUD" to 1.0),
        "CKD" to ("NZD" to 1.0),
        "XCG" to ("ANG" to 1.0),
    )

    // Live exchange rates supporting all world currencies including NPR and pegged territories
    suspend fun convertCurrency(amount: Double, from: String, to: String): Result<Pair<Double, String>> =
        withContext(Dispatchers.IO) {
            try {
                val f = from.uppercase().trim()
                val t = to.uppercase().trim()
                if (f == t) {
                    return@withContext Result.success(amount to "1 $f = 1 $t")
                }
                val fromPeg = peggedFallback[f]
                val apiFrom = fromPeg?.first ?: f
                val fromFactor = fromPeg?.second ?: 1.0

                val url = "https://open.er-api.com/v6/latest/${URLEncoder.encode(apiFrom, "UTF-8")}"
                val req = Request.Builder().url(url).build()
                client.newCall(req).execute().use { res ->
                    if (!res.isSuccessful) {
                        return@withContext Result.failure(Exception("Unable to load exchange rates right now. Please try again."))
                    }
                    val body = res.body?.string().orEmpty()
                    val json = JSONObject(body)
                    if (json.optString("result") != "success") {
                        return@withContext Result.failure(Exception("Exchange rate unavailable for $f → $t."))
                    }
                    val rates = json.getJSONObject("rates")
                    val (apiTo, toFactor, note) = when {
                        rates.has(t) -> Triple(t, 1.0, if (fromPeg != null) " (pegged to $apiFrom)" else "")
                        peggedFallback.containsKey(t) && rates.has(peggedFallback.getValue(t).first) -> {
                            val p = peggedFallback.getValue(t)
                            Triple(p.first, p.second, " (pegged to ${p.first})")
                        }
                        t == "SLE" && rates.has("SLL") -> Triple("SLL", 0.001, " (redenominated)")
                        else -> return@withContext Result.failure(Exception("Live market rate currently unavailable for $t."))
                    }
                    val rate = (rates.getDouble(apiTo) * toFactor) / fromFactor
                    val converted = amount * rate
                    val updated = json.optString("time_last_update_utc", "").take(16)
                    val rateStr = "1 $f = %.4f $t$note${if (updated.isNotBlank()) " • $updated" else ""}".format(rate)
                    Result.success(converted to rateStr)
                }
            } catch (e: Exception) {
                Result.failure(Exception("No internet connection or rate service unavailable."))
            }
        }

    // Live weather forecast by city search
    suspend fun fetchWeather(cityQuery: String): Result<WeatherData> = withContext(Dispatchers.IO) {
        try {
            val encoded = URLEncoder.encode(cityQuery.trim(), "UTF-8")
            val geoUrl = "https://geocoding-api.open-meteo.com/v1/search?name=$encoded&count=1&language=en&format=json"
            val geoJson = client.newCall(Request.Builder().url(geoUrl).build()).execute().use { res ->
                if (!res.isSuccessful) return@withContext Result.failure(Exception("Location search unavailable right now."))
                JSONObject(res.body?.string().orEmpty())
            }
            val results = geoJson.optJSONArray("results")
                ?: return@withContext Result.failure(Exception("No matching city found for \"$cityQuery\"."))
            val first = results.getJSONObject(0)
            val lat = first.getDouble("latitude")
            val lon = first.getDouble("longitude")
            val cityName = listOfNotNull(
                first.optString("name").takeIf { it.isNotBlank() },
                first.optString("admin1").takeIf { it.isNotBlank() && it != first.optString("name") },
                first.optString("country").takeIf { it.isNotBlank() },
            ).joinToString(", ")

            fetchWeatherByCoordsInternal(lat, lon, cityName)
        } catch (e: Exception) {
            Result.failure(Exception("Unable to fetch weather. Check your internet connection."))
        }
    }

    // Live weather forecast directly from device GPS coordinates
    suspend fun fetchWeatherByCoords(lat: Double, lon: Double, cityLabel: String? = null): Result<WeatherData> =
        withContext(Dispatchers.IO) {
            try {
                val resolvedName = cityLabel?.takeIf { it.isNotBlank() } ?: "%.3f, %.3f".format(lat, lon)
                fetchWeatherByCoordsInternal(lat, lon, resolvedName)
            } catch (e: Exception) {
                Result.failure(Exception("Unable to fetch weather for your location."))
            }
        }

    private fun fetchWeatherByCoordsInternal(lat: Double, lon: Double, cityName: String): Result<WeatherData> {
        val weatherUrl = "https://api.open-meteo.com/v1/forecast?latitude=$lat&longitude=$lon" +
            "&current=temperature_2m,relative_humidity_2m,apparent_temperature,precipitation,weather_code,surface_pressure,wind_speed_10m" +
            "&daily=temperature_2m_max,temperature_2m_min,uv_index_max,sunrise,sunset" +
            "&forecast_days=7&timezone=auto"
        val wJson = client.newCall(Request.Builder().url(weatherUrl).build()).execute().use { res ->
            if (!res.isSuccessful) return Result.failure(Exception("Weather forecast unavailable right now."))
            JSONObject(res.body?.string().orEmpty())
        }
        val current = wJson.getJSONObject("current")
        val daily = wJson.getJSONObject("daily")
        val highsArr = daily.getJSONArray("temperature_2m_max")
        val lowsArr = daily.getJSONArray("temperature_2m_min")
        val daysArr = daily.getJSONArray("time")
        val uvArr = daily.optJSONArray("uv_index_max")
        val sunriseArr = daily.optJSONArray("sunrise")
        val sunsetArr = daily.optJSONArray("sunset")

        val sunriseStr = sunriseArr?.optString(0)?.substringAfter("T").orEmpty().take(5)
        val sunsetStr = sunsetArr?.optString(0)?.substringAfter("T").orEmpty().take(5)
        val uvMax = uvArr?.optDouble(0, 0.0) ?: 0.0

        return Result.success(
            WeatherData(
                city = cityName,
                temperatureC = current.getDouble("temperature_2m"),
                feelsLikeC = current.getDouble("apparent_temperature"),
                humidity = current.getInt("relative_humidity_2m"),
                windKmh = current.getDouble("wind_speed_10m"),
                conditionLabel = wmoCodeLabel(current.optInt("weather_code", 0)),
                dailyHighs = (0 until highsArr.length()).map { highsArr.getDouble(it) },
                dailyLows = (0 until lowsArr.length()).map { lowsArr.getDouble(it) },
                dailyDays = (0 until daysArr.length()).map { daysArr.getString(it).takeLast(5) },
                pressureHpa = current.optDouble("surface_pressure", 0.0).toInt(),
                precipitationMm = current.optDouble("precipitation", 0.0),
                uvIndexMax = uvMax,
                sunrise = sunriseStr,
                sunset = sunsetStr,
                latitude = lat,
                longitude = lon,
            )
        )
    }

    private val dynamicMarketCategories = listOf(
        "smartphones", "laptops", "tablets", "mobile-accessories",
        "mens-watches", "womens-watches", "sports-accessories",
        "home-decoration", "kitchen-accessories", "sunglasses",
        "fragrances", "beauty", "groceries", "furniture",
    )
    private var marketCycleIndex = 0

    // Dynamic live product & food discovery returning photos, prices/stock (for products) or cuisine/prep time/calories (for food dishes)
    suspend fun searchEcommerceProducts(
        query: String,
        shuffleRefresh: Boolean = false,
        categoryFilter: String = "all",
    ): Result<List<MarketProduct>> = withContext(Dispatchers.IO) {
        try {
            val clean = query.trim()
            val cat = categoryFilter.lowercase().trim()
            val resultList: List<MarketProduct> = when (cat) {
                "food" -> {
                    val raw = fetchFoodRecipes(clean)
                    if (shuffleRefresh || clean.isBlank()) raw.shuffled() else raw
                }
                "groceries" -> {
                    val raw = if (clean.isBlank()) {
                        fetchProductsList("https://dummyjson.com/products/category/groceries?limit=30")
                    } else {
                        fetchProductsList("https://dummyjson.com/products/search?q=${URLEncoder.encode(clean, "UTF-8")}&limit=30")
                    }
                    if (shuffleRefresh || clean.isBlank()) raw.shuffled() else raw
                }
                "electronics" -> {
                    val raw = if (clean.isBlank()) {
                        fetchProductsList("https://dummyjson.com/products/category/smartphones?limit=15") +
                            fetchProductsList("https://dummyjson.com/products/category/laptops?limit=15")
                    } else {
                        fetchProductsList("https://dummyjson.com/products/search?q=${URLEncoder.encode(clean, "UTF-8")}&limit=30")
                    }
                    if (shuffleRefresh || clean.isBlank()) raw.shuffled() else raw
                }
                "fashion" -> {
                    val raw = if (clean.isBlank()) {
                        fetchProductsList("https://dummyjson.com/products/category/mens-shoes?limit=10") +
                            fetchProductsList("https://dummyjson.com/products/category/womens-dresses?limit=10") +
                            fetchProductsList("https://dummyjson.com/products/category/mens-watches?limit=10")
                    } else {
                        fetchProductsList("https://dummyjson.com/products/search?q=${URLEncoder.encode(clean, "UTF-8")}&limit=30")
                    }
                    if (shuffleRefresh || clean.isBlank()) raw.shuffled() else raw
                }
                "home" -> {
                    val raw = if (clean.isBlank()) {
                        fetchProductsList("https://dummyjson.com/products/category/kitchen-accessories?limit=15") +
                            fetchProductsList("https://dummyjson.com/products/category/home-decoration?limit=15")
                    } else {
                        fetchProductsList("https://dummyjson.com/products/search?q=${URLEncoder.encode(clean, "UTF-8")}&limit=30")
                    }
                    if (shuffleRefresh || clean.isBlank()) raw.shuffled() else raw
                }
                else -> {
                    if (clean.isBlank()) {
                        if (shuffleRefresh) {
                            marketCycleIndex = (marketCycleIndex + 1) % dynamicMarketCategories.size
                        }
                        val pickCat = dynamicMarketCategories[marketCycleIndex]
                        val prodUrl = "https://dummyjson.com/products/category/${URLEncoder.encode(pickCat, "UTF-8")}?limit=12"
                        val groceries = runCatching { fetchProductsList("https://dummyjson.com/products/category/groceries?limit=8") }.getOrDefault(emptyList())
                        val foods = runCatching { fetchFoodRecipes("").shuffled().take(10) }.getOrDefault(emptyList())
                        val prods = runCatching { fetchProductsList(prodUrl) }.getOrDefault(emptyList())
                        (foods + groceries + prods).distinctBy { it.id }.shuffled()
                    } else {
                        val prods = runCatching {
                            fetchProductsList("https://dummyjson.com/products/search?q=${URLEncoder.encode(clean, "UTF-8")}&limit=20")
                        }.getOrDefault(emptyList())
                        val foods = runCatching { fetchFoodRecipes(clean).take(12) }.getOrDefault(emptyList())
                        val combined = (foods + prods).distinctBy { it.id }
                        if (shuffleRefresh) combined.shuffled() else combined
                    }
                }
            }
            Result.success(resultList)
        } catch (e: Exception) {
            Result.failure(Exception("Unable to load market items. Check your internet connection."))
        }
    }

    private fun fetchFoodRecipes(query: String): List<MarketProduct> {
        val url = if (query.isBlank()) {
            "https://dummyjson.com/recipes?limit=24"
        } else {
            "https://dummyjson.com/recipes/search?q=${URLEncoder.encode(query, "UTF-8")}&limit=24"
        }
        val req = Request.Builder().url(url).build()
        return client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw Exception("Food catalog temporarily unavailable.")
            val json = JSONObject(res.body?.string().orEmpty())
            val arr = json.optJSONArray("recipes") ?: return@use emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val cuisine = obj.optString("cuisine", "Global")
                    val prep = obj.optInt("prepTimeMinutes", 0)
                    val cook = obj.optInt("cookTimeMinutes", 0)
                    val totalMin = (prep + cook).coerceAtLeast(prep)
                    val kcal = obj.optInt("caloriesPerServing", 0)
                    val mealArr = obj.optJSONArray("mealType")
                    val mealLabel = if (mealArr != null && mealArr.length() > 0) mealArr.optString(0) else "Meal"
                    val ingArr = obj.optJSONArray("ingredients")
                    val ingPreview = if (ingArr != null) {
                        (0 until minOf(4, ingArr.length())).joinToString(", ") { ingArr.optString(it) }
                    } else ""
                    val img = obj.optString("image", "")
                    add(
                        MarketProduct(
                            id = "food_${obj.optInt("id", i)}",
                            title = obj.optString("name", "Dish"),
                            description = if (ingPreview.isNotBlank()) "Key ingredients: $ingPreview" else "$cuisine • $mealLabel",
                            priceUsd = 0.0, // Real recipes API has no prices; UI shows prep time, cuisine & calories
                            stock = 1,
                            brand = cuisine,
                            category = "food-delivery",
                            thumbnailUrl = img,
                            rating = obj.optDouble("rating", 4.5),
                            discountPercent = 0.0,
                            images = if (img.isNotBlank()) listOf(img) else emptyList(),
                            isFoodItem = true,
                            prepTimeMinutes = totalMin,
                            calories = kcal,
                            cuisine = cuisine,
                        )
                    )
                }
            }
        }
    }

    suspend fun fetchProductsForComparison(category: String, excludeId: String): Result<List<MarketProduct>> =
        withContext(Dispatchers.IO) {
            try {
                if (category == "food-delivery") {
                    val items = fetchFoodRecipes("").filter { it.id != excludeId }.sortedBy { it.prepTimeMinutes }
                    return@withContext Result.success(items)
                }
                val url = if (category.isNotBlank()) {
                    "https://dummyjson.com/products/category/${URLEncoder.encode(category, "UTF-8")}?limit=20"
                } else {
                    "https://dummyjson.com/products?limit=20"
                }
                val items = fetchProductsList(url)
                    .filter { it.id != excludeId }
                    .sortedBy { it.priceUsd }
                Result.success(items)
            } catch (e: Exception) {
                Result.failure(Exception("Could not load price comparisons."))
            }
        }

    private fun fetchProductsList(url: String): List<MarketProduct> {
        val req = Request.Builder().url(url).build()
        return client.newCall(req).execute().use { res ->
            if (!res.isSuccessful) throw Exception("Product catalog temporarily unavailable.")
            val json = JSONObject(res.body?.string().orEmpty())
            val arr = json.optJSONArray("products") ?: return@use emptyList()
            buildList {
                for (i in 0 until arr.length()) {
                    val obj = arr.getJSONObject(i)
                    val imgsArr = obj.optJSONArray("images")
                    val imgs = if (imgsArr != null) {
                        (0 until imgsArr.length()).mapNotNull { idx -> imgsArr.optString(idx).takeIf { it.startsWith("http") } }
                    } else emptyList()
                    add(
                        MarketProduct(
                            id = obj.optInt("id", i).toString(),
                            title = obj.optString("title"),
                            description = obj.optString("description"),
                            priceUsd = obj.optDouble("price", 0.0),
                            stock = obj.optInt("stock", 0),
                            brand = obj.optString("brand", ""),
                            category = obj.optString("category", ""),
                            thumbnailUrl = obj.optString("thumbnail", ""),
                            rating = obj.optDouble("rating", 0.0),
                            discountPercent = obj.optDouble("discountPercentage", 0.0),
                            images = imgs,
                        )
                    )
                }
            }
        }
    }

    private fun wmoCodeLabel(code: Int): String = when (code) {
        0 -> "Clear Sky"
        1, 2 -> "Partly Cloudy"
        3 -> "Overcast"
        45, 48 -> "Foggy"
        51, 53, 55 -> "Light Drizzle"
        61, 63, 65 -> "Rain"
        71, 73, 75 -> "Snowfall"
        80, 81, 82 -> "Rain Showers"
        95, 96, 99 -> "Thunderstorm"
        else -> "Variable Conditions"
    }
}
