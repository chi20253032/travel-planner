package com.example.core.i18n

/**
 * What a library says when something fails, in words for travelers. On a trip there is often no signal, and
 * "Unable to resolve host "api.open-meteo.com": No address associated with hostname" helps nobody.
 * Only the technical part is replaced; the sentence around it stays, and so does everything unknown.
 */
object PlainErrors {
    private const val EXCEPTION = """(?:[a-z]+\.)+[A-Z]\w*(?:Exception|Error)"""
    private fun words(pattern: String) = Regex("""(?:$EXCEPTION:\s*)?(?:$pattern)[^\n）]*""", RegexOption.IGNORE_CASE)

    private val KINDS = listOf(
        words("""unable to resolve host|failed to connect to|could not connect|network is unreachable|no route to host|connection (?:refused|reset|closed)|software caused connection abort|unexpected end of stream|no address associated|client is offline|a network error|UnknownHostException|ConnectException|UnresolvedAddressException""") to
            "電波がないか、とても弱いようです。つながる所でもう一度試してください",
        words("""(?:connect |read |request |http )*timed out|timeout\b|SocketTimeoutException|HttpTimeoutException|deadline.exceeded""") to
            "返事に時間がかかりすぎました。少し待ってからもう一度試してください",
        words("""you exceeded your current quota|quota exceeded|resource.exhausted|too many requests""") to
            "使える回数の上限になりました。しばらくしてからもう一度試してください",
        words("""permission.denied|missing or insufficient permissions""") to
            "許可がないため、できませんでした",
        words("""ENOSPC|no space left on device""") to
            "空き容量が足りません",
        words("""not signed in|failed to refresh firebase token|TOKEN_EXPIRED|INVALID_REFRESH_TOKEN|INVALID_ID_TOKEN""") to
            "サインインの期限が切れました。もう一度サインインしてください",
        words("""family group \S+ not found|invalid group code""") to
            "この家族コードのグループが見つかりませんでした",
        words("""[\w ]*exceeds? \d+ ?[KM]B""") to
            "大きすぎて扱えませんでした"
    )

    fun plain(text: String, language: AppLanguage): String {
        // The app's own sentences hold none of these words, so that most texts cost one look each.
        KINDS.forEach { (shape, words) ->
            if (shape.containsMatchIn(text)) return shape.replace(text) { SaidText.say(words, language) }
        }
        return text
    }
}
