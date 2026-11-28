package com.landenlabs.all_devpages.data

import android.content.Context
import android.net.ConnectivityManager
import android.net.NetworkCapabilities
import android.net.wifi.WifiManager
import android.os.Build
import com.landenlabs.all_devpages.model.InfoNode
import com.landenlabs.all_devpages.model.info
import java.net.NetworkInterface

private val capNames by lazy { intConstants(NetworkCapabilities::class.java, "NET_CAPABILITY_") }
private val transportNames by lazy { intConstants(NetworkCapabilities::class.java, "TRANSPORT_") }

@Suppress("DEPRECATION")
fun connectivityInfo(context: Context): List<InfoNode> {
    val cm = context.getSystemService(ConnectivityManager::class.java)
    val wm = context.applicationContext.getSystemService(WifiManager::class.java)
    val active = cm.activeNetwork
    return info {
        group("Active network", actions = SysActions.network(context)) {
            val caps = cm.getNetworkCapabilities(active)
            val s = netSnapshot(caps)
            item("Connected", s.connected)
            item("Transport", s.transport)
            item("Validated (internet)", s.validated)
            item("Metered", s.metered)
            item("Downstream estimate", "${s.downKbps / 1000} Mbps")
            item("Upstream estimate", "${s.upKbps / 1000} Mbps")
            s.rssi?.let { item("Signal", "$it dBm") }
            item("Data saver", when (cm.restrictBackgroundStatus) { 1 -> "disabled"; 2 -> "whitelisted"; 3 -> "enabled"; else -> "?" }, actions = SysActions.dataUsage(context))
        }
        cm.allNetworks.forEach { n ->
            val caps = cm.getNetworkCapabilities(n)
            val lp = cm.getLinkProperties(n)
            val netActs = when (caps?.let { transportName(it) }) {
                "Wi-Fi" -> SysActions.wifi(context); "Cellular" -> SysActions.mobileData(context); "VPN" -> SysActions.vpn(context)
                "Bluetooth" -> SysActions.bluetooth(context); else -> SysActions.network(context)
            }
            group("Network $n" + if (n == active) " (active)" else "", caps?.let { transportName(it) }, actions = netActs) {
                caps?.let { c ->
                    item("Transports", transportNames.filterKeys { c.hasTransport(it) }.values.toList())
                    item("Capabilities", capNames.filterKeys { runCatching { c.hasCapability(it) }.getOrDefault(false) }.values.sorted())
                }
                lp?.let { l ->
                    item("Interface", l.interfaceName)
                    item("Addresses", l.linkAddresses.map { it.toString() })
                    item("DNS servers", l.dnsServers.map { it.hostAddress })
                    item("Domains", l.domains)
                    if (Build.VERSION.SDK_INT >= 29) item("MTU", l.mtu)
                    if (Build.VERSION.SDK_INT >= 28) item("Private DNS", if (l.isPrivateDnsActive) (l.privateDnsServerName ?: "automatic") else "off", actions = SysActions.network(context))
                    item("HTTP proxy", l.httpProxy?.toString())
                    group("Routes") { l.routes.forEach { r -> item(r.destination.toString(), r.gateway?.hostAddress ?: "direct") } }
                }
            }
        }
        group("Wi-Fi", actions = SysActions.wifi(context)) {
            item("Enabled", wm.isWifiEnabled, actions = SysActions.wifi(context))
            item("5 GHz supported", wm.is5GHzBandSupported)
            if (Build.VERSION.SDK_INT >= 30) item("6 GHz supported", wm.is6GHzBandSupported)
            if (Build.VERSION.SDK_INT >= 29) item("WPA3 SAE supported", wm.isWpa3SaeSupported)
            if (Build.VERSION.SDK_INT >= 30) item("Wi-Fi 6 (11ax) standard supported", wm.isWifiStandardSupported(6))
            if (Build.VERSION.SDK_INT >= 33) item("Wi-Fi 7 (11be) standard supported", wm.isWifiStandardSupported(8))
            val ci = wm.connectionInfo
            item("Link speed", "${ci.linkSpeed} Mbps")
            item("Frequency", "${ci.frequency} MHz")
            item("RSSI", "${ci.rssi} dBm")
            item("SSID", ci.ssid, "Shows <unknown ssid> unless location permission is granted")
        }
    }
}

fun interfacesInfo(context: Context): List<InfoNode> = (NetworkInterface.getNetworkInterfaces()?.toList() ?: emptyList())
    .sortedWith(compareBy({ !it.isUp }, { it.name }))
    .map { ni ->
        val acts = when {
            ni.name.startsWith("wlan") -> SysActions.wifi(context)
            ni.name.startsWith("rmnet") || ni.name.startsWith("ccmni") -> SysActions.mobileData(context)
            ni.name.startsWith("tun") || ni.name.startsWith("ipsec") -> SysActions.vpn(context)
            else -> emptyList()
        }
        InfoNode(ni.name, if (ni.isUp) "up" else "down", actions = acts, children = info {
            item("Display name", ni.displayName)
            item("Index", ni.index)
            item("MTU", runCatching { ni.mtu }.getOrNull())
            item("Loopback", ni.isLoopback)
            item("Virtual", ni.isVirtual)
            item("Point-to-point", runCatching { ni.isPointToPoint }.getOrNull())
            item("Multicast", runCatching { ni.supportsMulticast() }.getOrNull())
            item("Hardware address", runCatching { ni.hardwareAddress?.joinToString(":") { "%02x".format(it) } }.getOrNull() ?: "hidden (Android 11+)")
            ni.interfaceAddresses.forEach { a -> item(if (a.address is java.net.Inet4Address) "IPv4" else "IPv6", "${a.address.hostAddress}/${a.networkPrefixLength}") }
        })
    }
