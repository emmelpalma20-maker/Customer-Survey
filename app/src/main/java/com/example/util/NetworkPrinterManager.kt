package com.example.util

import android.content.Context
import android.net.ConnectivityManager
import android.net.Network
import android.net.NetworkCapabilities
import android.net.NetworkRequest
import android.net.nsd.NsdManager
import android.net.nsd.NsdServiceInfo
import android.net.wifi.WifiManager
import android.os.Build
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.intPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.data.local.SurveyEntity
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.coroutines.withTimeoutOrNull
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.RequestBody.Companion.toRequestBody
import java.io.ByteArrayOutputStream
import java.io.DataOutputStream
import java.net.Inet4Address
import java.net.InetAddress
import java.net.InetSocketAddress
import java.net.Socket
import java.nio.charset.StandardCharsets
import java.util.concurrent.Executors
import java.util.concurrent.TimeUnit

private val Context.printerDataStore: DataStore<Preferences> by preferencesDataStore(
    name = "default_printer_preferences"
)

data class DiscoveredPrinter(
    val serviceName: String,
    val displayName: String,
    val hostAddress: String,
    val port: Int,
    val resourcePath: String,
    val supportedFormats: Set<String>
) {
    val endpointLabel: String
        get() = "$hostAddress:$port"

    val ippUri: String
        get() = "ipp://$hostAddress:$port/${resourcePath.trimStart('/')}"

    val httpUrl: String
        get() = "http://$hostAddress:$port/${resourcePath.trimStart('/')}"

    val supportsPdf: Boolean
        get() = supportedFormats.any { it.equals("application/pdf", ignoreCase = true) }

    val supportsJpeg: Boolean
        get() = supportedFormats.any { it.equals("image/jpeg", ignoreCase = true) }
}

sealed interface PrinterConnectionState {
    data class Searching(val targetName: String = DEFAULT_PRINTER_NAME) : PrinterConnectionState
    data class Connected(val printer: DiscoveredPrinter) : PrinterConnectionState
    data class NotFound(
        val targetName: String = DEFAULT_PRINTER_NAME,
        val reason: String = "Connect to the same Wi-Fi network as $DEFAULT_PRINTER_NAME"
    ) : PrinterConnectionState

    companion object {
        const val DEFAULT_PRINTER_NAME = "EPSON L5290 Series"
    }
}

sealed interface DirectPrintResult {
    data class Success(val printer: DiscoveredPrinter, val pageCount: Int) : DirectPrintResult
    data class PrinterUnavailable(val reason: String) : DirectPrintResult
    data class Failed(val reason: String) : DirectPrintResult
}

/**
 * Automatically discovers and connects to the default Wi-Fi printer ("EPSON L5290 Series")
 * over the local network using Android NSD (mDNS `_ipp._tcp.`) and prints directly via
 * standard IPP/1.1 (RFC 8010/8011) with automatic PDF -> JPEG format negotiation.
 */
class NetworkPrinterManager(private val appContext: Context) {

    companion object {
        const val DEFAULT_PRINTER_NAME = PrinterConnectionState.DEFAULT_PRINTER_NAME
        private const val SERVICE_TYPE_IPP = "_ipp._tcp."
        private const val SCAN_TIMEOUT_MS = 10_000L
        private const val IPP_STATUS_DOC_FORMAT_NOT_SUPPORTED = 0x040A

        private val KEY_HOST = stringPreferencesKey("default_printer_host")
        private val KEY_PORT = intPreferencesKey("default_printer_port")
        private val KEY_PATH = stringPreferencesKey("default_printer_path")
        private val KEY_NAME = stringPreferencesKey("default_printer_display_name")
        private val KEY_PDL = stringPreferencesKey("default_printer_pdl")
    }

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
    private val nsdManager: NsdManager? =
        appContext.getSystemService(Context.NSD_SERVICE) as? NsdManager
    private val wifiManager: WifiManager? =
        appContext.applicationContext.getSystemService(Context.WIFI_SERVICE) as? WifiManager
    private val connectivityManager: ConnectivityManager? =
        appContext.getSystemService(Context.CONNECTIVITY_SERVICE) as? ConnectivityManager

    private val resolveExecutor = Executors.newSingleThreadExecutor()
    private val legacyResolveMutex = Mutex()
    private val ippHttpClient = OkHttpClient.Builder()
        .connectTimeout(6, TimeUnit.SECONDS)
        .writeTimeout(25, TimeUnit.SECONDS)
        .readTimeout(20, TimeUnit.SECONDS)
        .build()

    private val _connectionState = MutableStateFlow<PrinterConnectionState>(
        PrinterConnectionState.Searching(DEFAULT_PRINTER_NAME)
    )
    val connectionState: StateFlow<PrinterConnectionState> = _connectionState.asStateFlow()

    @Volatile
    private var activeDiscoveryListener: NsdManager.DiscoveryListener? = null
    @Volatile
    private var multicastLock: WifiManager.MulticastLock? = null
    @Volatile
    private var wifiCallbackRegistered = false
    private var activeScanJob: Job? = null

    private val wifiNetworkCallback = object : ConnectivityManager.NetworkCallback() {
        override fun onAvailable(network: Network) {
            // Device joined Wi-Fi: automatically reconnect to EPSON L5290 Series
            rescanNow()
        }

        override fun onLost(network: Network) {
            if (!isOnWifiNetwork()) {
                stopNsdDiscovery()
                _connectionState.value = PrinterConnectionState.NotFound(
                    targetName = DEFAULT_PRINTER_NAME,
                    reason = "Wi-Fi disconnected. Connect to the same Wi-Fi as $DEFAULT_PRINTER_NAME."
                )
            }
        }
    }

    fun startAutoDiscovery() {
        registerWifiMonitor()
        rescanNow()
    }

    fun stopAutoDiscovery() {
        activeScanJob?.cancel()
        activeScanJob = null
        stopNsdDiscovery()
        unregisterWifiMonitor()
    }

    fun rescanNow() {
        activeScanJob?.cancel()
        activeScanJob = scope.launch {
            if (!isOnWifiNetwork()) {
                stopNsdDiscovery()
                _connectionState.value = PrinterConnectionState.NotFound(
                    targetName = DEFAULT_PRINTER_NAME,
                    reason = "Wi-Fi is not connected. Connect to the same network as $DEFAULT_PRINTER_NAME."
                )
                return@launch
            }

            if (_connectionState.value !is PrinterConnectionState.Connected) {
                _connectionState.value = PrinterConnectionState.Searching(DEFAULT_PRINTER_NAME)
            }

            // 1. Fast path: verify cached LAN IP for EPSON L5290 Series if available
            val cached = loadCachedPrinter()
            if (cached != null && isTcpReachable(cached.hostAddress, cached.port, timeoutMs = 1200)) {
                _connectionState.value = PrinterConnectionState.Connected(cached)
                return@launch
            } else if (_connectionState.value is PrinterConnectionState.Connected) {
                // Previously connected IP is no longer reachable; re-scan via mDNS
                _connectionState.value = PrinterConnectionState.Searching(DEFAULT_PRINTER_NAME)
            }

            // 2. Live mDNS (_ipp._tcp.) discovery on the local Wi-Fi network
            startNsdDiscovery()

            delay(SCAN_TIMEOUT_MS)
            stopNsdDiscovery()
            if (_connectionState.value is PrinterConnectionState.Searching) {
                _connectionState.value = PrinterConnectionState.NotFound(
                    targetName = DEFAULT_PRINTER_NAME,
                    reason = "$DEFAULT_PRINTER_NAME not found on this Wi-Fi network."
                )
            }
        }
    }

    suspend fun printToDefaultPrinter(
        records: List<SurveyEntity>,
        scopeLabel: String
    ): DirectPrintResult = withContext(Dispatchers.IO) {
        if (records.isEmpty()) {
            return@withContext DirectPrintResult.Failed("No records available to print.")
        }

        if (!isOnWifiNetwork()) {
            return@withContext DirectPrintResult.PrinterUnavailable(
                "Wi-Fi is not connected. Connect to the same network as $DEFAULT_PRINTER_NAME."
            )
        }

        // Ensure we have a live connection to EPSON L5290 Series
        var printer = (_connectionState.value as? PrinterConnectionState.Connected)?.printer
        if (printer != null && !isTcpReachable(printer.hostAddress, printer.port, timeoutMs = 1200)) {
            printer = null
            _connectionState.value = PrinterConnectionState.Searching(DEFAULT_PRINTER_NAME)
        }

        if (printer == null) {
            if (_connectionState.value !is PrinterConnectionState.Searching) {
                rescanNow()
            }
            // Wait briefly for auto-discovery / cached probe to lock onto EPSON L5290 Series
            printer = withTimeoutOrNull(3_000L) {
                var resolved: DiscoveredPrinter? = null
                while (resolved == null) {
                    val state = _connectionState.value
                    if (state is PrinterConnectionState.Connected) {
                        resolved = state.printer
                    } else if (state is PrinterConnectionState.NotFound) {
                        break
                    } else {
                        delay(150L)
                    }
                }
                resolved
            }
        }

        if (printer == null) {
            return@withContext DirectPrintResult.PrinterUnavailable(
                "$DEFAULT_PRINTER_NAME was not found on this Wi-Fi network."
            )
        }

        val jobTitle = "Customer Survey - ${scopeLabel.replace('_', ' ').take(48)}"
        val preferJpeg = printer.supportedFormats.isNotEmpty() && !printer.supportsPdf && printer.supportsJpeg

        if (!preferJpeg) {
            val pdfBytes = SurveyPdfExporter.renderRecordsToPdfBytes(records).getOrElse { err ->
                return@withContext DirectPrintResult.Failed(err.localizedMessage ?: "Failed to build PDF.")
            }
            val pdfResponse = sendIppPrintJob(
                printer = printer,
                jobName = jobTitle,
                documentFormat = "application/pdf",
                documentBytes = pdfBytes
            )
            when (pdfResponse) {
                is IppAttemptResult.Success -> {
                    return@withContext DirectPrintResult.Success(printer, records.size)
                }
                is IppAttemptResult.FormatUnsupported -> {
                    // Fall through to JPEG IPP printing below (supported natively by Epson L5290)
                }
                is IppAttemptResult.Error -> {
                    return@withContext DirectPrintResult.Failed(pdfResponse.message)
                }
            }
        }

        // Send each report page as crisp high-resolution JPEG via IPP (widely supported by Epson EcoTank L5290)
        val jpegPages = SurveyPdfExporter.renderRecordsToJpegBytesList(records).getOrElse { err ->
            return@withContext DirectPrintResult.Failed(err.localizedMessage ?: "Failed to render printable pages.")
        }
        jpegPages.forEachIndexed { idx, jpegBytes ->
            val pageJobTitle = if (jpegPages.size == 1) jobTitle else "$jobTitle (${idx + 1}/${jpegPages.size})"
            when (val res = sendIppPrintJob(printer, pageJobTitle, "image/jpeg", jpegBytes)) {
                is IppAttemptResult.Success -> Unit
                is IppAttemptResult.FormatUnsupported -> {
                    return@withContext DirectPrintResult.Failed(
                        "${printer.displayName} rejected image/jpeg format."
                    )
                }
                is IppAttemptResult.Error -> {
                    return@withContext DirectPrintResult.Failed(res.message)
                }
            }
        }
        DirectPrintResult.Success(printer, records.size)
    }

    private fun startNsdDiscovery() {
        stopNsdDiscovery()
        val manager = nsdManager ?: return
        acquireMulticastLock()

        val listener = object : NsdManager.DiscoveryListener {
            override fun onDiscoveryStarted(regType: String) = Unit

            override fun onServiceFound(serviceInfo: NsdServiceInfo) {
                val name = serviceInfo.serviceName.orEmpty()
                // Resolve Epson or L5290 candidates first, or all IPP services to inspect TXT 'ty' record
                if (looksLikeTargetPrinter(name) || name.contains("epson", ignoreCase = true) || name.isNotBlank()) {
                    resolveDiscoveredService(serviceInfo)
                }
            }

            override fun onServiceLost(serviceInfo: NsdServiceInfo) {
                val current = (_connectionState.value as? PrinterConnectionState.Connected)?.printer
                if (current != null && current.serviceName.equals(serviceInfo.serviceName, ignoreCase = true)) {
                    _connectionState.value = PrinterConnectionState.NotFound(
                        targetName = DEFAULT_PRINTER_NAME,
                        reason = "$DEFAULT_PRINTER_NAME went offline on Wi-Fi."
                    )
                }
            }

            override fun onDiscoveryStopped(serviceType: String) = Unit

            override fun onStartDiscoveryFailed(serviceType: String, errorCode: Int) {
                stopNsdDiscovery()
            }

            override fun onStopDiscoveryFailed(serviceType: String, errorCode: Int) {
                releaseMulticastLock()
            }
        }

        activeDiscoveryListener = listener
        runCatching {
            manager.discoverServices(SERVICE_TYPE_IPP, NsdManager.PROTOCOL_DNS_SD, listener)
        }.onFailure {
            activeDiscoveryListener = null
            releaseMulticastLock()
        }
    }

    private fun stopNsdDiscovery() {
        val listener = activeDiscoveryListener
        activeDiscoveryListener = null
        if (listener != null) {
            runCatching { nsdManager?.stopServiceDiscovery(listener) }
        }
        releaseMulticastLock()
    }

    private fun resolveDiscoveredService(serviceInfo: NsdServiceInfo) {
        val manager = nsdManager ?: return
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.UPSIDE_DOWN_CAKE) {
            var callbackRef: NsdManager.ServiceInfoCallback? = null
            val callback = object : NsdManager.ServiceInfoCallback {
                override fun onServiceInfoCallbackRegistrationFailed(errorCode: Int) = Unit

                override fun onServiceUpdated(resolvedInfo: NsdServiceInfo) {
                    val host = pickBestHostAddress(resolvedInfo.hostAddresses) ?: return
                    handleResolvedService(
                        serviceName = resolvedInfo.serviceName.orEmpty(),
                        hostAddress = host,
                        port = resolvedInfo.port.takeIf { it > 0 } ?: 631,
                        attributes = resolvedInfo.attributes
                    )
                    callbackRef?.let { cb ->
                        runCatching { manager.unregisterServiceInfoCallback(cb) }
                    }
                }

                override fun onServiceLost() = Unit
                override fun onServiceInfoCallbackUnregistered() = Unit
            }
            callbackRef = callback
            runCatching {
                manager.registerServiceInfoCallback(serviceInfo, resolveExecutor, callback)
            }
        } else {
            scope.launch {
                legacyResolveMutex.withLock {
                    withTimeoutOrNull(2_000L) {
                        resolveLegacyService(manager, serviceInfo)
                    }
                }
            }
        }
    }

    @Suppress("DEPRECATION")
    private suspend fun resolveLegacyService(
        manager: NsdManager,
        serviceInfo: NsdServiceInfo
    ) = kotlinx.coroutines.suspendCancellableCoroutine { cont ->
        val listener = object : NsdManager.ResolveListener {
            override fun onResolveFailed(info: NsdServiceInfo, errorCode: Int) {
                if (cont.isActive) cont.resumeWith(Result.success(Unit))
            }

            override fun onServiceResolved(resolved: NsdServiceInfo) {
                val host = resolved.host?.hostAddress
                if (!host.isNullOrBlank()) {
                    handleResolvedService(
                        serviceName = resolved.serviceName.orEmpty(),
                        hostAddress = host,
                        port = resolved.port.takeIf { it > 0 } ?: 631,
                        attributes = resolved.attributes
                    )
                }
                if (cont.isActive) cont.resumeWith(Result.success(Unit))
            }
        }
        runCatching {
            manager.resolveService(serviceInfo, listener)
        }.onFailure {
            if (cont.isActive) cont.resumeWith(Result.success(Unit))
        }
    }

    private fun handleResolvedService(
        serviceName: String,
        hostAddress: String,
        port: Int,
        attributes: Map<String, ByteArray?>?
    ) {
        val ty = attributes?.get("ty")?.toString(StandardCharsets.UTF_8)?.trim().orEmpty()
        val product = attributes?.get("product")?.toString(StandardCharsets.UTF_8)?.trim().orEmpty()
        val rp = attributes?.get("rp")?.toString(StandardCharsets.UTF_8)?.trim()
            ?.takeIf { it.isNotEmpty() } ?: "ipp/print"
        val pdlRaw = attributes?.get("pdl")?.toString(StandardCharsets.UTF_8).orEmpty()
        val formats = pdlRaw.split(',')
            .map { it.trim().lowercase() }
            .filter { it.isNotEmpty() }
            .toSet()

        val matchesDefault = looksLikeTargetPrinter(serviceName) ||
            looksLikeTargetPrinter(ty) ||
            looksLikeTargetPrinter(product)

        if (!matchesDefault) return

        val resolvedName = ty.ifBlank { serviceName.ifBlank { DEFAULT_PRINTER_NAME } }
        val printer = DiscoveredPrinter(
            serviceName = serviceName.ifBlank { DEFAULT_PRINTER_NAME },
            displayName = resolvedName,
            hostAddress = hostAddress,
            port = port,
            resourcePath = rp,
            supportedFormats = formats
        )

        _connectionState.value = PrinterConnectionState.Connected(printer)
        stopNsdDiscovery()
        scope.launch {
            saveCachedPrinter(printer)
        }
    }

    private fun looksLikeTargetPrinter(candidate: String): Boolean {
        if (candidate.isBlank()) return false
        val normalized = candidate.lowercase().replace(Regex("\\s+"), " ").trim()
        return normalized.contains("epson l5290") ||
            normalized.contains("l5290 series") ||
            normalized.contains("l5290")
    }

    private fun pickBestHostAddress(addresses: List<InetAddress>): String? {
        val ipv4 = addresses.firstOrNull { it is Inet4Address && !it.isLoopbackAddress }
        if (ipv4 != null) return ipv4.hostAddress
        return addresses.firstOrNull { !it.isLoopbackAddress }?.hostAddress
    }

    private fun isOnWifiNetwork(): Boolean {
        val cm = connectivityManager ?: return false
        val active = cm.activeNetwork ?: return false
        val caps = cm.getNetworkCapabilities(active) ?: return false
        return caps.hasTransport(NetworkCapabilities.TRANSPORT_WIFI) ||
            caps.hasTransport(NetworkCapabilities.TRANSPORT_ETHERNET)
    }

    private fun isTcpReachable(host: String, port: Int, timeoutMs: Int): Boolean {
        return runCatching {
            Socket().use { socket ->
                socket.connect(InetSocketAddress(host, port), timeoutMs)
            }
            true
        }.getOrDefault(false)
    }

    private fun registerWifiMonitor() {
        if (wifiCallbackRegistered) return
        val cm = connectivityManager ?: return
        val request = NetworkRequest.Builder()
            .addTransportType(NetworkCapabilities.TRANSPORT_WIFI)
            .build()
        runCatching {
            cm.registerNetworkCallback(request, wifiNetworkCallback)
            wifiCallbackRegistered = true
        }
    }

    private fun unregisterWifiMonitor() {
        if (!wifiCallbackRegistered) return
        runCatching {
            connectivityManager?.unregisterNetworkCallback(wifiNetworkCallback)
        }
        wifiCallbackRegistered = false
    }

    private fun acquireMulticastLock() {
        if (multicastLock?.isHeld == true) return
        runCatching {
            val lock = wifiManager?.createMulticastLock("epson_l5290_mdns_lock")?.apply {
                setReferenceCounted(false)
                acquire()
            }
            multicastLock = lock
        }
    }

    private fun releaseMulticastLock() {
        runCatching {
            if (multicastLock?.isHeld == true) {
                multicastLock?.release()
            }
        }
        multicastLock = null
    }

    private suspend fun saveCachedPrinter(printer: DiscoveredPrinter) {
        appContext.printerDataStore.edit { prefs ->
            prefs[KEY_HOST] = printer.hostAddress
            prefs[KEY_PORT] = printer.port
            prefs[KEY_PATH] = printer.resourcePath
            prefs[KEY_NAME] = printer.displayName
            prefs[KEY_PDL] = printer.supportedFormats.joinToString(",")
        }
    }

    private suspend fun loadCachedPrinter(): DiscoveredPrinter? {
        val prefs = appContext.printerDataStore.data.first()
        val host = prefs[KEY_HOST]?.trim().orEmpty()
        if (host.isEmpty()) return null
        val port = prefs[KEY_PORT] ?: 631
        val path = prefs[KEY_PATH]?.takeIf { it.isNotBlank() } ?: "ipp/print"
        val name = prefs[KEY_NAME]?.takeIf { it.isNotBlank() } ?: DEFAULT_PRINTER_NAME
        val pdl = prefs[KEY_PDL].orEmpty()
            .split(',')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
            .toSet()
        return DiscoveredPrinter(
            serviceName = name,
            displayName = name,
            hostAddress = host,
            port = port,
            resourcePath = path,
            supportedFormats = pdl
        )
    }

    private sealed interface IppAttemptResult {
        data object Success : IppAttemptResult
        data object FormatUnsupported : IppAttemptResult
        data class Error(val message: String) : IppAttemptResult
    }

    private fun sendIppPrintJob(
        printer: DiscoveredPrinter,
        jobName: String,
        documentFormat: String,
        documentBytes: ByteArray
    ): IppAttemptResult {
        return try {
            val ippPayload = buildIppPrintJobPayload(
                printerUri = printer.ippUri,
                jobName = jobName,
                documentFormat = documentFormat,
                documentBytes = documentBytes
            )
            val requestBody = ippPayload.toRequestBody("application/ipp".toMediaType())
            val request = Request.Builder()
                .url(printer.httpUrl)
                .post(requestBody)
                .header("Content-Type", "application/ipp")
                .build()

            ippHttpClient.newCall(request).execute().use { response ->
                if (!response.isSuccessful) {
                    return IppAttemptResult.Error(
                        "Printer returned HTTP ${response.code} (${response.message})."
                    )
                }
                val body = response.body?.bytes()
                if (body == null || body.size < 4) {
                    return IppAttemptResult.Error("Empty response from ${printer.displayName}.")
                }
                val statusCode = ((body[2].toInt() and 0xFF) shl 8) or (body[3].toInt() and 0xFF)
                when {
                    statusCode in 0x0000..0x00FF -> IppAttemptResult.Success
                    statusCode == IPP_STATUS_DOC_FORMAT_NOT_SUPPORTED -> IppAttemptResult.FormatUnsupported
                    else -> IppAttemptResult.Error(
                        "${printer.displayName} returned IPP status 0x${statusCode.toString(16).uppercase()}."
                    )
                }
            }
        } catch (e: Throwable) {
            IppAttemptResult.Error(e.localizedMessage ?: "Failed to reach ${printer.displayName}.")
        }
    }

    /**
     * Constructs an RFC 8010 / RFC 8011 IPP/1.1 Print-Job (0x0002) request packet.
     */
    private fun buildIppPrintJobPayload(
        printerUri: String,
        jobName: String,
        documentFormat: String,
        documentBytes: ByteArray
    ): ByteArray {
        val baos = ByteArrayOutputStream(256 + documentBytes.size)
        val dos = DataOutputStream(baos)

        // IPP Version 1.1
        dos.writeByte(0x01)
        dos.writeByte(0x01)
        // Operation ID: Print-Job (0x0002)
        dos.writeShort(0x0002)
        // Request ID
        dos.writeInt(1)
        // Operation Attributes delimiter tag
        dos.writeByte(0x01)

        writeIppAttribute(dos, 0x47, "attributes-charset", "utf-8")
        writeIppAttribute(dos, 0x48, "attributes-natural-language", "en")
        writeIppAttribute(dos, 0x45, "printer-uri", printerUri)
        writeIppAttribute(dos, 0x42, "requesting-user-name", "CustomerSurvey")
        writeIppAttribute(dos, 0x42, "job-name", jobName)
        writeIppAttribute(dos, 0x49, "document-format", documentFormat)

        // End of Attributes tag
        dos.writeByte(0x03)
        // Document data immediately follows
        dos.write(documentBytes)
        dos.flush()
        return baos.toByteArray()
    }

    private fun writeIppAttribute(
        dos: DataOutputStream,
        valueTag: Int,
        name: String,
        value: String
    ) {
        val nameBytes = name.toByteArray(StandardCharsets.UTF_8)
        val valueBytes = value.toByteArray(StandardCharsets.UTF_8)
        dos.writeByte(valueTag)
        dos.writeShort(nameBytes.size)
        dos.write(nameBytes)
        dos.writeShort(valueBytes.size)
        dos.write(valueBytes)
    }
}
