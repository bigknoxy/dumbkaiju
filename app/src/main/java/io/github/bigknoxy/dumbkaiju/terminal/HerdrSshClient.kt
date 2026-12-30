package io.github.bigknoxy.dumbkaiju.terminal

import com.jcraft.jsch.ChannelShell
import com.jcraft.jsch.JSch
import com.jcraft.jsch.Session
import io.github.bigknoxy.dumbkaiju.data.HerdrAuthMode
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.cancel
import kotlinx.coroutines.currentCoroutineContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.isActive
import kotlinx.coroutines.launch
import java.io.InputStreamReader

sealed interface HerdrConnectionState {
    data object Disconnected : HerdrConnectionState
    data object Connecting : HerdrConnectionState
    data class Connected(val hostLabel: String) : HerdrConnectionState
    data class Error(val message: String) : HerdrConnectionState
}

/**
 * Owns a live JSch session + PTY shell channel and streams decoded output into an
 * [AnsiTerminalBuffer]. All blocking SSH work runs on [Dispatchers.IO].
 */
class HerdrSshClient {

    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)

    private val ansiBuffer = AnsiTerminalBuffer()
    private val bufferLock = Any()
    private val writeLock = Any()

    private val _connectionState = MutableStateFlow<HerdrConnectionState>(HerdrConnectionState.Disconnected)
    val connectionState: StateFlow<HerdrConnectionState> = _connectionState.asStateFlow()

    private val _terminalLines = MutableStateFlow<List<String>>(emptyList())
    val terminalLines: StateFlow<List<String>> = _terminalLines.asStateFlow()

    @Volatile
    private var session: Session? = null

    @Volatile
    private var channel: ChannelShell? = null

    private var connectJob: Job? = null
    private var readerJob: Job? = null

    fun connect(
        host: String,
        port: Int,
        username: String,
        authMode: HerdrAuthMode,
        privateKeyPem: String,
        passphrase: String,
        password: String,
        startupCommand: String
    ) {
        connectJob?.cancel()
        readerJob?.cancel()
        closeResources()
        synchronized(bufferLock) {
            ansiBuffer.clear()
            _terminalLines.value = emptyList()
        }
        _connectionState.value = HerdrConnectionState.Connecting

        connectJob = scope.launch {
            try {
                val jsch = JSch()
                if (authMode == HerdrAuthMode.PRIVATE_KEY && privateKeyPem.isNotBlank()) {
                    val passBytes = passphrase.takeIf { it.isNotEmpty() }?.toByteArray(Charsets.UTF_8)
                    jsch.addIdentity(
                        "dumbkaiju",
                        privateKeyPem.toByteArray(Charsets.UTF_8),
                        null,
                        passBytes
                    )
                }
                val newSession = jsch.getSession(username, host, port)
                newSession.setConfig("StrictHostKeyChecking", "no")
                newSession.setConfig(
                    "PreferredAuthentications",
                    "publickey,keyboard-interactive,password"
                )
                if (authMode == HerdrAuthMode.PASSWORD && password.isNotEmpty()) {
                    newSession.setPassword(password)
                }
                newSession.connect(CONNECT_TIMEOUT_MS)

                val newChannel = newSession.openChannel("shell") as ChannelShell
                newChannel.setPtyType("xterm-256color")
                newChannel.setPtySize(80, 24, 0, 0)
                newChannel.connect(CONNECT_TIMEOUT_MS)

                session = newSession
                channel = newChannel

                val reader = InputStreamReader(newChannel.inputStream, Charsets.UTF_8)
                readerJob = scope.launch { readLoop(reader) }

                if (startupCommand.isNotBlank()) {
                    writeRaw(startupCommand + "\n")
                }

                _connectionState.value = HerdrConnectionState.Connected("$username@$host:$port")
            } catch (cancelled: CancellationException) {
                closeResources()
                _connectionState.value = HerdrConnectionState.Disconnected
                throw cancelled
            } catch (error: Exception) {
                closeResources()
                _connectionState.value = HerdrConnectionState.Error(
                    error.message ?: "CONNECTION FAILED"
                )
            }
        }
    }

    fun sendCommand(cmd: String) {
        sendRaw(cmd + "\n")
    }

    fun sendRaw(text: String) {
        if (text.isEmpty()) return
        if (_connectionState.value !is HerdrConnectionState.Connected) return
        scope.launch {
            runCatching { writeRaw(text) }
        }
    }

    fun sendKey(key: TerminalKey) {
        if (_connectionState.value !is HerdrConnectionState.Connected) return
        scope.launch {
            runCatching { writeBytes(key.bytes) }
        }
    }

    fun clearBuffer() {
        synchronized(bufferLock) {
            ansiBuffer.clear()
            _terminalLines.value = ansiBuffer.lines()
        }
    }

    fun disconnect() {
        connectJob?.cancel()
        connectJob = null
        readerJob?.cancel()
        readerJob = null
        closeResources()
        _connectionState.value = HerdrConnectionState.Disconnected
    }

    fun shutdown() {
        disconnect()
        scope.cancel()
    }

    private suspend fun readLoop(reader: InputStreamReader) {
        val charBuffer = CharArray(READ_BUFFER_SIZE)
        try {
            while (currentCoroutineContext().isActive) {
                val count = reader.read(charBuffer)
                if (count < 0) break
                if (count > 0) {
                    val chunk = String(charBuffer, 0, count)
                    synchronized(bufferLock) {
                        ansiBuffer.append(chunk)
                        _terminalLines.value = ansiBuffer.lines()
                    }
                }
            }
            if (_connectionState.value is HerdrConnectionState.Connected) {
                closeResources()
                _connectionState.value = HerdrConnectionState.Disconnected
            }
        } catch (cancelled: CancellationException) {
            throw cancelled
        } catch (error: Exception) {
            closeResources()
            if (_connectionState.value is HerdrConnectionState.Connected) {
                _connectionState.value = HerdrConnectionState.Error(
                    error.message ?: "CONNECTION LOST"
                )
            }
        } finally {
            runCatching { reader.close() }
        }
    }

    private fun writeRaw(text: String) {
        writeBytes(text.toByteArray(Charsets.UTF_8))
    }

    private fun writeBytes(bytes: ByteArray) {
        synchronized(writeLock) {
            val activeChannel = channel ?: return
            val output = activeChannel.outputStream
            output.write(bytes)
            output.flush()
        }
    }

    private fun closeResources() {
        runCatching { channel?.disconnect() }
        channel = null
        runCatching { session?.disconnect() }
        session = null
    }

    private companion object {
        const val CONNECT_TIMEOUT_MS = 10_000
        const val READ_BUFFER_SIZE = 4096
    }
}
