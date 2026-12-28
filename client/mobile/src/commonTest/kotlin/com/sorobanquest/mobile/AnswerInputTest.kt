package com.sorobanquest.mobile

import androidx.compose.ui.text.TextRange
import kotlin.test.Test
import kotlin.test.assertEquals

class AnswerInputTest {
    @Test
    fun changingSignAlwaysLeavesTheCursorAfterTheLastCharacter() {
        val model = QuestController("http://localhost/api/v1", null) {}
        try {
            fun toggleAndCheck(expected: String) {
                model.toggleAnswerSign()
                assertEquals(expected, model.answer.text.toString())
                assertEquals(TextRange(expected.length), model.answer.selection)
            }

            toggleAndCheck("-")
            toggleAndCheck("")
            model.answer.edit {
                append("123")
                selection = TextRange(1)
            }
            toggleAndCheck("-123")
            model.answer.edit { selection = TextRange(1, 3) }
            toggleAndCheck("123")
        } finally {
            model.close()
        }
    }
}
