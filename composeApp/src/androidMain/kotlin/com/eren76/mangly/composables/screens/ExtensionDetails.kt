package com.eren76.mangly.composables.screens

import android.content.ClipData
import android.content.ClipboardManager
import android.content.SharedPreferences
import android.widget.Toast
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.KeyboardArrowDown
import androidx.compose.material.icons.filled.KeyboardArrowUp
import androidx.compose.material.icons.outlined.Warning
import androidx.compose.material3.Button
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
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
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.eren76.mangly.composables.shared.topbar.TopBarDeleteExtensionFromExtensionDetails
import com.eren76.manglyextension.plugins.LoadedSource
import com.eren76.manglyextension.plugins.PreferenceImplementation
import com.eren76.manglyextension.plugins.PreferenceUi
import com.eren76.manglyextension.plugins.Source


@Composable
fun ExtensionDetails(cardData: CardData, loadedSource: LoadedSource?, extensionTargetApiVersion: Int?) {
    Scaffold(
        topBar = { TopBarDeleteExtensionFromExtensionDetails(cardData.metadata) }
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .padding(paddingValues)
                .verticalScroll(rememberScrollState())
                .padding(horizontal = 24.dp, vertical = 16.dp)
        ) {
            Row(
                modifier = Modifier.fillMaxWidth().padding(bottom = 24.dp),
                horizontalArrangement = Arrangement.spacedBy(16.dp),
                verticalAlignment = Alignment.CenterVertically
            ) {
                Image(
                    painter = cardData.imagePainter,
                    contentDescription = null,
                    modifier = Modifier.size(56.dp).clip(RoundedCornerShape(12.dp))
                )
                Column(modifier = Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(4.dp)) {
                    Text(
                        text = cardData.title,
                        style = MaterialTheme.typography.headlineSmall,
                        modifier = Modifier.semantics { heading() }
                    )
                    Text(
                        text = "Version ${cardData.metadata.version}",
                        style = MaterialTheme.typography.bodyMedium,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                }
            }
            HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)

            if (loadedSource == null) {
                ExtensionError(
                    cardData = cardData,
                    extensionTargetApiVersion = extensionTargetApiVersion
                )
            } else {
                ExtensionSettings(loadedSource)
            }
        }
    }
}

@Composable
private fun ExtensionError(cardData: CardData, extensionTargetApiVersion: Int?) {
    val context = LocalContext.current
    var showTechnicalDetails by remember(cardData.metadata.extensionId, extensionTargetApiVersion) {
        mutableStateOf(false)
    }

    val (errorTitle, errorMessage) = when {
        extensionTargetApiVersion == null ->
            "Couldn't load this extension" to
                "This extension doesn't report an API version and couldn't be loaded. " +
                "Try an updated version, or contact its developer."
        extensionTargetApiVersion < Source.API_VERSION ->
            "Update this extension" to
                "This extension was built for an older version of Mangly. " +
                "Install an updated extension to use it."
        extensionTargetApiVersion > Source.API_VERSION ->
            "Check for a Mangly update" to
                "This extension was built for a newer version of Mangly. " +
                "Check for an app update, or ask its developer for a compatible version."
        else ->
            "This extension couldn't start" to
                "The API versions match, but source functions may be incompatible " +
                "or initialization may have failed. Contact the extension developer for a fix."
    }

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
            Icon(Icons.Outlined.Warning, contentDescription = null,
                tint = MaterialTheme.colorScheme.error, modifier = Modifier.size(18.dp))
            Text("Extension unavailable", style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.error)
        }
        Text(errorTitle, style = MaterialTheme.typography.titleLarge,
            modifier = Modifier.semantics { heading() })
        Text(errorMessage, style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant)
    }

    Surface(
        modifier = Modifier.fillMaxWidth().padding(top = 24.dp),
        shape = RoundedCornerShape(12.dp),
        color = MaterialTheme.colorScheme.surfaceContainerLow
    ) {
        Column(modifier = Modifier.padding(horizontal = 16.dp)) {
            TextButton(
                onClick = { showTechnicalDetails = !showTechnicalDetails },
                modifier = Modifier.fillMaxWidth().semantics {
                    stateDescription = if (showTechnicalDetails) "Expanded" else "Collapsed"
                },
                contentPadding = PaddingValues(vertical = 12.dp)
            ) {
                Text("Technical details", modifier = Modifier.weight(1f),
                    color = MaterialTheme.colorScheme.onSurface,
                    style = MaterialTheme.typography.bodyMedium)
                Icon(
                    if (showTechnicalDetails) Icons.Default.KeyboardArrowUp else Icons.Default.KeyboardArrowDown,
                    contentDescription = null,
                    tint = MaterialTheme.colorScheme.onSurfaceVariant,
                    modifier = Modifier.size(20.dp)
                )
            }
            AnimatedVisibility(visible = showTechnicalDetails) {
                Column(verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant)
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Extension target API", modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(extensionTargetApiVersion?.toString() ?: "Not declared",
                            style = MaterialTheme.typography.bodyMedium)
                    }
                    Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                        Text("Mangly API", modifier = Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant)
                        Text(Source.API_VERSION.toString(), style = MaterialTheme.typography.bodyMedium)
                    }
                    TextButton(
                        onClick = {
                            val details = "${cardData.title} (${cardData.metadata.version})\n" +
                                "$errorTitle\n$errorMessage\n\n" +
                                "Extension target API: ${extensionTargetApiVersion ?: "Not declared"}\n" +
                                "Mangly API: ${Source.API_VERSION}"
                            context.getSystemService(ClipboardManager::class.java)
                                .setPrimaryClip(ClipData.newPlainText("Extension compatibility", details))
                        },
                        modifier = Modifier.align(Alignment.End)
                    ) { Text("Copy details") }
                }
            }
        }
    }
}

@Composable
private fun ExtensionSettings(source: LoadedSource) {
    val allUiSettings = remember(source) { seedSettings(source) }
    val prefs = remember(source) { source.source.preferences as PreferenceImplementation }
    var refreshVersion by remember(source) { mutableStateOf(0) }

    if (allUiSettings == null) {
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
        return
    }
    for (setting in allUiSettings) {
        when (setting.uiElement) {
            PreferenceUi.SWITCH -> PreferenceSwitch(
                setting = setting,
                prefs = prefs,
                version = refreshVersion,
                notifyChanged = { refreshVersion++ }
            )
            PreferenceUi.TEXTAREA -> PreferenceTextArea(setting, prefs)
            else -> {}
        }
    }
}

@Composable
private fun PreferenceSwitch(
    setting: Source.SettingGen,
    prefs: PreferenceImplementation,
    version: Int,
    notifyChanged: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val key = setting.key
    var checked by remember(key, version) { mutableStateOf(prefs.getBoolean(key, false)) }

    Row(
        verticalAlignment = Alignment.CenterVertically,
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Text(
            text = setting.description,
            modifier = Modifier.weight(1f)
        )
        Switch(
            checked = checked,
            onCheckedChange = { newValue ->
                val disables = setting.disables ?: emptyList()
                val enables = setting.enables ?: emptyList()

                if (!newValue && disables.isNotEmpty() && disables.none { prefs.getBoolean(it, false) }) {
                    Toast.makeText(
                        context,
                        "At least one option must stay enabled.",
                        Toast.LENGTH_SHORT
                    ).show()
                    return@Switch
                }

                if (newValue) {
                    for (disableKey in disables) {
                        prefs.setBoolean(disableKey, false)
                    }
                    for (enableKey in enables) {
                        prefs.setBoolean(enableKey, true)
                    }
                }

                checked = newValue
                prefs.setBoolean(key, newValue)

                notifyChanged()
            }
        )
    }
}

@Composable
private fun PreferenceTextArea(
    setting: Source.SettingGen,
    prefs: PreferenceImplementation,
    modifier: Modifier = Modifier
) {
    val key = setting.key
    var text by remember(key) { mutableStateOf(prefs.getString(key, setting.content ?: "")) }
    var expanded by remember(key) { mutableStateOf(false) }

    Column(
        modifier = modifier
            .fillMaxWidth()
            .padding(vertical = 8.dp)
    ) {
        Row(
            verticalAlignment = Alignment.CenterVertically,
            modifier = Modifier.fillMaxWidth()
        ) {
            Text(
                text = setting.description,
                modifier = Modifier.weight(1f)
            )
            Button(onClick = { expanded = !expanded }) {
                Text(if (expanded) "Done" else "Edit")
            }
        }

        if (expanded) {
            OutlinedTextField(
                value = text,
                onValueChange = { newText ->
                    text = newText
                    prefs.setString(key, newText, uiElement = setting.uiElement)
                },
                label = { Text("Enter ${setting.description}") },
                modifier = Modifier
                    .fillMaxWidth()
                    .height(150.dp)
            )
        } else if (text.isNotBlank()) {
            Text(
                text = text,
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(top = 4.dp),
                fontSize = 14.sp,
                color = Color.DarkGray
            )
        }
    }
}

fun seedSettings(source: LoadedSource): List<Source.SettingGen>? {
    try {
        val rawSettings = source.source.generateSettings()
        val preferences: PreferenceImplementation =
            source.source.preferences as PreferenceImplementation
        val storedSettings = preferences.settings as SharedPreferences

        // If the UI settings aren't present yet, we initialize them
        for (setting in rawSettings) {
            if (!storedSettings.contains(setting.key)) {
                when (val settingUnknownType = setting.defaultValue) {
                    is Boolean -> preferences.setBoolean(
                        key = setting.key,
                        value = settingUnknownType,
                        uiElement = setting.uiElement
                    )

                    is String -> preferences.setString(
                        key = setting.key,
                        value = settingUnknownType,
                        uiElement = setting.uiElement
                    )

                    is Int -> preferences.setInt(
                        key = setting.key,
                        value = settingUnknownType,
                        uiElement = setting.uiElement
                    )

                    else -> throw IllegalArgumentException("Unsupported type for setting: ${settingUnknownType::class.java}")
                }
            }
        }

        return rawSettings
    } catch (e: NoSuchMethodError) {
        // Capture ABI/linkage issues between app and plugin versions.
        return null
    } catch (t: Throwable) {
        // Catch all throwables (including Errors) to keep UI stable.
        return null
    }

}
