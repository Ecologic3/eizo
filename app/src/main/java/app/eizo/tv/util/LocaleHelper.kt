package app.eizo.tv.util

import android.content.Context
import android.content.res.Configuration
import java.util.Locale

data class LocaleOption(
    val code: String,
    val label: String,
)

object LocaleHelper {
    val UI_LANGUAGES: List<LocaleOption> = listOf(
        LocaleOption("", ""),
        LocaleOption("en", "English"),
        LocaleOption("sk", "Slovenčina"),
    )

    val CONTENT_LANGUAGES: List<LocaleOption> = listOf(
        LocaleOption("", ""),
        LocaleOption("en", "English"),
        LocaleOption("sk", "Slovenčina"),
        LocaleOption("cs", "Čeština"),
        LocaleOption("de", "Deutsch"),
        LocaleOption("es", "Español"),
        LocaleOption("fr", "Français"),
        LocaleOption("it", "Italiano"),
        LocaleOption("pl", "Polski"),
        LocaleOption("pt", "Português"),
        LocaleOption("nl", "Nederlands"),
        LocaleOption("sv", "Svenska"),
        LocaleOption("uk", "Українська"),
        LocaleOption("ja", "日本語"),
        LocaleOption("ko", "한국어"),
    )

    val CONTENT_COUNTRIES: List<LocaleOption> = listOf(
        LocaleOption("", ""),
        LocaleOption("US", "United States"),
        LocaleOption("GB", "United Kingdom"),
        LocaleOption("CA", "Canada"),
        LocaleOption("AU", "Australia"),
        LocaleOption("DE", "Germany"),
        LocaleOption("AT", "Austria"),
        LocaleOption("CH", "Switzerland"),
        LocaleOption("FR", "France"),
        LocaleOption("ES", "Spain"),
        LocaleOption("IT", "Italy"),
        LocaleOption("NL", "Netherlands"),
        LocaleOption("PL", "Poland"),
        LocaleOption("CZ", "Czechia"),
        LocaleOption("SK", "Slovakia"),
        LocaleOption("SE", "Sweden"),
        LocaleOption("UA", "Ukraine"),
        LocaleOption("BR", "Brazil"),
        LocaleOption("JP", "Japan"),
        LocaleOption("KR", "South Korea"),
    )

    fun wrapContext(base: Context, languageTag: String): Context {
        if (languageTag.isBlank()) return base
        val locale = Locale.forLanguageTag(languageTag)
        Locale.setDefault(locale)
        val config = Configuration(base.resources.configuration).apply {
            setLocale(locale)
            setLayoutDirection(locale)
        }
        return base.createConfigurationContext(config)
    }

    fun resolveLanguageCode(preferred: String): String =
        preferred.ifBlank { Locale.getDefault().language.ifBlank { "en" } }

    fun resolveCountryCode(preferred: String): String =
        preferred.ifBlank { Locale.getDefault().country.ifBlank { "US" } }

    fun displayLanguageName(
        langCode: String?,
        rawLabel: String?,
        displayLocale: Locale = Locale.getDefault(),
    ): String {
        if (!rawLabel.isNullOrBlank()) return rawLabel
        if (langCode.isNullOrBlank() || langCode.equals("und", ignoreCase = true)) return ""
        val locale = Locale.forLanguageTag(langCode)
        val name = locale.getDisplayLanguage(displayLocale)
        return name.replaceFirstChar { it.titlecase(displayLocale) }.ifBlank { langCode }
    }
}
