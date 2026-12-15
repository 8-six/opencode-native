package dev.eightsix.opencode.feature.session

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.Checkbox
import androidx.compose.material3.DatePicker
import androidx.compose.material3.DatePickerDialog
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.RadioButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TimePicker
import androidx.compose.material3.rememberDatePickerState
import androidx.compose.material3.rememberTimePickerState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalUriHandler
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import dev.eightsix.opencode.core.data.session.FieldError
import dev.eightsix.opencode.core.data.session.FormLogic
import dev.eightsix.opencode.core.model.FormField
import dev.eightsix.opencode.core.model.FormInfo
import dev.eightsix.opencode.core.ui.OcButton
import dev.eightsix.opencode.core.ui.OcConfirmDialog
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.contentOrNull

/** Question dock (06 §5.2). A lone option question submits on tap; anything else is a form with Submit and Dismiss. */
@Composable
fun FormDock(
    form: FormInfo,
    onSubmit: (JsonObject) -> Unit,
    onDismiss: () -> Unit,
    modifier: Modifier = Modifier,
) {
    val answers = remember(form.id) { mutableStateMapOf<String, JsonElement>() }
    var showErrors by remember(form.id) { mutableStateOf(false) }
    var singleChoice by remember(form.id) { mutableStateOf<String?>(null) }
    val single = form.fields.singleOrNull()?.takeIf { it.type == "string" && !it.options.isNullOrEmpty() && !it.custom }
    Surface(
        modifier.fillMaxWidth().padding(12.dp),
        color = MaterialTheme.colorScheme.secondaryContainer,
        shape = MaterialTheme.shapes.large,
    ) {
        Column(
            Modifier.padding(16.dp).heightIn(max = 360.dp).verticalScroll(rememberScrollState()),
            verticalArrangement = Arrangement.spacedBy(8.dp),
        ) {
            if (form.title.isNotBlank()) Text(form.title, style = MaterialTheme.typography.titleMedium)
            if (single != null) {
                single.title?.let { Text(it, style = MaterialTheme.typography.bodyLarge) }
                dev.eightsix.opencode.core.ui.OcChoiceCards(
                    single.options.orEmpty().map { o ->
                        dev.eightsix.opencode.core.ui
                            .OcChoice(o.value, o.label, o.description)
                    },
                    singleChoice,
                    { value ->
                        singleChoice = value
                        onSubmit(JsonObject(mapOf(single.key to JsonPrimitive(value))))
                    },
                )
            } else {
                form.fields.filter { FormLogic.isVisible(it, answers) }.forEach { field ->
                    FieldInput(field, answers[field.key], if (showErrors) FormLogic.validate(field, answers[field.key]) else null) {
                        answers[field.key] = it
                    }
                }
            }
            Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (single == null) {
                    OcButton(
                        onClick = {
                            if (FormLogic.errors(form.fields, answers).isEmpty()) {
                                onSubmit(FormLogic.toAnswer(form.fields, answers))
                            } else {
                                showErrors =
                                    true
                            }
                        },
                        variant = dev.eightsix.opencode.core.ui.OcButtonVariant.Filled,
                    ) { Text(stringResource(R.string.form_submit)) }
                }
                OcButton(onClick = onDismiss) { Text(stringResource(R.string.form_dismiss)) }
            }
        }
    }
}

@Composable
private fun FieldInput(
    field: FormField,
    value: JsonElement?,
    error: FieldError?,
    onChange: (JsonElement) -> Unit,
) {
    val label = (field.title ?: field.key) + if (field.required) " *" else ""
    val errorText = error?.let { stringResource(R.string.form_invalid) }
    Column(verticalArrangement = Arrangement.spacedBy(4.dp)) {
        when {
            field.type == "boolean" -> {
                Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                    Text(label, Modifier.weight(1f))
                    Switch((value as? JsonPrimitive)?.contentOrNull == "true", { onChange(JsonPrimitive(it)) })
                }
            }

            field.type == "external" -> {
                val uri = LocalUriHandler.current
                Text(label, style = MaterialTheme.typography.labelLarge)
                field.url?.let { url ->
                    OcButton(
                        onClick = { uri.openUri(url) },
                        variant = dev.eightsix.opencode.core.ui.OcButtonVariant.Outlined,
                    ) { Text(stringResource(R.string.form_open_link)) }
                }
            }

            field.type == "multiselect" -> {
                val selected = (value as? JsonArray)?.mapNotNull { (it as? JsonPrimitive)?.contentOrNull }.orEmpty().toSet()
                Text(label, style = MaterialTheme.typography.labelLarge)
                dev.eightsix.opencode.core.ui.OcChoiceCardsMultiple(
                    field.options.orEmpty().map {
                        dev.eightsix.opencode.core.ui
                            .OcChoice(it.value, it.label, it.description)
                    },
                    selected,
                    { v ->
                        val next = if (v in selected) selected - v else selected + v
                        onChange(JsonArray(next.map(::JsonPrimitive)))
                    },
                )
            }

            field.type == "string" && !field.options.isNullOrEmpty() -> {
                val current = (value as? JsonPrimitive)?.contentOrNull
                Text(label, style = MaterialTheme.typography.labelLarge)
                dev.eightsix.opencode.core.ui.OcChoiceCards(
                    field.options.orEmpty().map {
                        dev.eightsix.opencode.core.ui
                            .OcChoice(it.value, it.label, it.description)
                    },
                    current,
                    { v -> onChange(JsonPrimitive(v)) },
                )
            }

            field.type == "string" && field.format in DateFormats -> {
                DateField(label, field.format.orEmpty(), (value as? JsonPrimitive)?.contentOrNull.orEmpty(), error != null, onChange)
            }

            else -> {
                OutlinedTextField(
                    value = (value as? JsonPrimitive)?.contentOrNull.orEmpty(),
                    onValueChange = { onChange(JsonPrimitive(it)) },
                    label = { Text(label) },
                    placeholder = field.placeholder?.let { { Text(it) } },
                    isError = error != null,
                    supportingText = errorText?.let { { Text(it) } },
                    keyboardOptions =
                        KeyboardOptions(
                            keyboardType =
                                when {
                                    field.type == "number" -> KeyboardType.Decimal
                                    field.type == "integer" -> KeyboardType.Number
                                    field.format == "email" -> KeyboardType.Email
                                    field.format == "uri" -> KeyboardType.Uri
                                    else -> KeyboardType.Text
                                },
                        ),
                    modifier = Modifier.fillMaxWidth(),
                )
            }
        }
        val choice = field.type == "multiselect" || (field.type == "string" && !field.options.isNullOrEmpty())
        if (error != null && choice) {
            Text(errorText.orEmpty(), color = MaterialTheme.colorScheme.error, style = MaterialTheme.typography.bodySmall)
        }
    }
}

private val DateFormats = setOf("date", "time", "date-time")

/** A read-only field that opens a date and/or time picker (06 §5.3). */
@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun DateField(
    label: String,
    format: String,
    value: String,
    isError: Boolean,
    onChange: (JsonElement) -> Unit,
) {
    var step by remember { mutableStateOf<String?>(null) }
    var pickedDate by remember { mutableStateOf("") }
    Box {
        OutlinedTextField(
            value = value,
            onValueChange = {},
            readOnly = true,
            label = { Text(label) },
            isError = isError,
            modifier = Modifier.fillMaxWidth(),
        )
        Box(Modifier.matchParentSize().clickable { step = if (format == "time") "time" else "date" })
    }
    if (step == "date") {
        val state = rememberDatePickerState()
        DatePickerDialog(
            onDismissRequest = { step = null },
            confirmButton = {
                OcButton(
                    enabled = state.selectedDateMillis != null,
                    onClick = {
                        val date = FormDates.date(state.selectedDateMillis ?: return@OcButton)
                        if (format == "date") {
                            onChange(JsonPrimitive(date))
                            step = null
                        } else {
                            pickedDate = date
                            step = "time"
                        }
                    },
                ) { Text(stringResource(R.string.form_pick_ok)) }
            },
            dismissButton = { OcButton(onClick = { step = null }) { Text(stringResource(R.string.form_dismiss)) } },
        ) { DatePicker(state) }
    }
    if (step == "time") {
        val state = rememberTimePickerState()
        OcConfirmDialog(
            title = null,
            body = "",
            confirmLabel = stringResource(R.string.form_pick_ok),
            onConfirm = {
                onChange(
                    JsonPrimitive(
                        if (format ==
                            "time"
                        ) {
                            FormDates.time(state.hour, state.minute)
                        } else {
                            FormDates.dateTime(pickedDate, state.hour, state.minute)
                        },
                    ),
                )
                step = null
            },
            onDismiss = { step = null },
            dismissLabel = stringResource(R.string.form_dismiss),
        ) { TimePicker(state) }
    }
}
