package com.gojo.assistant

import android.app.Service
import android.content.Intent
import android.os.IBinder
import org.json.JSONArray
import org.json.JSONObject
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket

class GojoMcpServer : Service() {
    @Volatile private var running = true
    private var server: ServerSocket? = null

    override fun onCreate() {
        super.onCreate()
        Thread({ serve() }, "gojo-mcp-loopback").apply { isDaemon = true; start() }
    }

    override fun onBind(intent: Intent?): IBinder? = null
    override fun onStartCommand(intent: Intent?, flags: Int, startId: Int): Int = START_NOT_STICKY

    override fun onDestroy() {
        running = false
        isListening = false
        runCatching { server?.close() }
        super.onDestroy()
    }

    private fun serve() {
        try {
            server = ServerSocket(8765, 8, InetAddress.getByName("127.0.0.1"))
            isListening = true
            while (running) {
                val client = server?.accept() ?: break
                Thread({ handle(client) }, "gojo-mcp-client").apply { isDaemon = true; start() }
            }
        } catch (_: Exception) {
            isListening = false
            if (running) stopSelf()
        } finally {
            isListening = false
        }
    }

    private fun handle(socket: Socket) {
        socket.use { client ->
            client.soTimeout = 5000
            val input = client.getInputStream().bufferedReader(Charsets.UTF_8)
            val requestLine = input.readLine().orEmpty()
            val headers = HashMap<String, String>()
            while (true) {
                val line = input.readLine() ?: break
                if (line.isEmpty()) break
                val split = line.indexOf(':')
                if (split > 0) headers[line.substring(0, split).trim().lowercase()] = line.substring(split + 1).trim()
            }
            val length = (headers["content-length"]?.toIntOrNull() ?: 0).coerceIn(0, 65536)
            val body = CharArray(length)
            var count = 0
            while (count < length) {
                val read = input.read(body, count, length - count)
                if (read < 0) break
                count += read
            }
            val path = requestLine.split(' ').getOrNull(1)
            val authorized = headers["authorization"] == "Bearer ${BridgeAuth.get(this)}"
            val reply = when {
                path != "/mcp" -> HttpResponse(404, "Not found")
                !authorized -> HttpResponse(401, "Unauthorized")
                else -> HttpResponse(200, handleRpc(String(body, 0, count)))
            }
            val bytes = reply.body.toByteArray(Charsets.UTF_8)
            val output = client.getOutputStream()
            output.write("HTTP/1.1 ${reply.status} ${if (reply.status == 200) "OK" else "Error"}\r\nContent-Type: application/json; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray(Charsets.US_ASCII))
            output.write(bytes)
            output.flush()
        }
    }

    private fun handleRpc(raw: String): String {
        val request = runCatching { JSONObject(raw) }.getOrElse { return rpcError(null, -32700, "Parse error") }
        val id = request.opt("id")
        return when (request.optString("method")) {
            "initialize" -> JSONObject().put("jsonrpc", "2.0").put("id", id).put("result", JSONObject()
                .put("protocolVersion", "2024-11-05")
                .put("capabilities", JSONObject().put("tools", JSONObject()))
                .put("serverInfo", JSONObject().put("name", "gojo-bridge").put("version", "0.1.0"))).toString()
            "notifications/initialized" -> "{}"
            "tools/list" -> JSONObject().put("jsonrpc", "2.0").put("id", id).put("result", JSONObject().put("tools", JSONArray()
                .put(JSONObject().put("name", "gojo_status").put("description", "Return the assistant's local status.").put("inputSchema", JSONObject().put("type", "object").put("properties", JSONObject())))
                .put(JSONObject().put("name", "gojo_read_screen").put("description", "Read a sanitized local accessibility tree; sensitive screens are blocked.").put("inputSchema", JSONObject().put("type", "object").put("properties", JSONObject()))))).toString()
            "tools/call" -> {
                val name = request.optJSONObject("params")?.optString("name").orEmpty()
                val result = when (name) {
                    "gojo_status" -> "GOJO local bridge active; no continuous speech capture."
                    "gojo_read_screen" -> GojoAccessibilityService.instance?.readVisibleTree() ?: "Accessibility service is not enabled."
                    else -> return rpcError(id, -32602, "Unsupported tool")
                }
                JSONObject().put("jsonrpc", "2.0").put("id", id).put("result", JSONObject()
                    .put("content", JSONArray().put(JSONObject().put("type", "text").put("text", result)))
                    .put("isError", false)).toString()
            }
            else -> rpcError(id, -32601, "Method not found")
        }
    }

    private fun rpcError(id: Any?, code: Int, message: String): String = JSONObject()
        .put("jsonrpc", "2.0").put("id", id ?: JSONObject.NULL)
        .put("error", JSONObject().put("code", code).put("message", message)).toString()

    private data class HttpResponse(val status: Int, val body: String)

    companion object {
        @Volatile var isListening: Boolean = false
            private set
    }
}
