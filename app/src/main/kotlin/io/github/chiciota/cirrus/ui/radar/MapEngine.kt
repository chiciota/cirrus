package io.github.chiciota.cirrus.ui.radar

import android.content.Context
import dagger.hilt.android.qualifiers.ApplicationContext
import javax.inject.Inject
import javax.inject.Singleton
import okhttp3.OkHttpClient
import org.maplibre.android.MapLibre
import org.maplibre.android.module.http.HttpRequestUtil

/** Starts the map library the first time a map is opened, never at app start. */
interface MapEngine {
    /** False when the native library cannot run on this phone. Call it on the main thread. */
    fun start(): Boolean
}

@Singleton
class MapLibreEngine @Inject constructor(
    @param:ApplicationContext private val context: Context,
    private val okHttpClient: OkHttpClient,
) : MapEngine {

    private val isRunning: Boolean by lazy(LazyThreadSafetyMode.NONE) {
        try {
            MapLibre.getInstance(context)
            HttpRequestUtil.setOkHttpClient(okHttpClient)
            true
        } catch (_: LinkageError) {
            false
        }
    }

    override fun start(): Boolean = isRunning
}
