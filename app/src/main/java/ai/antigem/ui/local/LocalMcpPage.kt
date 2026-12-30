package ai.antigem.ui.local

import ai.antigem.data.agent.local.LocalAgentPreferences
import ai.antigem.data.agent.local.LocalMcpBridge
import ai.antigem.i18n.L
import ai.antigem.ui.claude.ClaudeCard
import ai.antigem.ui.settings.McpPresets
import ai.antigem.ui.settings.McpPresetCell
import ai.antigem.ui.settings.McpSetupLinks
import ai.antigem.ui.settings.SettingsSection
import ai.antigem.ui.settings.agents.AgentColumn
import ai.antigem.ui.settings.components.SettingsRule
import ai.antigem.ui.settings.components.SettingsSwitch
import ai.antigem.ui.settings.search.SearchableSetting
import ai.antigem.ui.settings.search.searchableSetting
import androidx.compose.foundation.relocation.BringIntoViewRequester
import androidx.compose.foundation.relocation.bringIntoViewRequester
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Apps
import androidx.compose.material.icons.outlined.Delete
import androidx.compose.material.icons.outlined.EditNote
import androidx.compose.material.icons.outlined.Extension
import androidx.compose.material.icons.outlined.Hub
import androidx.compose.material.icons.outlined.Language
import androidx.compose.material.icons.outlined.NetworkCheck
import androidx.compose.material.icons.outlined.Palette
import androidx.compose.material.icons.outlined.Pets
import androidx.compose.material.icons.outlined.PhoneAndroid
import androidx.compose.material.icons.outlined.RecordVoiceOver
import androidx.compose.material.icons.outlined.Security
import androidx.compose.material.icons.outlined.Terminal
import androidx.compose.material.icons.outlined.VideoCall
import androidx.compose.material3.FilterChip
import androidx.compose.material3.FilterChipDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import ai.antigem.ui.components.LocalAccent

private class LocalMcpPreset(
    val tag: Modifier,
    val name: String,
    val subtitle: String,
    val icon: ImageVector,
    val server: String
)

/**
 * Settings → On-device → MCP servers: lets the local (LiteRT-LM) model call AntiGem's own MCP tools through
 * [LocalMcpBridge]. Everything runs on this phone; no external MCP client or server is started.
 */
@Composable
internal fun LocalMcpPage() {
    val context = LocalContext.current
    val prefs = remember(context) { LocalAgentPreferences.get(context) }
    val settings by prefs.settings.collectAsState()
    val netcapOn by ai.antigem.data.netcap.NetcapFeature.active.collectAsState()
    val listRequester = remember { BringIntoViewRequester() }

    val presets = buildList {
        fun add(tag: Modifier, name: String, subtitle: String, icon: ImageVector, server: String) =
            this@buildList.add(LocalMcpPreset(tag, name, subtitle, icon, server))
        add(Modifier.searchableSetting(SettingsSection.LOCAL_MCP, L.common.browser),
            L.common.browser, L.local.mcp.browserHint, Icons.Outlined.Language, "browser_mcp")
        add(Modifier.searchableSetting(SettingsSection.LOCAL_MCP, L.common.terminal),
            L.common.terminal, L.local.mcp.terminalHint, Icons.Outlined.Terminal, "terminal_mcp")
        add(Modifier.searchableSetting(SettingsSection.LOCAL_MCP, L.opencode.mcp.android),
            L.opencode.mcp.android, L.local.mcp.androidHint, Icons.Outlined.PhoneAndroid, "android_automation_mcp")
        add(Modifier.searchableSetting(SettingsSection.LOCAL_MCP, L.common.notesToDos),
            L.common.notesToDos, L.local.mcp.notesHint, Icons.Outlined.EditNote, "notes_mcp")
        add(Modifier.searchableSetting(SettingsSection.LOCAL_MCP, L.common.theme),
            L.common.theme, L.local.mcp.themeHint, Icons.Outlined.Palette, "theme_mcp")
        add(Modifier.searchableSetting(SettingsSection.LOCAL_MCP, L.common.language),
            L.common.language, L.local.mcp.languageHint, Icons.Outlined.Language, "language_mcp")
        add(Modifier.searchableSetting(SettingsSection.LOCAL_MCP, L.pets.packs.mcpTitle),
            L.pets.packs.mcpTitle, L.pets.packs.mcpSub, Icons.Outlined.Pets, "pet_mcp")
        add(Modifier.searchableSetting(SettingsSection.LOCAL_MCP, L.common.stitch),
            L.common.stitch, L.local.mcp.flowHint, Icons.Outlined.VideoCall, "google_flow_mcp")
        add(Modifier.searchableSetting(SettingsSection.LOCAL_MCP, L.common.pluginDeveloper),
            L.common.pluginDeveloper, L.local.mcp.pluginDevHint, Icons.Outlined.Extension, "custom_plugin_developer_mcp")
        add(Modifier.searchableSetting(SettingsSection.LOCAL_MCP, L.common.miniAppDeveloper),
            L.common.miniAppDeveloper, L.local.mcp.miniAppHint, Icons.Outlined.Apps, "mini_app_developer_mcp")
        add(Modifier.searchableSetting(SettingsSection.LOCAL_MCP, L.common.jarvis),
            L.common.jarvis, L.local.mcp.jarvisHint, Icons.Outlined.RecordVoiceOver, "jarvis_mcp")
        if (netcapOn) add(Modifier.searchableSetting(SettingsSection.LOCAL_MCP, L.netcap.preset.title),
            L.netcap.preset.title, L.netcap.preset.subtitle, Icons.Outlined.NetworkCheck, "network_mcp")
        LocalMcpBridge.extensionServers().forEach { ext ->
            add(Modifier, ext.title, ext.subtitle, Icons.Outlined.Extension, ext.name)
        }
    }

    fun toggle(server: String) {
        prefs.update { s ->
            s.copy(mcpServers = if (server in s.mcpServers) s.mcpServers - server else s.mcpServers + server)
        }
    }

    AgentColumn {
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

        ClaudeCard {
            McpPresets(
                presets, settings.mcpServers.size, listRequester, L.common.quickPresets,
                Modifier.searchableSetting(
                    SettingsSection.LOCAL_MCP, L.common.quickPresets,
                    keywords = "local on-device mcp server browser terminal android torch"
                )
            ) { p ->
                McpPresetCell(
                    tag = p.tag, name = p.name, subtitle = p.subtitle, icon = p.icon,
                    added = p.server in settings.mcpServers, addedLabel = L.local.mcp.enabled,
                    enabled = settings.mcpEnabled
                ) { toggle(p.server) }
            }
        }

        ClaudeCard {
            Text(L.local.mcp.enabledServers(settings.mcpServers.size),
                Modifier.bringIntoViewRequester(listRequester),
                fontWeight = FontWeight.Bold, fontSize = 14.sp)
            if (settings.mcpServers.isEmpty()) {
                Text(L.local.mcp.noServersYet, fontSize = 12.sp,
                    color = MaterialTheme.colorScheme.onSurfaceVariant, modifier = Modifier.padding(top = 4.dp))
            }
            settings.mcpServers.sorted().forEachIndexed { i, server ->
                if (i > 0) SettingsRule(0.dp)
                val known = LocalMcpBridge.builtInServers().firstOrNull { it.name == server }
                val label = known?.title
                    ?: LocalMcpBridge.extensionServers().firstOrNull { it.name == server }?.title
                    ?: server
                val subtitle = known?.subtitle ?: L.local.mcp.customServer
                ai.antigem.ui.settings.ConfiguredServer(
                    label, local = true, checked = settings.mcpEnabled,
                    status = if (settings.mcpEnabled) L.local.mcp.enabled else L.common.disabled,
                    color = if (settings.mcpEnabled) MaterialTheme.colorScheme.primary else MaterialTheme.colorScheme.onSurfaceVariant,
                    address = server, error = null, changing = false, enabled = false, toggle = {},
                    transport = L.local.mcp.inProcess
                ) {
                    TextButton(onClick = { toggle(server) }) { Text(L.common.remove) }
                }
                Text(subtitle, fontSize = 11.5.sp, color = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.padding(start = 36.dp))
            }
        }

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

        McpSetupLinks()
    }
}
