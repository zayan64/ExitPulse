package com.example.data.network

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import com.example.data.model.DeviceNetworkSnapshot
import java.net.Inet4Address

object DeviceNetworkInspector {
  fun inspect(context: Context): DeviceNetworkSnapshot {
    val cm = context.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager
      ?: return DeviceNetworkSnapshot(
        isConnected = false,
        hasVpnTransport = false,
        transportLabel = "Unavailable",
        localIp = "—",
        isMetered = false,
        dnsCount = 0,
      )

    val activeNetwork = cm.activeNetwork
      ?: return DeviceNetworkSnapshot(
        isConnected = false,
        hasVpnTransport = false,
        transportLabel = "Offline",
        localIp = "—",
        isMetered = false,
        dnsCount = 0,
      )

    val capabilities = cm.getNetworkCapabilities(activeNetwork)
    val linkProperties = cm.getLinkProperties(activeNetwork)

    val hasInternet = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET) == true ||
      capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
    val hasVpn = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true
    val hasWifi = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true
    val hasCellular = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true
    val hasEthernet = capabilities?.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET) == true
    val isMetered = capabilities?.hasCapability(NetworkCapabilities.NET_CAPABILITY_NOT_METERED) == false

    val baseTransport = when {
      hasWifi -> "Wi-Fi"
      hasCellular -> "Cellular"
      hasEthernet -> "Ethernet"
      else -> "Network"
    }
    val transportLabel = if (hasVpn) "VPN • $baseTransport" else baseTransport

    val localIp = linkProperties?.linkAddresses
      ?.map { it.address }
      ?.firstOrNull { !it.isLoopbackAddress && it is Inet4Address }
      ?.hostAddress
      ?: linkProperties?.linkAddresses
        ?.map { it.address }
        ?.firstOrNull { !it.isLoopbackAddress }
        ?.hostAddress
      ?: "—"

    val dnsCount = linkProperties?.dnsServers?.size ?: 0

    return DeviceNetworkSnapshot(
      isConnected = hasInternet,
      hasVpnTransport = hasVpn,
      transportLabel = transportLabel,
      localIp = localIp,
      isMetered = isMetered,
      dnsCount = dnsCount,
    )
  }
}
