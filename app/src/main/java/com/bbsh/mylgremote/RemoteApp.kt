package com.bbsh.mylgremote

import android.app.Application
import android.content.Context
import androidx.lifecycle.DefaultLifecycleObserver
import androidx.lifecycle.LifecycleOwner
import androidx.lifecycle.ProcessLifecycleOwner
import coil3.ImageLoader
import coil3.PlatformContext
import coil3.SingletonImageLoader
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import com.bbsh.mylgremote.data.prefs.TvPrefs
import com.bbsh.mylgremote.data.tv.LocalNetworkTls
import com.bbsh.mylgremote.data.tv.TvDiscovery
import com.bbsh.mylgremote.data.tv.TvRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.launch

/** Manual dependency container. */
class AppContainer(context: Context) {
    val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)
    val http = LocalNetworkTls.client()
    val prefs = TvPrefs(context)
    val discovery = TvDiscovery(context)
    val repository = TvRepository(http, prefs, scope)
}

class RemoteApp : Application(), SingletonImageLoader.Factory {
    lateinit var container: AppContainer
        private set

    override fun onCreate() {
        super.onCreate()
        container = AppContainer(this)
        container.scope.launch { container.prefs.migrateToEncrypted() }
        // Stay connected while any activity of the app is in the foreground.
        ProcessLifecycleOwner.get().lifecycle.addObserver(object : DefaultLifecycleObserver {
            override fun onStart(owner: LifecycleOwner) = container.repository.acquire()
            override fun onStop(owner: LifecycleOwner) = container.repository.release()
        })
    }

    override fun newImageLoader(context: PlatformContext): ImageLoader =
        ImageLoader.Builder(context)
            .components { add(OkHttpNetworkFetcherFactory(callFactory = { container.http })) }
            .build()
}

val Context.container: AppContainer get() = (applicationContext as RemoteApp).container
