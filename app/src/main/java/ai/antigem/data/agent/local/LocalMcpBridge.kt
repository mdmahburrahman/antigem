package ai.antigem.data.agent.local

import android.content.Context
import ai.antigem.data.remote.AndroidLocalBridgeServer
import ai.antigem.ui.browser.BrowserExtensionManager
import org.json.JSONArray
import org.json.JSONObject

/**
 * Connects the Local (on-device) agent to AntiGem's own MCP servers, in-process: no HTTP, no extra process and no
 * device-id header. LiteRT-LM has no native function-calling API, so the model asks for a tool with a small JSON
 * envelope in its answer (see [parseToolCall]); this bridge validates the name and runs the real MCP tool.
 *
 * Only servers that are safe to call in-process are offered here. Servers whose tools need a Jarvis chat session or a
 * mini-app permission context are handled separately or left to their own agent.
 */
object LocalMcpBridge {

    /** A built-in MCP server the on-device model can use. */
    data class Server(val name: String, val title: String, val subtitle: String)

    /** The built-in presets, in the order they appear in Settings. */
    fun builtInServers(): List<Server> = listOf(
        Server("browser_mcp", "Browser", "Open pages and read live information from the internet"),
        Server("terminal_mcp", "Terminal", "Run commands and scripts in the in-app terminal"),
        Server("android_automation_mcp", "Android automation", "Open apps, tap, type, torch and phone controls"),
        Server("notes_mcp", "Notes & To-dos", "Read and edit your notes"),
        Server("theme_mcp", "Theme", "Create and switch app themes"),
        Server("language_mcp", "Language", "Translate the app and add languages"),
        Server("pet_mcp", "Pets", "Create and change pets"),
        Server("google_flow_mcp", "Google Flow", "Generate images and videos"),
        Server("custom_plugin_developer_mcp", "Plugin developer", "Build and test AntiGem plugins"),
        Server("mini_app_developer_mcp", "Mini app developer", "Build, test and sign mini apps"),
        Server("jarvis_mcp", "Jarvis", "Timers, speech and Jarvis controls")
    )

    /** Installed browser plugins also expose MCP tools (extension_<id>). */
    fun extensionServers(): List<Server> = runCatching {
        BrowserExtensionManager.instance.extensions.filter { it.isEnabled && it.toolCount > 0 }.map { ext ->
            Server(BrowserExtensionManager.instance.mcpServerName(ext.id), ext.name, "Installed AntiGem plugin")
        }
    }.getOrDefault(emptyList())

    data class ToolCall(val server: String, val tool: String, val arguments: JSONObject)

    private fun jsonRpc(method: String, params: JSONObject = JSONObject()) = JSONObject()
        .put("jsonrpc", "2.0")
        .put("id", 1)
        .put("method", method)
        .put("params", params)

    private fun unwrap(res: JSONObject): JSONObject {
        res.optJSONObject("error")?.let { err ->
            return JSONObject().put("content", JSONArray().put(JSONObject()
                .put("type", "text")
                .put("text", "MCP error ${err.optInt("code")}: ${err.optString("message")}")))
                .put("isError", true)
        }
        return res.optJSONObject("result") ?: JSONObject().put("isError", true)
            .put("content", JSONArray().put(JSONObject().put("type", "text").put("text", "No result from MCP server")))
    }

    /** The tools of [server], as an MCP tools/list array. Empty when the server is not available. */
    suspend fun tools(context: Context, server: String): JSONArray = try {
        when {
            server.startsWith("extension_") -> {
                // extension_<id> tools are served by the installed plugin itself
                val res = BrowserExtensionManager.instance.tools(server.removePrefix("extension_"))
                res
            }
            server == "jarvis_mcp" -> ai.antigem.data.jarvis.JarvisMcp.tools()
            server == "custom_plugin_developer_mcp" -> ai.antigem.ui.browser.WebViewExtensionDeveloper.tools(context)
            server == "mini_app_developer_mcp" -> ai.antigem.ui.miniapps.MiniAppDevMcp.tools()
            server == "network_mcp" && ai.antigem.data.netcap.NetcapFeature.active.value -> {
                val body = jsonRpc("tools/list").toString()
                val (_, _, text) = ai.antigem.data.netcap.NetcapManager.proxyMcp(context, "POST", body)
                runCatching { JSONObject(text).optJSONObject("result")?.optJSONArray("tools") ?: JSONArray() }
                    .getOrDefault(JSONArray())
            }
            else -> {
                val res = AndroidLocalBridgeServer.instance.callMcpInProcess(context, server, jsonRpc("tools/list"))
                    ?: return JSONArray()
                unwrap(res).optJSONArray("tools") ?: JSONArray()
            }
        }
    } catch (t: Throwable) {
        JSONArray()
    }

    /** Runs [tool] on [server] with [args], returning the MCP result object (with content / isError). */
    suspend fun call(context: Context, server: String, tool: String, args: JSONObject): JSONObject = try {
        when {
            server.startsWith("extension_") -> BrowserExtensionManager.instance.callTool(
                server.removePrefix("extension_"), tool, args
            )
            server == "jarvis_mcp" -> ai.antigem.data.jarvis.JarvisMcp.call(context, tool, JSONObject(args.toString()))
            server == "custom_plugin_developer_mcp" -> ai.antigem.ui.browser.WebViewExtensionDeveloper.call(context, tool, args)
            server == "mini_app_developer_mcp" -> ai.antigem.ui.miniapps.MiniAppDevMcp.call(context, tool, args)
            server == "network_mcp" && ai.antigem.data.netcap.NetcapFeature.active.value -> {
                val body = jsonRpc("tools/call", JSONObject().put("name", tool).put("arguments", args)).toString()
                val (_, _, text) = ai.antigem.data.netcap.NetcapManager.proxyMcp(context, "POST", body)
                runCatching { unwrap(JSONObject(text)) }.getOrDefault(errorResult("Invalid response from network_mcp"))
            }
            else -> {
                val res = AndroidLocalBridgeServer.instance.callMcpInProcess(
                    context, server,
                    jsonRpc("tools/call", JSONObject().put("name", tool).put("arguments", args))
                ) ?: return errorResult("Unknown MCP server: $server")
                unwrap(res)
            }
        }
    } catch (t: Throwable) {
        errorResult("$tool failed: ${t.message ?: t.javaClass.simpleName}")
    }

    private fun errorResult(message: String) = JSONObject().put("isError", true)
        .put("content", JSONArray().put(JSONObject().put("type", "text").put("text", message)))

    /** Flattens an MCP result into text the on-device model can read (images become a short note). */
    fun formatResult(result: JSONObject, maxChars: Int = 3600): String {
        val content = result.optJSONArray("content") ?: JSONArray()
        val out = StringBuilder()
        for (i in 0 until content.length()) {
            val item = content.optJSONObject(i) ?: continue
            when (item.optString("type")) {
                "text" -> out.append(item.optString("text"))
                "image" -> out.append("[image: ${item.optString("mimeType", "image")}]")
                else -> item.optString("text").takeIf { it.isNotBlank() }?.let { out.append(it) }
            }
            if (out.length < maxChars) out.append('\n')
        }
        val prefix = if (result.optBoolean("isError")) "Tool error: " else ""
        return (prefix + out.toString().trim()).ifBlank { "(empty result)" }
            .let { if (it.length > maxChars) it.take(maxChars) + "\n…(truncated)" else it }
    }

    /** Read-only tools can run without an approval prompt; anything else asks the user first. */
    fun isReadOnly(tool: String): Boolean {
        val readWords = listOf("get", "read", "list", "find", "status", "screenshot", "search", "query", "inspect", "help", "version", "count", "fetch")
        return readWords.any { w -> tool.contains(w, true) } &&
            !listOf("set", "send", "create", "delete", "remove", "install", "uninstall", "tap", "type", "scroll", "swipe", "press", "run", "exec", "launch", "open", "click", "start", "stop", "kill", "write", "update", "cancel").any { w -> tool.contains(w, true) }
    }

    /**
     * Parses a tool request from the model's answer. Accepts a bare JSON object or one fenced in ```json … ```,
     * either as {"tool_call":{"server":…,"tool":…,"arguments":…}} or {"server":…,"tool":…,"arguments":…}.
     */
    fun parseToolCall(text: String, allowedServers: Set<String>): ToolCall? {
        val trimmed = text.trim()
        val candidates = mutableListOf<String>()
        Regex("```(?:json)?\\s*([\\s\\S]*?)```", RegexOption.IGNORE_CASE).findAll(trimmed)
            .forEach { candidates += it.groupValues[1].trim() }
        candidates += trimmed
        val start = trimmed.indexOf('{')
        val end = trimmed.lastIndexOf('}')
        if (start >= 0 && end > start) candidates += trimmed.substring(start, end + 1)
        for (c in candidates) {
            val obj = runCatching { JSONObject(c) }.getOrNull() ?: continue
            val call = obj.optJSONObject("tool_call") ?: obj
            val server = call.optString("server").trim()
            val tool = call.optString("tool").trim()
            if (server !in allowedServers || tool.isBlank()) continue
            val args = call.optJSONObject("arguments") ?: JSONObject()
            return ToolCall(server, tool, args)
        }
        return null
    }

    /** Compact tool catalog for the system prompt (kept small so it fits a phone-sized context window). */
    fun catalogPrompt(tools: List<Pair<String, JSONObject>>, maxChars: Int): String {
        if (tools.isEmpty()) return ""
        val out = StringBuilder("Available MCP tools (call only when needed):\n")
        for ((server, tool) in tools) {
            val name = tool.optString("name")
            val desc = tool.optString("description").lineSequence().firstOrNull().orEmpty().take(150)
            val props = tool.optJSONObject("inputSchema")?.optJSONObject("properties")
            val keys = props?.keys()?.asSequence()?.joinToString(",") { it.take(24) } ?: ""
            val line = "- $server/$name($keys): $desc\n"
            if (out.length + line.length > maxChars) break
            out.append(line)
        }
        return out.toString().trim()
    }
}
