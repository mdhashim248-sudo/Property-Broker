package com.example.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import kotlinx.coroutines.channels.awaitClose
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.callbackFlow
import kotlinx.coroutines.flow.distinctUntilChanged

/**
 * Observes real-time device internet connectivity via Android ConnectivityManager
 * so the UI can clearly indicate offline cached mode and sync recovery.
 */
object NetworkMonitor {
  fun isCurrentlyOnline(context: Context): Boolean {
    val cm =
      context.applicationContext.getSystemService(Context.CONNECTIVITY_SERVICE)
        as? ConnectivityManager ?: return true
    return runCatching {
      val activeNetwork = cm.activeNetwork ?: return@runCatching false
      val caps = cm.getNetworkCapabilities(activeNetwork) ?: return@runCatching false
      caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
        caps.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
    }.getOrDefault(true)
  }

  fun observeIsOnline(context: Context): Flow<Boolean> =
    callbackFlow {
      val appContext = context.applicationContext
      val cm =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      if (cm == null) {
        trySend(true)
        awaitClose {}
        return@callbackFlow
      }

      fun emitCurrent() {
        trySend(isCurrentlyOnline(appContext))
      }

      emitCurrent()

      val callback =
        object : ConnectivityManager.NetworkCallback() {
          override fun onAvailable(network: Network) {
            emitCurrent()
          }

          override fun onLost(network: Network) {
            emitCurrent()
          }

          override fun onCapabilitiesChanged(
            network: Network,
            networkCapabilities: NetworkCapabilities,
          ) {
            val validated =
              networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) &&
                networkCapabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)
            trySend(validated)
          }

          override fun onUnavailable() {
            trySend(false)
          }
        }

      val registered =
        runCatching {
          cm.registerDefaultNetworkCallback(callback)
          true
        }.getOrDefault(false)

      awaitClose {
        if (registered) {
          runCatching { cm.unregisterNetworkCallback(callback) }
        }
      }
    }.distinctUntilChanged()
}
