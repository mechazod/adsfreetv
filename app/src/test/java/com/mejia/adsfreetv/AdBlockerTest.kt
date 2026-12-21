package com.mejia.adsfreetv

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AdBlockerTest {

    @Test
    fun blocksKnownAdHostsAndSubdomains() {
        assertTrue(AdBlocker.shouldBlock("https://googleads.g.doubleclick.net/pagead/id"))
        assertTrue(AdBlocker.shouldBlock("https://pagead2.googlesyndication.com/pagead/js/adsbygoogle.js"))
        assertTrue(AdBlocker.shouldBlock("https://imasdk.googleapis.com/js/sdkloader/ima3.js"))
        assertTrue(AdBlocker.shouldBlock("https://doubleclick.net/"))
        assertTrue(AdBlocker.shouldBlock("https://www.googletagservices.com/tag/js/gpt.js"))
        assertTrue(AdBlocker.shouldBlock("https://adservice.google.co.uk/adsid/integrator.js"))
        assertTrue(AdBlocker.shouldBlock("https://ads.youtube.com/get_video_info"))
        assertTrue(AdBlocker.shouldBlock("https://cdn.doubleverify.com/dvtp_src.js"))
        assertTrue(AdBlocker.shouldBlock("https://sb.scorecardresearch.com/b"))
        assertTrue(AdBlocker.shouldBlock("https://s.innovid.com/1x1.gif"))
        assertTrue(AdBlocker.shouldBlock("https://fundingchoicesmessages.google.com/el/AGSK"))
    }

    @Test
    fun doesNotBlockLookalikeHosts() {
        assertFalse(AdBlocker.shouldBlock("https://notdoubleclick.net/x"))
        assertFalse(AdBlocker.shouldBlock("https://doubleclick.net.example.org/x"))
    }

    @Test
    fun blocksYoutubeAdEndpoints() {
        assertTrue(AdBlocker.shouldBlock("https://www.youtube.com/pagead/adview?ai=1"))
        assertTrue(AdBlocker.shouldBlock("https://www.youtube.com/api/stats/ads?ver=2"))
        assertTrue(AdBlocker.shouldBlock("https://www.youtube.com/ptracking?video_id=abc"))
    }

    @Test
    fun allowsNormalYoutubeTraffic() {
        assertFalse(AdBlocker.shouldBlock("https://www.youtube.com/tv"))
        assertFalse(AdBlocker.shouldBlock("https://www.youtube.com/watch?v=dQw4w9WgXcQ"))
        assertFalse(AdBlocker.shouldBlock("https://www.youtube.com/youtubei/v1/player?key=abc"))
        assertFalse(AdBlocker.shouldBlock("https://rr3---sn-abc.googlevideo.com/videoplayback?id=1"))
        assertFalse(AdBlocker.shouldBlock("https://i.ytimg.com/vi/abc/hqdefault.jpg"))
    }

    @Test
    fun hostParsingHandlesPortsAndUserInfo() {
        assertEquals("example.com", AdBlocker.hostOf("https://user:pw@Example.com:8443/a?b=c"))
        assertEquals("www.youtube.com", AdBlocker.hostOf("https://www.youtube.com"))
    }

    @Test
    fun navigationAllowList() {
        assertTrue(AdBlocker.isAllowedNavigation("https://www.youtube.com/tv"))
        assertTrue(AdBlocker.isAllowedNavigation("https://accounts.google.com/signin"))
        assertFalse(AdBlocker.isAllowedNavigation("https://evil.example.com/"))
        assertFalse(AdBlocker.isAllowedNavigation("https://youtube.com.evil.example/"))
    }
}
