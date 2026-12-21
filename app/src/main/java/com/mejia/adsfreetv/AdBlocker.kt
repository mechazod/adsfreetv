package com.mejia.adsfreetv

/**
 * Pure-Kotlin (no Android imports) request filter so it can be unit tested on the JVM.
 *
 * Layer 1 of the ad blocking: drop network requests to known ad hosts / ad endpoints.
 * Layer 2 lives in assets/adblock.js (strips ad data from player responses, skips ads in the DOM).
 */
object AdBlocker {

    /** Hosts (and all their subdomains) that are blocked outright. */
    private val blockedHosts = setOf(
        // Google / YouTube ad serving & measurement
        "doubleclick.net",
        "doubleclick.com",
        "googleadservices.com",
        "googlesyndication.com",
        "googletagservices.com",
        "googletagmanager.com",
        "google-analytics.com",
        "googleadsserving.cn",
        "adservice.google.com",
        "ads.google.com",
        "adsense.google.com",
        "adsettings.google.com",
        "ade.google.com",
        "fundingchoicesmessages.google.com",
        "pagead.l.google.com",
        "partnerad.l.google.com",
        "ssl-google-analytics.l.google.com",
        "www-google-analytics.l.google.com",
        "imasdk.googleapis.com",
        "admob.com",
        "admob.googleapis.com",
        "app-measurement.com",
        "ads.youtube.com",
        "ad.youtube.com",
        "2mdn.net",
        "dartsearch.net",
        "invitemedia.com",
        "admeld.com",
        "teracent.net",

        // Video ad verification, viewability & attribution
        "moatads.com",
        "adsafeprotected.com",
        "doubleverify.com",
        "innovid.com",
        "scorecardresearch.com",
        "imrworldwide.com",
        "flashtalking.com",
        "serving-sys.com",
        "sizmek.com",
        "quantserve.com",

        // Programmatic / VAST / CTV ad networks & trackers
        "adnxs.com",
        "adsrvr.org",
        "amazon-adsystem.com",
        "bidswitch.net",
        "bluekai.com",
        "casalemedia.com",
        "criteo.com",
        "criteo.net",
        "demdex.net",
        "freewheel.tv",
        "fwmrm.net",
        "indexww.com",
        "krxd.net",
        "omtrdc.net",
        "openx.net",
        "outbrain.com",
        "pubmatic.com",
        "rlcdn.com",
        "rubiconproject.com",
        "spotxchange.com",
        "springserve.com",
        "taboola.com",
        "tapad.com",
        "teads.tv",
    )

    /** Path fragments blocked on YouTube-owned hosts. Kept conservative so playback isn't broken. */
    private val blockedYoutubePaths = listOf(
        "/pagead/",
        "/api/stats/ads",
        "/ptracking",
        "/get_midroll_",
        "/youtubei/v1/player/ad_break",
    )

    /** Hosts the WebView is allowed to navigate to (top-level). Everything else is refused. */
    private val allowedNavigationHosts = setOf(
        "youtube.com",
        "google.com",
        "gstatic.com",
        "googlevideo.com",
        "ytimg.com",
        "ggpht.com",
        "googleusercontent.com",
    )

    fun hostOf(url: String): String {
        val afterScheme = url.substringAfter("://", missingDelimiterValue = url)
        val authority = afterScheme.substringBefore('/').substringBefore('?').substringBefore('#')
        val noUser = authority.substringAfterLast('@')
        return noUser.substringBefore(':').lowercase()
    }

    private fun pathOf(url: String): String {
        val afterScheme = url.substringAfter("://", missingDelimiterValue = url)
        val rest = afterScheme.substringAfter('/', missingDelimiterValue = "")
        return "/" + rest.substringBefore('#')
    }

    private fun hostMatches(host: String, domain: String) =
        host == domain || host.endsWith(".$domain")

    fun shouldBlock(url: String): Boolean {
        val host = hostOf(url)
        if (host.isEmpty()) return false
        if (host.startsWith("adservice.google.")) return true
        if (blockedHosts.any { hostMatches(host, it) }) return true
        if (hostMatches(host, "youtube.com") || hostMatches(host, "youtube-nocookie.com")) {
            val path = pathOf(url)
            return blockedYoutubePaths.any { path.contains(it) }
        }
        return false
    }

    fun isAllowedNavigation(url: String): Boolean {
        val host = hostOf(url)
        return allowedNavigationHosts.any { hostMatches(host, it) }
    }
}
