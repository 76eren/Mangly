package com.eren76.mangly.composables.screens.extensiondetails

import android.content.Context
import android.widget.Toast
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import com.eren76.manglyextension.plugins.PreferenceImplementation
import com.eren76.manglyextension.plugins.Source

@Composable
internal fun ExtensionPreferenceSwitch(
    setting: Source.SettingGen,
    groupSwitchKeys: List<String>,
    prefs: PreferenceImplementation,
    version: Int,
    notifyChanged: () -> Unit,
    modifier: Modifier = Modifier
): Unit {
    val context: Context = LocalContext.current
    val key: String = setting.key
    var checked: Boolean by remember(key, version) { mutableStateOf(prefs.getBoolean(key, false)) }

    BoxWithConstraints(
        contentAlignment = Alignment.CenterStart,
        modifier = modifier
            .fillMaxWidth()
            .heightIn(min = 72.dp)
            .toggleable(value = checked, role = Role.Switch, onValueChange = { newValue: Boolean ->
                val disables: List<String> = setting.disables ?: emptyList()
                val enables: List<String> = setting.enables ?: emptyList()

                if (!newValue && groupSwitchKeys.size > 1 &&
                    groupSwitchKeys.none { otherKey: String -> otherKey != key && prefs.getBoolean(otherKey, false) }) {
                    Toast.makeText(
                        context,
                        "At least one option must stay enabled.",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@toggleable
                }

                if (newValue) {
                    for (disableKey: String in disables) {
                        prefs.setBoolean(disableKey, false)
                    }
                    for (enableKey: String in enables) {
                        prefs.setBoolean(enableKey, true)
                    }
                }

                checked = newValue
                prefs.setBoolean(key, newValue)

                notifyChanged()
            })
            .padding(horizontal = 20.dp, vertical = 12.dp)
    ) {
        val stackControls: Boolean = this.maxWidth < 200.dp * LocalDensity.current.fontScale
        FlowRow(
            modifier = Modifier.fillMaxWidth(),
            maxItemsInEachRow = if (stackControls) 1 else 2,
            horizontalArrangement = Arrangement.spacedBy(16.dp, Alignment.End),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            itemVerticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = setting.description,
                modifier = Modifier.weight(1f)
            )
            Switch(checked = checked, onCheckedChange = null)
        }
    }
}

@Composable
internal fun ExtensionPreferenceTextArea(
    setting: Source.SettingGen,
    prefs: PreferenceImplementation,
    modifier: Modifier = Modifier
): Unit {
    val key: String = setting.key
    var text: String by remember(key) { mutableStateOf(prefs.getString(key, setting.content ?: "")) }
    var expanded: Boolean by remember(key) { mutableStateOf(false) }

    Column(
        modifier = modifier.fillMaxWidth(),
        verticalArrangement = Arrangement.spacedBy(12.dp)
    ) {
        Text(text = setting.description)

        if (expanded) {
            OutlinedTextField(
                value = text,
                onValueChange = { newText: String ->
                    text = newText
                    prefs.setString(key, newText, uiElement = setting.uiElement)
                },
                label = { Text(setting.description, maxLines = 1, overflow = TextOverflow.Ellipsis) },
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth(),
                minLines = 3,
                maxLines = 6
            )
        } else if (text.isNotBlank()) {
            Text(
                text = text,
                modifier = Modifier.fillMaxWidth(),
                style = MaterialTheme.typography.bodyMedium,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 3,
                overflow = TextOverflow.Ellipsis
            )
        }
        TextButton(
            onClick = { expanded = !expanded },
            modifier = Modifier.align(Alignment.End)
        ) {
            Text(if (expanded) "Done" else "Edit")
        }
    }
}
