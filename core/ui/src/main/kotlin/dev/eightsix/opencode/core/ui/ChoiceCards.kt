package dev.eightsix.opencode.core.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.designsystem.theme.LocalReduceMotion
import dev.eightsix.opencode.core.designsystem.theme.OcDimens

internal fun contrastRatio(
    a: Color,
    b: Color,
): Float {
    val la = a.luminance() + 0.05f
    val lb = b.luminance() + 0.05f
    return if (la > lb) la / lb else lb / la
}

internal fun choiceContentColor(
    bg: Color,
    scheme: androidx.compose.material3.ColorScheme,
): Color {
    val candidates = listOf(scheme.onSurface, scheme.surface, Color.Black, Color.White)
    return candidates.maxByOrNull { contrastRatio(it, bg) } ?: scheme.onSurface
}

internal fun choiceCardBackground(
    tint: Color,
    scheme: androidx.compose.material3.ColorScheme,
    selected: Boolean,
): Color = if (selected) tint else lerp(scheme.surface, tint, 0.55f)

@Composable
private fun contentOn(bg: Color): Color = choiceContentColor(bg, MaterialTheme.colorScheme)

/** One option of [OcChoiceCards]. */
data class OcChoice<T>(
    val value: T,
    val label: String,
    val description: String? = null,
)

/** One card per option, each in its own tint; the selected one gets a primary outline and a check. Radio semantics. */
@Composable
fun <T> OcChoiceCards(
    options: List<OcChoice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val tints = listOf(scheme.secondaryContainer, scheme.tertiaryContainer, scheme.surfaceContainerHighest, scheme.primaryContainer)
    Column(modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(OcDimens.seam)) {
        options.forEachIndexed { i, option ->
            val isSelected = option.value == selected
            val tint = tints[i % tints.size]
            val bg = choiceCardBackground(tint, scheme, isSelected)
            val contentColor = contentOn(bg)
            Surface(
                color = bg,
                contentColor = contentColor,
                shape = MaterialTheme.shapes.medium,
                border = if (isSelected) BorderStroke(2.dp, scheme.primary) else null,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .selectable(isSelected, role = Role.RadioButton) { onSelect(option.value) },
            ) {
                Row(
                    Modifier.heightIn(min = OcDimens.sizes.rowMin).padding(horizontal = OcDimens.sizes.rowPadH),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(OcDimens.sizes.iconGap),
                ) {
                    Column(Modifier.weight(1f).padding(vertical = OcDimens.sizes.rowPadV)) {
                        Text(option.label, style = MaterialTheme.typography.bodyLarge, color = contentColor)
                        option.description?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = contentColor)
                        }
                    }
                    if (isSelected) OcIcon(OcIcons.Check, null, Modifier.size(20.dp))
                }
            }
        }
    }
}

/** Multi-select variant of [OcChoiceCards]: checkboxes, each selected option outlined. */
@Composable
fun <T> OcChoiceCardsMultiple(
    options: List<OcChoice<T>>,
    selected: Set<T>,
    onToggle: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    val scheme = MaterialTheme.colorScheme
    val tints = listOf(scheme.secondaryContainer, scheme.tertiaryContainer, scheme.surfaceContainerHighest, scheme.primaryContainer)
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(OcDimens.seam)) {
        options.forEachIndexed { i, option ->
            val isSelected = option.value in selected
            val tint = tints[i % tints.size]
            val bg = choiceCardBackground(tint, scheme, isSelected)
            val contentColor = contentOn(bg)
            Surface(
                color = bg,
                contentColor = contentColor,
                shape = MaterialTheme.shapes.medium,
                border = if (isSelected) BorderStroke(2.dp, scheme.primary) else null,
                modifier =
                    Modifier
                        .fillMaxWidth()
                        .toggleable(isSelected, role = Role.Checkbox) { onToggle(option.value) },
            ) {
                Row(
                    Modifier.heightIn(min = OcDimens.sizes.rowMin).padding(horizontal = OcDimens.sizes.rowPadH),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(OcDimens.sizes.iconGap),
                ) {
                    Column(Modifier.weight(1f).padding(vertical = OcDimens.sizes.rowPadV)) {
                        Text(option.label, style = MaterialTheme.typography.bodyLarge, color = contentColor)
                        option.description?.let {
                            Text(it, style = MaterialTheme.typography.bodySmall, color = contentColor)
                        }
                    }
                    if (isSelected) OcIcon(OcIcons.Check, null, Modifier.size(20.dp))
                }
            }
        }
    }
}

/** A setting row that shows the current choice and, when tapped, folds the option cards open right below it. */
@Composable
fun <T> OcChoiceDropdown(
    icon: Int?,
    title: String,
    options: List<OcChoice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
) {
    var open by rememberSaveable { mutableStateOf(false) }
    val reduce = LocalReduceMotion.current
    val expandedDesc = stringResource(R.string.choice_expanded)
    val collapsedDesc = stringResource(R.string.choice_collapsed)
    val current = options.firstOrNull { it.value == selected }?.label
    Column(modifier) {
        OcSettingRow(
            icon,
            title,
            current,
            Modifier
                .clickable(role = Role.Button) { open = !open }
                .semantics { stateDescription = if (open) expandedDesc else collapsedDesc },
            trailing = { OcIcon(if (open) OcIcons.ExpandLess else OcIcons.ExpandMore, null, Modifier.size(20.dp)) },
        )
        AnimatedVisibility(
            open,
            enter = if (reduce) fadeIn() else expandVertically() + fadeIn(),
            exit = if (reduce) fadeOut() else shrinkVertically() + fadeOut(),
        ) {
            OcChoiceCards(
                options,
                selected,
                { value ->
                    open = false
                    onSelect(value)
                },
                Modifier.padding(horizontal = OcDimens.sizes.rowPadH).padding(bottom = OcDimens.sizes.rowPadV),
            )
        }
    }
}
