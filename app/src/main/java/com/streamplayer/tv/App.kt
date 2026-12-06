package com.streamplayer.tv

import android.app.Application
import android.content.Context
import coil.Coil
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.streamplayer.tv.data.NetworkModule

class App : Application(), ImageLoaderFactory {

    override fun newImageLoader(): ImageLoader = buildImageLoader(this)

    companion object {
        /** ImageLoader di Coil che usa lo stesso OkHttpClient (incluso l'eventuale proxy Tor). */
        fun buildImageLoader(context: Context): ImageLoader {
            val appContext = context.applicationContext
            return ImageLoader.Builder(appContext)
                .okHttpClient { NetworkModule.client(appContext) }
                .crossfade(true)
                .respectCacheHeaders(false)
                .build()
        }

        /** Da chiamare quando cambia l'impostazione del proxy. */
        fun refreshImageLoader(context: Context) {
            Coil.setImageLoader(buildImageLoader(context))
        }
    }
}
