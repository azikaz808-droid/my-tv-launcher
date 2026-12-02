package ru.azik.mytvlauncher.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities

enum class NetworkKind { WIFI, ETHERNET, MOBILE, OTHER, NONE }

data class NetworkState(
    val online: Boolean,
    val kind: NetworkKind,
    val label: String
)

/**
 * Текущее активное соединение — для индикатора в правом верхнем углу.
 * На приставке это обычно Wi-Fi или Ethernet (LAN).
 */
object NetworkStatus {

    fun read(context: Context): NetworkState {
        val manager = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
            ?: return NetworkState(false, NetworkKind.NONE, "Нет сети")

        val network = manager.activeNetwork ?: return NetworkState(false, NetworkKind.NONE, "Нет сети")
        val capabilities = manager.getNetworkCapabilities(network)
            ?: return NetworkState(false, NetworkKind.NONE, "Нет сети")

        val online = capabilities.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)

        return when {
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) ->
                NetworkState(online, NetworkKind.ETHERNET, "LAN")
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ->
                NetworkState(online, NetworkKind.WIFI, "Wi-Fi")
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) ->
                NetworkState(online, NetworkKind.MOBILE, "LTE")
            capabilities.hasTransport(NetworkCapabilities.TRANSPORT_VPN) ->
                NetworkState(online, NetworkKind.OTHER, "VPN")
            else -> NetworkState(online, NetworkKind.OTHER, "Сеть")
        }
    }
}
