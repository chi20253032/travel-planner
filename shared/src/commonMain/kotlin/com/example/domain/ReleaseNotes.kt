package com.example.domain

import com.example.core.i18n.AppLanguage

/** What a new version brings, taken from the text of its release page: one line for each change. */
object ReleaseNotes {
    private val MARK = Regex("^[-*•]\\s+")
    private val LINK = Regex("\\[([^\\]]+)]\\([^)]*\\)")
    private val ENGLISH = Regex("^#+\\s*(?:in )?english\\s*$", RegexOption.IGNORE_CASE)

    fun changes(body: String, language: AppLanguage): List<String> {
        val lines = body.lines().map { it.trim() }
        val split = lines.indexOfFirst { ENGLISH.matches(it) }
        val mine = when {
            split < 0 -> lines
            AppLanguage.resolveEffective(language) == AppLanguage.JA -> lines.take(split)
            else -> lines.drop(split + 1)
        }
        return mine.filter { MARK.containsMatchIn(it) }
            .map { it.replace(MARK, "").replace(LINK, "$1").replace("**", "").replace("`", "").trim() }
            // What GitHub adds by itself names commits and people, not what is new.
            .filter { it.isNotEmpty() && "https://" !in it && " by @" !in it }
    }
}
