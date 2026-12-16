package dev.eightsix.opencode.core.ui

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.selectableGroup
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Checkbox
import androidx.compose.material3.CheckboxDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.RadioButtonDefaults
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import androidx.compose.ui.text.style.TextOverflow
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

/** Selected and unselected containers are the same in single and multi choice groups. */
internal fun choiceCardBackground(
    tint: Color,
    scheme: androidx.compose.material3.ColorScheme,
    selected: Boolean,
): Color = if (selected) scheme.secondaryContainer else scheme.surfaceContainerHigh

/** Splits a trailing "(Recommended)" suffix from an option label (case-insensitive). */
internal fun splitRecommended(label: String): Pair<String, Boolean> {
    val match = Regex("""\s*\(\s*recommended\s*\)\s*$""", RegexOption.IGNORE_CASE).find(label) ?: return label.trim() to false
    val base = label.substring(0, match.range.first).trim()
    return (base.ifEmpty { label.trim() }) to true
}

/** One option of [OcChoiceCards]. */
data class OcChoice<T>(
    val value: T,
    val label: String,
    val description: String? = null,
)

/**
 * Single-select options as one connected group: unselected surfaceContainerHigh, selected secondaryContainer, leading
 * radio indicator, no outline. A trailing "(Recommended)" suffix becomes a tonal pill badge. [trailing] adds an optional
 * last row with the same grouped shape (for example the "answer in your own words" row).
 */
@Composable
fun <T> OcChoiceCards(
    options: List<OcChoice<T>>,
    selected: T,
    onSelect: (T) -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable (Shape) -> Unit)? = null,
) {
    val total = options.size + if (trailing != null) 1 else 0
    Column(modifier.fillMaxWidth().selectableGroup(), verticalArrangement = Arrangement.spacedBy(OcDimens.seam)) {
        options.forEachIndexed { index, option ->
            val isSelected = option.value == selected
            ChoiceCard(
                option = option,
                selected = isSelected,
                shape = groupedShape(index, total),
                modifier = Modifier.selectable(isSelected, role = Role.RadioButton) { onSelect(option.value) },
                indicator = { bg, content ->
                    val colors =
                        RadioButtonDefaults.colors(
                            selectedColor = content,
                            unselectedColor = content.copy(alpha = 0.6f),
                        )
                    RadioButton(selected = isSelected, onClick = null, colors = colors)
                },
            )
        }
        if (trailing != null) {
            trailing(groupedShape(total - 1, total))
        }
    }
}

/** Multi-select variant of [OcChoiceCards]: the same connected group language with checkboxes. */
@Composable
fun <T> OcChoiceCardsMultiple(
    options: List<OcChoice<T>>,
    selected: Set<T>,
    onToggle: (T) -> Unit,
    modifier: Modifier = Modifier,
    trailing: (@Composable (Shape) -> Unit)? = null,
) {
    val total = options.size + if (trailing != null) 1 else 0
    Column(modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(OcDimens.seam)) {
        options.forEachIndexed { index, option ->
            val isSelected = option.value in selected
            ChoiceCard(
                option = option,
                selected = isSelected,
                shape = groupedShape(index, total),
                modifier = Modifier.toggleable(isSelected, role = Role.Checkbox) { onToggle(option.value) },
                indicator = { bg, content ->
                    val colors =
                        CheckboxDefaults.colors(
                            checkedColor = content,
                            uncheckedColor = content.copy(alpha = 0.6f),
                            checkmarkColor = bg,
                        )
                    Checkbox(checked = isSelected, onCheckedChange = null, colors = colors)
                },
            )
        }
        if (trailing != null) {
            trailing(groupedShape(total - 1, total))
        }
    }
}

@Composable
private fun ChoiceCard(
    option: OcChoice<*>,
    selected: Boolean,
    shape: Shape,
    modifier: Modifier = Modifier,
    indicator: @Composable (bg: Color, content: Color) -> Unit,
) {
    val scheme = MaterialTheme.colorScheme
    val bg = choiceCardBackground(scheme.secondaryContainer, scheme, selected)
    val contentColor = choiceContentColor(bg, scheme)
    val (label, recommended) = splitRecommended(option.label)
    Surface(
        color = bg,
        contentColor = contentColor,
        shape = shape,
        modifier = modifier.fillMaxWidth(),
    ) {
        Row(
            Modifier
                .heightIn(min = OcDimens.sizes.rowMin)
                .padding(horizontal = OcDimens.sizes.rowPadH, vertical = OcDimens.sizes.rowPadV),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.spacedBy(OcDimens.sizes.iconGap),
        ) {
            Box(Modifier.size(ChoiceIndicatorSize), contentAlignment = Alignment.Center) {
                indicator(bg, contentColor)
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                FlowRow(
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                    verticalArrangement = Arrangement.spacedBy(4.dp),
                    itemVerticalAlignment = Alignment.CenterVertically,
                ) {
                    Text(
                        label,
                        style = MaterialTheme.typography.bodyLarge,
                        color = contentColor,
                        maxLines = 3,
                        overflow = TextOverflow.Ellipsis,
                    )
                    if (recommended) {
                        Surface(
                            color = scheme.tertiaryContainer,
                            contentColor = scheme.onTertiaryContainer,
                            shape = CircleShape,
                            modifier = Modifier.testTag("oc-choice-recommended"),
                        ) {
                            Text(
                                stringResource(R.string.choice_recommended),
                                style = MaterialTheme.typography.labelSmall,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 3.dp),
                            )
                        }
                    }
                }
                option.description?.let {
                    Text(
                        it,
                        style = MaterialTheme.typography.bodyMedium,
                        color = contentColor.copy(alpha = 0.8f),
                    )
                }
            }
        }
    }
}

private val ChoiceIndicatorSize = 20.dp

/**
 * A non-option row inside the same choice group (for example the question's "Answer in your own words" row): the same
 * unselected/selected surfaces, grouped shape and leading radio or checkbox indicator, with an optional [content]
 * slot revealed below the label (the caller controls visibility).
 */
@Composable
fun OcChoiceRow(
    label: String,
    checked: Boolean,
    multi: Boolean,
    shape: Shape,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    tag: String? = null,
    content: (@Composable () -> Unit)? = null,
) {
    val scheme = MaterialTheme.colorScheme
    val bg = choiceCardBackground(scheme.secondaryContainer, scheme, checked)
    val contentColor = choiceContentColor(bg, scheme)
    val selection =
        if (multi) {
            Modifier.toggleable(checked, role = Role.Checkbox, onValueChange = { onClick() })
        } else {
            Modifier.selectable(checked, role = Role.RadioButton, onClick = onClick)
        }
    Surface(color = bg, contentColor = contentColor, shape = shape, modifier = modifier) {
        Column(Modifier.fillMaxWidth()) {
            Row(
                Modifier
                    .fillMaxWidth()
                    .heightIn(min = OcDimens.sizes.rowMin)
                    .then(if (tag != null) Modifier.testTag(tag) else Modifier)
                    .then(selection)
                    .padding(horizontal = OcDimens.sizes.rowPadH, vertical = OcDimens.sizes.rowPadV),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(OcDimens.sizes.iconGap),
            ) {
                Box(Modifier.size(ChoiceIndicatorSize), contentAlignment = Alignment.Center) {
                    if (multi) {
                        val colors =
                            CheckboxDefaults.colors(
                                checkedColor = contentColor,
                                uncheckedColor = contentColor.copy(alpha = 0.6f),
                                checkmarkColor = bg,
                            )
                        Checkbox(checked = checked, onCheckedChange = null, colors = colors)
                    } else {
                        val colors =
                            RadioButtonDefaults.colors(
                                selectedColor = contentColor,
                                unselectedColor = contentColor.copy(alpha = 0.6f),
                            )
                        RadioButton(selected = checked, onClick = null, colors = colors)
                    }
                }
                Text(
                    label,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.bodyLarge,
                    color = contentColor,
                    maxLines = 3,
                    overflow = TextOverflow.Ellipsis,
                )
            }
            if (content != null) {
                Box(
                    Modifier
                        .fillMaxWidth()
                        .padding(
                            start = OcDimens.sizes.rowPadH + ChoiceIndicatorSize + OcDimens.sizes.iconGap,
                            end = OcDimens.sizes.rowPadH,
                        ),
                ) { content() }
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
    val current = options.firstOrNull { it.value == selected }?.label?.let { splitRecommended(it).first }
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
