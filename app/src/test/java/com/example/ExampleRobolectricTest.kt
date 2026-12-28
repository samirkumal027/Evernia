package com.example

import android.content.Context
import androidx.test.core.app.ApplicationProvider
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [36])
class ExampleRobolectricTest {

  @Test
  fun `read string from context`() {
    val context = ApplicationProvider.getApplicationContext<Context>()
    val appName = context.getString(R.string.app_name)
    assertTrue("Expected non-blank app_name", appName.isNotBlank())
  }

  @Test
  fun `music catalog keeps only full length streamable tracks`() {
    val sampleJson = """
        {
          "data": [
            {"id": "clip30", "title": "Short Teaser", "duration": 30, "is_streamable": true, "user": {"name": "A"}},
            {"id": "locked1", "title": "Not Streamable", "duration": 210, "is_streamable": false, "user": {"name": "B"}},
            {"id": "full1", "title": "Full Anthem", "duration": 225, "is_streamable": true, "genre": "Electronic", "user": {"name": "Evernia Artist"}}
          ]
        }
    """.trimIndent()
    val parsed = com.example.data.MusicCatalogService.parseAudiusTracksJson(
      jsonBody = sampleJson,
      host = "https://discoveryprovider.audius.co",
      limit = 10,
    )
    org.junit.Assert.assertEquals(1, parsed.size)
    val track = parsed.first()
    org.junit.Assert.assertEquals("Full Anthem", track.title)
    assertTrue(track.isFullTrack)
    org.junit.Assert.assertEquals(225_000L, track.durationMs)
    assertTrue(track.previewUrl.startsWith("https://discoveryprovider.audius.co/v1/tracks/full1/stream"))
  }
}
