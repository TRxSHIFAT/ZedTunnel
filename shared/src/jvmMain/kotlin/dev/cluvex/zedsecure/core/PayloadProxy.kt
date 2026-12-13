package dev.cluvex.zedsecure.core

import com.jcraft.jsch.Proxy
import com.jcraft.jsch.SocketFactory
import dev.cluvex.zedsecure.domain.config.SshProfile
import java.io.ByteArrayOutputStream
import java.io.EOFException
import java.io.InputStream
import java.io.OutputStream
import java.io.PushbackInputStream
import java.net.InetSocketAddress
import java.net.Socket
import javax.net.ssl.SNIHostName
import javax.net.ssl.SSLContext
import javax.net.ssl.SSLSocket
import javax.net.ssl.TrustManager
import javax.net.ssl.X509TrustManager
import java.security.cert.X509Certificate

class PayloadProxy(private val profile: SshProfile) : Proxy {
    private var socket: Socket? = null
    private var input: InputStream? = null
    private var output: OutputStream? = null

    override fun connect(socketFactory: SocketFactory?, host: String, port: Int, timeout: Int) {
        try {
            val viaProxy = profile.payloadMode == SshProfile.PAYLOAD_PROXY
            val dialHost = if (viaProxy) profile.proxyHost.trim() else host
            val dialPort = if (viaProxy) profile.proxyPort else port
            require(dialHost.isNotEmpty()) { "proxy host is empty" }

            val raw = Socket()
            socket = raw
            raw.tcpNoDelay = true
            raw.connect(InetSocketAddress(dialHost, dialPort), timeout)
            raw.soTimeout = timeout

            val sni = profile.sni.trim()
            val link = if (sni.isEmpty()) raw else wrapTls(raw, dialHost, dialPort, sni)
            socket = link

            val out = link.getOutputStream()
            val template = profile.payload.ifEmpty {
                if (viaProxy) DEFAULT_CONNECT else ""
            }
            if (template.isNotEmpty()) send(out, template, host, port)

            val incoming = PushbackInputStream(link.getInputStream(), MAGIC.length)
            if (template.isNotEmpty() && profile.responseMode != SshProfile.RESPONSE_NONE) {
                consumeHttpReplies(incoming)
            }
            link.soTimeout = 0
            input = incoming
            output = out
        } catch (e: Exception) {
            close()
            throw e
        }
    }

    private fun wrapTls(raw: Socket, host: String, port: Int, sni: String): Socket {
        // The SNI intentionally differs from the real server, so this outer layer is not verified.
        // The SSH host key check inside it is what authenticates the server.
        val trustAll = object : X509TrustManager {
            override fun checkClientTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun checkServerTrusted(chain: Array<out X509Certificate>?, authType: String?) = Unit
            override fun getAcceptedIssuers(): Array<X509Certificate> = emptyArray()
        }
        val context = SSLContext.getInstance("TLS")
        context.init(null, arrayOf<TrustManager>(trustAll), null)
        val tls = context.socketFactory.createSocket(raw, host, port, true) as SSLSocket
        val params = tls.sslParameters
        params.serverNames = listOf(SNIHostName(sni))
        tls.sslParameters = params
        tls.startHandshake()
        LogBus.append("I/$TAG TLS up with SNI $sni")
        return tls
    }

    private fun send(out: OutputStream, template: String, host: String, port: Int) {
        val pending = StringBuilder()
        var last = 0

        fun flush() {
            if (pending.isEmpty()) return
            out.write(pending.toString().toByteArray(Charsets.ISO_8859_1))
            out.flush()
            pending.clear()
        }

        for (match in TOKEN.findAll(template)) {
            pending.append(template, last, match.range.first)
            last = match.range.last + 1
            val name = match.groupValues[1].lowercase()
            when {
                name == "host" -> pending.append(host)
                name == "port" -> pending.append(port)
                name == "host_port" -> pending.append("$host:$port")
                name == "method" -> pending.append("CONNECT")
                name == "protocol" -> pending.append("HTTP/1.1")
                name == "crlf" -> pending.append("\r\n")
                name == "cr" -> pending.append('\r')
                name == "lf" -> pending.append('\n')
                name == "split" || name.startsWith("split=") -> {
                    flush()
                    val delay = name.substringAfter('=', "").toLongOrNull() ?: profile.payloadDelayMs.toLong()
                    Thread.sleep(delay.coerceIn(0L, MAX_DELAY_MS))
                }
                else -> {
                    LogBus.append("W/$TAG unknown payload tag ${match.value}, sent as written")
                    pending.append(match.value)
                }
            }
        }
        pending.append(template, last, template.length)
        flush()
    }

    private fun consumeHttpReplies(stream: PushbackInputStream) {
        repeat(MAX_REPLIES) {
            val head = ByteArray(MAGIC.length)
            var filled = 0
            while (filled < head.size) {
                val read = stream.read(head, filled, head.size - filled)
                if (read < 0) break
                filled += read
                val soFar = String(head, 0, filled, Charsets.ISO_8859_1)
                if (!MAGIC.startsWith(soFar)) break
            }
            if (filled == 0) throw EOFException("the server closed the connection after the payload")
            if (String(head, 0, filled, Charsets.ISO_8859_1) != MAGIC) {
                stream.unread(head, 0, filled)
                return
            }
            val status = MAGIC + readLine(stream)
            LogBus.append("I/$TAG reply: $status")
            var length = 0
            while (true) {
                val line = readLine(stream)
                if (line.isEmpty()) break
                if (line.startsWith("Content-Length:", ignoreCase = true)) {
                    length = line.substringAfter(':').trim().toIntOrNull() ?: 0
                }
            }
            repeat(length.coerceIn(0, MAX_BODY)) { stream.read() }
            val code = status.split(' ').getOrNull(1)?.toIntOrNull()
            if (profile.responseMode == SshProfile.RESPONSE_STRICT && code != 101 && code != 200) {
                throw IllegalStateException("payload rejected: $status")
            }
        }
    }

    private fun readLine(stream: InputStream): String {
        val line = ByteArrayOutputStream()
        while (true) {
            val next = stream.read()
            if (next < 0) throw EOFException("the reply ended early")
            if (next == '\n'.code) break
            if (next != '\r'.code) line.write(next)
            check(line.size() <= MAX_LINE) { "the reply line is too long" }
        }
        return line.toString("ISO-8859-1")
    }

    override fun getInputStream(): InputStream? = input

    override fun getOutputStream(): OutputStream? = output

    override fun getSocket(): Socket? = socket

    override fun close() {
        runCatching { socket?.close() }
        socket = null
        input = null
        output = null
    }

    private companion object {
        const val TAG = "Payload"
        const val MAGIC = "HTTP/"
        const val DEFAULT_CONNECT = "[method] [host_port] [protocol][crlf]Host: [host_port][crlf][crlf]"
        const val MAX_REPLIES = 8
        const val MAX_LINE = 8192
        const val MAX_BODY = 65536
        const val MAX_DELAY_MS = 10_000L
        val TOKEN = Regex("\\[([A-Za-z_]+(?:=\\d+)?)\\]")
    }
}
