package dev.eightsix.opencode.core.data.session

import dev.eightsix.opencode.core.model.FormField
import dev.eightsix.opencode.core.model.FormWhen
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject
import kotlinx.serialization.json.JsonPrimitive
import kotlinx.serialization.json.booleanOrNull
import kotlinx.serialization.json.contentOrNull

enum class FieldError { Required, TooShort, TooLong, Pattern, NotNumber, TooSmall, TooBig, TooFewItems, TooManyItems }

/** Pure form rules for the question dock (06 §5.2): visibility, validation and the reply body. */
object FormLogic {
    fun isVisible(
        field: FormField,
        answers: Map<String, JsonElement>,
    ): Boolean = !field.hidden && field.conditions.orEmpty().all { holds(it, answers) }

    private fun holds(
        cond: FormWhen,
        answers: Map<String, JsonElement>,
    ): Boolean {
        val actual = (answers[cond.key] as? JsonPrimitive)?.contentOrNull
        val expected = (cond.value as? JsonPrimitive)?.contentOrNull
        return if (cond.op == "neq") actual != expected else actual == expected
    }

    /** Null when valid. */
    fun validate(
        field: FormField,
        answer: JsonElement?,
    ): FieldError? {
        val primitive = answer as? JsonPrimitive
        val text = primitive?.contentOrNull.orEmpty()
        val empty =
            answer == null || (primitive != null && primitive.isString && text.isEmpty()) || (answer is JsonArray && answer.isEmpty())
        if (empty) return if (field.required && field.type != "boolean") FieldError.Required else null
        return when (field.type) {
            "string" -> {
                stringError(field, text)
            }

            "number", "integer" -> {
                numberError(field, text)
            }

            "multiselect" -> {
                val n = (answer as? JsonArray)?.size ?: 0
                when {
                    field.minItems != null && n < field.minItems!! -> FieldError.TooFewItems
                    field.maxItems != null && n > field.maxItems!! -> FieldError.TooManyItems
                    else -> null
                }
            }

            else -> {
                null
            }
        }
    }

    private fun stringError(
        field: FormField,
        text: String,
    ): FieldError? =
        when {
            field.minLength != null && text.length < field.minLength!! -> FieldError.TooShort
            field.maxLength != null && text.length > field.maxLength!! -> FieldError.TooLong
            field.pattern != null && runCatching { !Regex(field.pattern!!).containsMatchIn(text) }.getOrDefault(false) -> FieldError.Pattern
            else -> null
        }

    private fun numberError(
        field: FormField,
        text: String,
    ): FieldError? {
        val n = text.toDoubleOrNull() ?: return FieldError.NotNumber
        if (field.type == "integer" && n != Math.floor(n)) return FieldError.NotNumber
        return when {
            field.minimum != null && n < field.minimum!! -> FieldError.TooSmall
            field.maximum != null && n > field.maximum!! -> FieldError.TooBig
            else -> null
        }
    }

    /** Errors for every visible field; empty means the form can be submitted. */
    fun errors(
        fields: List<FormField>,
        answers: Map<String, JsonElement>,
    ): Map<String, FieldError> =
        fields
            .filter { it.type != "external" && isVisible(it, answers) }
            .mapNotNull { f -> validate(f, answers[f.key])?.let { f.key to it } }
            .toMap()

    /** The `answer` object: visible, non-empty fields only; numbers are sent as JSON numbers. */
    fun toAnswer(
        fields: List<FormField>,
        answers: Map<String, JsonElement>,
    ): JsonObject {
        val out = linkedMapOf<String, JsonElement>()
        for (f in fields) {
            if (f.type == "external" || !isVisible(f, answers)) continue
            val v = answers[f.key] ?: continue
            val p = v as? JsonPrimitive
            when {
                f.type == "number" || f.type == "integer" -> {
                    p?.contentOrNull?.toDoubleOrNull()?.let {
                        out[f.key] = JsonPrimitive(if (f.type == "integer") it.toLong() else it)
                    }
                }

                f.type == "boolean" -> {
                    out[f.key] = JsonPrimitive(p?.booleanOrNull ?: false)
                }

                p != null && p.isString && p.content.isEmpty() -> {
                    Unit
                }

                else -> {
                    out[f.key] = v
                }
            }
        }
        return JsonObject(out)
    }
}
