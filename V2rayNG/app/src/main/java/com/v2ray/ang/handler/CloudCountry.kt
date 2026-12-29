package com.v2ray.ang.handler

import java.util.Locale

data class CloudCountry(
    val code: String,
    val name: String,
)

object CloudCountryClassifier {
    private val countryCodeRegex = Regex("""(?:^|[^A-Za-z])([A-Za-z]{2})(?:$|[^A-Za-z])""")

    fun matchesCountry(nodeName: String, countryCode: String): Boolean =
        codeFromNodeName(nodeName) == countryCode

    fun codeFromNodeName(name: String): String? {
        val flagCode = flagCode(name)
        if (flagCode != null) return flagCode

        val normalized = name.lowercase(Locale.ROOT)
        val countries = Locale.getISOCountries()
        countries.forEach { code ->
            val country = Locale("", code)
            val aliases = listOf(
                country.getDisplayCountry(Locale.ENGLISH),
                country.getDisplayCountry(Locale.SIMPLIFIED_CHINESE),
                country.getDisplayCountry(Locale.TRADITIONAL_CHINESE),
            )
            if (aliases.any { alias ->
                    alias.isNotBlank() && normalized.contains(alias.lowercase(Locale.ROOT))
                }
            ) {
                return code
            }
        }

        return countryCodeRegex.findAll(name)
            .map { it.groupValues[1].uppercase(Locale.ROOT) }
            .firstOrNull { it in countries }
    }

    fun countriesFromNodeNames(names: Iterable<String>, locale: Locale): List<CloudCountry> =
        names.mapNotNull(::codeFromNodeName)
            .distinct()
            .map { code ->
                CloudCountry(
                    code = code,
                    name = Locale("", code).getDisplayCountry(locale).ifBlank { code },
                )
            }
            .sortedBy { it.name.lowercase(locale) }

    private fun flagCode(value: String): String? {
        val regionalIndicators = mutableListOf<Int>()
        var index = 0
        while (index < value.length) {
            val codePoint = Character.codePointAt(value, index)
            if (codePoint in REGIONAL_INDICATOR_FIRST..REGIONAL_INDICATOR_LAST) {
                regionalIndicators += codePoint
            }
            index += Character.charCount(codePoint)
        }
        if (regionalIndicators.size < 2) return null

        val code = buildString {
            append(('A'.code + regionalIndicators[0] - REGIONAL_INDICATOR_FIRST).toChar())
            append(('A'.code + regionalIndicators[1] - REGIONAL_INDICATOR_FIRST).toChar())
        }
        return code.takeIf { it in Locale.getISOCountries() }
    }

    private const val REGIONAL_INDICATOR_FIRST = 0x1F1E6
    private const val REGIONAL_INDICATOR_LAST = 0x1F1FF
}
