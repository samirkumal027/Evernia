package com.example.app

import android.content.Context
import android.content.Intent
import android.content.pm.PackageManager
import android.os.Build
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import java.security.MessageDigest
import java.util.UUID

private const val TAG = "AppCheckInit"
const val APPCHECK_DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val HARNESS_PREFS_NAME = "evernia_appcheck_prefs"
private const val HARNESS_TOKEN_SAVED_KEY = "harness_debug_token_saved"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

@Volatile
private var appCheckProviderStatus: String = "not_initialized"

@Volatile
private var appCheckLastError: String? = null

private fun resolveRecaptchaSiteKey(context: Context): String? {
    val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
    if (resId == 0) {
        Log.e(TAG, "recaptcha_site_key string resource not found in package.")
        return null
    }
    val siteKey = context.getString(resId)
    if (siteKey.isBlank() || siteKey.contains("pending-publish", ignoreCase = true)) {
        Log.w(TAG, "recaptcha_site_key is blank or pending publish.")
        return null
    }
    return siteKey
}

private fun getDebugStorePrefs(context: Context) = runCatching {
    if (FirebaseApp.getApps(context).isEmpty()) {
        FirebaseApp.initializeApp(context)
    }
    val persistenceKey = FirebaseApp.getInstance().persistenceKey
    context.getSharedPreferences("$DEBUG_STORE_PREFIX$persistenceKey", Context.MODE_PRIVATE)
}.getOrNull()

/**
 * Returns this device's local Firebase App Check debug token (ONLY on DEBUG builds),
 * so the project owner can register a sideloaded test APK in Firebase Console → App Check.
 * Always returns null on release builds.
 */
fun getLocalDebugAppCheckToken(context: Context): String? {
    if (!BuildConfig.DEBUG) return null
    val prefs = getDebugStorePrefs(context) ?: return null
    return prefs.getString(DEBUG_SECRET_KEY, null)?.takeIf { it.isNotBlank() }
}

@Suppress("DEPRECATION")
private fun readSigningCertDigest(context: Context, algorithm: String): String {
    return runCatching {
        val pm = context.packageManager
        val certBytes = if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.P) {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNING_CERTIFICATES)
            val signingInfo = info.signingInfo ?: return@runCatching "unavailable"
            val sig = if (signingInfo.hasMultipleSigners()) {
                signingInfo.apkContentsSigners.firstOrNull()
            } else {
                signingInfo.signingCertificateHistory.firstOrNull()
            }
            sig?.toByteArray()
        } else {
            val info = pm.getPackageInfo(context.packageName, PackageManager.GET_SIGNATURES)
            info.signatures?.firstOrNull()?.toByteArray()
        } ?: return@runCatching "unavailable"
        val digest = MessageDigest.getInstance(algorithm).digest(certBytes)
        digest.joinToString(":") { "%02X".format(it) }
    }.getOrDefault("unavailable")
}

/**
 * Builds a concise diagnostic report to help register this APK's SHA-1/SHA-256
 * (or debug token) in Firebase Console / Google Cloud reCAPTCHA Enterprise.
 */
fun getAppCheckDiagnostics(context: Context, errorMessage: String): String {
    val buildMode = if (BuildConfig.DEBUG) "DEBUG" else "RELEASE"
    val sha1 = readSigningCertDigest(context, "SHA-1")
    val sha256 = readSigningCertDigest(context, "SHA-256")
    val hasRecaptchaKey = resolveRecaptchaSiteKey(context) != null
    val debugTokenLine = if (BuildConfig.DEBUG) {
        "\nDebug Token: ${getLocalDebugAppCheckToken(context) ?: "none"}"
    } else ""
    val errLine = appCheckLastError?.let { "\nInit Error: $it" }.orEmpty()
    return """
        Evernia AI Diagnostics
        Package: ${context.packageName}
        Build: $buildMode
        App Check Provider: $appCheckProviderStatus
        reCAPTCHA Key Present: $hasRecaptchaKey$errLine
        SHA-1: $sha1
        SHA-256: $sha256$debugTokenLine
        Error: $errorMessage
    """.trimIndent()
}

/**
 * Configures Firebase App Check strictly before any Compose UI, ViewModel, or Firebase call.
 * - DEBUG builds: always installs DebugAppCheckProviderFactory (sync .commit() for harness token,
 *   or generates & persists a stable per-device UUID for sideloaded test APKs).
 * - RELEASE builds: installs RecaptchaAppCheckProviderFactory using the provisioned site key.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        }

        if (BuildConfig.DEBUG) {
            val persistenceKey = FirebaseApp.getInstance().persistenceKey
            val debugPrefs = context.getSharedPreferences(
                "$DEBUG_STORE_PREFIX$persistenceKey",
                Context.MODE_PRIVATE,
            )
            val harnessPrefs = context.getSharedPreferences(HARNESS_PREFS_NAME, Context.MODE_PRIVATE)
            val intentToken = intent?.getStringExtra(APPCHECK_DEBUG_TOKEN_EXTRA)

            if (!intentToken.isNullOrEmpty()) {
                // CRITICAL: synchronous commit() before DebugAppCheckProviderFactory initializes.
                debugPrefs.edit()
                    .putString(DEBUG_SECRET_KEY, intentToken)
                    .commit()
                harnessPrefs.edit()
                    .putBoolean(HARNESS_TOKEN_SAVED_KEY, true)
                    .commit()
                Log.d(TAG, "App Check harness debug secret configured successfully.")
            } else if (debugPrefs.getString(DEBUG_SECRET_KEY, null).isNullOrEmpty()) {
                // Ensure a stable local debug token exists on sideloaded debug APKs so owners
                // can register this test device in Firebase Console → App Check → Manage debug tokens.
                val generated = UUID.randomUUID().toString()
                debugPrefs.edit()
                    .putString(DEBUG_SECRET_KEY, generated)
                    .commit()
                harnessPrefs.edit()
                    .putBoolean(HARNESS_TOKEN_SAVED_KEY, false)
                    .commit()
                Log.w(TAG, "No harness debug token found; created local debug App Check token for device testing.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance(),
            )
            appCheckProviderStatus = "debug"
            appCheckLastError = null
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val siteKey = resolveRecaptchaSiteKey(context)
            if (siteKey != null) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey),
                )
                appCheckProviderStatus = "recaptcha_enterprise"
                appCheckLastError = null
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
            } else {
                appCheckProviderStatus = "missing_recaptcha_site_key"
                appCheckLastError = "recaptcha_site_key missing or blank"
                Log.e(TAG, "recaptcha_site_key unavailable for release build.")
            }
        }
    } catch (e: Exception) {
        appCheckProviderStatus = "init_failed"
        appCheckLastError = e.localizedMessage ?: e::class.java.simpleName
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
