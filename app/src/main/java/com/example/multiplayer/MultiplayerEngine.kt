package com.example.multiplayer

import com.example.game.PlayerStance
import com.example.game.RemotePlayerAvatar
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableSharedFlow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asSharedFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import org.json.JSONObject
import java.io.BufferedReader
import java.io.InputStreamReader
import java.io.PrintWriter
import java.net.Inet4Address
import java.net.NetworkInterface
import java.net.ServerSocket
import java.net.Socket
import java.util.concurrent.CopyOnWriteArrayList
import kotlin.math.cos
import kotlin.math.sin

data class ChatMessage(
    val id: Long,
    val sender: String,
    val text: String,
    val isSystem: Boolean = false
)

data class BlockSyncDelta(
    val wx: Int,
    val y: Int,
    val wz: Int,
    val blockId: Byte
)

data class MultiplayerState(
    val modeLabel: String = "Offline Solo",
    val isHosting: Boolean = false,
    val isConnected: Boolean = false,
    val hostAddress: String = "127.0.0.1",
    val port: Int = 25565,
    val roomCode: String = "VQ-LOCAL",
    val companionActive: Boolean = false,
    val peerCount: Int = 0,
    val statusText: String = "Ready for LAN Co-op or Companion Explorer"
)

class MultiplayerEngine(private val localPlayerName: String = "Explorer") {
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val _state = MutableStateFlow(MultiplayerState())
    val state: StateFlow<MultiplayerState> = _state.asStateFlow()

    private val _chat = MutableStateFlow<List<ChatMessage>>(
        listOf(
            ChatMessage(1L, "System", "Multiplayer Hub ready. Host a LAN Shared World, join a friend's IP, or summon a Co-op Companion.", true)
        )
    )
    val chat: StateFlow<List<ChatMessage>> = _chat.asStateFlow()

    private val _incomingBlockDeltas = MutableSharedFlow<BlockSyncDelta>(extraBufferCapacity = 64)
    val incomingBlockDeltas = _incomingBlockDeltas.asSharedFlow()

    val remotePlayers = CopyOnWriteArrayList<RemotePlayerAvatar>()

    private var serverSocket: ServerSocket? = null
    private var clientSocket: Socket? = null
    private var clientWriter: PrintWriter? = null
    private val connectedWriters = CopyOnWriteArrayList<PrintWriter>()
    private var networkJob: Job? = null
    private var companionJob: Job? = null

    fun hostLanServer(port: Int = 25565, seed: Long) {
        disconnect()
        val ip = getLocalIpAddress()
        _state.value = MultiplayerState(
            modeLabel = "Hosting LAN Server",
            isHosting = true,
            isConnected = true,
            hostAddress = ip,
            port = port,
            roomCode = "VQ-${(seed and 0xFFFF).toString(16).uppercase()}",
            statusText = "Listening on $ip:$port"
        )
        addChat("System", "Started Shared World server on $ip:$port (Code: ${_state.value.roomCode})", true)

        networkJob = scope.launch {
            try {
                val srv = ServerSocket(port)
                serverSocket = srv
                while (isActive) {
                    val sock = srv.accept()
                    val writer = PrintWriter(sock.getOutputStream(), true)
                    connectedWriters.add(writer)
                    _state.value = _state.value.copy(peerCount = connectedWriters.size)
                    addChat("System", "A friend joined the world!", true)
                    launch { handleIncomingStream(sock) }
                }
            } catch (e: Exception) {
                if (isActive) {
                    addChat("System", "Server stopped: ${e.message ?: "closed"}", true)
                }
            }
        }
    }

    fun joinLanServer(hostIp: String, port: Int = 25565) {
        disconnect()
        _state.value = _state.value.copy(
            modeLabel = "Connecting...",
            hostAddress = hostIp,
            port = port,
            statusText = "Connecting to $hostIp:$port"
        )
        networkJob = scope.launch {
            try {
                val sock = Socket(hostIp, port)
                clientSocket = sock
                clientWriter = PrintWriter(sock.getOutputStream(), true)
                _state.value = _state.value.copy(
                    modeLabel = "Connected to Friend",
                    isConnected = true,
                    peerCount = 1,
                    statusText = "Synced with $hostIp:$port"
                )
                addChat("System", "Joined shared world at $hostIp:$port!", true)
                handleIncomingStream(sock)
            } catch (e: Exception) {
                _state.value = _state.value.copy(
                    modeLabel = "Connection Failed",
                    isConnected = false,
                    statusText = e.localizedMessage ?: "Could not reach $hostIp:$port"
                )
                addChat("System", "Could not connect to $hostIp:$port (${e.localizedMessage})", true)
            }
        }
    }

    fun toggleCompanion(anchorX: () -> Float, anchorY: () -> Float, anchorZ: () -> Float) {
        val enabling = !_state.value.companionActive
        _state.value = _state.value.copy(companionActive = enabling)
        if (!enabling) {
            companionJob?.cancel()
            remotePlayers.removeAll { it.id == "companion_1" }
            addChat("System", "Co-op Companion returned to camp.", true)
            return
        }

        val companion = RemotePlayerAvatar(
            id = "companion_1",
            name = "Aria (Co-op)",
            x = anchorX() + 3f,
            y = anchorY(),
            z = anchorZ() + 3f,
            yaw = 0f,
            colorHex = 0xFF38BDF8L,
            heldItemName = "Iron Pickaxe",
            isMoving = true
        )
        remotePlayers.removeAll { it.id == "companion_1" }
        remotePlayers.add(companion)
        addChat("Aria (Co-op)", "Ready to explore dungeons and gather ores with you!", false)

        companionJob = scope.launch {
            var angle = 0f
            while (isActive && _state.value.companionActive) {
                angle += 0.08f
                val targetX = anchorX() + cos(angle) * 4.2f
                val targetZ = anchorZ() + sin(angle) * 4.2f
                companion.x = companion.x + (targetX - companion.x) * 0.12f
                companion.z = companion.z + (targetZ - companion.z) * 0.12f
                companion.y = anchorY()
                companion.yaw = -Math.toDegrees(angle.toDouble()).toFloat()
                delay(50)
            }
        }
    }

    fun broadcastPlayerMove(
        x: Float,
        y: Float,
        z: Float,
        yaw: Float,
        heldItem: String,
        stance: PlayerStance = PlayerStance.STANDING,
        isClimbing: Boolean = false,
        isSwimming: Boolean = false,
        isFlying: Boolean = false,
        isSprinting: Boolean = false,
        isAirborne: Boolean = false,
        vy: Float = 0f
    ) {
        val json = JSONObject().apply {
            put("type", "move")
            put("id", localPlayerName)
            put("x", x.toDouble())
            put("y", y.toDouble())
            put("z", z.toDouble())
            put("yaw", yaw.toDouble())
            put("held", heldItem)
            put("stance", stance.name)
            put("climb", isClimbing)
            put("swim", isSwimming)
            put("fly", isFlying)
            put("sprint", isSprinting)
            put("air", isAirborne)
            put("vy", vy.toDouble())
        }.toString()
        sendPacket(json)
    }

    fun broadcastBlockDelta(wx: Int, y: Int, wz: Int, blockId: Byte) {
        val json = JSONObject().apply {
            put("type", "block")
            put("wx", wx)
            put("y", y)
            put("wz", wz)
            put("b", blockId.toInt())
        }.toString()
        sendPacket(json)
    }

    fun sendChat(text: String) {
        val clean = text.trim()
        if (clean.isEmpty()) return
        addChat(localPlayerName, clean, false)
        val json = JSONObject().apply {
            put("type", "chat")
            put("sender", localPlayerName)
            put("text", clean)
        }.toString()
        sendPacket(json)
    }

    private fun sendPacket(raw: String) {
        scope.launch {
            try {
                clientWriter?.println(raw)
                connectedWriters.forEach { it.println(raw) }
            } catch (_: Exception) {
            }
        }
    }

    private fun handleIncomingStream(socket: Socket) {
        try {
            val reader = BufferedReader(InputStreamReader(socket.getInputStream()))
            while (true) {
                val line = reader.readLine() ?: break
                val obj = JSONObject(line)
                when (obj.optString("type")) {
                    "move" -> {
                        val id = obj.getString("id")
                        val existing = remotePlayers.firstOrNull { it.id == id }
                        val x = obj.getDouble("x").toFloat()
                        val y = obj.getDouble("y").toFloat()
                        val z = obj.getDouble("z").toFloat()
                        val yaw = obj.getDouble("yaw").toFloat()
                        val held = obj.optString("held", "Pickaxe")
                        val stanceName = obj.optString("stance", PlayerStance.STANDING.name)
                        val stanceVal = runCatching { PlayerStance.valueOf(stanceName) }.getOrDefault(PlayerStance.STANDING)
                        val climb = obj.optBoolean("climb", false)
                        val swim = obj.optBoolean("swim", false)
                        val fly = obj.optBoolean("fly", false)
                        val sprint = obj.optBoolean("sprint", false)
                        val air = obj.optBoolean("air", false)
                        val rVy = obj.optDouble("vy", 0.0).toFloat()
                        if (existing != null) {
                            existing.x = x; existing.y = y; existing.z = z; existing.yaw = yaw
                            existing.heldItemName = held; existing.isMoving = true
                            existing.stance = stanceVal
                            existing.isClimbing = climb
                            existing.isSwimming = swim
                            existing.isFlying = fly
                            existing.isSprinting = sprint
                            existing.isAirborne = air
                            existing.vy = rVy
                        } else {
                            remotePlayers.add(
                                RemotePlayerAvatar(
                                    id = id,
                                    name = id,
                                    x = x,
                                    y = y,
                                    z = z,
                                    yaw = yaw,
                                    colorHex = 0xFF34D399L,
                                    heldItemName = held,
                                    isMoving = true,
                                    stance = stanceVal,
                                    isClimbing = climb,
                                    isSwimming = swim,
                                    isFlying = fly,
                                    isSprinting = sprint,
                                    isAirborne = air,
                                    vy = rVy
                                )
                            )
                        }
                    }
                    "block" -> {
                        _incomingBlockDeltas.tryEmit(
                            BlockSyncDelta(
                                wx = obj.getInt("wx"),
                                y = obj.getInt("y"),
                                wz = obj.getInt("wz"),
                                blockId = obj.getInt("b").toByte()
                            )
                        )
                    }
                    "chat" -> {
                        addChat(obj.optString("sender", "Friend"), obj.optString("text", ""), false)
                    }
                }
            }
        } catch (_: Exception) {
        }
    }

    fun disconnect() {
        networkJob?.cancel()
        companionJob?.cancel()
        try { serverSocket?.close() } catch (_: Exception) {}
        try { clientSocket?.close() } catch (_: Exception) {}
        connectedWriters.clear()
        remotePlayers.clear()
        serverSocket = null
        clientSocket = null
        clientWriter = null
        _state.value = MultiplayerState()
    }

    private fun addChat(sender: String, text: String, isSystem: Boolean) {
        val current = _chat.value.toMutableList()
        current.add(ChatMessage(System.nanoTime(), sender, text, isSystem))
        if (current.size > 40) current.removeAt(0)
        _chat.value = current
    }

    private fun getLocalIpAddress(): String {
        try {
            val interfaces = NetworkInterface.getNetworkInterfaces()
            while (interfaces.hasMoreElements()) {
                val iface = interfaces.nextElement()
                val addrs = iface.inetAddresses
                while (addrs.hasMoreElements()) {
                    val addr = addrs.nextElement()
                    if (!addr.isLoopbackAddress && addr is Inet4Address) {
                        return addr.hostAddress ?: "127.0.0.1"
                    }
                }
            }
        } catch (_: Exception) {
        }
        return "127.0.0.1"
    }
}
