package com.upright.domain

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PostureDataExporterTest {

    @Test
    fun `formatSummariesCsv sorts chronologically and calculates average pitch`() {
        val csv = PostureDataExporter.formatSummariesCsv(
            listOf(
                DailySummaryRecord(
                    dayKey = 20261127,
                    goodSamples = 30,
                    concerningSamples = 10,
                    ignoredSamples = 5,
                    monitoringSeconds = 900,
                    pitchSumDegrees = 1800.0,
                    pitchSampleCount = 40,
                    stepsObserved = 1450,
                    peakSedentaryMinutes = 42
                ),
                DailySummaryRecord(
                    dayKey = 20261126,
                    goodSamples = 0,
                    concerningSamples = 0,
                    ignoredSamples = 2,
                    monitoringSeconds = 120,
                    pitchSumDegrees = 0.0,
                    pitchSampleCount = 0,
                    stepsObserved = 80,
                    peakSedentaryMinutes = 10
                )
            )
        ).trim().lines()

        assertEquals(3, csv.size)
        assertTrue(csv[0].startsWith("day_key,monitoring_minutes"))
        assertEquals("20261126,2,0,0,2,,80,10", csv[1])
        assertEquals("20261127,15,30,10,5,45.0,1450,42", csv[2])
    }

    @Test
    fun `formatBackupJson emits structured summaries and escaped event entries`() {
        val json = PostureDataExporter.formatBackupJson(
            summaries = listOf(
                DailySummaryRecord(
                    dayKey = 20261127,
                    goodSamples = 20,
                    concerningSamples = 5,
                    ignoredSamples = 1,
                    monitoringSeconds = 600,
                    pitchSumDegrees = 1050.0,
                    pitchSampleCount = 25,
                    stepsObserved = 600,
                    peakSedentaryMinutes = 35
                )
            ),
            events = listOf(
                PostureEventRecord(
                    timestampMillis = 123456L,
                    eventType = "ALERT_\"CUSTOM\"",
                    averagePitchDegrees = 28.5f,
                    windowDurationSeconds = 120
                )
            ),
            exportedAtMillis = 999999L
        )

        assertTrue(json.contains("\"exportedAtMillis\": 999999"))
        assertTrue(json.contains("\"dayKey\": 20261127"))
        assertTrue(json.contains("\"stepsObserved\": 600"))
        assertTrue(json.contains("\"eventType\": \"ALERT_\\\"CUSTOM\\\"\""))
    }
}
