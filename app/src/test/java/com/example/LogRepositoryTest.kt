package com.example

import com.example.data.model.LogLevel
import com.example.data.repository.LogRepository
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

class LogRepositoryTest {

    @Before
    fun setup() {
        LogRepository.clear()
    }

    @Test
    fun `log entries are recorded and formatted for export`() {
        LogRepository.log("Starting decompile", LogLevel.INFO)
        LogRepository.log("Decode failed", LogLevel.ERROR, "java.lang.IllegalStateException")

        val logs = LogRepository.logs.value
        assertEquals(2, logs.size)
        assertEquals(LogLevel.INFO, logs[0].level)
        assertEquals(LogLevel.ERROR, logs[1].level)

        val exported = LogRepository.formatForExport(logs)
        assertTrue(exported.contains("[INFO] Starting decompile"))
        assertTrue(exported.contains("[ERROR] Decode failed"))
        assertTrue(exported.contains("java.lang.IllegalStateException"))
    }
}
