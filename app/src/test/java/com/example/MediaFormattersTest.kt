package com.example

import com.example.core.media.MediaFormatters
import org.junit.Assert.assertEquals
import org.junit.Test

class MediaFormattersTest {

    @Test
    fun formatBytes_scalesUnitsCorrectly() {
        assertEquals("0 B", MediaFormatters.formatBytes(0))
        assertEquals("512 B", MediaFormatters.formatBytes(512))
        assertEquals("1.0 KB", MediaFormatters.formatBytes(1024))
        assertEquals("1.5 MB", MediaFormatters.formatBytes((1.5 * 1024 * 1024).toLong()))
        assertEquals("2.0 GB", MediaFormatters.formatBytes(2L * 1024 * 1024 * 1024))
    }

    @Test
    fun formatDuration_formatsMinutesAndHours() {
        assertEquals("0:00", MediaFormatters.formatDuration(0L))
        assertEquals("0:42", MediaFormatters.formatDuration(42_000L))
        assertEquals("3:05", MediaFormatters.formatDuration(185_000L))
        assertEquals("1:02:03", MediaFormatters.formatDuration(3_723_000L))
    }
}
