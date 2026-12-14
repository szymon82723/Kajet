package pl.kajet.ui.settings

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.AutoAwesome
import androidx.compose.material.icons.rounded.DarkMode
import androidx.compose.material.icons.rounded.Contrast
import androidx.compose.material.icons.rounded.LightMode
import androidx.compose.material.icons.rounded.TouchApp
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.ListItem
import androidx.compose.material3.ListItemDefaults
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import pl.kajet.model.ThemeMode
import pl.kajet.platform.supportsDynamicColor
import pl.kajet.ui.components.MorphingBadge
import pl.kajet.ui.home.HomeViewModel

@Composable
fun SettingsTab(vm: HomeViewModel) {
    val s by vm.settings.collectAsState()
    Column(
        Modifier.fillMaxSize().statusBarsPadding().verticalScroll(rememberScrollState()).padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Column(Modifier.widthIn(max = 760.dp).fillMaxWidth()) {
            Text("Ustawienia", style = MaterialTheme.typography.displaySmall)
            Spacer(Modifier.height(24.dp))

            Group("Wygląd") {
                Column(Modifier.padding(20.dp)) {
                    Text("Motyw", style = MaterialTheme.typography.titleMedium)
                    Spacer(Modifier.height(12.dp))
                    Row(horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween)) {
                        ThemeMode.entries.forEachIndexed { i, mode ->
                            ToggleButton(
                                checked = s.themeMode == mode,
                                onCheckedChange = { vm.saveSettings(s.copy(themeMode = mode)) },
                                shapes = when (i) {
                                    0 -> ButtonGroupDefaults.connectedLeadingButtonShapes()
                                    ThemeMode.entries.lastIndex -> ButtonGroupDefaults.connectedTrailingButtonShapes()
                                    else -> ButtonGroupDefaults.connectedMiddleButtonShapes()
                                },
                                modifier = Modifier.weight(1f),
                            ) {
                                Icon(
                                    when (mode) {
                                        ThemeMode.SYSTEM -> Icons.Rounded.Contrast
                                        ThemeMode.LIGHT -> Icons.Rounded.LightMode
                                        ThemeMode.DARK -> Icons.Rounded.DarkMode
                                    }, null,
                                )
                                Spacer(Modifier.width(8.dp))
                                Text(mode.label)
                            }
                        }
                    }
                }
                ListItem(
                    headlineContent = { Text("Kolory z tapety (Material You)") },
                    supportingContent = {
                        Text(if (supportsDynamicColor) "Aplikacja dopasuje barwy do Twojej tapety" else "Wymaga Androida 12 lub nowszego")
                    },
                    leadingContent = { Icon(Icons.Rounded.AutoAwesome, null) },
                    trailingContent = {
                        Switch(s.dynamicColor && supportsDynamicColor, { vm.saveSettings(s.copy(dynamicColor = it)) }, enabled = supportsDynamicColor)
                    },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }

            Spacer(Modifier.height(16.dp))
            Group("Pisanie") {
                ListItem(
                    headlineContent = { Text("Pisz palcem") },
                    supportingContent = {
                        Text("Domyślnie pisze tylko rysik, a palcem przewijasz i powiększasz. Włącz, jeśli nie masz rysika.")
                    },
                    leadingContent = { Icon(Icons.Rounded.TouchApp, null) },
                    trailingContent = { Switch(s.fingerDrawing, { vm.saveSettings(s.copy(fingerDrawing = it)) }) },
                    colors = ListItemDefaults.colors(containerColor = Color.Transparent),
                )
            }

            Spacer(Modifier.height(16.dp))
            Group("O aplikacji") {
                Row(Modifier.padding(20.dp), verticalAlignment = Alignment.CenterVertically) {
                    MorphingBadge(MaterialShapes.Cookie12Sided, MaterialTheme.colorScheme.primaryContainer, "📓", 72.dp, active = false, spin = true)
                    Spacer(Modifier.width(16.dp))
                    Column {
                        Text("Kajet 1.0", style = MaterialTheme.typography.titleLarge)
                        Text(
                            "Notatki do szkoły – przedmioty, zeszyty, rysik i klawiatura. Wszystko zostaje na tym urządzeniu.",
                            style = MaterialTheme.typography.bodyMedium, color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    }
                }
            }
        }
    }
}

@Composable
private fun Group(title: String, content: @Composable () -> Unit) {
    Text(title, style = MaterialTheme.typography.titleSmall, color = MaterialTheme.colorScheme.primary, modifier = Modifier.padding(start = 8.dp, bottom = 8.dp))
    Surface(shape = RoundedCornerShape(28.dp), color = MaterialTheme.colorScheme.surfaceContainer) {
        Column { content() }
    }
}
