package com.amelia.ai.data.ai

import android.content.Context
import android.content.Intent
import android.util.Log
import com.amelia.ai.BuildConfig
import com.google.firebase.FirebaseApp
import com.google.firebase.appcheck.FirebaseAppCheck
import com.google.firebase.appcheck.debug.DebugAppCheckProviderFactory
import com.google.firebase.appcheck.recaptcha.RecaptchaAppCheckProviderFactory
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

private const val TAG = "AppCheckInit"

// App Check contract keys defined by the Firebase SDK and runtime harness.
private const val DEBUG_TOKEN_EXTRA = "FIREBASE_APPCHECK_DEBUG_TOKEN"
private const val DEBUG_STORE_PREFIX = "com.google.firebase.appcheck.debug.store."
private const val DEBUG_SECRET_KEY = "com.google.firebase.appcheck.debug.DEBUG_SECRET"
private const val RECAPTCHA_SITE_KEY_RES = "recaptcha_site_key"

data class FirebaseAiSetupStatus(
    val isFirebaseReady: Boolean = false,
    val isAppCheckReady: Boolean = false,
    val projectId: String = "",
    val modeLabel: String = "Not configured",
    val detailMessage: String = "Add google-services.json and App Check to enable Firebase Gemini."
) {
    val canUseNativeFirebaseGemini: Boolean
        get() = isFirebaseReady && isAppCheckReady
}

object FirebaseSetupTracker {
    private val _status = MutableStateFlow(FirebaseAiSetupStatus())
    val status: StateFlow<FirebaseAiSetupStatus> = _status.asStateFlow()

    fun update(newStatus: FirebaseAiSetupStatus) {
        _status.value = newStatus
    }
}

/**
 * Configures Firebase App Check inside MainActivity.onCreate() BEFORE Compose UI, ViewModels,
 * or any Firebase AI Logic calls.
 * - Handles missing google-services.json gracefully so the app never crashes if Rio builds without it.
 * - Uses synchronous SharedPreferences.commit() in debug builds to avoid token race conditions.
 * - Looks up recaptcha_site_key safely in release builds.
 */
fun configureAppCheck(context: Context, intent: Intent?) {
    try {
        val app = if (FirebaseApp.getApps(context).isEmpty()) {
            FirebaseApp.initializeApp(context)
        } else {
            FirebaseApp.getInstance()
        }

        if (app == null) {
            Log.w(TAG, "FirebaseApp could not initialize (missing google-services.json).")
            FirebaseSetupTracker.update(
                FirebaseAiSetupStatus(
                    isFirebaseReady = false,
                    isAppCheckReady = false,
                    projectId = "",
                    modeLabel = "Needs google-services.json",
                    detailMessage = "Supply app/google-services.json from Firebase Console, or use your 50 API key slots in Settings."
                )
            )
            return
        }

        val projectId = app.options.projectId.orEmpty()

        if (BuildConfig.DEBUG) {
            val debugToken = intent?.getStringExtra(DEBUG_TOKEN_EXTRA)
            if (!debugToken.isNullOrEmpty()) {
                val persistenceKey = app.persistenceKey
                val prefs = context.getSharedPreferences(
                    "$DEBUG_STORE_PREFIX$persistenceKey",
                    Context.MODE_PRIVATE
                )
                // CRITICAL: MUST use commit() instead of apply() so the secret is written
                // synchronously before DebugAppCheckProviderFactory reads it.
                prefs.edit()
                    .putString(DEBUG_SECRET_KEY, debugToken)
                    .commit()
                Log.d(TAG, "App Check debug secret configured successfully.")
            } else {
                Log.w(TAG, "No debug token found in Intent extra; using SDK debug provider.")
            }

            FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                DebugAppCheckProviderFactory.getInstance()
            )
            Log.d(TAG, "DebugAppCheckProviderFactory installed.")

            FirebaseSetupTracker.update(
                FirebaseAiSetupStatus(
                    isFirebaseReady = true,
                    isAppCheckReady = true,
                    projectId = projectId,
                    modeLabel = "Connected (Debug App Check)",
                    detailMessage = "Firebase AI Logic ready via App Check ($projectId). No raw Gemini API key needed."
                )
            )
        } else {
            val resId = context.resources.getIdentifier(RECAPTCHA_SITE_KEY_RES, "string", context.packageName)
            if (resId != 0) {
                val siteKey = context.getString(resId)
                if (siteKey.isNotBlank()) {
                    FirebaseAppCheck.getInstance().installAppCheckProviderFactory(
                        RecaptchaAppCheckProviderFactory.getInstance(siteKey)
                    )
                    Log.d(TAG, "RecaptchaAppCheckProviderFactory installed.")
                    FirebaseSetupTracker.update(
                        FirebaseAiSetupStatus(
                            isFirebaseReady = true,
                            isAppCheckReady = true,
                            projectId = projectId,
                            modeLabel = "Connected (reCAPTCHA App Check)",
                            detailMessage = "Firebase AI Logic protected by App Check ($projectId)."
                        )
                    )
                    return
                } else {
                    Log.e(TAG, "recaptcha_site_key resource string is blank.")
                }
            } else {
                Log.e(TAG, "recaptcha_site_key string resource not found in package.")
            }

            FirebaseSetupTracker.update(
                FirebaseAiSetupStatus(
                    isFirebaseReady = true,
                    isAppCheckReady = false,
                    projectId = projectId,
                    modeLabel = "App Check setup needed",
                    detailMessage = "Firebase connected ($projectId), but release App Check needs recaptcha_site_key in res/values/firebase_applet_config.xml."
                )
            )
        }
    } catch (e: Exception) {
        Log.e(TAG, "Failed to initialize Firebase App Check", e)
        FirebaseSetupTracker.update(
            FirebaseAiSetupStatus(
                isFirebaseReady = false,
                isAppCheckReady = false,
                projectId = "",
                modeLabel = "Setup error",
                detailMessage = e.localizedMessage ?: "Firebase App Check could not be initialized."
            )
        )
    }
}
