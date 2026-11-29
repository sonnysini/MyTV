package app.opentv.data.parser

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuidePlaceholderTest {
    @Test
    fun fillerTitlesAreRecognised() {
        assertTrue(GuidePlaceholder.isPlaceholder("EPG non disponibile"))
        assertTrue(GuidePlaceholder.isPlaceholder("  Programmazione non disponibile "))
        assertTrue(GuidePlaceholder.isPlaceholder("No Data"))
        assertTrue(GuidePlaceholder.isPlaceholder(""))
    }

    @Test
    fun realTitlesAreKept() {
        assertFalse(GuidePlaceholder.isPlaceholder("Speciale Tg1"))
        assertFalse(GuidePlaceholder.isPlaceholder("Che tempo fa"))
        assertFalse(GuidePlaceholder.isPlaceholder("Data Room"))
    }
}
