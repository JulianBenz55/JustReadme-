package com.aryan.reader.epubreader

import com.aryan.reader.shared.reader.SHARED_VERTICAL_RESTORE_SETTLE_TIMEOUT_MILLIS
import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class EpubVerticalOpenStateTest {

    @Test
    fun `visible CFI range parser accepts object and quoted JSON responses`() {
        assertEquals(
            "/4/2:10" to "/4/2:90",
            readingPositionCfiRangeFromJavascriptResult(
                """{"topCfi":"/4/2:10","bottomCfi":"/4/2:90"}"""
            )
        )
        assertEquals(
            "/4/2:11" to "/4/2:91",
            readingPositionCfiRangeFromJavascriptResult(
                JSONObject.quote("""{"topCfi":"/4/2:11","bottomCfi":"/4/2:91"}""")
            )
        )
    }

    @Test
    fun `visible CFI range parser rejects invalid endpoints`() {
        assertEquals(
            null,
            readingPositionCfiRangeFromJavascriptResult(
                """{"topCfi":"not-a-cfi","bottomCfi":""}"""
            )
        )
    }

    @Test
    fun `vertical position save waits for the restore scroll to settle`() {
        assertFalse(
            shouldSaveVerticalOpenPosition(
                isVerticalMode = true,
                hasWebView = true,
                isChapterReady = true,
                isRestoreSettled = false
            )
        )

        assertTrue(
            shouldSaveVerticalOpenPosition(
                isVerticalMode = true,
                hasWebView = true,
                isChapterReady = true,
                isRestoreSettled = true
            )
        )
    }

    @Test
    fun `vertical position save rejects surfaces without a live webview`() {
        assertFalse(
            shouldSaveVerticalOpenPosition(
                isVerticalMode = true,
                hasWebView = false,
                isChapterReady = true,
                isRestoreSettled = true
            )
        )
    }

    @Test
    fun `restore settles when the scroll finished signal arrives`() {
        assertTrue(
            resolveVerticalRestoreSettled(
                scrollFinishedReported = true,
                restoreStartedAtMillis = 1_000L,
                nowMillis = 1_100L
            )
        )
    }

    @Test
    fun `restore stays pending until the shared settle timeout`() {
        assertFalse(
            resolveVerticalRestoreSettled(
                scrollFinishedReported = false,
                restoreStartedAtMillis = 1_000L,
                nowMillis = 1_000L + SHARED_VERTICAL_RESTORE_SETTLE_TIMEOUT_MILLIS - 1L
            )
        )

        assertTrue(
            resolveVerticalRestoreSettled(
                scrollFinishedReported = false,
                restoreStartedAtMillis = 1_000L,
                nowMillis = 1_000L + SHARED_VERTICAL_RESTORE_SETTLE_TIMEOUT_MILLIS
            )
        )
    }

    @Test
    fun `restore is treated as settled when no restore is in flight`() {
        assertTrue(
            resolveVerticalRestoreSettled(
                scrollFinishedReported = false,
                restoreStartedAtMillis = 0L,
                nowMillis = 5_000L
            )
        )
    }
}
