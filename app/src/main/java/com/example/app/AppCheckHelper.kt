package com.example.app

import android.content.Context
import android.content.Intent
import android.util.Log
import com.example.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import java.util.UUID

private const val TAG = "AppCheckInit"
const val APPCHECK_DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val HARNESS_PREFS_NAME = "evernia_appcheck_prefs"
private const val HARNESS_TOKEN_SAVED_KEY = "harness_debug_token_saved"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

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
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")
        } else {
            val siteKey = resolveRecaptchaSiteKey(context)
            if (siteKey != null) {
                FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                    RecaptchaAppCheckProviderFactory.getInstance(siteKey),
                )
                Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
            } else {
                Log.e(TAG, "recaptcha_site_key unavailable for release build.")
            }
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
    }
}
