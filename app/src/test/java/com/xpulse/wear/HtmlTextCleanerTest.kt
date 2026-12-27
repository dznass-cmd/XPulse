package com.xpulse.wear

import com.xpulse.wear.data.parser.HtmlTextCleaner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class HtmlTextCleanerTest {
    @Test
    fun stripsTagsAndDecodesEntities() {
        val raw = "<p>Novidade no X &amp; Wear OS!<br/>Confira &#39;agora&#39; &quot;ao vivo&quot;.</p>"
        val cleaned = HtmlTextCleaner.clean(raw)
        assertEquals("Novidade no X & Wear OS!\nConfira 'agora' \"ao vivo\".", cleaned)
    }

    @Test
    fun detectsMediaHints() {
        assertTrue(HtmlTextCleaner.containsMediaHint("<img src=\"https://pbs.twimg.com/media/abc.jpg\" />"))
        assertTrue(HtmlTextCleaner.containsMediaHint("Check https://video.twimg.com/ext_tw_video/1.mp4"))
        assertFalse(HtmlTextCleaner.containsMediaHint("<p>Texto simples sem mídia</p>"))
    }
}
