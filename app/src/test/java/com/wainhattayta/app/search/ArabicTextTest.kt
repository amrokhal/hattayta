package com.wainhattayta.app.search

import org.junit.Assert.assertEquals
import org.junit.Test

class ArabicTextTest {

    @Test fun `normalizes hamza alef and teh marbuta`() {
        assertEquals("احمد", ArabicText.normalize("أحمد"))
        assertEquals("التسريحه", ArabicText.normalize("التسريحة"))
        assertEquals("مدرسه", ArabicText.normalize("مدرسة"))
    }

    @Test fun `strips diacritics and collapses spaces`() {
        // normalize() strips diacritics and collapses spaces; it keeps the
        // definite article (prefix-stripping is tokens()'s job, tested below).
        assertEquals("شاحن الموبايل", ArabicText.normalize("شَاحِن  الموبايل"))
    }

    @Test fun `strips the definite article and clitics`() {
        assertEquals("شاحن", ArabicText.stripPrefixes("الشاحن"))
        assertEquals("مفاتيح", ArabicText.stripPrefixes("للمفاتيح"))
        assertEquals("مطبخ", ArabicText.stripPrefixes("بالمطبخ"))
        assertEquals("ولد", ArabicText.stripPrefixes("ولد"))
    }
}
