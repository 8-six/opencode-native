package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.material3.Checkbox
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.data.session.FormLogic
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.model.FormField
import dev.eightsix.opencode.core.model.FormInfo
import dev.eightsix.opencode.core.ui.OcIcon
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal fun isQuestionForm(form: FormInfo): Boolean = (form.metadata?.get("kind") as? JsonPrimitive)?.contentOrNull == "question"

/** Inline question tool card: one question per step, with options, multiple choice and typed answers. */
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
    Surface(
        modifier.fillMaxWidth(),
        shape = MaterialTheme.shapes.extraLarge,
        color = MaterialTheme.colorScheme.surfaceContainer,
        tonalElevation = 2.dp,
        shadowElevation = 2.dp,
    ) {
        Column(Modifier.fillMaxWidth().padding(bottom = 12.dp)) {
            Row(
                Modifier.fillMaxWidth().padding(start = 4.dp, end = 4.dp, top = 4.dp),
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                if (index > 0) {
                    IconButton(onClick = {
                        step = index - 1
                        showError = false
                    }) {
                        OcIcon(OcIcons.ArrowBack, stringResource(dev.eightsix.opencode.core.ui.R.string.action_back))
                    }
                } else {
                    Spacer(Modifier.width(48.dp))
                }
                Text(
                    header,
                    Modifier.weight(1f),
                    style = MaterialTheme.typography.titleMedium,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                )
                Text(
                    stringResource(R.string.question_progress, index + 1, fields.size),
                    style = MaterialTheme.typography.labelLarge,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                )
                IconButton(onClick = onDismiss) { OcIcon(OcIcons.Close, stringResource(R.string.form_dismiss)) }
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 20.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                if (!question.isNullOrBlank() && question != header) {
                    Text(question, style = MaterialTheme.typography.titleMedium)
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
                )
                if (showError && error != null) {
                    Text(
                        stringResource(R.string.form_invalid),
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.error,
                    )
                }
                Row(
                    Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp),
                ) {
                    if (field.type == "multiselect") {
                        Text(
                            stringResource(R.string.question_select_many),
                            Modifier.weight(1f),
                            style = MaterialTheme.typography.bodySmall,
                            color = MaterialTheme.colorScheme.onSurfaceVariant,
                        )
                    } else {
                        Spacer(Modifier.weight(1f))
                    }
                    val last = index == fields.lastIndex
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
                        modifier = Modifier.size(48.dp),
                    ) {
                        OcIcon(
                            if (last) OcIcons.Check else OcIcons.ChevronRight,
                            stringResource(if (last) R.string.form_submit else R.string.question_next),
                        )
                    }
                }
            }
        }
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
) {
    when {
        field.type == "string" && !field.options.isNullOrEmpty() -> {
            val current = (answer as? JsonPrimitive)?.contentOrNull
            field.options.orEmpty().forEach { option ->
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
            if (field.custom) {
                CustomAnswerField(field, customText) { text ->
                    val value = text.ifBlank { null }
                    onCustom(value)
                    onAnswer(value?.let(::JsonPrimitive))
                    onChange()
                }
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
            field.options.orEmpty().forEach { option ->
                ChoiceRow(
                    label = option.label,
                    description = option.description,
                    selected = option.value in selected,
                    multiple = true,
                    onClick = { update(if (option.value in selected) selected - option.value else selected + option.value, customText) },
                )
            }
            if (field.custom) {
                CustomAnswerField(field, customText) { text -> update(selected, text) }
            }
        }

        field.type == "boolean" -> {
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                Text((field.title ?: field.key) + if (field.required) " *" else "", Modifier.weight(1f))
                val checked = (answer as? JsonPrimitive)?.contentOrNull == "true"
                Switch(checked, {
                    onAnswer(JsonPrimitive(it))
                    onChange()
                })
            }
        }

        field.type == "external" -> {
            val uri = LocalUriHandler.current
            field.url?.let { url ->
                androidx.compose.material3.OutlinedButton(onClick = { uri.openUri(url) }) {
                    Text(stringResource(R.string.form_open_link))
                }
            }
        }

        else -> {
            val text = (answer as? JsonPrimitive)?.contentOrNull.orEmpty()
            QuestionTextField(
                field,
                text,
                onValueChange = { changed ->
                    onAnswer(if (changed.isBlank()) null else JsonPrimitive(changed))
                    onChange()
                },
            )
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
            .clickable(role = if (multiple) Role.Checkbox else Role.RadioButton, onClick = onClick)
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        if (multiple) Checkbox(selected, null) else RadioButton(selected, null)
        Column(Modifier.weight(1f)) {
            Text(label, style = MaterialTheme.typography.bodyLarge)
            description?.takeIf { it.isNotBlank() }?.let {
                Text(it, style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.onSurfaceVariant)
            }
        }
    }
}

@Composable
private fun CustomAnswerField(
    field: FormField,
    text: String,
    onValueChange: (String) -> Unit,
) {
    QuestionTextField(field, text, onValueChange, placeholder = stringResource(R.string.question_custom))
}

@Composable
private fun QuestionTextField(
    field: FormField,
    text: String,
    onValueChange: (String) -> Unit,
    placeholder: String? = field.placeholder,
) {
    OutlinedTextField(
        value = text,
        onValueChange = onValueChange,
        modifier = Modifier.fillMaxWidth(),
        placeholder = placeholder?.let { { Text(it) } },
        singleLine = field.format !in setOf("date", "time", "date-time"),
        shape = MaterialTheme.shapes.large,
    )
}
