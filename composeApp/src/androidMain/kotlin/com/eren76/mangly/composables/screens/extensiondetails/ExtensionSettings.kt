package com.eren76.mangly.composables.screens.extensiondetails

import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.dp
import com.eren76.manglyextension.plugins.LoadedSource
import com.eren76.manglyextension.plugins.PreferenceImplementation
import com.eren76.manglyextension.plugins.PreferenceUi
import com.eren76.manglyextension.plugins.Source

@Composable
internal fun ExtensionSettings(source: LoadedSource): Unit {
    val allUiSettings: List<Source.SettingGen>? = remember(source) { seedExtensionSettings(source) }
    val prefs: PreferenceImplementation = remember(source) { source.source.preferences as PreferenceImplementation }

    if (allUiSettings == null) {
        ExtensionSettingsUnavailable()
        return
    }

    // Some settings are supposed to be grouped together, for instance settings that enable/disable each other.
    // All groups get their own area this way
    val settingGroups: List<List<Source.SettingGen>> = remember(allUiSettings) {
        groupExtensionSettings(allUiSettings)
            .map { group: List<Source.SettingGen> ->
                group.filter { setting: Source.SettingGen ->
                    setting.uiElement == PreferenceUi.SWITCH || setting.uiElement == PreferenceUi.TEXTAREA
                }
            }
            .filter { group: List<Source.SettingGen> -> group.isNotEmpty() }
    }

    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp)
    ) {
        if (settingGroups.isEmpty()) {
            Text("This extension has no configurable settings.",
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant)
        } else {
            Text("Settings", style = MaterialTheme.typography.titleMedium,
                modifier = Modifier.semantics { heading() })
            for (group: List<Source.SettingGen> in settingGroups) {
                key(source, group.first().key) {
                    ExtensionSettingGroup(group, prefs)
                }
            }
        }
    }
}

@Composable
private fun ExtensionSettingGroup(settings: List<Source.SettingGen>, prefs: PreferenceImplementation): Unit {
    var refreshVersion: Int by remember { mutableStateOf(0) }
    val groupSwitchKeys: List<String> = remember(settings) {
        settings.filter { setting: Source.SettingGen -> setting.uiElement == PreferenceUi.SWITCH }
            .map { setting: Source.SettingGen -> setting.key }
    }

    Surface(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        border = BorderStroke(1.dp, MaterialTheme.colorScheme.outlineVariant),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column {
            if (groupSwitchKeys.size > 1) {
                Text("Keep at least one option enabled.",
                    modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 16.dp, bottom = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
            settings.forEachIndexed { index: Int, setting: Source.SettingGen ->
                key(setting.key) {
                    when (setting.uiElement) {
                        PreferenceUi.SWITCH -> ExtensionPreferenceSwitch(
                            setting = setting,
                            groupSwitchKeys = groupSwitchKeys,
                            prefs = prefs,
                            version = refreshVersion,
                            notifyChanged = { refreshVersion++ }
                        )
                        PreferenceUi.TEXTAREA -> ExtensionPreferenceTextArea(
                            setting = setting,
                            prefs = prefs,
                            modifier = Modifier.padding(horizontal = 20.dp, vertical = 16.dp)
                        )
                        else -> {}
                    }
                }
                if (index < settings.lastIndex) {
                    HorizontalDivider(modifier = Modifier.padding(horizontal = 20.dp),
                        color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.6f))
                }
            }
        }
    }
}

@Composable
private fun ExtensionSettingsUnavailable(): Unit {
    Column(
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp)
            .background(MaterialTheme.colorScheme.errorContainer, RoundedCornerShape(12.dp))
            .padding(16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Row(
            horizontalArrangement = Arrangement.spacedBy(8.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Icon(
                Icons.Outlined.Warning,
                contentDescription = null,
                tint = MaterialTheme.colorScheme.error,
                modifier = Modifier.size(18.dp)
            )
            Text("Settings unavailable", style = MaterialTheme.typography.titleMedium)
        }
        Text(
            "Reopen this page to try again. If the problem continues, contact the extension developer.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant
        )
    }
}
