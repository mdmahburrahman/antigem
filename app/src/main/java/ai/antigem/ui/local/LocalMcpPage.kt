package ai.antigem.ui.local

import ai.antigem.data.agent.local.LocalAgentPreferences
import ai.antigem.data.agent.local.LocalMcpBridge
import ai.antigem.i18n.L
import ai.antigem.ui.claude.ClaudeCard
import ai.antigem.ui.components.LocalAccent
import ai.antigem.ui.settings.McpSetupLinks
import ai.antigem.ui.settings.SettingsSection
import ai.antigem.ui.settings.components.SettingsList
import ai.antigem.ui.settings.components.SettingsSwitch
import ai.antigem.ui.settings.search.SearchableSetting
import ai.antigem.ui.settings.search.searchableSetting
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * Settings → On-device → MCP servers: lets the local (LiteRT-LM) model call AntiGem's own MCP tools through
 * [LocalMcpBridge]. Everything runs on this phone; no external MCP client or server is started.
 *
 * Uses a single LazyColumn so it never nests a scrolling column inside another scrolling column.
 */
@Composable
internal fun LocalMcpPage() {
    val context = LocalContext.current
    val prefs = remember(context) { LocalAgentPreferences.get(context) }
    val settings by prefs.settings.collectAsState()
    val netcapOn by ai.antigem.data.netcap.NetcapFeature.active.collectAsState()

    val servers = buildList {
        addAll(LocalMcpBridge.builtInServers())
        if (netcapOn) add(LocalMcpBridge.Server("network_mcp", L.netcap.preset.title, L.netcap.preset.subtitle))
        addAll(LocalMcpBridge.extensionServers())
    }

    fun toggle(server: String) {
        prefs.update { s ->
            s.copy(mcpServers = if (server in s.mcpServers) s.mcpServers - server else s.mcpServers + server)
        }
    }

    SettingsList(verticalArrangement = Arrangement.spacedBy(12.dp)) {
        item {
            ClaudeCard {
                SearchableSetting(SettingsSection.LOCAL_MCP, L.local.mcp.tools) {
                    Column {
                        SettingsSwitch(
                            L.local.mcp.tools,
                            settings.mcpEnabled,
                            { v -> prefs.update { it.copy(mcpEnabled = v) } },
                            hint = L.local.mcp.toolsHint,
                            horizontalPadding = 0.dp
                        )
                        Text(
                            L.local.mcp.howItWorks,
                            fontSize = 11.5.sp, lineHeight = 16.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                            modifier = Modifier.padding(top = 6.dp)
                        )
                    }
                }
            }
        }
        item {
            ClaudeCard {
                Text(L.local.mcp.enabledServers(settings.mcpServers.size),
                    fontWeight = FontWeight.Bold, fontSize = 14.sp)
                Text(L.local.mcp.serverListHint, fontSize = 11.5.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(top = 4.dp, bottom = 6.dp))
                servers.forEach { server ->
                    val title = if (server.title.isNotBlank()) server.title else server.name
                    Column(Modifier.searchableSetting(SettingsSection.LOCAL_MCP, title, keywords = "mcp " + server.name)) {
                        SettingsSwitch(
                            title,
                            server.name in settings.mcpServers,
                            { toggle(server.name) },
                            enabled = settings.mcpEnabled,
                            hint = server.subtitle,
                            horizontalPadding = 0.dp
                        )
                    }
                }
            }
        }
        item {
            ClaudeCard {
                SearchableSetting(SettingsSection.LOCAL_MCP, L.local.mcp.maxToolCalls) {
                    Column {
                        Text(L.local.mcp.maxToolCalls, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                        Text(L.local.mcp.maxToolCallsHint, fontSize = 11.5.sp,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                            (1..8).forEach { n ->
                                FilterChip(
                                    selected = settings.mcpMaxCalls == n,
                                    onClick = { prefs.update { it.copy(mcpMaxCalls = n) } },
                                    label = { Text(n.toString(), fontSize = 12.sp) },
                                    colors = FilterChipDefaults.filterChipColors(selectedContainerColor = LocalAccent.copy(alpha = 0.2f))
                                )
                            }
                        }
                    }
                }
                Spacer(Modifier.height(8.dp))
                SearchableSetting(SettingsSection.LOCAL_MCP, L.local.mcp.askBeforeActions) {
                    SettingsSwitch(
                        L.local.mcp.askBeforeActions, settings.mcpConfirmActions,
                        { v -> prefs.update { it.copy(mcpConfirmActions = v) } },
                        hint = L.local.mcp.askBeforeActionsHint, horizontalPadding = 0.dp
                    )
                }
                if (settings.mcpTrustedTools.isNotEmpty()) {
                    Spacer(Modifier.height(8.dp))
                    Text(L.local.mcp.trustedTools, fontWeight = FontWeight.SemiBold, fontSize = 13.5.sp)
                    settings.mcpTrustedTools.sorted().forEach { key ->
                        Row(verticalAlignment = Alignment.CenterVertically) {
                            Icon(Icons.Outlined.Security, null, Modifier.padding(end = 8.dp),
                                tint = MaterialTheme.colorScheme.onSurfaceVariant)
                            Text(key, fontSize = 12.sp, modifier = Modifier.weight(1f))
                            IconButton(onClick = { prefs.update { it.copy(mcpTrustedTools = it.mcpTrustedTools - key) } }) {
                                Icon(Icons.Outlined.Delete, L.common.remove, tint = MaterialTheme.colorScheme.error)
                            }
                        }
                    }
                }
            }
        }
        item { McpSetupLinks() }
    }
}
