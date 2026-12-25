package com.example.core

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import java.io.InterruptedIOException
import java.net.ConnectException
import java.net.SocketTimeoutException
import java.net.URI
import java.net.UnknownHostException
import java.security.cert.CertificateException
import javax.net.ssl.SSLException
import javax.net.ssl.SSLHandshakeException

object NetworkSecurityHelper {

    fun isNetworkAvailable(context: Context): Boolean {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return true
        val network = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(network) ?: return false
        return caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) && (
            caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ||
                caps.hasTransport(NetworkCapabilities.TRANSPORT_VPN)
            )
    }

    fun observeNetworkConnectivity(context: Context): Flow<Boolean> = callbackFlow {
        val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
        if (cm == null) {
            trySend(true)
            close()
            return@callbackFlow
        }

        val updateOnlineState = {
            trySend(isNetworkAvailable(context))
        }

        updateOnlineState()

        val callback = object : ConnectivityManager.NetworkCallback() {
            override fun onAvailable(network: Network) {
                updateOnlineState()
            }

            override fun onLost(network: Network) {
                updateOnlineState()
            }

            override fun onUnavailable() {
                trySend(false)
            }

            override fun onCapabilitiesChanged(network: Network, networkCapabilities: NetworkCapabilities) {
                val hasInternet = networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                trySend(hasInternet && isNetworkAvailable(context))
            }
        }

        val request = NetworkRequest.Builder()
            .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
            .build()

        val registered = runCatching {
            cm.registerNetworkCallback(request, callback)
            true
        }.getOrDefault(false)

        if (!registered) {
            runCatching { cm.registerDefaultNetworkCallback(callback) }
        }

        awaitClose {
            runCatching { cm.unregisterNetworkCallback(callback) }
        }
    }.distinctUntilChanged()

    fun isLoopbackOrPrivateHost(host: String): Boolean {
        val clean = host.trim().lowercase().removeSurrounding("[", "]")
        if (clean.isEmpty()) return false
        if (clean == "localhost" || clean == "127.0.0.1" || clean == "::1") return true
        if (clean.startsWith("10.") || clean.startsWith("192.168.")) return true
        if (clean.startsWith("100.")) {
            val second = clean.removePrefix("100.").substringBefore(".").toIntOrNull()
            if (second != null && second in 64..127) return true
        }
        if (clean.startsWith("172.")) {
            val second = clean.removePrefix("172.").substringBefore(".").toIntOrNull()
            if (second != null && second in 16..31) return true
        }
        return false
    }

    fun enforceHttpsExternalUrl(rawUrl: String): String {
        val trimmed = rawUrl.trim()
        if (!trimmed.startsWith("http://", ignoreCase = true)) return trimmed
        val parsed = runCatching { URI(trimmed) }.getOrNull() ?: return trimmed
        val host = parsed.host.orEmpty()
        return if (host.isNotBlank() && !isLoopbackOrPrivateHost(host)) {
            "https://" + trimmed.substring(7)
        } else {
            trimmed
        }
    }

    fun classifyFriendlyNetworkError(
        error: Throwable,
        isOfflineNow: Boolean,
        isAdmin: Boolean
    ): String {
        val chain = generateSequence(error) { it.cause }.toList()
        val combinedMessages = chain.mapNotNull { it.message }.joinToString(" | ")
        val lowerMsg = combinedMessages.lowercase()

        if ("cleartext http traffic" in lowerMsg || "cleartext communication" in lowerMsg) {
            return "Insecure HTTP connection was blocked by Firechat TLS security policy. Please use an HTTPS URL."
        }
        if (chain.any { it is SSLHandshakeException || it is SSLException || it is CertificateException }) {
            return "Secure TLS connection failed (certificate or network proxy issue). Try switching networks or disabling VPN/proxy, then tap Retry."
        }
        if (isOfflineNow || chain.any { it is UnknownHostException || it is ConnectException }) {
            return "No internet connection or server unreachable. Reconnect to Wi-Fi/mobile data and tap Retry."
        }
        if (chain.any { it is SocketTimeoutException || it is InterruptedIOException }) {
            return "Connection timed out waiting for the AI server. Tap Retry or switch to Low/Chat mode for a faster reply."
        }

        val fallbackRaw = error.localizedMessage ?: "Operation failed. Please check your connection and try again."
        return SecretRedactor.sanitizeForUser(fallbackRaw, isAdmin)
    }
}
