package com.example.data

import android.content.Context
import android.util.Log
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONArray
import org.json.JSONObject
import java.io.File
import java.io.StringReader
import java.security.MessageDigest
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.concurrent.TimeUnit

private data class NewsFeedSource(
    val name: String,
    val category: String, // "Nepal", "World", "Tech"
    val url: String,
    val maxItems: Int = 8,
)

object DailyNewspaperService {
    private const val TAG = "DailyNewspaperService"
    private const val PREFS_NAME = "evernia_newspaper_prefs"
    private const val KEY_COUNTRY = "selected_country_code"
    private const val CACHE_FILE = "daily_newspaper_cache.json"

    private val client = OkHttpClient.Builder()
        .connectTimeout(12, TimeUnit.SECONDS)
        .readTimeout(15, TimeUnit.SECONDS)
        .followRedirects(true)
        .build()

    fun getSelectedCountryCode(context: Context): String =
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .getString(KEY_COUNTRY, "NP")
            ?.uppercase(Locale.US)
            ?.ifBlank { "NP" } ?: "NP"

    fun setSelectedCountryCode(context: Context, code: String) {
        context.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)
            .edit()
            .putString(KEY_COUNTRY, code.uppercase(Locale.US))
            .apply()
    }

    private fun sourcesForCountry(country: WorldCountry): List<NewsFeedSource> {
        val code = country.code.uppercase(Locale.US)
        if (code == "NP") {
            return listOf(
                NewsFeedSource("BBC Nepali", "Top", "https://feeds.bbci.co.uk/nepali/rss.xml", 12),
                NewsFeedSource("Kathmandu Post", "Top", "https://kathmandupost.com/rss", 10),
                NewsFeedSource("Nepal News", "Top", "https://news.google.com/rss?hl=en-NP&gl=NP&ceid=NP:en", 10),
                NewsFeedSource("BBC World", "World", "https://feeds.bbci.co.uk/news/world/rss.xml", 8),
                NewsFeedSource("BBC Tech", "Tech", "https://feeds.bbci.co.uk/news/technology/rss.xml", 6),
            )
        }
        val encName = java.net.URLEncoder.encode(country.name, "UTF-8")
        return listOf(
            NewsFeedSource("${country.name} News", "Top", "https://news.google.com/rss?hl=en&gl=$code&ceid=$code:en", 14),
            NewsFeedSource("${country.name} Local", "Top", "https://news.google.com/rss/search?q=$encName+news&hl=en&gl=US&ceid=US:en", 10),
            NewsFeedSource("BBC World", "World", "https://feeds.bbci.co.uk/news/world/rss.xml", 8),
            NewsFeedSource("BBC Tech", "Tech", "https://feeds.bbci.co.uk/news/technology/rss.xml", 6),
        )
    }

    private fun cacheFileFor(context: Context, countryCode: String): File {
        val clean = countryCode.uppercase(Locale.US).replace(Regex("[^A-Z]"), "").ifBlank { "NP" }
        return if (clean == "NP") {
            File(context.filesDir, CACHE_FILE)
        } else {
            File(context.filesDir, "daily_newspaper_cache_$clean.json")
        }
    }

    suspend fun fetchAndCacheDailyEdition(
        context: Context,
        countryCode: String = getSelectedCountryCode(context),
    ): Result<NewspaperEdition> = withContext(Dispatchers.IO) {
        val country = WorldCountries.byCode(countryCode)
        val collected = mutableListOf<NewsArticle>()
        var anySuccess = false

        sourcesForCountry(country).forEach { src ->
            runCatching {
                val req = Request.Builder()
                    .url(src.url)
                    .header("User-Agent", "EverniaWorld/1.0")
                    .build()
                client.newCall(req).execute().use { res ->
                    if (res.isSuccessful) {
                        val xml = res.body?.string().orEmpty()
                        val parsed = parseRssXml(xml, src)
                        if (parsed.isNotEmpty()) {
                            collected.addAll(parsed)
                            anySuccess = true
                        }
                    }
                }
            }.onFailure { err ->
                Log.w(TAG, "Feed failed for ${src.name}: ${err.message}")
            }
        }

        if (!anySuccess || collected.isEmpty()) {
            val cached = loadCachedEdition(context, country.code)
            return@withContext if (cached != null && cached.articles.isNotEmpty()) {
                Result.success(cached)
            } else {
                Result.failure(Exception("Could not load ${country.name} news. Check your internet connection and retry."))
            }
        }

        val deduped = collected.distinctBy { it.link.ifBlank { it.title } }
        val now = System.currentTimeMillis()
        val dateLabel = SimpleDateFormat("EEEE, dd MMM yyyy", Locale.getDefault()).format(Date(now))
        val edition = NewspaperEdition(
            dateLabel = dateLabel,
            fetchedAtMillis = now,
            articles = deduped,
        )
        saveCachedEdition(context, edition, country.code)
        Result.success(edition)
    }

    fun loadCachedEdition(
        context: Context,
        countryCode: String = getSelectedCountryCode(context),
    ): NewspaperEdition? {
        return runCatching {
            val file = cacheFileFor(context, countryCode)
            if (!file.exists()) return null
            val root = JSONObject(file.readText())
            val arr = root.optJSONArray("articles") ?: JSONArray()
            val list = buildList {
                for (i in 0 until arr.length()) {
                    val o = arr.getJSONObject(i)
                    add(
                        NewsArticle(
                            id = o.optString("id"),
                            title = o.optString("title"),
                            summary = o.optString("summary"),
                            source = o.optString("source"),
                            category = o.optString("category"),
                            link = o.optString("link"),
                            imageUrl = o.optString("imageUrl"),
                            publishedAt = o.optString("publishedAt"),
                        )
                    )
                }
            }
            NewspaperEdition(
                dateLabel = root.optString("dateLabel"),
                fetchedAtMillis = root.optLong("fetchedAtMillis", 0L),
                articles = list,
            )
        }.getOrNull()
    }

    private fun saveCachedEdition(context: Context, edition: NewspaperEdition, countryCode: String) {
        runCatching {
            val arr = JSONArray()
            edition.articles.forEach { a ->
                arr.put(
                    JSONObject().apply {
                        put("id", a.id)
                        put("title", a.title)
                        put("summary", a.summary)
                        put("source", a.source)
                        put("category", a.category)
                        put("link", a.link)
                        put("imageUrl", a.imageUrl)
                        put("publishedAt", a.publishedAt)
                    }
                )
            }
            val root = JSONObject().apply {
                put("dateLabel", edition.dateLabel)
                put("fetchedAtMillis", edition.fetchedAtMillis)
                put("articles", arr)
            }
            cacheFileFor(context, countryCode).writeText(root.toString())
        }.onFailure {
            Log.w(TAG, "Failed saving newspaper cache: ${it.message}")
        }
    }

    internal fun parseRssXml(xml: String, sourceName: String, category: String, maxItems: Int = 8): List<NewsArticle> =
        parseRssXml(xml, NewsFeedSource(sourceName, category, "", maxItems))

    private fun parseRssXml(xml: String, src: NewsFeedSource): List<NewsArticle> {
        val articles = mutableListOf<NewsArticle>()
        runCatching {
            val dbf = javax.xml.parsers.DocumentBuilderFactory.newInstance().apply {
                isNamespaceAware = false
                runCatching { setFeature("http://apache.org/xml/features/disallow-doctype-decl", true) }
                runCatching { setFeature("http://xml.org/sax/features/external-general-entities", false) }
                runCatching { setFeature("http://xml.org/sax/features/external-parameter-entities", false) }
            }
            val doc = dbf.newDocumentBuilder().parse(org.xml.sax.InputSource(StringReader(xml)))
            val items = doc.getElementsByTagName("item").let { list ->
                if (list.length > 0) list else doc.getElementsByTagName("entry")
            }

            for (i in 0 until items.length) {
                if (articles.size >= src.maxItems) break
                val node = items.item(i) as? org.w3c.dom.Element ?: continue

                fun childText(vararg tags: String): String {
                    for (t in tags) {
                        val nl = node.getElementsByTagName(t)
                        if (nl.length > 0) {
                            val v = nl.item(0).textContent.orEmpty().trim()
                            if (v.isNotBlank()) return v
                        }
                    }
                    return ""
                }

                val title = stripHtml(childText("title"))
                val summary = stripHtml(childText("description", "summary")).take(280)
                val pubDate = childText("pubDate", "published", "updated").take(25)

                var link = childText("link")
                if (!link.startsWith("http")) {
                    val linkNodes = node.getElementsByTagName("link")
                    for (k in 0 until linkNodes.length) {
                        val el = linkNodes.item(k) as? org.w3c.dom.Element ?: continue
                        val href = el.getAttribute("href").orEmpty().trim()
                        if (href.startsWith("http")) {
                            link = href
                            break
                        }
                    }
                }

                var imageUrl = ""
                for (mediaTag in listOf("media:thumbnail", "media:content", "enclosure")) {
                    val mNodes = node.getElementsByTagName(mediaTag)
                    if (mNodes.length > 0) {
                        val el = mNodes.item(0) as? org.w3c.dom.Element ?: continue
                        val u = el.getAttribute("url").orEmpty().trim()
                        val type = el.getAttribute("type").orEmpty()
                        if (u.startsWith("http") && (type.isBlank() || type.startsWith("image"))) {
                            imageUrl = u
                            break
                        }
                    }
                }

                if (title.isNotBlank() && link.startsWith("http")) {
                    articles.add(
                        NewsArticle(
                            id = hashId(link),
                            title = title,
                            summary = summary,
                            source = src.name,
                            category = src.category,
                            link = link,
                            imageUrl = imageUrl,
                            publishedAt = pubDate,
                        )
                    )
                }
            }
        }
        return articles
    }

    private fun stripHtml(raw: String): String =
        raw.replace(Regex("<[^>]*>"), " ")
            .replace("&amp;", "&")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
            .replace("&nbsp;", " ")
            .replace(Regex("\\s+"), " ")
            .trim()

    private fun hashId(input: String): String {
        val md = MessageDigest.getInstance("SHA-256").digest(input.toByteArray())
        return md.take(8).joinToString("") { "%02x".format(it) }
    }
}
