package com.example.core.i18n

import androidx.compose.material3.LocalTextStyle
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextDecoration
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.TextUnit

/**
 * English for the sentences that the newer cards write in Japanese themselves instead of taking them from
 * [AppStrings]. Whoever does not read Japanese gets these; anything not in [SAID], above all what the
 * family has typed, stays as it is.
 */
object SaidText {
    private class Pattern(val shape: Regex, val english: List<String>)

    private val UNITS = listOf("時間", "分", "日", "件", "人", "円", "ml", "%")
    private val exact = HashMap<String, String>()
    private val patterns = ArrayList<Pattern>()
    private val known = HashMap<String, String?>()

    init {
        SAID.lineSequence().filter { "=>" in it }.forEach { line ->
            val (ja, en) = line.split("=>", limit = 2).map { it.trim().replace("\\n", "\n") }
            if ("{}" !in ja) exact[ja] = en
            else patterns += Pattern(Regex(shapeOf(ja.split("{}")), RegexOption.DOT_MATCHES_ALL), en.split("{}"))
        }
        // The one with the most words of its own knows best.
        patterns.sortByDescending { it.shape.pattern.length }
    }

    /** What stands before a unit is a number; "天守まで40分" is something the family wrote. */
    private fun shapeOf(pieces: List<String>): String = pieces.withIndex().joinToString("", "^", "$") { (i, piece) ->
        val gap = if (i == 0) "" else if (UNITS.any(piece::startsWith)) "([0-9,.]+)" else "(.+?)"
        gap + Regex.escape(piece)
    }

    fun say(text: String, language: AppLanguage): String =
        if (AppLanguage.resolveEffective(language) == AppLanguage.JA || text.none { it in 'ぁ'..'ヶ' || it in '一'..'龠' }) text else english(text) ?: text

    private fun english(text: String, depth: Int = 0): String? {
        val key = text.trim()
        exact[key]?.let { return it }
        if (known.containsKey(key)) return known[key]
        var found: String? = null
        for (p in patterns) {
            val parts = p.shape.matchEntire(key)?.groupValues?.drop(1) ?: continue
            found = buildString {
                p.english.forEachIndexed { i, piece ->
                    append(piece)
                    if (i < parts.size) append(if (depth < 3) english(parts[i], depth + 1) ?: parts[i] else parts[i])
                }
            }
            break
        }
        if (known.size > 400) known.clear()
        known[key] = found
        return found
    }
}

/** [text] in the language of the app, where it is one of the app's own sentences. */
@Composable
fun said(text: String): String = SaidText.say(text, LocalAppStrings.current.language)

/** Material's text, for cards that write their sentences themselves. */
@Composable
fun SaidText(
    text: String,
    modifier: Modifier = Modifier,
    color: Color = Color.Unspecified,
    fontSize: TextUnit = TextUnit.Unspecified,
    fontWeight: FontWeight? = null,
    fontFamily: FontFamily? = null,
    textAlign: TextAlign? = null,
    textDecoration: TextDecoration? = null,
    lineHeight: TextUnit = TextUnit.Unspecified,
    overflow: TextOverflow = TextOverflow.Clip,
    maxLines: Int = Int.MAX_VALUE,
    minLines: Int = 1,
    style: TextStyle = LocalTextStyle.current
) = Text(
    text = said(text), modifier = modifier, color = color, fontSize = fontSize, fontWeight = fontWeight, fontFamily = fontFamily,
    textAlign = textAlign, textDecoration = textDecoration, lineHeight = lineHeight, overflow = overflow, maxLines = maxLines, minLines = minLines, style = style
)
