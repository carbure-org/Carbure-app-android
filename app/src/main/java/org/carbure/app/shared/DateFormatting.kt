package org.carbure.app.shared

import java.time.LocalDate
import java.time.YearMonth
import java.time.format.DateTimeFormatter
import java.time.format.DateTimeParseException
import java.time.format.FormatStyle
import java.util.Locale

/** Localized month name and year, sentence-cased: "Octobre 2026". */
fun YearMonth.monthName(locale: Locale = Locale.getDefault()): String =
    format(DateTimeFormatter.ofPattern("LLLL yyyy", locale)).capitalizedSentence(locale)

/** The month without its year, as written inside a sentence: "November", "novembre". */
fun YearMonth.monthOnlyName(locale: Locale = Locale.getDefault()): String =
    format(DateTimeFormatter.ofPattern("LLLL", locale))

/** Short axis label, e.g. "O 26". */
fun YearMonth.axisLabel(locale: Locale = Locale.getDefault()): String =
    format(DateTimeFormatter.ofPattern("LLLLL yy", locale)).uppercase(locale)

/** First letter uppercased, the rest lowercased. */
fun String.capitalizedSentence(locale: Locale = Locale.getDefault()): String =
    take(1).uppercase(locale) + drop(1).lowercase(locale)

/** An API `yyyy-MM-dd` date rendered in the medium style, or the raw value when unparsable. */
fun formatApiDate(raw: String, locale: Locale = Locale.getDefault()): String = try {
    LocalDate.parse(raw).format(DateTimeFormatter.ofLocalizedDate(FormatStyle.MEDIUM).withLocale(locale))
} catch (error: DateTimeParseException) {
    raw
}
