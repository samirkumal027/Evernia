package com.example.data

import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import okhttp3.OkHttpClient
import okhttp3.Request
import org.json.JSONObject
import java.net.URLEncoder
import java.util.concurrent.TimeUnit

data class WebSummaryResult(
    val title: String,
    val summary: String,
    val sourceName: String,
    val sourceUrl: String,
    val relatedLinks: List<Pair<String, String>> = emptyList(),
)

/**
 * Fetches real, free, no-API-key public knowledge summaries from Wikipedia
 * (Nepali or English) and DuckDuckGo Instant Answer API.
 * Always labeled clearly in the UI as a live web reference — never disguised as Gemini AI.
 */
object LiveWebSummaryService {

    private val client = OkHttpClient.Builder()
        .connectTimeout(10, TimeUnit.SECONDS)
        .readTimeout(12, TimeUnit.SECONDS)
        .build()

    private const val USER_AGENT = "EverniaApp/1.0 (https://samirkumal.netlify.app)"

    private fun hasDevanagari(text: String): Boolean =
        text.any { it in '\u0900'..'\u097F' }

    private fun encode(value: String): String =
        URLEncoder.encode(value.trim(), "UTF-8")

    private fun fetchJson(url: String): JSONObject? = runCatching {
        val req = Request.Builder()
            .url(url)
            .header("User-Agent", USER_AGENT)
            .header("Accept", "application/json")
            .build()
        client.newCall(req).execute().use { resp ->
            if (!resp.isSuccessful) return@use null
            val body = resp.body?.string().orEmpty()
            if (body.isBlank()) null else JSONObject(body)
        }
    }.getOrNull()

    private fun stripHtml(raw: String): String =
        raw.replace(Regex("<[^>]*>"), "")
            .replace("&quot;", "\"")
            .replace("&amp;", "&")
            .replace("&#039;", "'")
            .replace("&lt;", "<")
            .replace("&gt;", ">")
            .replace(Regex("\\s+"), " ")
            .trim()

    suspend fun searchSummary(rawQuery: String): WebSummaryResult? = withContext(Dispatchers.IO) {
        val query = rawQuery.trim()
        if (query.isBlank()) return@withContext null

        val primaryLang = if (hasDevanagari(query)) "ne" else "en"
        val wikiLangs = if (primaryLang == "ne") listOf("ne", "en") else listOf("en")

        // 1. Try Wikipedia Search + REST Summary (most reliable & clean for study/facts)
        for (lang in wikiLangs) {
            val searchUrl = "https://$lang.wikipedia.org/w/api.php?action=query&list=search&srsearch=${encode(query)}&srlimit=3&format=json&utf8=1"
            val searchJson = fetchJson(searchUrl)
            val results = searchJson?.optJSONObject("query")?.optJSONArray("search")
            if (results != null && results.length() > 0) {
                val top = results.optJSONObject(0)
                val title = top?.optString("title").orEmpty().trim()
                val snippet = stripHtml(top?.optString("snippet").orEmpty())
                if (title.isNotBlank()) {
                    val summaryUrl = "https://$lang.wikipedia.org/api/rest_v1/page/summary/${encode(title).replace("+", "_")}"
                    val summaryJson = fetchJson(summaryUrl)
                    val extract = summaryJson?.optString("extract").orEmpty().trim()
                    val pageUrl = summaryJson
                        ?.optJSONObject("content_urls")
                        ?.optJSONObject("mobile")
                        ?.optString("page")
                        .orEmpty()
                        .ifBlank { "https://$lang.wikipedia.org/wiki/${encode(title).replace("+", "_")}" }

                    val related = buildList {
                        for (i in 1 until results.length()) {
                            val item = results.optJSONObject(i) ?: continue
                            val rTitle = item.optString("title").trim()
                            if (rTitle.isNotBlank()) {
                                add(rTitle to "https://$lang.wikipedia.org/wiki/${encode(rTitle).replace("+", "_")}")
                            }
                        }
                    }

                    val body = extract.ifBlank { snippet }
                    if (body.isNotBlank()) {
                        return@withContext WebSummaryResult(
                            title = title,
                            summary = body,
                            sourceName = if (lang == "ne") "Wikipedia (नेपाली)" else "Wikipedia",
                            sourceUrl = pageUrl,
                            relatedLinks = related,
                        )
                    }
                }
            }
        }

        // 2. Fallback: DuckDuckGo Instant Answer API (free, zero key)
        val ddgUrl = "https://api.duckduckgo.com/?q=${encode(query)}&format=json&no_html=1&skip_disambig=1"
        val ddgJson = fetchJson(ddgUrl)
        if (ddgJson != null) {
            val abstractText = ddgJson.optString("AbstractText").trim()
            val answer = ddgJson.optString("Answer").trim()
            val heading = ddgJson.optString("Heading").trim().ifBlank { query }
            val source = ddgJson.optString("AbstractSource").trim().ifBlank { "DuckDuckGo" }
            val sourceUrl = ddgJson.optString("AbstractURL").trim()
                .ifBlank { "https://duckduckgo.com/?q=${encode(query)}" }

            val related = buildList {
                val topics = ddgJson.optJSONArray("RelatedTopics")
                if (topics != null) {
                    for (i in 0 until topics.length()) {
                        if (size >= 3) break
                        val obj = topics.optJSONObject(i) ?: continue
                        val text = obj.optString("Text").trim()
                        val firstUrl = obj.optString("FirstURL").trim()
                        if (text.isNotBlank() && firstUrl.isNotBlank()) {
                            add(text.take(70) to firstUrl)
                        }
                    }
                }
            }

            val finalText = when {
                answer.isNotBlank() && abstractText.isNotBlank() -> "$answer\n\n$abstractText"
                abstractText.isNotBlank() -> abstractText
                answer.isNotBlank() -> answer
                else -> ""
            }
            if (finalText.isNotBlank()) {
                return@withContext WebSummaryResult(
                    title = heading,
                    summary = finalText,
                    sourceName = source,
                    sourceUrl = sourceUrl,
                    relatedLinks = related,
                )
            }
        }

        null
    }
}
