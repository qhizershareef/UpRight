package com.upright.domain

import java.util.Locale

/**
 * Pure Kotlin formatter producing offline CSV summaries and JSON backups
 * of UpRight telemetry without network or Android dependencies.
 */
object PostureDataExporter {

    fun formatSummariesCsv(summaries: List<DailySummaryRecord>): String {
        val sb = StringBuilder()
        sb.appendLine(
            "day_key,monitoring_minutes,good_samples,concerning_samples,ignored_samples,avg_pitch_deg,steps_accounted,peak_sedentary_minutes"
        )
        summaries.sortedBy { it.dayKey }.forEach { record ->
            val avgPitch = if (record.pitchSampleCount > 0) {
                String.format(Locale.US, "%.1f", record.pitchSumDegrees / record.pitchSampleCount)
            } else {
                ""
            }
            val monitoringMinutes = (record.monitoringSeconds / 60).coerceAtLeast(0)
            sb.appendLine(
                "${record.dayKey},$monitoringMinutes,${record.goodSamples},${record.concerningSamples},${record.ignoredSamples},$avgPitch,${record.stepsObserved},${record.peakSedentaryMinutes}"
            )
        }
        return sb.toString()
    }

    fun formatBackupJson(
        summaries: List<DailySummaryRecord>,
        events: List<PostureEventRecord>,
        exportedAtMillis: Long
    ): String {
        val sb = StringBuilder()
        sb.append("{\n")
        sb.append("  \"exportedAtMillis\": ").append(exportedAtMillis).append(",\n")
        sb.append("  \"dailySummaries\": [")
        val sortedSummaries = summaries.sortedBy { it.dayKey }
        sortedSummaries.forEachIndexed { idx, s ->
            if (idx > 0) sb.append(',')
            val avgPitch = if (s.pitchSampleCount > 0) {
                String.format(Locale.US, "%.2f", s.pitchSumDegrees / s.pitchSampleCount)
            } else {
                "null"
            }
            sb.append("\n    {")
            sb.append("\"dayKey\": ").append(s.dayKey)
            sb.append(", \"monitoringSeconds\": ").append(s.monitoringSeconds)
            sb.append(", \"goodSamples\": ").append(s.goodSamples)
            sb.append(", \"concerningSamples\": ").append(s.concerningSamples)
            sb.append(", \"ignoredSamples\": ").append(s.ignoredSamples)
            sb.append(", \"averagePitchDegrees\": ").append(avgPitch)
            sb.append(", \"stepsObserved\": ").append(s.stepsObserved)
            sb.append(", \"peakSedentaryMinutes\": ").append(s.peakSedentaryMinutes)
            sb.append('}')
        }
        if (sortedSummaries.isNotEmpty()) sb.append("\n  ")
        sb.append("],\n")

        sb.append("  \"events\": [")
        val sortedEvents = events.sortedByDescending { it.timestampMillis }
        sortedEvents.forEachIndexed { idx, e ->
            if (idx > 0) sb.append(',')
            sb.append("\n    {")
            sb.append("\"timestampMillis\": ").append(e.timestampMillis)
            sb.append(", \"eventType\": \"").append(escapeJson(e.eventType)).append('"')
            sb.append(", \"averagePitchDegrees\": ").append(String.format(Locale.US, "%.2f", e.averagePitchDegrees))
            sb.append(", \"windowDurationSeconds\": ").append(e.windowDurationSeconds)
            sb.append('}')
        }
        if (sortedEvents.isNotEmpty()) sb.append("\n  ")
        sb.append("]\n")
        sb.append("}\n")
        return sb.toString()
    }

    private fun escapeJson(raw: String): String {
        val out = StringBuilder(raw.length)
        for (ch in raw) {
            when (ch) {
                '\\' -> out.append("\\\\")
                '"' -> out.append("\\\"")
                '\n' -> out.append("\\n")
                '\r' -> out.append("\\r")
                '\t' -> out.append("\\t")
                else -> out.append(ch)
            }
        }
        return out.toString()
    }
}
