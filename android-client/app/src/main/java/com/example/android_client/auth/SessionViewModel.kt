package com.example.android_client.auth

import android.app.Application
import android.util.Log
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.credentials.ClearCredentialStateRequest
import androidx.credentials.CredentialManager
import androidx.credentials.exceptions.GetCredentialCancellationException
import androidx.credentials.exceptions.GetCredentialException
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.android_client.core.AccountPreferences
import com.example.android_client.device.DeviceApi
import com.example.android_client.device.ChromePairingRequest
import com.example.android_client.device.DeviceIdentityStore
import com.example.android_client.device.DeviceUiState
import com.example.android_client.device.RegisteredDevice
import com.example.android_client.network.ApiClient
import com.example.android_client.network.ApiException
import com.example.android_client.onboarding.ONBOARDING_DONE_FLAG
import com.example.android_client.sync.SyncScheduler
import com.example.android_client.sync.SyncSocket
import com.example.android_client.sync.RelayKeys
import com.google.firebase.FirebaseApp
import com.google.firebase.messaging.FirebaseMessaging
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import org.json.JSONObject
import java.util.UUID

/** Who is signed in, and their devices. Outlives screen rotation, unlike the activity. */
class SessionViewModel(application: Application) : AndroidViewModel(application) {
    private val apiClient = ApiClient()
    private val api = AuthApi(apiClient)
    private val deviceApi = DeviceApi(apiClient)
    private val relayKeys = RelayKeys(application)
    private val deviceIdentity = DeviceIdentityStore(application)
    private val sessionStore = SecureSessionStore(application)
    private val syncSocket = SyncSocket(application)
    private val credentials = CredentialManager.create(application)

    var state by mutableStateOf<SessionState>(SessionState.Loading)
        private set
    var devices by mutableStateOf(DeviceUiState())
        private set

    /**
     * Opens a saved session straight away, without the network: the user's data is on this phone.
     * Returns false when there is no session, so there is nothing to check with the server.
     */
    fun openSavedSession(): Boolean {
        Log.i(TAG, "Session restore started")
        if (sessionStore.read() == null) {
            Log.i(TAG, "Session restore finished result=no_local_session")
            state = SessionState.SignedOut
            return false
        }
        val user = sessionStore.readUser()
        state = if (user == null) SessionState.Loading else SessionState.SignedIn(user)
        return true
    }

    /** Checks the saved session with the server. Only a refusal signs the user out, never a lost connection. */
    suspend fun verifySession() {
        val token = sessionStore.read() ?: run {
            state = SessionState.SignedOut
            return
        }
        try {
            val user = api.me(token)
            sessionStore.saveDeviceId(deviceApi.registerCurrent(token, deviceIdentity.descriptor()))
            if (sessionStore.read() != token) return // Signed out while we were asking.
            sessionStore.saveUser(user)
            state = SessionState.SignedIn(user)
            startSync(user.id, token)
            refreshDevices()
            Log.i(TAG, "Session restore finished result=authenticated")
        } catch (ex: CancellationException) {
            throw ex
        } catch (ex: ApiException) {
            Log.w(TAG, "Session restore failed httpStatus=${ex.status}")
            if (sessionStore.read() != token) return
            if (ex.status == 401 || ex.status == 403) closeSession()
            else stayOfflineOr("Could not check your account. Please try again.")
        } catch (ex: Exception) {
            Log.e(TAG, "Session restore failed type=${ex.javaClass.simpleName}")
            if (sessionStore.read() != token) return
            stayOfflineOr("Could not connect. Please try again.")
        }
    }

    /** Keeps a known user in the app. Shows [message] only when we don't know who the session belongs to. */
    fun stayOfflineOr(message: String) {
        val signedIn = state as? SessionState.SignedIn
        val token = sessionStore.read()
        if (signedIn == null || token == null) {
            state = SessionState.Error(message, retryRestore = true)
            return
        }
        devices = devices.copy(loading = false, error = "Could not load devices. Please try again.")
        startSync(signedIn.user.id, token)
    }

    fun showSignInError(message: String, mode: GoogleAuthMode) {
        state = SessionState.Error(message, retryMode = mode)
    }

    /** [requestGoogleIdToken] shows Google's account picker, which needs the activity. */
    suspend fun authenticate(mode: GoogleAuthMode, requestGoogleIdToken: suspend (nonce: String) -> String) {
        state = SessionState.Loading
        val requestId = UUID.randomUUID().toString()
        val flow = mode.name.lowercase()
        var stage = "challenge"
        Log.i(TAG, "requestId=$requestId flow=$flow started")
        try {
            val nonce = api.challenge(requestId)
            Log.i(TAG, "requestId=$requestId flow=$flow challenge received")
            stage = "google-credential"
            val idToken = requestGoogleIdToken(nonce)
            Log.i(TAG, "requestId=$requestId Google credential received")
            stage = "server-exchange"
            val descriptor = deviceIdentity.descriptor()
            val session = when (mode) {
                GoogleAuthMode.REGISTER -> api.register(idToken, nonce, descriptor, requestId)
                GoogleAuthMode.LOGIN -> api.login(idToken, nonce, descriptor, requestId)
            }
            Log.i(TAG, "requestId=$requestId server session received")
            stage = "session-storage"
            sessionStore.save(session.accessToken)
            sessionStore.saveDeviceId(session.deviceId)
            sessionStore.saveUser(session.user)
            state = SessionState.SignedIn(session.user)
            startSync(session.user.id, session.accessToken)
            refreshDevices()
            Log.i(TAG, "requestId=$requestId flow=$flow completed")
        } catch (ex: CancellationException) {
            throw ex
        } catch (_: GetCredentialCancellationException) {
            Log.i(TAG, "requestId=$requestId Google chooser cancelled")
            state = SessionState.SignedOut
        } catch (ex: GetCredentialException) {
            Log.e(TAG, "requestId=$requestId Google credential failed type=${ex.javaClass.simpleName} providerType=${ex.type}")
            showSignInError("Google sign-in did not complete. Please try again.", mode)
        } catch (ex: ApiException) {
            Log.e(TAG, "requestId=$requestId flow=$flow API failed stage=$stage httpStatus=${ex.status}")
            showSignInError(
                when (ex.status) {
                    401 -> if (mode == GoogleAuthMode.LOGIN) "No account found for this Google sign-in, or sign-in expired. Try again or create an account."
                        else "Google sign-in expired. Please try again."
                    503 -> "Google sign-in is not configured on the server yet."
                    else -> if (mode == GoogleAuthMode.LOGIN) "Could not sign in. Please try again."
                        else "Could not create your account. Please try again."
                }, mode
            )
        } catch (ex: Exception) {
            Log.e(TAG, "requestId=$requestId flow=$flow failed stage=$stage type=${ex.javaClass.simpleName}")
            showSignInError(when (stage) {
                "challenge" -> "Can't connect right now. Check your connection and try again."
                "google-credential" -> "Google sign-in isn't available right now. Please try again."
                "server-exchange" -> "Could not finish account setup with the server. Please try again."
                else -> "Could not save your session on this device. Please try again."
            }, mode)
        }
    }

    fun signOut() {
        val signedIn = state as? SessionState.SignedIn ?: return
        if (signedIn.signingOut) return
        state = signedIn.copy(signingOut = true, error = null)
        viewModelScope.launch {
            val token = sessionStore.read()
            try {
                if (token != null && FirebaseApp.getApps(getApplication()).isNotEmpty()) {
                    try { apiClient.request("DELETE", "/api/v1/devices/current/push-token", bearer = token) }
                    catch (_: Exception) { }
                }
                if (token != null) api.logout(token)
                closeSession()
                forgetGoogleAccount()
            } catch (ex: ApiException) {
                if (ex.status == 401) closeSession() else state = signedIn.copy(error = SIGN_OUT_FAILED)
            } catch (_: Exception) {
                state = signedIn.copy(error = SIGN_OUT_FAILED)
            }
        }
    }

    fun refreshDevices() {
        if (state !is SessionState.SignedIn) return
        devices = devices.copy(loading = true, error = null)
        viewModelScope.launch {
            val token = sessionStore.read() ?: run {
                closeSession()
                return@launch
            }
            try {
                val registered = deviceApi.list(token)
                val pending = deviceApi.pendingChromePairings(token)
                val userId = (state as? SessionState.SignedIn)?.user?.id ?: return@launch
                devices = DeviceUiState(devices = registered, pairings = pending,
                    approvedKeys = relayKeys.approved(userId), loading = false)
            } catch (ex: ApiException) {
                if (ex.status == 401) closeSession()
                else devices = devices.copy(loading = false, error = "Could not load devices. Please try again.")
            } catch (ex: Exception) {
                Log.e("ClemDevices", "Device list failed type=${ex.javaClass.simpleName}")
                devices = devices.copy(loading = false, error = "Could not load devices. Please try again.")
            }
        }
    }

    fun decideChromePairing(pairing: ChromePairingRequest, approve: Boolean) {
        if (state !is SessionState.SignedIn || devices.pairingActionId != null) return
        devices = devices.copy(pairingActionId = pairing.id, error = null)
        viewModelScope.launch {
            val token = sessionStore.read() ?: run { closeSession(); return@launch }
            try {
                val userId = (state as? SessionState.SignedIn)?.user?.id ?: return@launch
                val envelope = if (approve) withContext(Dispatchers.Default) {
                    relayKeys.wrapFor(userId, pairing.id, pairing.browserPublicKey)
                } else null
                deviceApi.decideChromePairing(token, pairing.id, approve, envelope)
                if (approve && envelope != null) withContext(Dispatchers.IO) {
                    relayKeys.rememberApproved(userId, pairing.id, pairing.displayName, envelope)
                }
                if (approve) runCatching { SyncScheduler.signal(getApplication()) }
                devices = devices.copy(pairingActionId = null)
                refreshDevices()
            } catch (ex: CancellationException) {
                throw ex
            } catch (ex: ApiException) {
                if (ex.status == 401) closeSession()
                else devices = devices.copy(pairingActionId = null,
                    error = "Could not ${if (approve) "approve" else "deny"} this request. Refresh and try again.")
            } catch (ex: Exception) {
                Log.e("ClemDevices", "Pairing decision failed type=${ex.javaClass.simpleName}")
                devices = devices.copy(pairingActionId = null, error = "Could not update this request. Try again.")
            }
        }
    }

    fun removeDevice(device: RegisteredDevice) {
        if (state !is SessionState.SignedIn || devices.removingId != null) return
        devices = devices.copy(removingId = device.id, error = null)
        viewModelScope.launch {
            val token = sessionStore.read() ?: run {
                closeSession()
                return@launch
            }
            try {
                deviceApi.remove(token, device.id)
                Log.i("ClemDevices", "Device removed id=${device.id} current=${device.current}")
                if (device.current) {
                    closeSession()
                    forgetGoogleAccount()
                } else {
                    devices = devices.copy(removingId = null)
                    refreshDevices()
                }
            } catch (ex: ApiException) {
                if (ex.status == 401) closeSession()
                else devices = devices.copy(removingId = null, error = "Could not remove device. Please try again.")
            } catch (ex: Exception) {
                Log.e("ClemDevices", "Device removal failed type=${ex.javaClass.simpleName}")
                devices = devices.copy(removingId = null, error = "Could not remove device. Please try again.")
            }
        }
    }

    /** Debug builds only: shows the signed-in app without Google or a server, for UI tests. */
    fun openTestAccount() {
        devices = DeviceUiState(loading = false)
        // UI tests should land on Today, not the onboarding wizard.
        AccountPreferences(getApplication(), TEST_USER_ID).setFlag(ONBOARDING_DONE_FLAG, true)
        val user = RegisteredUser(TEST_USER_ID, "Test account", null)
        // InterventionService and UsageCollectorService both gate startup on a persisted session;
        // without this they silently never start under a test account (no overlay, no detection).
        sessionStore.saveUser(user)
        state = SessionState.SignedIn(user)
    }

    /** Forgets the session on this phone. The account's database stays: it is the only copy of their data. */
    private fun closeSession() {
        sessionStore.clear()
        stopSync()
        devices = DeviceUiState()
        state = SessionState.SignedOut
    }

    private suspend fun forgetGoogleAccount() {
        try { credentials.clearCredentialState(ClearCredentialStateRequest()) } catch (_: Exception) { }
    }

    private fun startSync(userId: String, token: String) {
        SyncScheduler.start(getApplication())
        syncSocket.start(token)
        if (FirebaseApp.getApps(getApplication()).isNotEmpty()) {
            FirebaseMessaging.getInstance().token.addOnSuccessListener { pushToken ->
                viewModelScope.launch {
                    try {
                        apiClient.request("PUT", "/api/v1/devices/current/push-token",
                            JSONObject().put("token", pushToken), bearer = token)
                    } catch (ex: Exception) {
                        Log.w("ClemSync", "push token registration failed type=${ex.javaClass.simpleName}")
                    }
                }
            }
        }
    }

    private fun stopSync() {
        syncSocket.stop()
        SyncScheduler.stop(getApplication())
    }

    override fun onCleared() {
        syncSocket.stop()
    }

    private companion object {
        const val TAG = "ClemRegistration"
        const val SIGN_OUT_FAILED = "Could not sign out. Please try again when connected."
        const val TEST_USER_ID = "00000000-0000-0000-0000-000000000000"
    }
}
