package com.xpulse.wear

import com.xpulse.wear.data.parser.FeedParseException
import com.xpulse.wear.data.parser.FeedParser
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class FeedParserTest {
    @Test
    fun parsesNitterStyleRssFeed() {
        val rss = """
            <?xml version="1.0" encoding="UTF-8"?>
            <rss version="2.0" xmlns:dc="http://purl.org/dc/elements/1.1/">
              <channel>
                <title>Samsung Brasil / @SamsungBrasil</title>
                <item>
                  <title>RT by @SamsungBrasil: Galaxy Watch 7 com Wear OS super fluido!</title>
                  <description><![CDATA[<p>Galaxy Watch 7 com Wear OS super fluido!</p><img src="https://pbs.twimg.com/media/watch.jpg"/>]]></description>
                  <dc:creator>@AndroidDev</dc:creator>
                  <pubDate>Sun, 27 Dec 2026 17:30:00 GMT</pubDate>
                  <link>https://x.com/AndroidDev/status/123456789</link>
                  <guid>https://x.com/AndroidDev/status/123456789</guid>
                </item>
                <item>
                  <title>Atualização rápida sem mídia</title>
                  <description>Atualização rápida sem mídia &amp; leve</description>
                  <author>news@example.com (Radar News)</author>
                  <pubDate>Sun, 27 Dec 2026 16:00:00 GMT</pubDate>
                  <link>https://x.com/radarnews/status/987654321</link>
                </item>
              </channel>
            </rss>
        """.trimIndent()

        val items = FeedParser.parse(rss, "https://nitter.example/SamsungBrasil/rss")
        assertEquals(2, items.size)

        val first = items[0]
        assertEquals("AndroidDev", first.handle)
        assertTrue(first.isRetweet)
        assertTrue(first.hasMedia)
        assertEquals("Galaxy Watch 7 com Wear OS super fluido!", first.text)

        val second = items[1]
        // Must not extract email domain "example" as @handle
        assertEquals("radarnews", second.handle)
        assertFalse(second.hasMedia)
        assertTrue(second.text.contains("& leve"))
    }

    @Test
    fun parsesAtomFeed() {
        val atom = """
            <?xml version="1.0" encoding="utf-8"?>
            <feed xmlns="http://www.w3.org/2005/Atom">
              <title>Dev Updates</title>
              <entry>
                <id>tag:x.com,2026:111</id>
                <title>R to @dev: Ótima dica de bateria!</title>
                <content type="html">R to @dev: Ótima dica de bateria!</content>
                <author><name>Maria (@maria_dev)</name></author>
                <link rel="alternate" href="https://x.com/maria_dev/status/111" />
                <published>2026-12-27T18:00:00Z</published>
              </entry>
            </feed>
        """.trimIndent()

        val items = FeedParser.parse(atom, "https://rsshub.example/twitter/user/maria_dev")
        assertEquals(1, items.size)
        assertEquals("maria_dev", items[0].handle)
        assertEquals("Maria", items[0].authorName)
        assertTrue(items[0].isReply)
    }

    @Test
    fun parsesJsonFeed11() {
        val jsonFeed = """
            {
              "version": "https://jsonfeed.org/version/1.1",
              "title": "X Pulse JSON",
              "items": [
                {
                  "id": "post-42",
                  "url": "https://x.com/xpulse_app/status/42",
                  "content_text": "Primeiro post via JSON Feed 1.1!",
                  "date_published": "2026-12-27T19:00:00Z",
                  "authors": [{"name": "XPulse (@xpulse_app)"}],
                  "attachments": [{"url": "https://pbs.twimg.com/media/demo.jpg", "mime_type": "image/jpeg"}]
                }
              ]
            }
        """.trimIndent()

        val items = FeedParser.parse(jsonFeed, "https://feeds.example/xpulse.json")
        assertEquals(1, items.size)
        assertEquals("xpulse_app", items[0].handle)
        assertEquals("XPulse", items[0].authorName)
        assertEquals("Primeiro post via JSON Feed 1.1!", items[0].text)
        assertTrue(items[0].hasMedia)
    }

    @Test
    fun parsesSimpleJsonArray() {
        val jsonArray = """
            [
              {
                "id": "a1",
                "author": "Tech BR",
                "handle": "@techbr",
                "text": "JSON simples funcionando no Watch 7",
                "created_at": "2026-12-27T19:30:00Z",
                "is_retweet": true
              }
            ]
        """.trimIndent()

        val items = FeedParser.parse(jsonArray, "https://api.example/tweets")
        assertEquals(1, items.size)
        assertEquals("techbr", items[0].handle)
        assertTrue(items[0].isRetweet)
    }

    @Test(expected = FeedParseException::class)
    fun rejectsUnsupportedContent() {
        FeedParser.parse("hello world", "https://example.com/feed")
    }
}
