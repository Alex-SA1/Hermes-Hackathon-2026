package com.example.android_client

import android.app.Application
import com.example.android_client.core.AppContainer

/** Lives as long as the app process, so screens and background workers share one [AppContainer]. */
class ClemenTimeApplication : Application() {
    val container by lazy { AppContainer(this) }
}
