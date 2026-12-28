package com.gojo.assistant

import android.app.Service
import android.content.Intent
import android.os.IBinder
import org.json.JSONArray
import org.json.JSONObject
import java.io.BufferedInputStream
import java.io.ByteArrayOutputStream
import java.net.InetAddress
import java.net.ServerSocket
import java.net.Socket
import java.security.MessageDigest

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
            val input = BufferedInputStream(client.getInputStream())
            val requestLine = readAsciiLine(input).orEmpty()
            val headers = HashMap<String, String>()
            while (true) {
                val line = readAsciiLine(input) ?: break
                if (line.isEmpty()) break
                val split = line.indexOf(':')
                if (split > 0) headers[line.substring(0, split).trim().lowercase()] = line.substring(split + 1).trim()
            }
            val length = (headers["content-length"]?.toIntOrNull() ?: 0)
            if (length !in 0..65536) {
                writeResponse(client, HttpResponse(413, "{}"))
                return
            }
            val body = ByteArray(length)
            var count = 0
            while (count < length) {
                val read = input.read(body, count, length - count)
                if (read < 0) break
                count += read
            }
            val path = requestLine.split(' ').getOrNull(1)
            val token = BridgeAuth.get(this)
            val expected = "Bearer $token".toByteArray(Charsets.UTF_8)
            val provided = headers["authorization"].orEmpty().toByteArray(Charsets.UTF_8)
            val authorized = MessageDigest.isEqual(expected, provided)
            val reply = when {
                path != "/mcp" -> HttpResponse(404, "{}")
                !authorized -> HttpResponse(401, "{}")
                count != length -> HttpResponse(400, "{}")
                else -> HttpResponse(200, handleRpc(String(body, Charsets.UTF_8)))
            }
            writeResponse(client, reply)
        }
    }

    private fun readAsciiLine(input: BufferedInputStream): String? {
        val bytes = ByteArrayOutputStream()
        while (true) {
            val value = input.read()
            if (value < 0) return if (bytes.size() == 0) null else bytes.toString(Charsets.US_ASCII.name())
            if (value == '\n'.code) break
            if (value != '\r'.code) {
                if (bytes.size() >= 8192) return null
                bytes.write(value)
            }
        }
        return bytes.toString(Charsets.US_ASCII.name())
    }

    private fun writeResponse(client: Socket, response: HttpResponse) {
        val bytes = response.body.toByteArray(Charsets.UTF_8)
        val reason = when (response.status) {
            200 -> "OK"
            400 -> "Bad Request"
            401 -> "Unauthorized"
            404 -> "Not Found"
            else -> "Error"
        }
        val output = client.getOutputStream()
        output.write("HTTP/1.1 ${response.status} $reason\r\nContent-Type: application/json; charset=utf-8\r\nContent-Length: ${bytes.size}\r\nConnection: close\r\n\r\n".toByteArray(Charsets.US_ASCII))
        output.write(bytes)
        output.flush()
    }

    private fun handleRpc(raw: String): String {
        val request = runCatching { JSONObject(raw) }.getOrElse { return rpcError(null, -32700, "Parse error") }
        val id = request.opt("id")
        return when (request.optString("method")) {
            "initialize" -> JSONObject().put("jsonrpc", "2.0").put("id", id).put("result", JSONObject()
                .put("protocolVersion", "2024-11-05")
                .put("capabilities", JSONObject().put("tools", JSONObject()))
                .put("serverInfo", JSONObject().put("name", "gojo-bridge").put("version", "2.0.0"))).toString()
            "notifications/initialized" -> "{}"
            "tools/list" -> JSONObject().put("jsonrpc", "2.0").put("id", id).put("result", JSONObject().put("tools", toolDefinitions())).toString()
            "tools/call" -> callTool(id, request.optJSONObject("params") ?: JSONObject())
            else -> rpcError(id, -32601, "Method not found")
        }
    }

    private fun toolDefinitions(): JSONArray {
        val tools = JSONArray()
        fun add(name: String, description: String, properties: JSONObject = JSONObject(), required: JSONArray = JSONArray()) {
            tools.put(JSONObject().put("name", name).put("description", description)
                .put("inputSchema", JSONObject().put("type", "object").put("properties", properties).put("required", required)))
        }
        fun textProperty(name: String, desc: String) = JSONObject().put(name, JSONObject().put("type", "string").put("description", desc))
        fun textRequired(name: String) = JSONArray().put(name)
        add("gojo_status", "Read actual local assistant and MCP state.")
        add("gojo_read_screen", "Read a sanitized local accessibility tree; sensitive-looking content blocks the result.")
        add("gojo_open_app", "Open an installed app by its visible label.", textProperty("app", "Installed app label"), textRequired("app"))
        add("gojo_open_url", "Open an HTTPS URL in the Android default handler.", textProperty("url", "HTTPS URL"), textRequired("url"))
        add("gojo_browser_search", "Open a web search in the default browser.", textProperty("query", "Search query"), textRequired("query"))
        add("gojo_youtube_play", "Open YouTube search results; playback is not automated.", textProperty("query", "Search query"), textRequired("query"))
        add("gojo_press_back", "Request Android Back using the enabled accessibility service.")
        add("gojo_press_home", "Open the Android Home screen.")
        add("gojo_stop", "Report whether a supported background operation is running; this build has no autonomous loop.")
        return tools
    }

    private fun callTool(id: Any?, params: JSONObject): String {
        val name = params.optString("name")
        val args = params.optJSONObject("arguments") ?: JSONObject()
        val result = when (name) {
            "gojo_status" -> "GOJO MCP ${if (isListening) "listening" else "stopped"}; command recognition is one-shot; no autonomous action is running."
            "gojo_read_screen" -> GojoAccessibilityService.instance?.readVisibleTree() ?: "Accessibility service is not enabled."
            "gojo_open_url" -> {
                val url = args.optString("url").trim()
                if (!url.startsWith("https://", true)) "Blocked: only HTTPS URLs are accepted by MCP."
                else FastPathRouter(this).execute("open url $url")
            }
            "gojo_browser_search" -> FastPathRouter(this).execute("browser search ${args.optString("query")}")
            "gojo_youtube_play" -> FastPathRouter(this).execute("youtube ${args.optString("query")}")
            "gojo_open_app" -> FastPathRouter(this).execute("open ${args.optString("app")}")
            "gojo_press_back" -> FastPathRouter(this).execute("back")
            "gojo_press_home" -> FastPathRouter(this).execute("home")
            "gojo_stop" -> "No autonomous or background operation is running."
            else -> return rpcError(id, -32602, "Unsupported tool")
        }
        val isError = result.startsWith("Blocked", true) || result.startsWith("Command not available", true) || result.startsWith("Enable GOJO", true)
        return JSONObject().put("jsonrpc", "2.0").put("id", id).put("result", JSONObject()
            .put("content", JSONArray().put(JSONObject().put("type", "text").put("text", result)))
            .put("isError", isError)).toString()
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
