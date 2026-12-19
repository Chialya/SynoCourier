package de.dasuku.synocourier.backup.modules

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.IOException

class SelectYearsTest {
    private fun f(name: String, dir: Boolean = false) = YearFileEntry(name, dir)
    private val local = listOf(2022, 2023, 2024, 2025, 2026)

    @Test fun fullModeTakesAllLocalYears() =
        assertEquals(local, selectYears("sms_", local, listOf(f("sms_2026.json")), 2026, continuous = false))

    @Test fun continuousWithCurrentYearOnNasOnlyCurrentYear() =
        assertEquals(listOf(2026), selectYears("sms_", local, listOf(f("sms_2025.json"), f("sms_2026.json")), 2026, continuous = true))

    @Test fun continuousContinuesFromNewestNasYear() =
        assertEquals(listOf(2024, 2025, 2026), selectYears("calls_", local, listOf(f("calls_2023.json"), f("calls_2024.json")), 2026, continuous = true))

    @Test fun continuousWithoutNasFileStartsAtOldestLocal() =
        assertEquals(local, selectYears("sms_", local, emptyList(), 2026, continuous = true))

    @Test fun ignoresOtherPrefixesAndFutureYears() =
        assertEquals(listOf(2025, 2026), selectYears("sms_", local, listOf(f("calls_2026.json"), f("sms_2025.json"), f("sms_2030.json")), 2026, continuous = true))

    @Test(expected = IOException::class)
    fun yearFileAsFolderIsError() {
        selectYears("sms_", local, listOf(f("sms_2025.json", dir = true)), 2026, continuous = true)
    }
}
