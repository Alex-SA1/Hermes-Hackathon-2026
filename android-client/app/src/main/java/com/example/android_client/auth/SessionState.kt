package com.example.android_client.auth

enum class GoogleAuthMode { REGISTER, LOGIN }

sealed interface SessionState {
    data object Loading : SessionState
    data object SignedOut : SessionState
    data class SignedIn(val user: RegisteredUser, val signingOut: Boolean = false,
                        val error: String? = null) : SessionState
    data class Error(val message: String, val retryRestore: Boolean = false,
                     val retryMode: GoogleAuthMode = GoogleAuthMode.REGISTER) : SessionState
}
