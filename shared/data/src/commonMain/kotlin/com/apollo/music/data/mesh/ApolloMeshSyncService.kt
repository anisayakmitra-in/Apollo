package com.apollo.music.data.mesh

import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList

@Serializable
data class MeshSyncPacket(
    val trackId: String,
    val title: String,
    val artist: String,
    val album: String = "",
    val uri: String,
    val artworkUri: String? = null,
    val durationMs: Long = 0L,
    val isPlaying: Boolean = false,
    val positionMs: Long = 0L,
    val hostEpochMs: Long = System.currentTimeMillis(),
    val monarchName: String = "Monarch",
    val monarchOnlyControl: Boolean = true
)

enum class MeshMode { OFF, HOST, CLIENT }

data class MeshUiState(
    val mode: MeshMode = MeshMode.OFF,
    val hostAddress: String = "",
    val port: Int = 7878,
    val connectedPeers: Int = 0,
    val syncOffsetMs: Int = 0,
    val monarchName: String = "Monarch",
    val monarchOnlyControl: Boolean = true,
    val statusMessage: String = "Offline — start a Mesh Host or scan a room QR to sync speakers"
) {
    val qrUri: String
        get() = if (hostAddress.isNotBlank()) "apollo://mesh/$hostAddress:$port" else ""
}

/**
 * Local Wi-Fi / Hotspot LAN Multi-Phone & Multi-Bluetooth Surround Sync Engine.
 * Works across Android, Windows, and Linux with zero internet requirement.
 * Each joined device can drive its phone speaker + 1-2 Bluetooth speakers (Dual Audio)
 * with independent Surround channel routing and ±300 ms latency fine-tuning.
 */
class ApolloMeshSyncService(
    private val onRemotePacketReceived: (MeshSyncPacket) -> Unit = {}
) {
    private val json = Json { ignoreUnknownKeys = true; encodeDefaults = true }
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(MeshUiState())
    val state: StateFlow<MeshUiState> = _state.asStateFlow()

    private var serverSocket: ServerSocket? = null
    private var serverJob: Job? = null
    private var clientJob: Job? = null
    private val clientWriters = CopyOnWriteArrayList<PrintWriter>()

    @Volatile
    private var latestPacket: MeshSyncPacket? = null

    fun startHost(port: Int = 7878) {
        stop()
        val ip = detectLocalIpv4()
        _state.value = MeshUiState(
            mode = MeshMode.HOST,
            hostAddress = ip,
            port = port,
            connectedPeers = 0,
            syncOffsetMs = _state.value.syncOffsetMs,
            statusMessage = "Hosting Mesh Surround at $ip:$port — share QR for friends to join"
        )
        serverJob = scope.launch {
            runCatching {
                val ss = ServerSocket(port)
                serverSocket = ss
                while (isActive && !ss.isClosed) {
                    val socket = runCatching { ss.accept() }.getOrNull() ?: break
                    val writer = PrintWriter(socket.getOutputStream(), true)
                    clientWriters.add(writer)
                    _state.update {
                        it.copy(
                            connectedPeers = clientWriters.size,
                            statusMessage = "Hosting at $ip:$port · ${clientWriters.size} device(s) synced"
                        )
                    }
                    latestPacket?.let { pkt ->
                        runCatching { writer.println(json.encodeToString(pkt)) }
                    }
                }
            }.onFailure { err ->
                _state.update { it.copy(statusMessage = "Mesh Host stopped: ${err.message}") }
            }
        }
    }

    fun broadcastState(packet: MeshSyncPacket) {
        latestPacket = packet
        if (_state.value.mode != MeshMode.HOST || clientWriters.isEmpty()) return
        val encoded = json.encodeToString(packet)
        scope.launch {
            val dead = mutableListOf<PrintWriter>()
            for (w in clientWriters) {
                if (runCatching { w.println(encoded); w.checkError() }.getOrDefault(true)) {
                    dead += w
                }
            }
            if (dead.isNotEmpty()) {
                clientWriters.removeAll(dead.toSet())
                _state.update { it.copy(connectedPeers = clientWriters.size) }
            }
        }
    }

    fun joinHost(hostInput: String) {
        stop()
        val parsed = parseMeshTarget(hostInput)
        if (parsed == null) {
            _state.update { it.copy(statusMessage = "Invalid Mesh address — scan QR or enter IP:7878") }
            return
        }
        val (host, port) = parsed
        _state.value = MeshUiState(
            mode = MeshMode.CLIENT,
            hostAddress = host,
            port = port,
            syncOffsetMs = _state.value.syncOffsetMs,
            statusMessage = "Connecting to Mesh Host $host:$port..."
        )
        clientJob = scope.launch {
            runCatching {
                Socket(host, port).use { sock ->
                    _state.update { it.copy(connectedPeers = 1, statusMessage = "Synced with Host $host:$port") }
                    val reader = BufferedReader(InputStreamReader(sock.getInputStream()))
                    while (isActive) {
                        val line = reader.readLine() ?: break
                        val pkt = runCatching { json.decodeFromString<MeshSyncPacket>(line) }.getOrNull() ?: continue
                        val drift = (System.currentTimeMillis() - pkt.hostEpochMs).coerceIn(0L, 2000L)
                        val adjustedPos = (pkt.positionMs + drift + _state.value.syncOffsetMs).coerceAtLeast(0L)
                        onRemotePacketReceived(pkt.copy(positionMs = adjustedPos))
                    }
                }
            }.onFailure { err ->
                _state.update {
                    it.copy(
                        mode = MeshMode.OFF,
                        connectedPeers = 0,
                        statusMessage = "Disconnected from $host: ${err.message}"
                    )
                }
            }
        }
    }

    fun updateSyncOffset(offsetMs: Int) {
        _state.update { it.copy(syncOffsetMs = offsetMs.coerceIn(-300, 300)) }
    }

    fun passMonarchyTo(memberName: String) {
        val clean = memberName.trim().ifBlank { return }
        _state.update {
            it.copy(
                monarchName = clean,
                statusMessage = "👑 Monarchy transferred to $clean"
            )
        }
        latestPacket?.let { pkt ->
            broadcastState(pkt.copy(monarchName = clean, hostEpochMs = System.currentTimeMillis()))
        }
    }

    fun stop() {
        serverJob?.cancel()
        clientJob?.cancel()
        runCatching { serverSocket?.close() }
        serverSocket = null
        clientWriters.clear()
        _state.update {
            it.copy(
                mode = MeshMode.OFF,
                connectedPeers = 0,
                statusMessage = "Offline — start a Mesh Host or scan a room QR to sync speakers"
            )
        }
    }

    companion object {
        fun parseMeshTarget(raw: String): Pair<String, Int>? {
            val cleaned = raw.trim()
                .removePrefix("apollo://mesh/")
                .substringBefore("?")
                .trim()
            if (cleaned.isBlank()) return null
            val parts = cleaned.split(":")
            val host = parts[0].trim()
            if (host.isBlank()) return null
            val port = parts.getOrNull(1)?.toIntOrNull() ?: 7878
            return host to port
        }

        fun detectLocalIpv4(): String {
            return runCatching {
                val interfaces = NetworkInterface.getNetworkInterfaces()
                while (interfaces.hasMoreElements()) {
                    val nif = interfaces.nextElement()
                    if (!nif.isUp || nif.isLoopback) continue
                    val addrs = nif.inetAddresses
                    while (addrs.hasMoreElements()) {
                        val addr = addrs.nextElement()
                        if (addr is Inet4Address && !addr.isLoopbackAddress) {
                            return addr.hostAddress ?: "192.168.43.1"
                        }
                    }
                }
                "192.168.43.1"
            }.getOrDefault("192.168.43.1")
        }
    }
}
