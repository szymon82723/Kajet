package pl.kajet.ui.editor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.rounded.Close
import androidx.compose.material.icons.rounded.Functions
import androidx.compose.material3.ButtonGroupDefaults
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.ToggleButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

data class SymbolGroup(val name: String, val symbols: List<String>)

val SymbolGroups = listOf(
    SymbolGroup(
        "Greckie",
        "α β γ δ ε ζ η θ ι κ λ μ ν ξ ο π ρ σ τ υ φ χ ψ ω Γ Δ Θ Λ Ξ Π Σ Φ Ψ Ω".split(" "),
    ),
    SymbolGroup(
        "Matematyka",
        ("+ − × ÷ · ± = ≠ ≈ ≡ < > ≤ ≥ √ ∛ ∞ % ‰ ° ′ ″ ∠ ⊥ ∥ △ □ ○ π " +
            "∈ ∉ ⊂ ⊆ ∪ ∩ ∅ ℕ ℤ ℚ ℝ ∑ ∏ ∫ ∂ → ⇒ ⇔ ↔ ∧ ∨ ¬ ∀ ∃ ½ ⅓ ¼ ¾ … | ⌊ ⌋").split(" "),
    ),
    SymbolGroup(
        "Rzymskie",
        "I II III IV V VI VII VIII IX X XI XII XIII XIV XV XVI XVII XVIII XIX XX XXI L C D M".split(" "),
    ),
    SymbolGroup(
        "Indeksy",
        "⁰ ¹ ² ³ ⁴ ⁵ ⁶ ⁷ ⁸ ⁹ ⁺ ⁻ ⁼ ⁽ ⁾ ⁿ ˣ ₀ ₁ ₂ ₃ ₄ ₅ ₆ ₇ ₈ ₉ ₊ ₋ ₌ ₍ ₎ ₙ ₓ".split(" "),
    ),
    SymbolGroup(
        "Fizyka i chemia",
        "Ω µ Å ℃ ℉ ∆ λ ν ρ ⇌ ⟶ ↑ ↓ ⊕ ⊖ ≅ ∝ ħ ° ′ e⁻ H₂O CO₂ O₂ H⁺ OH⁻".split(" "),
    ),
)

/** Floating Material 3 panel with tabs of symbols; tapping one types it. */
@Composable
fun SymbolPanel(onSymbol: (String) -> Unit, onClose: () -> Unit, modifier: Modifier = Modifier) {
    var group by rememberSaveable { mutableIntStateOf(0) }
    val haptics = LocalHapticFeedback.current
    Surface(
        shape = RoundedCornerShape(32.dp),
        color = MaterialTheme.colorScheme.surfaceContainerHigh,
        shadowElevation = 10.dp,
        modifier = modifier.width(520.dp),
    ) {
        Column(Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Icon(Icons.Rounded.Functions, null, tint = MaterialTheme.colorScheme.primary)
                Spacer(Modifier.width(8.dp))
                Text("Symbole", style = MaterialTheme.typography.titleLarge, modifier = Modifier.weight(1f))
                IconButton(onClick = onClose) { Icon(Icons.Rounded.Close, "Zamknij") }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(ButtonGroupDefaults.ConnectedSpaceBetween),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.padding(vertical = 8.dp),
            ) {
                SymbolGroups.forEachIndexed { i, g ->
                    ToggleButton(checked = group == i, onCheckedChange = { group = i }) { Text(g.name) }
                }
            }
            FlowRow(
                horizontalArrangement = Arrangement.spacedBy(6.dp),
                verticalArrangement = Arrangement.spacedBy(6.dp),
                modifier = Modifier.fillMaxWidth().heightIn(max = 300.dp).verticalScroll(rememberScrollState()),
            ) {
                SymbolGroups[group].symbols.forEach { sym ->
                    Surface(
                        onClick = { onSymbol(sym); haptics.performHapticFeedback(HapticFeedbackType.SegmentTick) },
                        shape = RoundedCornerShape(14.dp),
                        color = MaterialTheme.colorScheme.secondaryContainer,
                        modifier = Modifier.heightIn(min = 52.dp),
                    ) {
                        Box(Modifier.padding(horizontal = 10.dp).size(width = if (sym.length > 2) 62.dp else 34.dp, height = 52.dp), contentAlignment = Alignment.Center) {
                            Text(sym, fontSize = 22.sp, textAlign = TextAlign.Center, maxLines = 1)
                        }
                    }
                }
            }
            Text(
                "Symbol wpisze się w miejscu kursora. Jeśli nic nie piszesz, trafi do automatycznego tekstu na stronie.",
                style = MaterialTheme.typography.bodySmall,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                modifier = Modifier.padding(top = 10.dp),
            )
        }
    }
}
