package de.dasuku.synocourier.network

import de.dasuku.synocourier.StringResources
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class NasErrorsTest {
    @Before fun useGermanTexts() = StringResources.install()

    private fun file(code: Int, isTarget: Boolean = false) =
        NasErrors.fileMessage(code, "Ordner auflisten", "/home/phonebackup", isFolder = true, isTarget = isTarget)

    @Test
    fun dateifehlerNennenNieDasPasswort() {
        (100..120).plus(400..421).plus(listOf(599, 900, 1100, 1101, 1200, 1800, 1805)).forEach {
            assertFalse("Code $it", file(it).contains("Passwort"))
        }
    }

    @Test
    fun fehlenderOrdnerWirdBenannt() {
        assertTrue(file(408).contains("Der Ordner „/home/phonebackup“ wurde auf dem NAS nicht gefunden"))
        assertTrue(file(408, isTarget = true).contains("Zielordner überprüfen"))
        assertTrue(NasErrors.loginMessage(408).contains("Passwort"))
    }

    @Test
    fun anmeldefehlerWerdenNieWiederholt() {
        (400..410).forEach { assertFalse("Code $it", NasErrors.isRetryable(it, login = true)) }
        assertTrue(NasErrors.isRetryable(119, login = false))
    }
}
