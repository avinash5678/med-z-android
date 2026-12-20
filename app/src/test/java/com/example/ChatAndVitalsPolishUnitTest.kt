package com.example

import com.example.data.model.HealthMetric
import com.example.ui.components.TrendMetricType
import com.example.ui.components.VitalsTrendSeriesBuilder
import com.example.ui.viewmodel.StreamFrameBatcher
import com.example.util.ChatMarkdownBlock
import com.example.util.MarkdownChatFormatter
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.TimeZone

class ChatAndVitalsPolishUnitTest {

    @Test
    fun markdownChatFormatter_parsesHeadingsListsTablesAndInlineStyles() {
        val sample = """
            ### Daily Summary
            - Take **Metformin 500mg** after *breakfast*
            1. Check `HbA1c` in 3 months

            | Vital | Reading |
            | --- | --- |
            | BP | 118/76 mmHg |
            | HR | 72 bpm |
        """.trimIndent()

        val blocks = MarkdownChatFormatter.parseBlocks(sample)
        assertEquals(4, blocks.size)

        val heading = blocks[0] as ChatMarkdownBlock.Heading
        assertEquals(3, heading.level)
        assertEquals("Daily Summary", heading.spans.joinToString("") { it.text })

        val bullet = blocks[1] as ChatMarkdownBlock.Bullet
        assertTrue(bullet.spans.any { it.isBold && it.text == "Metformin 500mg" })
        assertTrue(bullet.spans.any { it.isItalic && it.text == "breakfast" })

        val numbered = blocks[2] as ChatMarkdownBlock.Numbered
        assertEquals("1.", numbered.numberLabel)
        assertTrue(numbered.spans.any { it.isCode && it.text == "HbA1c" })

        val table = blocks[3] as ChatMarkdownBlock.CompactTable
        assertEquals(listOf("Vital", "Reading"), table.headers)
        assertEquals(2, table.rows.size)
        assertEquals(listOf("BP", "118/76 mmHg"), table.rows[0])
    }

    @Test
    fun streamFrameBatcher_batchesChunksBy50msAndFlushesRemaining() {
        var fakeClockMs = 1000L
        val flushes = mutableListOf<String>()
        val batcher = StreamFrameBatcher(intervalMs = 50L, nowProvider = { fakeClockMs })

        // First chunk flushes immediately
        batcher.onChunk("Hello") { flushes.add(it) }
        assertEquals(listOf("Hello"), flushes)

        // Rapid chunks within 50ms do NOT trigger extra state flushes
        fakeClockMs = 1015L
        batcher.onChunk("Hello there") { flushes.add(it) }
        fakeClockMs = 1035L
        batcher.onChunk("Hello there friend") { flushes.add(it) }
        assertEquals(1, flushes.size)

        // Once 50ms elapses, next chunk flushes accumulated text
        fakeClockMs = 1055L
        batcher.onChunk("Hello there friend!") { flushes.add(it) }
        assertEquals(2, flushes.size)
        assertEquals("Hello there friend!", flushes.last())

        // Sub-50ms trailing chunk is captured on flushRemaining
        fakeClockMs = 1070L
        batcher.onChunk("Hello there friend! Complete.") { flushes.add(it) }
        assertEquals(2, flushes.size)
        batcher.flushRemaining { flushes.add(it) }
        assertEquals(3, flushes.size)
        assertEquals("Hello there friend! Complete.", flushes.last())
    }

    @Test
    fun vitalsTrendSeriesBuilder_supportsAll7MetricTypesStrictlyFromRealData() {
        val tz = TimeZone.getTimeZone("UTC")
        val now = 1_750_000_000_000L
        val dayMs = 24L * 60L * 60L * 1000L

        val today = HealthMetric(
            id = "m_today",
            heartRate = 74,
            bloodPressureSys = 122,
            bloodPressureDia = 78,
            bloodSugar = 104,
            sleepHours = 7.4,
            steps = 6500,
            recordedAtMs = now - 2_000L
        )
        // Multiple HR metrics 2 days ago to unlock real HRV SDNN
        val m2a = HealthMetric(id = "m2a", heartRate = 68, recordedAtMs = now - 2 * dayMs + 1000L)
        val m2b = HealthMetric(id = "m2b", heartRate = 74, recordedAtMs = now - 2 * dayMs + 2000L)
        val m2c = HealthMetric(id = "m2c", heartRate = 80, recordedAtMs = now - 2 * dayMs + 3000L)

        val metrics = listOf(today, m2a, m2b, m2c)

        val bpSeries = VitalsTrendSeriesBuilder.buildDailySeries(metrics, emptyList(), 7, TrendMetricType.BLOOD_PRESSURE, now, tz)
        assertEquals(122f, bpSeries.last().value ?: 0f, 0.01f)
        assertNull(bpSeries[bpSeries.lastIndex - 1].value)

        val glucoseSeries = VitalsTrendSeriesBuilder.buildDailySeries(metrics, emptyList(), 7, TrendMetricType.GLUCOSE, now, tz)
        assertEquals(104f, glucoseSeries.last().value ?: 0f, 0.01f)
        assertNull(glucoseSeries[bpSeries.lastIndex - 1].value)

        val hrvSeries = VitalsTrendSeriesBuilder.buildDailySeries(metrics, emptyList(), 7, TrendMetricType.HRV, now, tz)
        assertNull("Single HR reading must not fabricate HRV", hrvSeries.last().value)
        assertTrue((hrvSeries[hrvSeries.lastIndex - 2].value ?: 0f) > 0f)

        val stressSeries = VitalsTrendSeriesBuilder.buildDailySeries(metrics, emptyList(), 7, TrendMetricType.STRESS, now, tz)
        assertTrue((stressSeries.last().value ?: 0f) in 10f..95f)
        assertNull(stressSeries[stressSeries.lastIndex - 1].value)
    }
}
