package io.pureg.launcher.feature.dns

import android.content.Context
import android.content.Intent
import android.net.VpnService
import android.os.ParcelFileDescriptor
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
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.FileInputStream
import java.io.FileOutputStream
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SSLSocket
import javax.net.ssl.SSLSocketFactory

/**
 * Fallback leve via VPN local exclusivamente para consultas DNS (rota /32 dedicada)
 * encaminhadas por DNS-over-TLS (porta 853) quando `WRITE_SECURE_SETTINGS` não está disponível.
 */
class PureGLocalDnsVpnService : VpnService() {

    private var vpnInterface: ParcelFileDescriptor? = null
    private var serviceScope: CoroutineScope? = null
    private var loopJob: Job? = null

    @Volatile
    private var targetHostname: String = DEFAULT_PRIVATE_DNS_HOST

    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int {
        if (intent?.action == ACTION_STOP) {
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
        targetHostname = requestedHost

        startTunnel()
        return START_STICKY
    }

    override fun onRevoke() {
        shutdownVpn()
        stopSelf()
        super.onRevoke()
    }

    override fun onDestroy() {
        shutdownVpn()
        super.onDestroy()
    }

    private fun startTunnel() {
        shutdownVpn()

        val builder = Builder()
            .setSession("PureG DNS")
            .setMtu(VPN_MTU)
            .addAddress(VIRTUAL_TUN_IP, 32)
            .addDnsServer(VIRTUAL_DNS_IP)
            .addRoute(VIRTUAL_DNS_IP, 32)
        runCatching { builder.addDisallowedApplication(packageName) }

        val pfd = runCatching { builder.establish() }.getOrNull()
        if (pfd == null) {
            _isRunning.value = false
            _activeHostname.value = null
            stopSelf()
            return
        }

        vpnInterface = pfd
        _isRunning.value = true
        _activeHostname.value = targetHostname

        val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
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
                launch {
                    val dnsResponse = forwardDnsOverTls(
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

    private fun forwardDnsOverTls(
        hostname: String,
        queryPayload: ByteArray,
    ): ByteArray? {
        return runCatching {
            val rawSocket = Socket()
            protect(rawSocket)
            rawSocket.soTimeout = DOT_TIMEOUT_MS
            rawSocket.connect(InetSocketAddress(hostname, DOT_PORT), DOT_TIMEOUT_MS)

            val sslSocket = (SSLSocketFactory.getDefault() as SSLSocketFactory)
                .createSocket(rawSocket, hostname, DOT_PORT, true) as SSLSocket

            sslSocket.use { tls ->
                tls.soTimeout = DOT_TIMEOUT_MS
                tls.sslParameters = tls.sslParameters.apply {
                    endpointIdentificationAlgorithm = "HTTPS"
                }
                tls.startHandshake()

                val out = DataOutputStream(tls.outputStream)
                out.writeShort(queryPayload.size)
                out.write(queryPayload)
                out.flush()

                val input = DataInputStream(tls.inputStream)
                val responseLen = input.readUnsignedShort()
                if (responseLen <= 0 || responseLen > 4096) return null
                ByteArray(responseLen).also { input.readFully(it) }
            }
        }.getOrNull()
    }

    private fun shutdownVpn() {
        loopJob?.cancel()
        loopJob = null
        serviceScope?.cancel()
        serviceScope = null
        runCatching { vpnInterface?.close() }
        vpnInterface = null
        _isRunning.value = false
        _activeHostname.value = null
    }

    companion object {
        private const val ACTION_START = "io.pureg.launcher.action.START_LOCAL_DNS_VPN"
        private const val ACTION_STOP = "io.pureg.launcher.action.STOP_LOCAL_DNS_VPN"
        private const val EXTRA_HOSTNAME = "hostname"
        private const val VIRTUAL_TUN_IP = "10.215.173.1"
        private const val VIRTUAL_DNS_IP = "10.215.173.2"
        private const val VPN_MTU = 1500
        private const val DOT_PORT = 853
        private const val DOT_TIMEOUT_MS = 5_000

        private val _isRunning = MutableStateFlow(false)
        val isRunning: StateFlow<Boolean> = _isRunning.asStateFlow()

        private val _activeHostname = MutableStateFlow<String?>(null)
        val activeHostname: StateFlow<String?> = _activeHostname.asStateFlow()

        fun start(context: Context, hostname: String) {
            val intent = Intent(context, PureGLocalDnsVpnService::class.java).apply {
                action = ACTION_START
                putExtra(EXTRA_HOSTNAME, hostname)
            }
            context.startService(intent)
        }

        fun stop(context: Context) {
            val intent = Intent(context, PureGLocalDnsVpnService::class.java).apply {
                action = ACTION_STOP
            }
            context.startService(intent)
        }
    }
}
