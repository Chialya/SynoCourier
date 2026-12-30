package de.dasuku.synocourier

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

/** Schützt vor Übersetzungsfehlern, die erst zur Laufzeit auffallen würden. */
class StringResourcesTest {
    private val placeholder = Regex("""%\d+\${'$'}s""")

    private fun placeholders(text: String) = placeholder.findAll(text).map { it.value }.toSet()

    @Test fun translationsKeepKeysAndPlaceholders() {
        StringResources.byFolder.forEach { (folder, texts) ->
            assertTrue("$folder: unbekannte Schlüssel ${texts.keys - StringResources.default.keys}", StringResources.default.keys.containsAll(texts.keys))
            texts.forEach { (key, text) ->
                assertEquals("$folder/$key", placeholders(StringResources.default.getValue(key)), placeholders(text))
            }
        }
    }

    @Test fun textsWithPlaceholdersAreValidFormats() {
        StringResources.byFolder.forEach { (_, texts) ->
            texts.values.filter { placeholders(it).isNotEmpty() }.forEach { String.format(it, 1, 2, 3, 4, 5) }
        }
    }
}
