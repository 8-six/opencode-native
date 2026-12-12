package dev.eightsix.opencode.core.model

import kotlinx.serialization.SerialName
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.JsonElement
import kotlinx.serialization.json.JsonObject

@Serializable
data class FormOption(
    val value: String,
    val label: String = value,
    val description: String? = null,
)

@Serializable
data class FormWhen(
    val key: String,
    val op: String = "eq",
    val value: JsonElement? = null,
)

/** Flattened `Form.Field` union: one class carries every variant's attributes. */
@Serializable
data class FormField(
    val key: String,
    val type: String = "string",
    val title: String? = null,
    val description: String? = null,
    val required: Boolean = false,
    val hidden: Boolean = false,
    @SerialName("when") val conditions: List<FormWhen>? = null,
    val format: String? = null,
    val minLength: Int? = null,
    val maxLength: Int? = null,
    val pattern: String? = null,
    val placeholder: String? = null,
    val options: List<FormOption>? = null,
    val custom: Boolean = false,
    val minimum: Double? = null,
    val maximum: Double? = null,
    val minItems: Int? = null,
    val maxItems: Int? = null,
    val url: String? = null,
)

@Serializable
data class FormInfo(
    val id: String,
    val sessionID: String = "",
    val title: String = "",
    val metadata: JsonObject? = null,
    val fields: List<FormField> = emptyList(),
)
