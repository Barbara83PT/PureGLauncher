package io.pureg.launcher.feature.dns

import android.app.Notification
import android.app.NotificationChannel
import android.app.NotificationManager
import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.ServiceInfo
import android.net.VpnService
import android.os.Build
import android.os.ParcelFileDescriptor
import androidx.core.content.ContextCompat
import io.pureg.launcher.MainActivity
import io.pureg.launcher.R
import io.pureg.launcher.core.coroutines.PureGCoroutineHandlers
import io.pureg.launcher.core.preferences.LauncherPreferencesRepository
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.FileInputStream
import java.io.FileOutputStream

/**
 * Fallback leve via VPN local exclusivamente para consultas DNS (rota /32 dedicada)
 * encaminhadas por DNS-over-TLS (porta 853) quando `WRITE_SECURE_SETTINGS` não está disponível.
 *
 * Auditoria [PERF-03]:
 * - Usa [DnsOverTlsForwarder] com semáforo (`permits = 6`), cache LRU TTL (256 entradas)
 *   e canal DoT persistente com reconexão automática;
 * - Promovido a `startForeground` discreto (`IMPORTANCE_LOW`) para estabilidade contínua.
 */
class PureGLocalDnsVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private var serviceScope: CoroutineScope? = null
    private var loopJob: Job? = null
    private var forwarder: DnsOverTlsForwarder? = null

    @Volatile
    private var targetHostname: String = DEFAULT_PRIVATE_DNS_HOST

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
            LauncherPreferencesRepository.cacheVpnAutoStartEnabledSync(this, false)
            shutdownVpn()
            stopSelf()
            return START_NOT_STICKY
        }

        val explicitHost = intent?.getStringExtra(EXTRA_HOSTNAME)
            ?.let(PrivateDnsValidator::normalizeHostname)
            ?.takeIf(PrivateDnsValidator::isValidHostname)
        val cachedHost = LauncherPreferencesRepository.readCachedVpnHostname(this)
            ?.let(PrivateDnsValidator::normalizeHostname)
            ?.takeIf(PrivateDnsValidator::isValidHostname)
        val requestedHost = explicitHost ?: cachedHost ?: DEFAULT_PRIVATE_DNS_HOST
        LauncherPreferencesRepository.cacheVpnHostnameSync(this, requestedHost)
        LauncherPreferencesRepository.cacheVpnAutoStartEnabledSync(this, true)
        targetHostname = requestedHost

        promoteToForeground(requestedHost)
        startTunnel()
        return START_STICKY
    }

    override fun onRevoke() {
        LauncherPreferencesRepository.cacheVpnAutoStartEnabledSync(this, false)
        shutdownVpn()
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        shutdownVpn()
        super.onDestroy()
    }

    private fun promoteToForeground(hostname: String) {
        ensureNotificationChannel()
        val openAppIntent = PendingIntent.getActivity(
            this,
            0,
            Intent(this, MainActivity::class.java).addFlags(
                Intent.FLAG_ACTIVITY_SINGLE_TOP or Intent.FLAG_ACTIVITY_CLEAR_TOP,
            ),
            PendingIntent.FLAG_IMMUTABLE,
        )
        val notification = Notification.Builder(this, NOTIFICATION_CHANNEL_ID)
            .setSmallIcon(R.mipmap.ic_launcher)
            .setContentTitle(getString(R.string.settings_private_dns_title))
            .setContentText(getString(R.string.dns_status_vpn_active, hostname))
            .setOngoing(true)
            .setContentIntent(openAppIntent)
            .build()

        runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
                startForeground(
                    FOREGROUND_NOTIFICATION_ID,
                    notification,
                    ServiceInfo.FOREGROUND_SERVICE_TYPE_SPECIAL_USE,
                )
            } else {
                startForeground(FOREGROUND_NOTIFICATION_ID, notification)
            }
        }
    }

    private fun ensureNotificationChannel() {
        val manager = getSystemService(NotificationManager::class.java) ?: return
        if (manager.getNotificationChannel(NOTIFICATION_CHANNEL_ID) != null) return
        val channel = NotificationChannel(
            NOTIFICATION_CHANNEL_ID,
            getString(R.string.settings_private_dns_title),
            NotificationManager.IMPORTANCE_LOW,
        ).apply {
            setShowBadge(false)
        }
        manager.createNotificationChannel(channel)
    }

    private fun startTunnel() {
        shutdownVpn(keepForeground = true)

        val builder = Builder()
            .setSession("PureG DNS")
            .setMtu(VPN_MTU)
            .addAddress(VIRTUAL_TUN_IP, 32)
            .addDnsServer(VIRTUAL_DNS_IP)
            .addRoute(VIRTUAL_DNS_IP, 32)
        runCatching { builder.addDisallowedApplication(packageName) }

        val pfd = runCatching { builder.establish() }.getOrNull()
        if (pfd == null) {
            LauncherPreferencesRepository.cacheVpnAutoStartEnabledSync(this, false)
            shutdownVpn()
            stopSelf()
            return
        }

        vpnInterface = pfd
        _isRunning.value = true
        _activeHostname.value = targetHostname

        val dotForwarder = DnsOverTlsForwarder(
            protectSocket = { rawSocket -> protect(rawSocket) },
        )
        forwarder = dotForwarder

        val scope = CoroutineScope(
            SupervisorJob() + Dispatchers.IO + PureGCoroutineHandlers.defaultHandler("LocalDnsVpn"),
        )
        serviceScope = scope

        loopJob = scope.launch {
            val input = FileInputStream(pfd.fileDescriptor)
            val output = FileOutputStream(pfd.fileDescriptor)
            val outputLock = Any()
            val buffer = ByteArray(2048)

            while (isActive) {
                val readBytes = runCatching { input.read(buffer) }.getOrDefault(-1)
                if (readBytes <= 0) break

                val query = Ipv4UdpDnsCodec.parseIpv4UdpDnsQuery(buffer, readBytes) ?: continue
                val cachedDns = dotForwarder.resolveCachedOrNull(targetHostname, query.dnsPayload)
                if (cachedDns != null) {
                    val packets = Ipv4UdpDnsCodec.buildIpv4UdpDnsResponsePackets(
                        query = query,
                        dnsResponse = cachedDns,
                        mtu = VPN_MTU,
                    )
                    synchronized(outputLock) {
                        packets.forEach { packet -> runCatching { output.write(packet) } }
                    }
                    continue
                }

                launch {
                    val dnsResponse = dotForwarder.forward(
                        hostname = targetHostname,
                        queryPayload = query.dnsPayload,
                    ) ?: Ipv4UdpDnsCodec.buildServFailDnsResponse(query.dnsPayload)
                        ?: return@launch

                    val packets = Ipv4UdpDnsCodec.buildIpv4UdpDnsResponsePackets(
                        query = query,
                        dnsResponse = dnsResponse,
                        mtu = VPN_MTU,
                    )
                    synchronized(outputLock) {
                        packets.forEach { packet ->
                            runCatching { output.write(packet) }
                        }
                    }
                }
            }
        }
    }

    private fun shutdownVpn(keepForeground: Boolean = false) {
        loopJob?.cancel()
        loopJob = null
        serviceScope?.cancel()
        serviceScope = null
        forwarder?.close()
        forwarder = null
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        _isRunning.value = false
        _activeHostname.value = null
        if (!keepForeground) {
            runCatching { stopForeground(STOP_FOREGROUND_REMOVE) }
        }
    }

    companion object {
        private const val ACTION_START = "io.pureg.launcher.action.START_LOCAL_DNS_VPN"
        private const val ACTION_STOP = "io.pureg.launcher.action.STOP_LOCAL_DNS_VPN"
        private const val EXTRA_HOSTNAME = "hostname"
        private const val VIRTUAL_TUN_IP = "10.215.173.1"
        private const val VIRTUAL_DNS_IP = "10.215.173.2"
        private const val VPN_MTU = 1500
        private const val FOREGROUND_NOTIFICATION_ID = 4109
        private const val NOTIFICATION_CHANNEL_ID = "pureg_local_dns_vpn"

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _activeHostname = MutableStateFlow<String?>(null)
        val activeHostname: StateFlow<String?> = _activeHostname.asStateFlow()

        fun start(context: Context, hostname: String) {
            val intent = Intent(context, PureGLocalDnsVpnService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_HOSTNAME, hostname)
            }
            ContextCompat.startForegroundService(context, intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, PureGLocalDnsVpnService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
