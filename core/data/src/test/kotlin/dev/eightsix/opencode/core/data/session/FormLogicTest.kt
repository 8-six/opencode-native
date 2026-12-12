package dev.eightsix.opencode.core.data.session

import dev.eightsix.opencode.core.model.FormField
import dev.eightsix.opencode.core.model.FormWhen
import kotlinx.serialization.json.JsonArray
import kotlinx.serialization.json.JsonPrimitive
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class FormLogicTest {
    @Test
    fun conditionsControlVisibility() {
        val f = FormField("b", conditions = listOf(FormWhen("a", "eq", JsonPrimitive("yes"))))
        assertFalse(FormLogic.isVisible(f, emptyMap()))
        assertTrue(FormLogic.isVisible(f, mapOf("a" to JsonPrimitive("yes"))))
        val neq = f.copy(conditions = listOf(FormWhen("a", "neq", JsonPrimitive("yes"))))
        assertTrue(FormLogic.isVisible(neq, mapOf("a" to JsonPrimitive("no"))))
        assertFalse(FormLogic.isVisible(f.copy(hidden = true, conditions = null), emptyMap()))
    }

    @Test
    fun validatesStringsAndNumbers() {
        val s = FormField("s", required = true, minLength = 3, pattern = "^[a-z]+$")
        assertEquals(FieldError.Required, FormLogic.validate(s, null))
        assertEquals(FieldError.TooShort, FormLogic.validate(s, JsonPrimitive("ab")))
        assertEquals(FieldError.Pattern, FormLogic.validate(s, JsonPrimitive("ab1")))
        assertNull(FormLogic.validate(s, JsonPrimitive("abc")))
        val n = FormField("n", type = "integer", minimum = 1.0, maximum = 5.0)
        assertEquals(FieldError.NotNumber, FormLogic.validate(n, JsonPrimitive("1.5")))
        assertEquals(FieldError.TooBig, FormLogic.validate(n, JsonPrimitive("9")))
        assertNull(FormLogic.validate(n, JsonPrimitive("3")))
    }

    @Test
    fun validatesMultiselect() {
        val m = FormField("m", type = "multiselect", minItems = 1, maxItems = 2)
        assertEquals(FieldError.TooManyItems, FormLogic.validate(m, JsonArray(listOf("a", "b", "c").map(::JsonPrimitive))))
        assertNull(FormLogic.validate(m, JsonArray(listOf(JsonPrimitive("a")))))
    }

    @Test
    fun buildsAnswerFromVisibleFieldsOnly() {
        val fields =
            listOf(
                FormField("name"),
                FormField("age", type = "integer"),
                FormField("ok", type = "boolean"),
                FormField("secret", hidden = true),
                FormField("blank"),
            )
        val answer =
            FormLogic.toAnswer(
                fields,
                mapOf(
                    "name" to JsonPrimitive("x"),
                    "age" to JsonPrimitive("7"),
                    "ok" to JsonPrimitive(true),
                    "secret" to JsonPrimitive("s"),
                    "blank" to JsonPrimitive(""),
                ),
            )
        assertEquals(setOf("name", "age", "ok"), answer.keys)
        assertEquals("7", answer["age"].toString())
    }
}
