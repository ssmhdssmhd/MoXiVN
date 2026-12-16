package com.v2ray.ang.handler

import android.os.SystemClock
import com.v2ray.ang.AppConfig
import com.v2ray.ang.util.LogUtil
import okhttp3.Credentials
import okhttp3.OkHttpClient
import okhttp3.Request
import java.net.InetSocketAddress
import java.net.Proxy
import java.util.concurrent.TimeUnit

/**
 * Measures the download speed of the currently connected server. VPN and root modes route the
 * socket through the tunnel, proxy mode uses the local SOCKS inbound.
 */
object ServerSpeedTester {
    private const val TEST_URL = "https://speed.cloudflare.com/__down?bytes=25000000"
    private const val MAX_DURATION_MS = 6000L
    private const val CONNECT_TIMEOUT_SECONDS = 8L

    fun measure(): Long {
        val builder = OkHttpClient.Builder()
            .connectTimeout(CONNECT_TIMEOUT_SECONDS, TimeUnit.SECONDS)
            .readTimeout(MAX_DURATION_MS, TimeUnit.MILLISECONDS)
            .callTimeout(MAX_DURATION_MS + 3000L, TimeUnit.MILLISECONDS)

        if (!SettingsManager.isVpnMode() && !SettingsManager.isRootMode()) {
            val port = SettingsManager.getSocksPort()
            builder.proxy(Proxy(Proxy.Type.SOCKS, InetSocketAddress("127.0.0.1", port)))
            val username = SettingsManager.getSocksUsername()
            val password = SettingsManager.getSocksPassword()
            if (!username.isNullOrBlank() && !password.isNullOrBlank()) {
                builder.proxyAuthenticator { _, response ->
                    if (response.request.header("Proxy-Authorization") != null) {
                        null
                    } else {
                        response.request.newBuilder()
                            .header("Proxy-Authorization", Credentials.basic(username, password))
                            .build()
                    }
                }
            }
        }

        return runCatching {
            val request = Request.Builder().url(TEST_URL).build()
            builder.build().newCall(request).execute().use { response ->
                if (!response.isSuccessful) return@use 0L
                response.body.byteStream().use { input ->
                    val buffer = ByteArray(64 * 1024)
                    var total = 0L
                    val start = SystemClock.elapsedRealtime()
                    while (true) {
                        val read = input.read(buffer)
                        if (read <= 0) break
                        total += read
                        if (SystemClock.elapsedRealtime() - start >= MAX_DURATION_MS) break
                    }
                    val elapsed = (SystemClock.elapsedRealtime() - start).coerceAtLeast(1L)
                    total * 1000L / elapsed
                }
            }
        }.getOrElse {
            LogUtil.e(AppConfig.TAG, "Failed to measure the current server download speed", it)
            0L
        }
    }
}
