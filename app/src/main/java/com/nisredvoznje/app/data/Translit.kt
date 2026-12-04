package com.nisredvoznje.app.data

/** Serbian Cyrillic → Latin (НИШКА БАЊА → NIŠKA BANJA, Љубице → Ljubice). */
object Translit {
    private val map = mapOf(
        'а' to "a", 'б' to "b", 'в' to "v", 'г' to "g", 'д' to "d", 'ђ' to "đ",
        'е' to "e", 'ж' to "ž", 'з' to "z", 'и' to "i", 'ј' to "j", 'к' to "k",
        'л' to "l", 'љ' to "lj", 'м' to "m", 'н' to "n", 'њ' to "nj", 'о' to "o",
        'п' to "p", 'р' to "r", 'с' to "s", 'т' to "t", 'ћ' to "ć", 'у' to "u",
        'ф' to "f", 'х' to "h", 'ц' to "c", 'ч' to "č", 'џ' to "dž", 'ш' to "š",
    )

    fun toLatin(text: String): String {
        val sb = StringBuilder(text.length + 8)
        for (i in text.indices) {
            val ch = text[i]
            val lower = ch.lowercaseChar()
            val latin = map[lower]
            when {
                latin == null -> sb.append(ch)
                ch == lower -> sb.append(latin)
                latin.length == 1 -> sb.append(latin.uppercase())
                else -> {
                    // ЊЕГОШЕВА → NJEGOŠEVA, but Његошева → Njegoševa
                    val nextUpper = i + 1 < text.length && text[i + 1].isUpperCase()
                    val prevUpper = i > 0 && text[i - 1].isUpperCase()
                    sb.append(if (nextUpper || prevUpper) latin.uppercase() else latin.replaceFirstChar { it.uppercaseChar() })
                }
            }
        }
        return sb.toString()
    }

    private val toCyr = map.entries.associate { (c, l) -> l to c }

    /** Serbian Latin → Cyrillic (Kalča → Калча), so typed Latin finds OpenStreetMap names, which are in Cyrillic. */
    fun toCyrillic(text: String): String {
        val sb = StringBuilder(text.length)
        var i = 0
        while (i < text.length) {
            val two = if (i + 1 < text.length) text.substring(i, i + 2) else null
            val hit = two?.let { toCyr[it.lowercase()] }?.let { it to 2 }
                ?: toCyr[text[i].lowercase()]?.let { it to 1 }
            if (hit == null) {
                sb.append(text[i]); i++
            } else {
                sb.append(if (text[i].isUpperCase()) hit.first.uppercaseChar() else hit.first)
                i += hit.second
            }
        }
        return sb.toString()
    }
}
