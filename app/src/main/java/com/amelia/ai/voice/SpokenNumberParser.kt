package com.amelia.ai.voice

/**
 * Parses spoken numbers in English digits, English words ("seven", "twenty four"),
 * SpeechRecognizer homophones ("for" -> 4 when in tap/overlay mode), and Hindi ("सात", "saat").
 */
object SpokenNumberParser {

    private val exactWordNumbers = mapOf(
        // English 1..60
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
        "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9, "ten" to 10,
        "eleven" to 11, "twelve" to 12, "thirteen" to 13, "fourteen" to 14, "fifteen" to 15,
        "sixteen" to 16, "seventeen" to 17, "eighteen" to 18, "nineteen" to 19, "twenty" to 20,
        "thirty" to 30, "forty" to 40, "fifty" to 50, "sixty" to 60,
        // Ordinals
        "first" to 1, "second" to 2, "third" to 3, "fourth" to 4, "fifth" to 5,
        "sixth" to 6, "seventh" to 7, "eighth" to 8, "ninth" to 9, "tenth" to 10,
        // Hindi Devanagari 1..32
        "एक" to 1, "दो" to 2, "तीन" to 3, "चार" to 4, "पांच" to 5, "पाँच" to 5,
        "छह" to 6, "छ:" to 6, "सात" to 7, "आठ" to 8, "नौ" to 9, "दस" to 10,
        "ग्यारह" to 11, "बारह" to 12, "तेरह" to 13, "चौदह" to 14, "पंद्रह" to 15,
        "सोलह" to 16, "सत्रह" to 17, "अठारह" to 18, "उन्नीस" to 19, "बीस" to 20,
        "इक्कीस" to 21, "बाईस" to 22, "तेईस" to 23, "चौबीस" to 24, "पच्चीस" to 25,
        "छब्बीस" to 26, "सत्ताईस" to 27, "अट्ठाईस" to 28, "उनतीस" to 29, "तीस" to 30,
        "इकतीस" to 31, "बत्तीस" to 32,
        // Romanized Hindi 1..20
        "ek" to 1, "teen" to 3, "chaar" to 4, "char" to 4, "paanch" to 5, "panch" to 5,
        "chhe" to 6, "che" to 6, "saat" to 7, "sat" to 7, "aath" to 8, "ath" to 8,
        "nau" to 9, "das" to 10, "gyarah" to 11, "barah" to 12, "terah" to 13,
        "chaudah" to 14, "pandrah" to 15, "solah" to 16, "satrah" to 17,
        "atharah" to 18, "unnees" to 19, "bees" to 20
    )

    // Only applied when explicitly preceded by "tap/click/number/grid" or when numbers/grid overlay is active
    private val homophoneNumbers = mapOf(
        "won" to 1,
        "to" to 2,
        "too" to 2,
        "tu" to 2,
        "tree" to 3,
        "free" to 3,
        "for" to 4,
        "fore" to 4,
        "sex" to 6,
        "ate" to 8,
        "tin" to 10,
        "do" to 2
    )

    private val tensMap = mapOf(
        "twenty" to 20,
        "thirty" to 30,
        "forty" to 40,
        "fifty" to 50
    )

    private val unitsMap = mapOf(
        "one" to 1, "two" to 2, "three" to 3, "four" to 4, "five" to 5,
        "six" to 6, "seven" to 7, "eight" to 8, "nine" to 9
    )

    /**
     * Parses a spoken number token/phrase into an Int in [minValue..maxValue], or null if not a number.
     */
    fun parseNumber(
        raw: String,
        allowHomophones: Boolean = false,
        minValue: Int = 1,
        maxValue: Int = 60
    ): Int? {
        val cleaned = raw.trim()
            .lowercase()
            .replace(Regex("[.,!?#]"), "")
            .replace("-", " ")
            .replace(Regex("\\s+"), " ")
            .trim()
        if (cleaned.isBlank()) return null

        // Direct integer digits (e.g., "7", "24")
        cleaned.toIntOrNull()?.let { n ->
            return n.takeIf { it in minValue..maxValue }
        }

        // Exact word match ("seven", "सात", "twelve")
        exactWordNumbers[cleaned]?.let { n ->
            return n.takeIf { it in minValue..maxValue }
        }

        if (allowHomophones) {
            homophoneNumbers[cleaned]?.let { n ->
                return n.takeIf { it in minValue..maxValue }
            }
        }

        // Compound English numbers ("twenty one", "thirty four")
        val parts = cleaned.split(" ")
        if (parts.size == 2) {
            val tens = tensMap[parts[0]]
            val unit = unitsMap[parts[1]] ?: if (allowHomophones) homophoneNumbers[parts[1]] else null
            if (tens != null && unit != null && unit in 1..9) {
                val combined = tens + unit
                return combined.takeIf { it in minValue..maxValue }
            }
        }

        return null
    }
}
