package com.icegps.netlinkswitch.net

import android.Manifest
import android.content.Context
import android.content.pm.PackageManager
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.telephony.SubscriptionManager
import android.util.Log
import androidx.core.content.ContextCompat
import com.icegps.netlinkswitch.logic.LinkClassifier
import com.icegps.netlinkswitch.logic.LinkKind
import com.icegps.netlinkswitch.logic.TransportFacts
import java.util.concurrent.ConcurrentHashMap
import java.util.concurrent.CopyOnWriteArrayList
import java.util.concurrent.atomic.AtomicBoolean

data class LinkSnapshot(
    val kind: LinkKind,
    val dataSlot: Int?,
    val carrier: String?,
    val phonePermissionGranted: Boolean,
    val monitorFailed: Boolean,
) {
    companion object {
        val Unknown = LinkSnapshot(
            kind = LinkKind.NONE,
            dataSlot = null,
            carrier = null,
            phonePermissionGranted = false,
            monitorFailed = false,
        )
    }
}

class LinkMonitor(context: Context) {
    private val app = context.applicationContext
    private val connectivity = app.getSystemService(ConnectivityManager::class.java)
    private val subscriptions = app.getSystemService(SubscriptionManager::class.java)
    private val main = Handler(Looper.getMainLooper())
    private val listeners = CopyOnWriteArrayList<(LinkSnapshot) -> Unit>()
    private val started = AtomicBoolean(false)

    @Volatile
    var current: LinkSnapshot = LinkSnapshot.Unknown
        private set

    private val seenNetworks = ConcurrentHashMap.newKeySet<Network>()

    private val networkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) = publish()
        override fun onLost(network: Network) = publish()
        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) = publish()
    }

    private val censusCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            seenNetworks.add(network)
            publish()
        }

        override fun onLost(network: Network) {
            seenNetworks.remove(network)
            publish()
        }

        override fun onCapabilitiesChanged(network: Network, caps: NetworkCapabilities) {
            seenNetworks.add(network)
            publish()
        }
    }

    private val subscriptionListener = object : SubscriptionManager.OnSubscriptionsChangedListener() {
        override fun onSubscriptionsChanged() = publish()
    }

    fun start() {
        if (!started.compareAndSet(false, true)) return
        publishOnMain()
        try {
            connectivity.registerDefaultNetworkCallback(networkCallback)
            val census = android.net.NetworkRequest.Builder()
                .addCapability(NetworkCapabilities.NET_CAPABILITY_INTERNET)
                .build()
            connectivity.registerNetworkCallback(census, censusCallback)
        } catch (t: Throwable) {
            Log.e(TAG, "Default network callback failed", t)
            current = current.copy(monitorFailed = true)
            dispatch()
        }
        if (subscriptions != null) {
            try {
                if (Build.VERSION.SDK_INT >= 30) {
                    subscriptions.addOnSubscriptionsChangedListener(app.mainExecutor, subscriptionListener)
                } else {
                    @Suppress("DEPRECATION")
                    subscriptions.addOnSubscriptionsChangedListener(subscriptionListener)
                }
            } catch (t: Throwable) {
                Log.w(TAG, "Subscription listener not available", t)
            }
        }
    }

    fun refresh() = publish()

    fun addListener(listener: (LinkSnapshot) -> Unit): () -> Unit {
        listeners.add(listener)
        listener(current)
        return { listeners.remove(listener) }
    }

    private fun publish() {
        if (Looper.myLooper() == Looper.getMainLooper()) publishOnMain() else main.post { publishOnMain() }
    }

    private fun publishOnMain() {
        current = read()
        dispatch()
    }

    private fun dispatch() {
        val snapshot = current
        for (listener in listeners) listener(snapshot)
    }

    private fun read(): LinkSnapshot {
        val phoneGranted = ContextCompat.checkSelfPermission(
            app,
            Manifest.permission.READ_PHONE_STATE,
        ) == PackageManager.PERMISSION_GRANTED
        val slot = readSlot(phoneGranted)
        return try {
            val facts = readFacts(slot.slot)
            LinkSnapshot(
                kind = LinkClassifier.classify(facts),
                dataSlot = slot.slot,
                carrier = slot.carrier,
                phonePermissionGranted = phoneGranted,
                monitorFailed = false,
            )
        } catch (t: Throwable) {
            Log.e(TAG, "Reading the default network failed", t)
            LinkSnapshot(
                kind = LinkKind.NONE,
                dataSlot = slot.slot,
                carrier = slot.carrier,
                phonePermissionGranted = phoneGranted,
                monitorFailed = true,
            )
        }
    }

    private fun readFacts(slot: Int?): TransportFacts {
        val active = connectivity.activeNetwork
        val activeCaps = active?.let { connectivity.getNetworkCapabilities(it) }
        val others = seenNetworks.mapNotNull { network ->
            if (network == active) null else connectivity.getNetworkCapabilities(network)
        }
        return TransportFacts(
            hasDefaultNetwork = activeCaps != null,
            defaultHasWifi = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) == true,
            defaultHasCellular = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR) == true,
            defaultHasVpn = activeCaps?.hasTransport(NetworkCapabilities.TRANSPORT_VPN) == true,
            validatedWifiElsewhere = others.any { it.hasWifi() && it.validated() },
            validatedCellularElsewhere = others.any { it.hasCell() && it.validated() },
            wifiElsewhere = others.any { it.hasWifi() },
            cellularElsewhere = others.any { it.hasCell() },
            dataSlot = slot,
        )
    }

    private fun readSlot(phoneGranted: Boolean): SlotInfo {
        val subId = try {
            SubscriptionManager.getDefaultDataSubscriptionId()
        } catch (t: Throwable) {
            Log.w(TAG, "Default data subscription is unavailable", t)
            return SlotInfo(null, null)
        }
        if (subId == SubscriptionManager.INVALID_SUBSCRIPTION_ID) return SlotInfo(null, null)
        var slot: Int? = null
        try {
            val index = SubscriptionManager.getSlotIndex(subId)
            if (index != SubscriptionManager.INVALID_SIM_SLOT_INDEX && index >= 0) slot = index
        } catch (t: Throwable) {
            Log.w(TAG, "Slot index is unavailable", t)
        }
        var carrier: String? = null
        val sm = subscriptions
        if (phoneGranted && sm != null) {
            try {
                val info = sm.getActiveSubscriptionInfo(subId)
                if (slot == null) {
                    val fromInfo = info?.simSlotIndex ?: -1
                    if (fromInfo >= 0) slot = fromInfo
                }
                carrier = info?.carrierName?.toString()?.takeIf { it.isNotBlank() }
            } catch (t: SecurityException) {
                Log.w(TAG, "Subscription info requires phone permission", t)
            }
        }
        return SlotInfo(slot, carrier)
    }

    private fun NetworkCapabilities.hasWifi() = hasTransport(NetworkCapabilities.TRANSPORT_WIFI)
    private fun NetworkCapabilities.hasCell() = hasTransport(NetworkCapabilities.TRANSPORT_CELLULAR)
    private fun NetworkCapabilities.validated() = hasCapability(NetworkCapabilities.NET_CAPABILITY_VALIDATED)

    private data class SlotInfo(val slot: Int?, val carrier: String?)

    private companion object {
        const val TAG = "NetLinkSwitch"
    }
}
