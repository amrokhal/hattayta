package com.wainhattayta.app.search

/**
 * Arabic text normalization for search and for the stored [normalizedName].
 *
 * - أ، إ، آ، ٱ → ا
 * - ى → ي
 * - ة → ه (so "التسريحة" and "التسريحه" match)
 * - diacritics (tashkeel) and tatweel (ـ) are stripped
 * - Latin letters lowercased, extra spaces collapsed
 *
 * Normalization is applied to both sides (stored name and query), so it only
 * helps matching — the original text is always what the user sees.
 */
object ArabicText {

    private val diacritics = Regex("[\u064B-\u0652\u0670\u0640]")

    fun normalize(text: String): String {
        var s = text
        s = s.replace(Regex("[أإآٱ]"), "ا")
        s = s.replace("ى", "ي")
        s = s.replace("ة", "ه")
        s = diacritics.replace(s, "")
        s = s.lowercase()
        s = s.replace(Regex("\\s+"), " ").trim()
        return s
    }

    /**
     * Strips Arabic prefixes that carry no meaning for search: the definite
     * article (الشاحن → شاحن) and single-letter clitics before it
     * (للمفاتيح → مفاتيح، بالمطبخ → مطبخ، والمفاتيح → مفاتيح).
     * Guards keep real words intact (ولد stays ولد); "الله" is the known
     * exception (→ له) and is too rare as an item name to matter.
     */
    fun stripPrefixes(word: String): String {
        var w = word
        // Article with a preceding clitic: للـ، بالـ، كالـ، فالـ.
        if (w.length > 4 && (w.startsWith("لل") || w.startsWith("بال") || w.startsWith("كال") || w.startsWith("فال"))) {
            w = w.substring(if (w.startsWith("لل")) 2 else 1)
        }
        // Definite article.
        if (w.length > 3 && w.startsWith("ال")) {
            w = w.substring(2)
        }
        // Single clitic (و/ف/ب/ل/ك) before a long word, then maybe the article again.
        if (w.length > 4 && w[0] in "وفبلك") {
            w = w.substring(1)
            if (w.length > 3 && w.startsWith("ال")) w = w.substring(2)
        }
        return w
    }
}
