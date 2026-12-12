package com.solthariel.pawchan

import com.solthariel.pawchan.composer.CommentEdit
import com.solthariel.pawchan.composer.MONKEY_MENTION
import com.solthariel.pawchan.composer.insertAtCursor
import org.junit.Assert.assertEquals
import org.junit.Test

class CommentInsertionTest {
    @Test fun mentionStartsTheEmptyComment() {
        val edit = insertAtCursor(CommentEdit("", 0, 0), MONKEY_MENTION)
        assertEquals("@monkey ", edit.text)
        assertEquals(8, edit.selectionStart)
        assertEquals(8, edit.selectionEnd)
    }

    @Test fun mentionGoesToTheCursorAndTheCaretStaysAfterIt() {
        val edit = insertAtCursor(CommentEdit("привет\nкак дела", 7, 7), MONKEY_MENTION)
        assertEquals("привет\n@monkey как дела", edit.text)
        assertEquals(15, edit.selectionStart)
    }

    @Test fun wordOnTheLeftGetsASeparatingSpace() {
        val edit = insertAtCursor(CommentEdit("вопрос", 6, 6), MONKEY_MENTION)
        assertEquals("вопрос @monkey ", edit.text)
        assertEquals(edit.text.length, edit.selectionStart)
    }

    @Test fun selectedTextIsReplacedAndReversedSelectionWorks() {
        assertEquals("a @monkey c", insertAtCursor(CommentEdit("a bb c", 2, 4), "@monkey").text.replace("  ", " "))
        assertEquals("@monkey ", insertAtCursor(CommentEdit("xyz", 3, 0), MONKEY_MENTION).text)
    }

    @Test fun outOfRangeCursorIsClamped() {
        assertEquals("ab @monkey ", insertAtCursor(CommentEdit("ab", 99, 99), MONKEY_MENTION).text)
    }
}
