package com.streamplayer.tv.data

import android.content.Context
import okhttp3.OkHttpClient
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

/**
 * OkHttpClient condiviso da API, Coil e Media3.
 * Timeout generosi (30 s) e proxy SOCKS5 opzionale verso Orbot (127.0.0.1:9050).
 * Con un proxy SOCKS OkHttp passa il nome host non risolto: la risoluzione DNS
 * avviene quindi dentro Tor (funzionano anche gli indirizzi .onion).
 */
object NetworkModule {

    const val TOR_HOST = "127.0.0.1"
    const val TOR_PORT = 9050
    const val USER_AGENT = "XtreamPlayer/1.0 (Linux; Android)"
    private const val TIMEOUT_SECONDS = 30L

    @Volatile
    private var cachedClient: OkHttpClient? = null

    @Volatile
    private var cachedTor: Boolean? = null

    fun client(context: Context): OkHttpClient {
        val useTor = SessionStore(context).useTor
        synchronized(this) {
            val current = cachedClient
            if (current != null && cachedTor == useTor) return current

            val builder = OkHttpClient.Builder()
                .connectTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .readTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .writeTimeout(TIMEOUT_SECONDS, TimeUnit.SECONDS)
                .retryOnConnectionFailure(true)
                .followRedirects(true)
                .followSslRedirects(true)
                .addInterceptor { chain ->
                    val request = chain.request().newBuilder()
                        .header("User-Agent", USER_AGENT)
                        .build()
                    chain.proceed(request)
                }

            if (useTor) {
                builder.proxy(Proxy(Proxy.Type.SOCKS, InetSocketAddress(TOR_HOST, TOR_PORT)))
            }

            val newClient = builder.build()
            cachedClient = newClient
            cachedTor = useTor
            return newClient
        }
    }
}
