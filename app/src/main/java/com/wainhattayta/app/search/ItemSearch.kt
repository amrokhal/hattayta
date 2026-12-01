package com.wainhattayta.app.search

import com.wainhattayta.app.data.Item

/**
 * Turns "where's my passport?" / "где мой паспорт" / "وين الشاحن؟" into a
 * ranked list of items.
 *
 * Pure Kotlin, fully offline, instant. Filler words are dropped, Arabic text
 * is normalized (أ/إ/آ→ا، ى→ي، ة→ه، no diacritics) on both sides, query words
 * expand through a local synonym dictionary (تلفون/هاتف/موبايل، مفاتيح/مفتاح…),
 * and words are compared by stem so "passports" matches "passport" and
 * "سماعات" matches "سماعة" (a cheap stand-in for stemming).
 *
 * Scoring: name 5, tags 3, place 2, note / lent-to / voice transcript 1.
 * This is real token matching with ranking — never an exact-string check.
 */
object ItemSearch {

    private val splitter = Regex("[^\\p{L}\\p{N}]+")

    private val stopWords = setOf(
        // English
        "where", "wheres", "s", "is", "are", "the", "a", "an", "my", "our", "did", "i",
        "put", "leave", "left", "keep", "kept", "store", "stored", "find", "can", "t", "cant",
        "do", "have", "it", "to", "of", "in", "on", "at", "for", "what", "about",
        // Russian
        "где", "мой", "моя", "моё", "мое", "мои", "лежит", "лежат", "я", "положил", "положила",
        "найти", "не", "могу", "это", "в", "на", "у", "с", "куда",
        // Arabic (normalized forms: أ→ا، ة→ه، so "أين" is "اين" here)
        "وين", "فين", "شنو", "شو", "ايش", "ايه", "اين", "وينه", "وينها", "وينو",
        "في", "على", "من", "الى", "عن", "مع", "بعد", "قبل", "لي", "ليا", "لنا",
        "دي", "ده", "دا", "ذي", "ذى", "هذه", "هذا", "هادا", "هادي",
        "حطيت", "حطيتها", "حط", "حطيتو", "حطيتي", "وضعت", "وضعتها", "خليت", "خليتها",
        "فتش", "فتشلي", "فتشلى", "ابحث", "ابحثلي", "دور", "دوري", "لقي", "لقى", "اجد",
        "حقي", "حاجتي", "حاجاتي", "عندي", "عندنا", "انا", "انت", "انتي",
        "يا", "هو", "هي", "كان", "كانت", "يكون", "فيها", "فيه", "بتاعي", "بتاعتي",
        "ممكن", "تقدر", "تعرف", "شنوها", "شنوه", "وينها",
    )

    /**
     * Local synonym groups, in normalized form (see [ArabicText.normalize]).
     * Broken plurals are listed explicitly: Arabic plurals rarely share a
     * stem (مفتاح/مفاتيح، كتاب/كتب), so suffix rules alone can't find them.
     */
    private val synonymGroups = listOf(
        setOf("هاتف", "تلفون", "موبايل", "جوال", "تليفون"),
        setOf("مفتاح", "مفاتيح"),
        setOf("ملابس", "هدوم", "تياب"),
        setOf("خزانه", "دولاب"),
        setOf("حقيبه", "شنطه"),
        setOf("حذاء", "جزمه", "احذيه"),
        setOf("شاحن", "شواحن"),
        setOf("جواز", "باسبور"),
        setOf("نظاره", "نضاره", "نظارات"),
        setOf("ساعه", "ساعات"),
        setOf("محفظه", "جزدان", "بوك"),
        setOf("سماعه", "سماعات", "ايربودز"),
        setOf("لابتوب", "كمبيوتر", "حاسوب"),
        setOf("كتاب", "كتب"),
        setOf("بطاقه", "كارت", "كرت"),
        setOf("قلم", "اقلام"),
        setOf("عطر", "برفان"),
        setOf("تلفزيون", "تلفاز"),
        setOf("كاميرا", "كاميره"),
        setOf("شاشه", "شاشات"),
        setOf("كيبل", "كابل", "سلك"),
        setOf("بطاريه", "بطاريات"),
        setOf("مروحه", "مراوح"),
        setOf("ريموت"),
    )

    /** All words that mean the same as [word] (itself included). */
    private fun synonymsOf(word: String): Set<String> {
        val group = synonymGroups.firstOrNull { word in it } ?: return setOf(word)
        return group
    }

    fun tokens(text: String): List<String> =
        ArabicText.normalize(text)
            .split(splitter)
            .map { ArabicText.stripPrefixes(it) }
            .filter { it.length > 1 && it !in stopWords }

    /**
     * Ranked matches for [query]. [transcripts] maps an item id to the text of
     * its voice notes (when a transcript exists); those words score like a note.
     */
    fun search(
        query: String,
        items: List<Item>,
        transcripts: Map<Long, List<String>> = emptyMap(),
    ): List<Item> {
        val queryTokens = tokens(query)
        if (queryTokens.isEmpty()) return emptyList()
        val expanded = queryTokens.map { it to synonymsOf(it) }

        return items
            .map { it to score(expanded, it, transcripts[it.id].orEmpty()) }
            .filter { (_, score) -> score > 0 }
            .sortedWith(
                compareByDescending<Pair<Item, Int>> { it.second }
                    .thenByDescending { it.first.updatedAt },
            )
            .map { it.first }
    }

    private fun score(
        query: List<Pair<String, Set<String>>>,
        item: Item,
        transcripts: List<String>,
    ): Int {
        val nameWords = tokens(item.normalizedName.ifBlank { item.name })
        val tagWords = tokens(item.tags)
        val placeWords = tokens(item.place)
        val otherWords = tokens(item.note) + tokens(item.lentTo.orEmpty()) +
            transcripts.flatMap(::tokens)

        return query.sumOf { (_, variants) ->
            when {
                nameWords.any { w -> variants.any { matches(it, w) } } -> 5
                tagWords.any { w -> variants.any { matches(it, w) } } -> 3
                placeWords.any { w -> variants.any { matches(it, w) } } -> 2
                otherWords.any { w -> variants.any { matches(it, w) } } -> 1
                else -> 0
            }
        }
    }

    /**
     * Exact match, or the same stem (3+ letters) with grammatical endings only:
     * key/keys, box/boxes, battery/batteries, ключ/ключи, сумка/сумку, тетрадь/тетради,
     * سماعة/سماعات، شاحن/شاحنات.
     *
     * Anything else after the stem is a different word: car/card, part/party,
     * box/boxer, pen/pencil. (The old rule allowed any 1-2 extra letters, so
     * "car" found the "card" and "box" found the "boxer shorts".)
     */
    internal fun matches(a: String, b: String): Boolean {
        if (a == b) return true
        val common = a.commonPrefixWith(b).length
        if (common < MIN_STEM) return false
        // The shared prefix can swallow the first letter of an ending (мама/мамам,
        // stem "мам" + а/ам), so also try a stem one or two letters shorter.
        for (stem in common downTo maxOf(MIN_STEM, common - 2)) {
            if (isEndingPair(a.substring(stem), b.substring(stem))) return true
        }
        return false
    }

    private const val MIN_STEM = 3

    private val englishEndings = setOf("", "s", "es")

    private val russianEndings = setOf(
        "", "а", "я", "у", "ю", "ы", "и", "е", "о", "ь", "й",
        "ом", "ем", "ой", "ей", "ам", "ям", "ах", "ях", "ов", "ев", "ёв",
        "ами", "ями",
    )

    /** Arabic suffixes: plural/dual/possessive endings (ة is already normalized to ه). */
    private val arabicEndings = setOf(
        "", "ه", "ات", "ين", "ون", "ان", "ا", "و", "ي", "ك", "ها", "هم", "نا", "تان",
    )

    private fun isEndingPair(x: String, y: String): Boolean =
        (x in englishEndings && y in englishEndings) ||
            (x in russianEndings && y in russianEndings) ||
            (x in arabicEndings && y in arabicEndings) ||
            // battery/batteries, box/boxes are covered above
            (x == "y" && y == "ies") || (x == "ies" && y == "y")
}
