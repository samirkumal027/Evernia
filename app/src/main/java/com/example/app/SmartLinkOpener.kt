package com.example.app

import android.content.ActivityNotFoundException
import android.content.Context
import android.content.Intent
import android.net.Uri
import android.os.Build

/**
 * Opens an external URL directly inside its installed native Android app whenever available
 * (using FLAG_ACTIVITY_REQUIRE_NON_BROWSER on Android 11+ so zero broad package queries are needed),
 * and gracefully falls back to the default web browser if the app is not installed.
 */
object SmartLinkOpener {

    private fun normalizeUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (trimmed.isBlank()) return ""
        return when {
            trimmed.startsWith("http://", ignoreCase = true) ||
                trimmed.startsWith("https://", ignoreCase = true) ||
                trimmed.startsWith("mailto:", ignoreCase = true) ||
                trimmed.startsWith("tel:", ignoreCase = true) ||
                trimmed.startsWith("geo:", ignoreCase = true) ||
                trimmed.startsWith("intent:", ignoreCase = true) -> trimmed
            else -> "https://$trimmed"
        }
    }

    /**
     * Returns true if launched in a native app or browser successfully.
     */
    fun openPreferNativeApp(context: Context, rawUrl: String): Boolean {
        val normalized = normalizeUrl(rawUrl)
        if (normalized.isBlank()) return false
        val uri = runCatching { Uri.parse(normalized) }.getOrNull() ?: return false

        // On Android 11+ (API 30+), ask the OS to launch a matching native app first (not a browser).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.R &&
            (uri.scheme.equals("https", ignoreCase = true) || uri.scheme.equals("http", ignoreCase = true))
        ) {
            val nativeIntent = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_REQUIRE_NON_BROWSER
            }
            try {
                context.startActivity(nativeIntent)
                return true
            } catch (_: ActivityNotFoundException) {
                // App not installed — fall through to browser cleanly
            } catch (_: Throwable) {
                // Fall through to standard VIEW intent
            }
        }

        // Standard VIEW intent opens default browser (or app link chooser on older Android)
        return runCatching {
            val fallback = Intent(Intent.ACTION_VIEW, uri).apply {
                addCategory(Intent.CATEGORY_BROWSABLE)
                flags = Intent.FLAG_ACTIVITY_NEW_TASK
            }
            context.startActivity(fallback)
            true
        }.getOrDefault(false)
    }
}
