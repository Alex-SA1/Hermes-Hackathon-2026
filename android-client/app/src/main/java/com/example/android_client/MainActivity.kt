package com.example.android_client

import android.Manifest
import android.content.pm.PackageManager
import android.os.Build
import android.os.Bundle
import android.content.MutableContextWrapper
import android.util.Log
import androidx.activity.result.contract.ActivityResultContracts
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Path
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.CustomCredential
import androidx.credentials.GetCredentialRequest
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.lifecycleScope
import com.example.android_client.auth.AuthApi
import com.example.android_client.auth.RegisteredUser
import com.example.android_client.auth.SecureSessionStore
import com.example.android_client.device.DeviceApi
import com.example.android_client.device.DeviceIdentityStore
import com.example.android_client.device.DeviceManagementContent
import com.example.android_client.device.DeviceUiState
import com.example.android_client.device.RegisteredDevice
import com.example.android_client.network.ApiClient
import com.example.android_client.network.ApiException
import com.example.android_client.sync.SyncScheduler
import com.example.android_client.sync.SyncSocket
import com.example.android_client.sync.SyncStore
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import com.example.android_client.ui.theme.AndroidclientTheme
import com.example.android_client.ui.theme.Clementine
import com.example.android_client.ui.theme.Peach
import com.google.android.libraries.identity.googleid.GetSignInWithGoogleOption
import com.google.android.libraries.identity.googleid.GoogleIdTokenCredential
import kotlinx.coroutines.launch
import java.net.URI
import java.util.UUID

class MainActivity : ComponentActivity() {
    private val apiClient = ApiClient()
    private val api = AuthApi(apiClient)
    private val deviceApi = DeviceApi(apiClient)
    private val deviceIdentity by lazy { DeviceIdentityStore(applicationContext) }
    private val sessionStore by lazy { SecureSessionStore(applicationContext) }
    private val syncStore by lazy { SyncStore(applicationContext) }
    private val syncSocket by lazy { SyncSocket(applicationContext) }
    private val credentials by lazy { CredentialManager.create(this) }
    private var screen by mutableStateOf<RegistrationState>(RegistrationState.Loading)
    private var deviceUi by mutableStateOf(DeviceUiState())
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
        enableEdgeToEdge()
        setContent {
            AndroidclientTheme {
                Scaffold { padding ->
                    RegistrationContent(
                        state = screen,
                        deviceState = deviceUi,
                        configured = BuildConfig.GOOGLE_WEB_CLIENT_ID.isNotBlank(),
                        onRegister = { authenticate(GoogleAuthMode.REGISTER) },
                        onLogin = { authenticate(GoogleAuthMode.LOGIN) },
                        onRetryAuth = ::authenticate,
                        onRetry = ::restore,
                        onSignOut = ::signOut,
                        onRefreshDevices = ::refreshDevices,
                        onRemoveDevice = ::removeDevice,
                        modifier = Modifier.padding(padding),
                    )
                }
            }
        }
        restore()
    }

    private fun restore() {
        screen = RegistrationState.Loading
        Log.i("ClemRegistration", "Session restore started")
        lifecycleScope.launch {
            val token = sessionStore.read()
            if (token == null) {
                Log.i("ClemRegistration", "Session restore finished result=no_local_session")
                screen = RegistrationState.SignedOut
                return@launch
            }
            if (requestLocalNetworkPermissionIfNeeded(
                    onGranted = ::restore,
                    onDenied = { screen = RegistrationState.Error("Allow Nearby devices access to connect to the local development server.", true) },
                )) return@launch
            try {
                val user = api.me(token)
                deviceApi.registerCurrent(token, deviceIdentity.descriptor())
                screen = RegistrationState.SignedIn(user)
                startSync(user.id, token)
                refreshDevices()
                Log.i("ClemRegistration", "Session restore finished result=authenticated")
            } catch (ex: ApiException) {
                Log.w("ClemRegistration", "Session restore failed httpStatus=${ex.status}")
                if (ex.status == 401 || ex.status == 403) {
                    sessionStore.clear()
                    stopSync()
                    screen = RegistrationState.SignedOut
                } else {
                    screen = RegistrationState.Error("Could not check your account. Please try again.", true)
                }
            } catch (ex: Exception) {
                Log.e("ClemRegistration", "Session restore failed type=${ex.javaClass.simpleName}")
                screen = RegistrationState.Error("Could not connect. Please try again.", true)
            }
        }
    }

    private fun authenticate(mode: GoogleAuthMode) {
        if (screen == RegistrationState.Loading || BuildConfig.GOOGLE_WEB_CLIENT_ID.isBlank()) return
        if (requestLocalNetworkPermissionIfNeeded(
                onGranted = { authenticate(mode) },
                onDenied = { screen = RegistrationState.Error("Allow Nearby devices access to connect to the local development server.", retryMode = mode) },
            )) return
        screen = RegistrationState.Loading
        lifecycleScope.launch {
            val requestId = UUID.randomUUID().toString()
            var stage = "challenge"
            Log.i("ClemRegistration", "requestId=$requestId flow=${mode.name.lowercase()} started")
            try {
                val nonce = api.challenge(requestId)
                Log.i("ClemRegistration", "requestId=$requestId flow=${mode.name.lowercase()} challenge received")
                stage = "google-credential"
                val option = GetSignInWithGoogleOption.Builder(BuildConfig.GOOGLE_WEB_CLIENT_ID)
                    .setNonce(nonce)
                    .build()
                val request = GetCredentialRequest.Builder().addCredentialOption(option).build()
                val credential = credentials.getCredential(MutableContextWrapper(this@MainActivity), request).credential
                if (credential !is CustomCredential ||
                    credential.type != GoogleIdTokenCredential.TYPE_GOOGLE_ID_TOKEN_CREDENTIAL
                ) throw IllegalStateException("Google did not return a sign-in token")
                val idToken = GoogleIdTokenCredential.createFrom(credential.data).idToken
                Log.i("ClemRegistration", "requestId=$requestId Google credential received")
                stage = "server-exchange"
                val descriptor = deviceIdentity.descriptor()
                val session = when (mode) {
                    GoogleAuthMode.REGISTER -> api.register(idToken, nonce, descriptor, requestId)
                    GoogleAuthMode.LOGIN -> api.login(idToken, nonce, descriptor, requestId)
                }
                Log.i("ClemRegistration", "requestId=$requestId server session received")
                stage = "session-storage"
                sessionStore.save(session.accessToken)
                screen = RegistrationState.SignedIn(session.user)
                startSync(session.user.id, session.accessToken)
                refreshDevices()
                Log.i("ClemRegistration", "requestId=$requestId flow=${mode.name.lowercase()} completed")
            } catch (_: GetCredentialCancellationException) {
                Log.i("ClemRegistration", "requestId=$requestId Google chooser cancelled")
                screen = RegistrationState.SignedOut
            } catch (ex: GetCredentialException) {
                Log.e("ClemRegistration", "requestId=$requestId Google credential failed type=${ex.javaClass.simpleName} providerType=${ex.type}")
                screen = RegistrationState.Error("Google sign-in did not complete. Please try again.", retryMode = mode)
            } catch (ex: ApiException) {
                Log.e("ClemRegistration", "requestId=$requestId flow=${mode.name.lowercase()} API failed stage=$stage httpStatus=${ex.status}")
                screen = RegistrationState.Error(
                    when (ex.status) {
                        401 -> if (mode == GoogleAuthMode.LOGIN) "No account found for this Google sign-in, or sign-in expired. Try again or create an account."
                            else "Google sign-in expired. Please try again."
                        503 -> "Google sign-in is not configured on the server yet."
                        else -> if (mode == GoogleAuthMode.LOGIN) "Could not sign in. Please try again."
                            else "Could not create your account. Please try again."
                    }, retryMode = mode
                )
            } catch (ex: Exception) {
                Log.e("ClemRegistration", "requestId=$requestId flow=${mode.name.lowercase()} failed stage=$stage type=${ex.javaClass.simpleName}")
                screen = RegistrationState.Error(when (stage) {
                    "challenge" -> "Can't connect right now. Check your connection and try again."
                    "google-credential" -> "Google sign-in isn't available right now. Please try again."
                    "server-exchange" -> "Could not finish account setup with the server. Please try again."
                    else -> "Could not save your session on this device. Please try again."
                }, retryMode = mode)
            }
        }
    }

    private fun requestLocalNetworkPermissionIfNeeded(onGranted: () -> Unit, onDenied: () -> Unit): Boolean {
        if (!BuildConfig.DEBUG || Build.VERSION.SDK_INT < 37) return false
        val host = try { URI(BuildConfig.API_BASE_URL).host.orEmpty() } catch (_: Exception) { "" }
        val localHost = host.startsWith("192.168.") || host.startsWith("10.") ||
            Regex("^172\\.(1[6-9]|2[0-9]|3[01])\\.").containsMatchIn(host)
        if (!localHost || checkSelfPermission(Manifest.permission.ACCESS_LOCAL_NETWORK) == PackageManager.PERMISSION_GRANTED) return false
        Log.i("ClemRegistration", "Requesting local API network permission")
        afterLocalNetworkPermission = onGranted
        onLocalNetworkPermissionDenied = onDenied
        localNetworkPermission.launch(Manifest.permission.ACCESS_LOCAL_NETWORK)
        return true
    }

    private fun signOut() {
        val signedIn = screen as? RegistrationState.SignedIn ?: return
        screen = RegistrationState.Loading
        lifecycleScope.launch {
            val token = sessionStore.read()
            try {
                if (token != null && FirebaseApp.getApps(applicationContext).isNotEmpty()) {
                    try { apiClient.request("DELETE", "/api/v1/devices/current/push-token", bearer = token) }
                    catch (_: Exception) { }
                }
                if (token != null) api.logout(token)
                sessionStore.clear()
                stopSync()
                deviceUi = DeviceUiState()
                try { credentials.clearCredentialState(ClearCredentialStateRequest()) } catch (_: Exception) { }
                screen = RegistrationState.SignedOut
            } catch (ex: ApiException) {
                if (ex.status == 401) {
                    sessionStore.clear()
                    stopSync()
                    deviceUi = DeviceUiState()
                    screen = RegistrationState.SignedOut
                } else {
                    screen = signedIn.copy(error = "Could not sign out. Please try again when connected.")
                }
            } catch (_: Exception) {
                screen = signedIn.copy(error = "Could not sign out. Please try again when connected.")
            }
        }
    }

    private fun refreshDevices() {
        if (screen !is RegistrationState.SignedIn) return
        deviceUi = deviceUi.copy(loading = true, error = null)
        lifecycleScope.launch {
            val token = sessionStore.read() ?: run {
                screen = RegistrationState.SignedOut
                return@launch
            }
            try {
                deviceUi = DeviceUiState(devices = deviceApi.list(token), loading = false)
            } catch (ex: ApiException) {
                if (ex.status == 401) {
                    sessionStore.clear()
                    stopSync()
                    screen = RegistrationState.SignedOut
                } else {
                    deviceUi = deviceUi.copy(loading = false, error = "Could not load devices. Please try again.")
                }
            } catch (ex: Exception) {
                Log.e("ClemDevices", "Device list failed type=${ex.javaClass.simpleName}")
                deviceUi = deviceUi.copy(loading = false, error = "Could not load devices. Please try again.")
            }
        }
    }

    private fun removeDevice(device: RegisteredDevice) {
        if (screen !is RegistrationState.SignedIn || deviceUi.removingId != null) return
        deviceUi = deviceUi.copy(removingId = device.id, error = null)
        lifecycleScope.launch {
            val token = sessionStore.read() ?: run {
                screen = RegistrationState.SignedOut
                return@launch
            }
            try {
                deviceApi.remove(token, device.id)
                Log.i("ClemDevices", "Device removed id=${device.id} current=${device.current}")
                if (device.current) {
                    sessionStore.clear()
                    stopSync()
                    deviceUi = DeviceUiState()
                    try { credentials.clearCredentialState(ClearCredentialStateRequest()) } catch (_: Exception) { }
                    screen = RegistrationState.SignedOut
                } else {
                    deviceUi = deviceUi.copy(removingId = null)
                    refreshDevices()
                }
            } catch (ex: ApiException) {
                if (ex.status == 401) {
                    sessionStore.clear()
                    stopSync()
                    screen = RegistrationState.SignedOut
                } else {
                    deviceUi = deviceUi.copy(removingId = null, error = "Could not remove device. Please try again.")
                }
            } catch (ex: Exception) {
                Log.e("ClemDevices", "Device removal failed type=${ex.javaClass.simpleName}")
                deviceUi = deviceUi.copy(removingId = null, error = "Could not remove device. Please try again.")
            }
        }
    }

    private fun startSync(userId: String, token: String) {
        syncStore.activate(userId)
        SyncScheduler.start(applicationContext)
        syncSocket.start(token)
        if (FirebaseApp.getApps(applicationContext).isNotEmpty()) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { pushToken ->
                lifecycleScope.launch {
                    try {
                        apiClient.request("PUT", "/api/v1/devices/current/push-token",
                            org.json.JSONObject().put("token", pushToken), bearer = token)
                    } catch (ex: Exception) {
                        Log.w("ClemSync", "push token registration failed type=${ex.javaClass.simpleName}")
                    }
                }
            }
        }
    }

    private fun stopSync() {
        syncSocket.stop()
        syncStore.deactivate()
        SyncScheduler.stop(applicationContext)
    }

    override fun onDestroy() {
        syncSocket.stop()
        super.onDestroy()
    }
}

private enum class GoogleAuthMode { REGISTER, LOGIN }

private sealed interface RegistrationState {
    data object Loading : RegistrationState
    data object SignedOut : RegistrationState
    data class SignedIn(val user: RegisteredUser, val error: String? = null) : RegistrationState
    data class Error(val message: String, val retryRestore: Boolean = false,
                     val retryMode: GoogleAuthMode = GoogleAuthMode.REGISTER) : RegistrationState
}

@Composable
private fun RegistrationContent(
    state: RegistrationState,
    deviceState: DeviceUiState,
    configured: Boolean,
    onRegister: () -> Unit,
    onLogin: () -> Unit,
    onRetryAuth: (GoogleAuthMode) -> Unit,
    onRetry: () -> Unit,
    onSignOut: () -> Unit,
    onRefreshDevices: () -> Unit,
    onRemoveDevice: (RegisteredDevice) -> Unit,
    modifier: Modifier = Modifier,
) {
    Column(
        modifier = modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(24.dp),
        verticalArrangement = Arrangement.Center,
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Surface(color = Peach, shape = MaterialTheme.shapes.extraLarge, modifier = Modifier.size(208.dp)) {
            Box(contentAlignment = Alignment.Center) { ClementineIllustration() }
        }
        Spacer(Modifier.height(32.dp))
        Text("Hey, I'm Clem.", style = MaterialTheme.typography.headlineMedium, fontWeight = FontWeight.SemiBold)
        Spacer(Modifier.height(12.dp))
        Text(
            "Let's notice your digital habits and make room for what matters to you.",
            style = MaterialTheme.typography.bodyLarge,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
        )
        Spacer(Modifier.height(36.dp))
        when (state) {
            RegistrationState.Loading -> CircularProgressIndicator()
            RegistrationState.SignedOut -> {
                if (!configured) {
                    Text("Google sign-in needs a Web client ID before you can continue.",
                        textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.error)
                    Spacer(Modifier.height(16.dp))
                }
                Button(onClick = onRegister, enabled = configured, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text("Create account with Google")
                }
                Spacer(Modifier.height(12.dp))
                OutlinedButton(onClick = onLogin, enabled = configured, modifier = Modifier.fillMaxWidth().height(52.dp)) {
                    Text("Sign in with Google")
                }
                Spacer(Modifier.height(12.dp))
                Text("One step at a time. No shame, no scores.",
                    style = MaterialTheme.typography.bodySmall, textAlign = TextAlign.Center)
            }
            is RegistrationState.SignedIn -> {
                Text("You're in, ${state.user.displayName}.", style = MaterialTheme.typography.titleLarge)
                Spacer(Modifier.height(8.dp))
                Text("Your account is ready.", style = MaterialTheme.typography.bodyMedium)
                if (state.error != null) {
                    Spacer(Modifier.height(12.dp))
                    Text(state.error, color = MaterialTheme.colorScheme.error, textAlign = TextAlign.Center)
                }
                Spacer(Modifier.height(24.dp))
                OutlinedButton(onClick = onSignOut) { Text("Sign out") }
                DeviceManagementContent(deviceState, onRefreshDevices, onRemoveDevice)
            }
            is RegistrationState.Error -> {
                Text(state.message, textAlign = TextAlign.Center, color = MaterialTheme.colorScheme.error)
                Spacer(Modifier.height(16.dp))
                Button(onClick = { if (state.retryRestore) onRetry() else onRetryAuth(state.retryMode) },
                    enabled = state.retryRestore || configured,
                    modifier = Modifier.fillMaxWidth()) { Text("Try again") }
            }
        }
    }
}

@Composable
private fun ClementineIllustration() {
    Canvas(Modifier.size(130.dp)) {
        drawCircle(Clementine, radius = size.minDimension * 0.39f, center = center.copy(y = center.y + 8.dp.toPx()))
        val leaf = Path().apply {
            moveTo(center.x + 2.dp.toPx(), center.y - 42.dp.toPx())
            quadraticTo(center.x + 44.dp.toPx(), center.y - 72.dp.toPx(), center.x + 47.dp.toPx(), center.y - 38.dp.toPx())
            quadraticTo(center.x + 23.dp.toPx(), center.y - 27.dp.toPx(), center.x + 2.dp.toPx(), center.y - 42.dp.toPx())
            close()
        }
        drawPath(leaf, Color(0xFF548664))
        drawCircle(Color(0xFFFFB38A), radius = 7.dp.toPx(), center = center.copy(x = center.x - 18.dp.toPx(), y = center.y - 2.dp.toPx()))
    }
}
