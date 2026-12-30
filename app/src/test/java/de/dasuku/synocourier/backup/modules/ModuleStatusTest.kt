package de.dasuku.synocourier.backup.modules

import de.dasuku.synocourier.backup.RunCoordinator
import de.dasuku.synocourier.network.NasException
import de.dasuku.synocourier.StringResources
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertThrows
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class ModuleStatusTest {
    @Before fun useGermanTexts() = StringResources.install()

    private val all = listOf("SMS", "Anrufliste", "Signal", "WhatsApp")
    private val started = ArrayList<String>()

    private fun run(loginLost: Boolean = false, backup: (String) -> ModuleResult) =
        runEachModule(all, label = { it }, loginLost = { loginLost }) { _, name ->
            started += name
            backup(name)
        }

    @Test fun failedModuleDoesNotStopTheOthers() {
        val result = run { if (it == "SMS") throw MissingPermissionException("READ_SMS") else ModuleResult("$it ok.") }
        assertEquals(all, started)
        assertFalse(result.allOk())
        assertTrue(result.isPartial())
        assertEquals("SMS: nicht gesichert. Die Berechtigung fehlt\nAnrufliste ok\nSignal ok\nWhatsApp ok", result.message())
    }

    @Test fun lostLoginStopsWithoutFurtherAttempts() {
        val result = run(loginLost = true) { throw NasException("Passwort falsch.", false) }
        assertEquals(listOf("SMS"), started)
        assertEquals(all, result.map { it.label })
        assertTrue(result.none { it.retryable } && !result.isPartial())
    }

    @Test fun cancelStopsEverything() {
        assertThrows(RunCoordinator.CancelledException::class.java) { run { throw RunCoordinator.CancelledException() } }
        assertEquals(listOf("SMS"), started)
    }

    @Test fun deferredModuleIsNoFailure() {
        val result = run { ModuleResult(it, deferred = it == "Signal") }
        assertTrue(result.allOk())
        assertEquals(ModuleState.DEFERRED, result[2].state)
    }

    @Test fun followUpKeepsOtherModules() {
        val first = run { ModuleResult(it, deferred = it == "Signal") }
        val merged = first.updatedWith(listOf(ModuleStatus.failed("Signal", "Signal: schreibt noch.", false)))
        assertEquals(all, merged.map { it.label })
        assertEquals("Signal: nicht gesichert. schreibt noch\nSMS\nAnrufliste\nWhatsApp", merged.message())
        assertTrue(merged.isPartial())
        assertTrue(first.updatedWith(listOf(ModuleStatus("Signal", ModuleState.SAVED, "Signal"))).allOk())
    }
}
