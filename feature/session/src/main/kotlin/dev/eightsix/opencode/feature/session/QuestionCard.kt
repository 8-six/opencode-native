package dev.eightsix.opencode.feature.session

import androidx.compose.animation.animateContentSize
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextField
import androidx.compose.material3.TextFieldDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.data.session.FormLogic
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.designsystem.theme.LocalReduceMotion
import dev.eightsix.opencode.core.model.FormField
import dev.eightsix.opencode.core.model.FormInfo
import dev.eightsix.opencode.core.ui.OcIcon
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal fun isQuestionForm(form: FormInfo): Boolean = (form.metadata?.get("kind") as? JsonPrimitive)?.contentOrNull == "question"

/**
 * The question tool, drawn inside the composer's surface in place of the text field (the composer morphs into it).
 * One question per step: header with progress and dismiss, the question, options split by thin dividers, and a last
 * row with the typed answer (when allowed) and the next/submit button.
 */
@Composable
fun QuestionCard(
    form: FormInfo,
    onSubmit: (JsonObject) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val answers = remember(form.id) { mutableStateMapOf<String, JsonElement>() }
    val custom = remember(form.id) { mutableStateMapOf<String, String>() }
    var step by remember(form.id) { mutableIntStateOf(0) }
    var showError by remember(form.id) { mutableStateOf(false) }
    val fields = form.fields.filter { FormLogic.isVisible(it, answers) }
    if (fields.isEmpty()) return
    val index = step.coerceIn(0, fields.lastIndex)
    val field = fields[index]
    val answer = answers[field.key]
    val error = FormLogic.validate(field, answer)
    val header =
        field.title?.takeIf { it.isNotBlank() } ?: form.title.takeIf { it.isNotBlank() } ?: stringResource(R.string.session_question)
    val question =
        field.description?.takeIf { it.isNotBlank() } ?: field.title?.takeIf { it.isNotBlank() } ?: form.title.takeIf { it.isNotBlank() }
    val last = index == fields.lastIndex
    val next: @Composable () -> Unit = {
        FilledIconButton(
            onClick = {
                if (error != null) {
                    showError = true
                } else if (!last) {
                    step = index + 1
                    showError = false
                } else {
                    onSubmit(FormLogic.toAnswer(form.fields, answers))
                }
            },
            modifier = Modifier.size(COMPOSER_BUTTON),
            shape = MaterialTheme.shapes.medium,
        ) {
            OcIcon(
                if (last) OcIcons.Check else OcIcons.ChevronRight,
                stringResource(if (last) R.string.form_submit else R.string.question_next),
            )
        }
    }
    val maxHeight = LocalConfiguration.current.screenHeightDp.dp * MAX_SCREEN_FRACTION
    val reduce = LocalReduceMotion.current
    // Steps differ in height; the panel grows or shrinks to the next one instead of jumping.
    Column(
        modifier
            .fillMaxWidth()
            .then(if (reduce) Modifier else Modifier.animateContentSize())
            .heightIn(max = maxHeight),
    ) {
        Row(
            Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp),
            verticalAlignment = Alignment.CenterVertically,
        ) {
            if (index > 0) {
                IconButton(onClick = {
                    step = index - 1
                    showError = false
                }) {
                    OcIcon(OcIcons.ArrowBack, stringResource(dev.eightsix.opencode.core.ui.R.string.action_back))
                }
            } else {
                Spacer(Modifier.width(12.dp))
            }
            Text(
                header,
                Modifier.weight(1f),
                style = MaterialTheme.typography.labelLarge,
                color = MaterialTheme.colorScheme.onSurfaceVariant,
                maxLines = 1,
                overflow = TextOverflow.Ellipsis,
            )
            if (fields.size > 1) {
                Text(
                    stringResource(R.string.question_progress, index + 1, fields.size),
                    style = MaterialTheme.typography.labelMedium,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
            }
            IconButton(onClick = onDismiss) { OcIcon(OcIcons.Close, stringResource(R.string.form_dismiss)) }
        }
        Column(Modifier.weight(1f, fill = false).verticalScroll(rememberScrollState())) {
            if (!question.isNullOrBlank() && question != header) {
                Text(
                    question,
                    Modifier.padding(start = 16.dp, end = 16.dp, bottom = 8.dp),
                    style = MaterialTheme.typography.bodyLarge,
                )
            }
            QuestionField(
                field = field,
                answer = answer,
                customText = custom[field.key].orEmpty(),
                onAnswer = { value ->
                    if (value == null) answers.remove(field.key) else answers[field.key] = value
                },
                onCustom = { text ->
                    if (text == null) custom.remove(field.key) else custom[field.key] = text
                },
                onChange = { showError = false },
                next = next,
            )
            if (showError && error != null) {
                Text(
                    stringResource(R.string.form_invalid),
                    Modifier.padding(horizontal = 16.dp, vertical = 4.dp),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.error,
                )
            }
        }
    }
}

private const val MAX_SCREEN_FRACTION = 0.6f

/** A thin divider between rows of the question, inset like the rows' text. */
@Composable
private fun RowDivider() {
    HorizontalDivider(Modifier.padding(horizontal = 16.dp), color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = DIVIDER_ALPHA))
}

private const val DIVIDER_ALPHA = 0.6f

/** The last row: optional leading control, content, and the next/submit button. */
@Composable
private fun LastRow(
    next: @Composable () -> Unit,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 4.dp, end = 8.dp, top = 2.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        content()
        next()
    }
}

@Composable
private fun QuestionField(
    field: FormField,
    answer: JsonElement?,
    customText: String,
    onAnswer: (JsonElement?) -> Unit,
    onCustom: (String?) -> Unit,
    onChange: () -> Unit,
    next: @Composable () -> Unit,
) {
    when {
        field.type == "string" && !field.options.isNullOrEmpty() -> {
            val current = (answer as? JsonPrimitive)?.contentOrNull
            field.options.orEmpty().forEachIndexed { i, option ->
                if (i > 0) RowDivider()
                ChoiceRow(
                    label = option.label,
                    description = option.description,
                    selected = current == option.value,
                    multiple = false,
                    onClick = {
                        onCustom(null)
                        onAnswer(JsonPrimitive(option.value))
                        onChange()
                    },
                )
            }
            RowDivider()
            if (field.custom) {
                LastRow(next) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { RadioButton(customText.isNotBlank(), null) }
                    InlineField(
                        customText,
                        onValueChange = { text ->
                            val value = text.ifBlank { null }
                            onCustom(value)
                            onAnswer(value?.let(::JsonPrimitive))
                            onChange()
                        },
                        placeholder = stringResource(R.string.question_custom),
                        modifier = Modifier.weight(1f).offset(x = -FIELD_INSET),
                    )
                }
            } else {
                LastRow(next) { Spacer(Modifier.weight(1f)) }
            }
        }

        field.type == "multiselect" -> {
            val optionValues =
                field.options
                    .orEmpty()
                    .map { it.value }
                    .toSet()
            val selected =
                (answer as? JsonArray)
                    ?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }
                    .orEmpty()
                    .filter { it in optionValues }
                    .toSet()

            fun update(
                next: Set<String>,
                text: String,
            ) {
                onCustom(text.ifBlank { null })
                val list = next.toList() + if (text.isNotBlank()) listOf(text) else emptyList()
                onAnswer(if (list.isEmpty()) null else JsonArray(list.map(::JsonPrimitive)))
                onChange()
            }
            field.options.orEmpty().forEachIndexed { i, option ->
                if (i > 0) RowDivider()
                ChoiceRow(
                    label = option.label,
                    description = option.description,
                    selected = option.value in selected,
                    multiple = true,
                    onClick = { update(if (option.value in selected) selected - option.value else selected + option.value, customText) },
                )
            }
            RowDivider()
            LastRow(next) {
                if (field.custom) {
                    Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) { Checkbox(customText.isNotBlank(), null) }
                    InlineField(
                        customText,
                        onValueChange = { text -> update(selected, text) },
                        placeholder = stringResource(R.string.question_custom),
                        modifier = Modifier.weight(1f).offset(x = -FIELD_INSET),
                    )
                } else {
                    Text(
                        stringResource(R.string.question_select_many),
                        Modifier.weight(1f).padding(start = 12.dp),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant,
                    )
                }
            }
        }

        field.type == "boolean" -> {
            Row(Modifier.fillMaxWidth().padding(horizontal = 16.dp), verticalAlignment = Alignment.CenterVertically) {
                Text((field.title ?: field.key) + if (field.required) " *" else "", Modifier.weight(1f))
                val checked = (answer as? JsonPrimitive)?.contentOrNull == "true"
                Switch(checked, {
                    onAnswer(JsonPrimitive(it))
                    onChange()
                })
            }
            LastRow(next) { Spacer(Modifier.weight(1f)) }
        }

        field.type == "external" -> {
            val uri = LocalUriHandler.current
            LastRow(next) {
                field.url?.let { url ->
                    androidx.compose.material3.OutlinedButton(onClick = { uri.openUri(url) }, Modifier.padding(start = 12.dp)) {
                        Text(stringResource(R.string.form_open_link))
                    }
                }
                Spacer(Modifier.weight(1f))
            }
        }

        else -> {
            val text = (answer as? JsonPrimitive)?.contentOrNull.orEmpty()
            LastRow(next) {
                InlineField(
                    text,
                    onValueChange = { changed ->
                        onAnswer(if (changed.isBlank()) null else JsonPrimitive(changed))
                        onChange()
                    },
                    placeholder = field.placeholder ?: stringResource(R.string.question_custom),
                    modifier = Modifier.weight(1f).padding(start = 4.dp),
                    singleLine = field.format !in setOf("date", "time", "date-time"),
                )
            }
        }
    }
}

@Composable
private fun ChoiceRow(
    label: String,
    description: String?,
    selected: Boolean,
    multiple: Boolean,
    onClick: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .then(
                if (multiple) {
                    Modifier.toggleable(selected, role = Role.Checkbox, onValueChange = { onClick() })
                } else {
                    Modifier.selectable(selected, role = Role.RadioButton, onClick = onClick)
                },
            ).padding(start = 4.dp, end = 16.dp, top = 6.dp, bottom = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(48.dp), contentAlignment = Alignment.Center) {
            if (multiple) Checkbox(selected, null) else RadioButton(selected, null)
        }
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            description?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

/** A borderless text field for typed answers, like the composer's own field. */
@Composable
private fun InlineField(
    text: String,
    onValueChange: (String) -> Unit,
    placeholder: String,
    modifier: Modifier = Modifier,
    singleLine: Boolean = false,
) {
    TextField(
        value = text,
        onValueChange = onValueChange,
        modifier = modifier,
        placeholder = { Text(placeholder) },
        singleLine = singleLine,
        maxLines = if (singleLine) 1 else MAX_ANSWER_LINES,
        textStyle = MaterialTheme.typography.bodyLarge,
        colors =
            TextFieldDefaults.colors(
                focusedContainerColor = Color.Transparent,
                unfocusedContainerColor = Color.Transparent,
                focusedIndicatorColor = Color.Transparent,
                unfocusedIndicatorColor = Color.Transparent,
            ),
    )
}

private const val MAX_ANSWER_LINES = 4

/** TextField's own start padding before the text. */
private val FIELD_INSET = 16.dp
