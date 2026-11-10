package com.ping.sms.data.logo

import java.net.URLEncoder

/**
 * The two online logo sources (master prompt A6, user decision 10 Nov 2026). Only the brand's website name goes into a URL;
 * never an SMS text, a phone number or a contact.
 */
object LogoUrls {
    /** Logo.dev (free plan). `fallback=404` so a missing logo is an error here, not a made-up monogram. */
    fun logoDev(domain: String, token: String): String =
        "https://img.logo.dev/${enc(domain)}?token=${enc(token)}&size=96&retina=true&format=png&fallback=404"

    /** Google's unofficial favicon service: no key, small icons; a missing site answers 404. */
    fun googleFavicon(domain: String): String = "https://www.google.com/s2/favicons?domain=${enc(domain)}&sz=128"

    private fun enc(s: String) = URLEncoder.encode(s, "UTF-8")
}
