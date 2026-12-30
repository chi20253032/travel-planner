package com.example.service.web

import com.example.core.platform.platformUuid

/**
 * Who may come in over the Wi-Fi. A hotel or a café shares its network with strangers, so the page of the trip opens
 * only with the key that is part of its address. The browser keeps the key as a cookie that no other website can use.
 */
class WebDoor(private val key: String) {
    enum class Answer { OPEN, WELCOME, SHUT }

    /** WELCOME: came with the right key in the address, and the browser is to keep it. */
    fun answer(target: String, cookies: String?): Answer {
        val given = target.substringAfter('?', "").split('&').firstOrNull { it.startsWith("$PARAM=") }?.substringAfter('=')
        val kept = cookies.orEmpty().split(';').map { it.trim() }.filter { it.startsWith("$COOKIE=") }.map { it.substringAfter('=') }
        return when {
            kept.any(::fits) -> Answer.OPEN
            given != null && fits(given) -> if (target.substringBefore('?') == "/") Answer.WELCOME else Answer.OPEN
            else -> Answer.SHUT
        }
    }

    fun address(base: String): String = "$base/?$PARAM=$key"

    fun cookie(): String = "$COOKIE=$key; Path=/; Max-Age=2592000; HttpOnly; SameSite=Strict"

    /** Takes as long for a key that is nearly right as for one that is all wrong. */
    private fun fits(given: String): Boolean {
        var wrong = given.length xor key.length
        for (i in key.indices) wrong = wrong or (key[i].code xor (given.getOrNull(i)?.code ?: 0))
        return key.isNotEmpty() && wrong == 0
    }

    companion object {
        private const val PARAM = "k"
        private const val COOKIE = "tabi_key"

        fun newKey(): String = platformUuid().filter { it.isLetterOrDigit() }.lowercase().take(12)

        /** The page as the phone or the computer that serves it opens it: inside the device, the Wi-Fi is not needed. */
        fun onThisDevice(address: String): String = address.replace(Regex("^http://[^:/]+:"), "http://127.0.0.1:")

        fun shutPage(japanese: Boolean): String {
            val (title, text) = if (japanese) "このしおりには鍵がかかっています" to "家族の画面に出ているQRコードを読むか、アドレスを最後まで全部入れて開いてください。"
            else "This travel page is locked" to "Scan the QR code on your family's screen, or open the whole address up to its last letter."
            return "<!doctype html><html lang=\"${if (japanese) "ja" else "en"}\"><meta charset=\"utf-8\"><meta name=\"viewport\" content=\"width=device-width\"><title>$title</title>" +
                "<body style=\"font-family:sans-serif;max-width:28em;margin:18vh auto;padding:0 1.5em;line-height:1.7;color:#1e293b\"><h1 style=\"font-size:1.3em\">$title</h1><p>$text</p></body></html>"
        }
    }
}
