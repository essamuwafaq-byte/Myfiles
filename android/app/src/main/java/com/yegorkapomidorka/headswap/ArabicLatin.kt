package com.yegorkapomidorka.headswap

/**
 * Arabic (and Persian/Kurdish) script -> readable Latin letters for the car's dashboard.
 *
 * The Toyota Levin's HSAE cluster has no Arabic font: a UTF-8 street name like "شارع الجامع" arrives intact but
 * is drawn as symbols. Phone and Android Auto screens are untouched; only CarLife metadata (NAVI_NEXT_TURN_INFO
 * roadName, MEDIA_INFO song/artist/album) goes through here. Text without Arabic letters is returned as is.
 *
 * Simple rule-based transliteration (no dictionary): "ساحة ميسلون" -> "Saha Mislun", "شارع الجامع" -> "Shar al-Jam".
 */
object ArabicLatin {

    private val CONSONANTS = mapOf(
        'ب' to "b", 'ت' to "t", 'ث' to "th", 'ج' to "j", 'ح' to "h", 'خ' to "kh", 'د' to "d", 'ذ' to "dh",
        'ر' to "r", 'ز' to "z", 'س' to "s", 'ش' to "sh", 'ص' to "s", 'ض' to "d", 'ط' to "t", 'ظ' to "z",
        'ع' to "", 'غ' to "gh", 'ف' to "f", 'ق' to "q", 'ك' to "k", 'ل' to "l", 'م' to "m", 'ن' to "n",
        'ه' to "h", 'ة' to "a", 'ء' to "", 'ؤ' to "u", 'ئ' to "i",
        // Persian / Kurdish
        'پ' to "p", 'چ' to "ch", 'ژ' to "zh", 'گ' to "g", 'ڤ' to "v", 'ک' to "k", 'ھ' to "h", 'ڕ' to "r", 'ڵ' to "l",
        'ە' to "a", 'ۆ' to "o", 'ێ' to "e",
    )

    private val VOWELS = setOf("a", "i", "u", "o", "e", "w", "y")

    private val ALEFS = setOf('ا', 'أ', 'إ', 'آ', 'ٱ')
    private val WAW = 'و'
    private val YAS = setOf('ي', 'ی', 'ى')

    /** True if the text has any Arabic-script letter or digit. */
    fun hasArabic(s: String): Boolean = s.any { isArabic(it) }

    private fun isArabic(c: Char): Boolean =
        c in '؀'..'ۿ' || c in 'ݐ'..'ݿ' || c in 'ࢠ'..'ࣿ' ||
            c in 'ﭐ'..'﷿' || c in 'ﹰ'..'﻿'

    fun latinize(s: String): String {
        if (!hasArabic(s)) return s
        // presentation forms (FB50-FEFF) -> base letters
        val norm = java.text.Normalizer.normalize(s, java.text.Normalizer.Form.NFKC)
        val out = StringBuilder()
        var i = 0
        while (i < norm.length) {
            val c = norm[i]
            if (isArabicLetter(c)) {
                var j = i
                while (j < norm.length && (isArabicLetter(norm[j]) || isMark(norm[j]))) j++
                out.append(word(norm.substring(i, j)))
                i = j
                continue
            }
            out.append(
                when (c) {
                    in '٠'..'٩' -> '0' + (c - '٠')
                    in '۰'..'۹' -> '0' + (c - '۰')
                    '،' -> ','
                    '؛' -> ';'
                    '؟' -> '?'
                    'ـ' -> "" // tatweel
                    else -> if (isMark(c)) "" else c
                },
            )
            i++
        }
        return out.toString().replace(Regex(" {2,}"), " ").trim()
    }

    private fun isMark(c: Char) = c in 'ً'..'ٟ' || c == 'ٰ' || c == 'ـ'

    private fun isArabicLetter(c: Char) =
        c in CONSONANTS || c in ALEFS || c == WAW || c in YAS

    private fun word(w0: String): String {
        val w = w0.filter { !isMark(it) || it == 'َ' || it == 'ُ' || it == 'ِ' }
        val parts = ArrayList<String>()
        var start = 0
        var prefix = ""
        if (w.length > 3 && w[0] in ALEFS && w[1] == 'ل') {
            prefix = "al-"
            start = 2
        }
        for (k in start until w.length) {
            val c = w[k]
            val prev = if (k > start) w[k - 1] else null
            val next = w.getOrNull(k + 1)
            val first = k == start
            parts.add(
                when {
                    c == 'َ' -> "a"
                    c == 'ُ' -> "u"
                    c == 'ِ' -> "i"
                    c in ALEFS -> if (c == 'إ') "i" else if (prev in ALEFS) "" else "a"
                    c == WAW -> if (first || prev in ALEFS || next in ALEFS || next == null && prev == null) "w" else "u"
                    c == 'ى' && next == null -> "a"
                    c in YAS -> if (first || prev in ALEFS || next in ALEFS) "y" else "i"
                    else -> CONSONANTS[c] ?: ""
                },
            )
        }
        // Short vowels are not written; a word opening with two consonants ("رمضان" r-m-d-a-n, "بغداد") almost always
        // has a vowel between them: Rmdan -> Ramdan, Bghdad -> Baghdad.
        val units = parts.filter { it.isNotEmpty() }.toMutableList()
        if (units.size >= 3 && units[0] !in VOWELS && units[1] !in VOWELS) units.add(1, "a")
        var body = units.joinToString("").replace(Regex("([aiu])\\1+"), "$1")
        if (body.isEmpty()) return prefix.trimEnd('-')
        body = body.replaceFirstChar { it.uppercaseChar() }
        return if (prefix.isEmpty()) body else prefix + body
    }
}
