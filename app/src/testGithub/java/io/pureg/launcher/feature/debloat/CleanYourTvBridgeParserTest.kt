package io.pureg.launcher.feature.debloat

import io.pureg.launcher.feature.watchnext.WatchNextOrigin
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CleanYourTvBridgeParserTest {

    @Test
    fun `parseWatchNextPayload separa watch next e preview channels corretamente`() {
        val json = """
            [
              {
                "id": "wn-10",
                "packageName": "com.netflix.ninja",
                "appLabel": "Netflix",
                "title": "Dark",
                "episodeTitle": "Secrets",
                "seasonNumber": "1",
                "episodeNumber": "1",
                "posterUri": "https://example.com/dark.jpg",
                "intentUri": "intent:#Intent;package=com.netflix.ninja;end",
                "progressFraction": 0.45,
                "lastEngagementMillis": 2000,
                "origin": "WATCH_NEXT_PROVIDER",
                "isPriorityWatchNext": true,
                "isFromContinueChannel": false
              },
              {
                "id": "pv-20",
                "packageName": "org.xbmc.kodi",
                "appLabel": "Kodi",
                "title": "Dune",
                "episodeTitle": null,
                "seasonNumber": null,
                "episodeNumber": null,
                "progressFraction": 0.2,
                "lastEngagementMillis": 1000,
                "origin": "PREVIEW_CHANNEL",
                "isPriorityWatchNext": false,
                "isFromContinueChannel": true
              }
            ]
        """.trimIndent()

        val result = CleanYourTvBridgeParser.parseWatchNextPayload(
            rawJson = json,
            adbStatus = "CONNECTED",
            diagnosticSummary = "ok",
            watchNextRawCount = 1,
            previewRawCount = 1,
            channelRawCount = 1,
        )

        assertEquals("CONNECTED", result.adbStatus)
        assertEquals(1, result.watchNextItems.size)
        assertEquals(1, result.previewItems.size)
        assertEquals(2, result.items.size)
        assertEquals(WatchNextOrigin.WATCH_NEXT_PROVIDER, result.watchNextItems.first().origin)
        assertEquals("Dark", result.watchNextItems.first().title)
        assertEquals("1", result.watchNextItems.first().seasonNumber)
        assertEquals(0.45f, result.watchNextItems.first().progressFraction ?: 0f, 0.001f)
        assertNull(result.previewItems.first().episodeTitle)
        assertTrue(result.previewItems.first().isFromContinueChannel)
    }

    @Test
    fun `parseWatchNextJsonArray devolve lista vazia quando json e invalido`() {
        assertEquals(emptyList<Any>(), CleanYourTvBridgeParser.parseWatchNextJsonArray("{invalido"))
        assertEquals(emptyList<Any>(), CleanYourTvBridgeParser.parseWatchNextJsonArray(""))
    }
}
