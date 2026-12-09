package com.coffeepeek.feature.shelf.domain.usecase

import com.coffeepeek.feature.shelf.domain.model.*

/** Conservative local extraction. Ambiguous weights/types stay blank; a catalogue roaster is matched by its full name. */
fun readBagLabel(text: List<String>, roasters: List<String> = emptyList()): BagLabel {
    val lines = text.map(String::trim).filter(String::isNotEmpty).take(100)
    val joined = lines.joinToString(" ").lowercase()
    val roaster = roasters.filter { normal(it).length >= 4 && normal(it) in normal(joined) }.maxByOrNull { it.length }
        ?: lines.firstOrNull { Regex("""(?i)roasters?|обжарщик""").containsMatchIn(it) && it.length in 4..70 }
    val name = labelName(lines, roaster)
    return BagLabel(name, roaster, labelWeight(joined), labelGrind(joined), labelPurpose(joined))
}

private fun normal(value: String) = value.lowercase().filter(Char::isLetterOrDigit)

private fun labelName(lines: List<String>, roaster: String?): String? {
    val countries = Regex("""(?i)колумби|бразил|эфиоп|кени[яй]|гватемал|коста.?рик|colombia|brazil|ethiopia|kenya|guatemala|costa.?rica""")
    val usable = lines.filter { it.length in 4..100 && it != roaster && it.count(Char::isLetter) >= 4 }
    return usable.firstOrNull { countries.containsMatchIn(it.lowercase()) }
        ?: usable.firstOrNull { Regex("""(?i)^(кофе|coffee|название|name)\s*:""").containsMatchIn(it) }
            ?.substringAfter(':')?.trim()?.takeIf(String::isNotEmpty)
}

private fun labelWeight(text: String): Int? {
    val pattern = Regex("""(?i)(?<![\d.,])([0-9]{1,4}(?:[.,][0-9]{1,3})?)\s*(кг|kg|грамм(?:ов|а)?|grams?|гр|г|g)(?![a-zа-я])""")
    val values = pattern.findAll(text).mapNotNull { match ->
        val amount = match.groupValues[1].replace(',', '.').toDoubleOrNull() ?: return@mapNotNull null
        val grams = amount * if (match.groupValues[2] in listOf("кг", "kg")) 1000 else 1
        grams.toInt().takeIf { it.toDouble() == grams && it in 50..5000 }
    }.distinct().toList()
    return values.singleOrNull()
}

private fun labelGrind(text: String): ShelfGrind? {
    val beans = Regex("""(?i)зерн[оа]|в з[её]рнах|whole\s*beans?""").containsMatchIn(text)
    val ground = Regex("""(?i)молот|ground""").containsMatchIn(text)
    return if (beans == ground) null else if (beans) ShelfGrind.Beans else ShelfGrind.Ground
}

private fun labelPurpose(text: String): ShelfRoastPurpose? {
    val filter = Regex("""(?i)фильтр|filter""").containsMatchIn(text)
    val espresso = Regex("""(?i)эспрессо|espresso""").containsMatchIn(text)
    return if (filter == espresso) null else if (filter) ShelfRoastPurpose.Filter else ShelfRoastPurpose.Espresso
}
