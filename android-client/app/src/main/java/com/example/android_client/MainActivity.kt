package com.example.android_client

import android.Manifest
import android.content.Intent
import android.content.MutableContextWrapper
import android.content.pm.PackageManager
import android.graphics.Color as AndroidColor
import android.os.Build
import android.os.Bundle
import android.util.Log
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.viewModels
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.lifecycleScope
import com.example.android_client.auth.GoogleAuthMode
import com.example.android_client.auth.SessionState
import com.example.android_client.auth.SessionViewModel
import com.example.android_client.auth.WelcomeScreen
import com.example.android_client.core.AccountPreferences
import com.example.android_client.core.navigation.MainNavigation
import com.example.android_client.detection.UsageAccess
import com.example.android_client.nudges.Nudge
import com.example.android_client.nudges.PatternNudges
import com.example.android_client.onboarding.ONBOARDING_DONE_FLAG
import com.example.android_client.onboarding.OnboardingScreen
import com.example.android_client.reflection.CheckInHost
import com.example.android_client.reflection.CheckInRequest
import com.example.android_client.reflection.DailyCheckInScheduler
import com.example.android_client.ui.theme.ClemTheme
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch
import java.net.URI

/**
 * Shows the welcome screen or the app, depending on the session. Keeps only what needs an activity:
 * Google's account picker and Android permission prompts.
 */
class MainActivity : ComponentActivity() {
    private val session: SessionViewModel by viewModels()
    private val credentials by lazy { CredentialManager.create(this) }
    private val nudges by lazy { PatternNudges(applicationContext) }
    private var pendingNudge: Nudge? = null
    private var checkInNudge by mutableStateOf<Nudge?>(null)
    private var askHowAreYou by mutableStateOf(false)
    private val notificationPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        val nudge = pendingNudge
        pendingNudge = null
        if (granted && nudge != null && nudge.userId == (session.state as? SessionState.SignedIn)?.user?.id) {
            nudges.post(nudge)
        }
    }
    private var afterLocalNetworkPermission: (() -> Unit)? = null
    private var onLocalNetworkPermissionDenied: (() -> Unit)? = null
    private val localNetworkPermission = registerForActivityResult(ActivityResultContracts.RequestPermission()) { granted ->
        Log.i("ClemRegistration", "Local API network permission granted=$granted")
        val next = if (granted) afterLocalNetworkPermission else onLocalNetworkPermissionDenied
        afterLocalNetworkPermission = null
        onLocalNetworkPermissionDenied = null
        next?.invoke()
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        pendingNudge = savedInstanceState?.getBundle(PENDING_NUDGE)?.let { Nudge.from(Intent().putExtras(it)) }
        // After a rotation the old intent is still here, so only the saved state counts then.
        checkInNudge = if (savedInstanceState == null) Nudge.from(intent)
        else savedInstanceState.getBundle(CHECK_IN_NUDGE)?.let { Nudge.from(Intent().putExtras(it)) }
        askHowAreYou = if (savedInstanceState == null) DailyCheckInScheduler.isFromNotification(intent)
        else savedInstanceState.getBoolean(ASK_HOW_ARE_YOU, false)
        enableEdgeToEdge()
        setContent {
            val container = (application as ClementineApplication).container
            val darkMode by container.themePreferences.darkMode.collectAsStateWithLifecycle()
            DisposableEffect(darkMode) {
                val barStyle = if (darkMode) {
                    SystemBarStyle.dark(AndroidColor.TRANSPARENT)
                } else {
                    SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
                }
                enableEdgeToEdge(statusBarStyle = barStyle, navigationBarStyle = barStyle)
                onDispose {}
            }
            ClemTheme(darkTheme = darkMode) {
                when (val state = session.state) {
                    is SessionState.SignedIn -> {
                        LaunchedEffect(state.user.id) {
                            nudges.observe(state.user.id, container.visibleData(state.user.id), ::deliverNudge)
                        }
                        val preferences = remember(state.user.id) { AccountPreferences(applicationContext, state.user.id) }
                        var onboarding by remember(state.user.id) { mutableStateOf(!preferences.flag(ONBOARDING_DONE_FLAG)) }
                        if (onboarding) {
                            OnboardingScreen(userId = state.user.id, container = container, onFinish = {
                                preferences.setFlag(ONBOARDING_DONE_FLAG, true)
                                onboarding = false
                            })
                        } else {
                            MainNavigation(
                                session = state,
                                devices = session.devices,
                                onSignOut = {
                                    DailyCheckInScheduler.cancel(applicationContext)
                                    session.signOut()
                                },
                                onRefreshDevices = session::refreshDevices,
                                onRemoveDevice = session::removeDevice,
                                onDecidePairing = session::decideChromePairing,
                                onAskHowAreYou = { askHowAreYou = true },
                                onShowDemoNudge = ::deliverNudge,
                            )
                            CheckInHost(
                                container = container,
                                userId = state.user.id,
                                request = checkInNudge?.takeIf { it.userId == state.user.id }
                                    ?.let { CheckInRequest(it.eventId, it.appId, it.appName) },
                                onRequestDone = { checkInNudge = null },
                                askNow = askHowAreYou,
                                onAskDone = { askHowAreYou = false },
                            )
                        }
                    }
                    else -> WelcomeScreen(
                        state = state,
                        configured = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank(),
                        onAuthenticate = ::authenticate,
                        onRetryRestore = ::restore,
                    )
                }
            }
        }
        // After a rotation the session is already there. Loading means a first start, or a sign-in the rotation cut off.
        if (session.state != SessionState.Loading) return
        if (BuildConfig.DEBUG && intent.getBooleanExtra("testAccount", false)) {
            // UI tests should land on Today, not on the usage access introduction.
            UsageAccess(this).markIntroduced()
            session.openTestAccount()
        } else restore()
    }

    override fun onSaveInstanceState(outState: Bundle) {
        super.onSaveInstanceState(outState)
        pendingNudge?.let { outState.putBundle(PENDING_NUDGE, it.writeTo(Intent()).extras) }
        checkInNudge?.let { outState.putBundle(CHECK_IN_NUDGE, it.writeTo(Intent()).extras) }
        outState.putBoolean(ASK_HOW_ARE_YOU, askHowAreYou)
    }

    override fun onNewIntent(intent: Intent) {
        super.onNewIntent(intent)
        Nudge.from(intent)?.let { checkInNudge = it }
        if (DailyCheckInScheduler.isFromNotification(intent)) askHowAreYou = true
    }

    private fun deliverNudge(nudge: Nudge) {
        if (!nudges.needsPermission()) {
            nudges.post(nudge)
        } else if (nudges.markPermissionRequested()) {
            pendingNudge = nudge
            notificationPermission.launch(Manifest.permission.POST_NOTIFICATIONS)
        }
    }

    private fun restore() {
        if (!session.openSavedSession()) return
        withLocalNetwork(onDenied = { session.stayOfflineOr(NEARBY_DEVICES_NEEDED) }) {
            lifecycleScope.launch { session.verifySession() }
        }
    }

    private fun authenticate(mode: GoogleAuthMode) {
        if (session.state == SessionState.Loading || BuildConfig.GOOGLE_WEB_CLIENT_ID.isBlank()) return
        withLocalNetwork(onDenied = { session.showSignInError(NEARBY_DEVICES_NEEDED, mode) }) {
            lifecycleScope.launch { session.authenticate(mode, ::requestGoogleIdToken) }
        }
    }

    private suspend fun requestGoogleIdToken(nonce: String): String {
        val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID)
            .setNonce(nonce)
            .build()
        val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
        val credential = credentials.getCredential(MutableContextWrapper(this), request).credential
        if (credential !is CustomCredential ||
            credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
        ) throw IllegalStateException("Google did not return a sign-in token")
        return GoogleIdTokenCredential.createFrom(credential.data).idToken
    }

    /** Android 17 asks before an app may reach a development server on the local network. */
    private fun withLocalNetwork(onDenied: () -> Unit, action: () -> Unit) {
        if (!needsLocalNetworkPermission()) return action()
        Log.i("ClemRegistration", "Requesting local API network permission")
        afterLocalNetworkPermission = action
        onLocalNetworkPermissionDenied = onDenied
        localNetworkPermission.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
    }

    private fun needsLocalNetworkPermission(): Boolean {
        if (!BuildConfig.DEBUG || Build.VERSION.SDK_INT < 37) return false
        val host = try { URI(BuildConfig.API_BASE_URL).host.orEmpty() } catch (_: Exception) { "" }
        val localHost = host.startsWith("192.168.") || host.startsWith("10.") ||
            Regex("^172\\.(1[6-9]|2[0-9]|3[01])\\.").containsMatchIn(host)
        return localHost && checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) != PackageManager.PERMISSION_GRANTED
    }

    private companion object {
        const val PENDING_NUDGE = "pending_nudge"
        const val CHECK_IN_NUDGE = "check_in_nudge"
        const val ASK_HOW_ARE_YOU = "ask_how_are_you"
        const val NEARBY_DEVICES_NEEDED = "Allow Nearby devices access to connect to the local development server."
    }
}
