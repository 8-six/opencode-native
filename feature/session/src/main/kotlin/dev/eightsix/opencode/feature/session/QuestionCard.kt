package dev.eightsix.opencode.feature.session

import androidx.compose.animation.animateContentSize
import androidx.compose.animation.core.tween
import androidx.compose.animation.expandVertically
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.shrinkVertically
import androidx.compose.foundation.layout.Arrangement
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
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.FilledIconButton
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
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
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.data.session.FormLogic
import dev.eightsix.opencode.core.designsystem.icons.OcIcons
import dev.eightsix.opencode.core.designsystem.theme.LocalReduceMotion
import dev.eightsix.opencode.core.model.FormField
import dev.eightsix.opencode.core.model.FormInfo
import dev.eightsix.opencode.core.ui.OcAnimatedVisibility
import dev.eightsix.opencode.core.ui.OcChoice
import dev.eightsix.opencode.core.ui.OcChoiceCards
import dev.eightsix.opencode.core.ui.OcChoiceCardsMultiple
import dev.eightsix.opencode.core.ui.OcChoiceRow
import dev.eightsix.opencode.core.ui.OcIcon
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

internal fun isQuestionForm(form: FormInfo): Boolean = (form.metadata?.get("kind") as? JsonPrimitive)?.contentOrNull == "question"

/**
 * The question tool, drawn inside the composer's surface in place of the text field (the composer morphs into it).
 * One question per step: header with progress and dismiss, the question, the connected option group (a custom
 * "Answer in your own words" row expands into a text field) and the 48dp next/submit button, enabled once the step
 * has an answer.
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
    val hasAnswer =
        field.type == "external" ||
            when (val current = answer) {
                null -> false
                is JsonPrimitive -> !current.contentOrNull.isNullOrBlank()
                is JsonArray -> current.isNotEmpty()
                else -> true
            }
    val onNext: () -> Unit = {
        if (error != null) {
            showError = true
        } else if (!last) {
            step = index + 1
            showError = false
        } else {
            onSubmit(FormLogic.toAnswer(form.fields, answers))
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
                last = last,
                nextEnabled = hasAnswer,
                onNext = onNext,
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
private val ACTION_BUTTON_SIZE = 48.dp

/** The 48dp square next/submit button, disabled until the current step has an answer. */
@Composable
private fun NextButton(
    last: Boolean,
    enabled: Boolean,
    onClick: () -> Unit,
) {
    FilledIconButton(
        onClick = onClick,
        modifier = Modifier.size(ACTION_BUTTON_SIZE),
        enabled = enabled,
        shape = MaterialTheme.shapes.large,
    ) {
        OcIcon(
            if (last) OcIcons.Check else OcIcons.ChevronRight,
            stringResource(if (last) R.string.form_submit else R.string.question_next),
        )
    }
}

/** The last row: optional leading control, content, and the next/submit button. */
@Composable
private fun LastRow(
    last: Boolean,
    nextEnabled: Boolean,
    onNext: () -> Unit,
    content: @Composable androidx.compose.foundation.layout.RowScope.() -> Unit,
) {
    Row(
        Modifier.fillMaxWidth().padding(start = 16.dp, end = 12.dp, top = 4.dp, bottom = 8.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        content()
        NextButton(last, nextEnabled, onNext)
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
    last: Boolean,
    nextEnabled: Boolean,
    onNext: () -> Unit,
) {
    when {
        field.type == "string" && !field.options.isNullOrEmpty() -> {
            val current = (answer as? JsonPrimitive)?.contentOrNull
            var customOpen by remember(field.key) { mutableStateOf(false) }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OcChoiceCards(
                    options =
                        field.options.orEmpty().map {
                            OcChoice(it.value, it.label, it.description)
                        },
                    selected = current,
                    onSelect = { value ->
                        customOpen = false
                        onCustom(null)
                        onAnswer(JsonPrimitive(value))
                        onChange()
                    },
                    modifier = Modifier.fillMaxWidth(),
                    trailing =
                        if (field.custom) {
                            { shape ->
                                CustomAnswerRow(
                                    shape = shape,
                                    customText = customText,
                                    expanded = customOpen,
                                    multi = false,
                                    tag = "question-custom-single",
                                    onToggle = { customOpen = !customOpen },
                                    onValueChange = { text ->
                                        val value = text.ifBlank { null }
                                        onCustom(value)
                                        onAnswer(value?.let(::JsonPrimitive))
                                        onChange()
                                    },
                                    last = last,
                                    nextEnabled = nextEnabled,
                                    onNext = onNext,
                                )
                            }
                        } else {
                            null
                        },
                )
                if (!field.custom) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { NextButton(last, nextEnabled, onNext) }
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
            var customOpen by remember(field.key) { mutableStateOf(false) }

            fun update(
                next: Set<String>,
                text: String,
            ) {
                onCustom(text.ifBlank { null })
                val list = next.toList() + if (text.isNotBlank()) listOf(text) else emptyList()
                onAnswer(if (list.isEmpty()) null else JsonArray(list.map(::JsonPrimitive)))
                onChange()
            }
            Column(
                Modifier.fillMaxWidth().padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                OcChoiceCardsMultiple(
                    options =
                        field.options.orEmpty().map {
                            OcChoice(it.value, it.label, it.description)
                        },
                    selected = selected,
                    onToggle = { value -> update(if (value in selected) selected - value else selected + value, customText) },
                    modifier = Modifier.fillMaxWidth(),
                    trailing =
                        if (field.custom) {
                            { shape ->
                                CustomAnswerRow(
                                    shape = shape,
                                    customText = customText,
                                    expanded = customOpen,
                                    multi = true,
                                    tag = "question-custom-multi",
                                    onToggle = { customOpen = !customOpen },
                                    onValueChange = { text -> update(selected, text) },
                                    last = last,
                                    nextEnabled = nextEnabled,
                                    onNext = onNext,
                                )
                            }
                        } else {
                            null
                        },
                )
                if (!field.custom) {
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) { NextButton(last, nextEnabled, onNext) }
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
            LastRow(last, nextEnabled, onNext) { Spacer(Modifier.weight(1f)) }
        }

        field.type == "external" -> {
            val uri = LocalUriHandler.current
            LastRow(last, nextEnabled, onNext) {
                field.url?.let { url ->
                    dev.eightsix.opencode.core.ui.OcButton(
                        onClick = { uri.openUri(url) },
                        modifier = Modifier.padding(start = 12.dp),
                        variant = dev.eightsix.opencode.core.ui.OcButtonVariant.Outlined,
                    ) {
                        Text(stringResource(R.string.form_open_link))
                    }
                }
                Spacer(Modifier.weight(1f))
            }
        }

        else -> {
            val text = (answer as? JsonPrimitive)?.contentOrNull.orEmpty()
            LastRow(last, nextEnabled, onNext) {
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

/** The "Answer in your own words" group row: expands into the borderless field; the action button stays beside it. */
@Composable
private fun CustomAnswerRow(
    shape: Shape,
    customText: String,
    expanded: Boolean,
    multi: Boolean,
    tag: String,
    onToggle: () -> Unit,
    onValueChange: (String) -> Unit,
    last: Boolean,
    nextEnabled: Boolean,
    onNext: () -> Unit,
) {
    val reduce = LocalReduceMotion.current
    Row(
        Modifier.fillMaxWidth(),
        verticalAlignment = if (expanded) Alignment.Top else Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        OcChoiceRow(
            label = stringResource(R.string.question_custom),
            checked = customText.isNotBlank(),
            multi = multi,
            shape = shape,
            onClick = onToggle,
            tag = tag,
            modifier = Modifier.weight(1f),
        ) {
            OcAnimatedVisibility(
                visible = expanded,
                enter = if (reduce) fadeIn(tween(120)) else expandVertically() + fadeIn(),
                exit = if (reduce) fadeOut(tween(100)) else shrinkVertically() + fadeOut(),
            ) {
                InlineField(
                    customText,
                    onValueChange = onValueChange,
                    placeholder = stringResource(R.string.question_custom_hint),
                    modifier =
                        Modifier
                            .fillMaxWidth()
                            .offset(x = -FIELD_INSET)
                            .padding(bottom = dev.eightsix.opencode.core.designsystem.theme.OcDimens.sizes.rowPadV),
                )
            }
        }
        NextButton(last, nextEnabled, onNext)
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
