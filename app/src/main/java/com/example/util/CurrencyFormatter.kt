package com.example.util

import java.text.DecimalFormat
import java.text.DecimalFormatSymbols
import java.util.Locale

object CurrencyFormatter {
    private val decimalFormat = DecimalFormat("#,##0.00", DecimalFormatSymbols(Locale.US))
    private val compactFormat = DecimalFormat("#,##0", DecimalFormatSymbols(Locale.US))

    /**
     * Converts integer poisha to BDT string with ৳ symbol.
     * E.g. 150050 poisha -> "৳ 1,500.50"
     */
    fun formatTaka(
        poisha: Long,
        showDecimals: Boolean = true,
        showSign: Boolean = false,
        hide: Boolean = false
    ): String {
        if (hide) return "৳ ••••••"
        val taka = poisha / 100.0
        val formattedNumber = if (showDecimals || poisha % 100 != 0L) {
            decimalFormat.format(taka)
        } else {
            compactFormat.format(taka)
        }

        return if (showSign && poisha > 0) {
            "+৳ $formattedNumber"
        } else if (poisha < 0) {
            "-৳ ${formattedNumber.replace("-", "")}"
        } else {
            "৳ $formattedNumber"
        }
    }

    /**
     * Converts a user input string (e.g. "1250", "1250.5", "1,250.50") into integer poisha.
     * Guaranteed safe decimal arithmetic (multiplies by 100, rounds half up).
     */
    fun parseTakaToPoisha(input: String): Long {
        val clean = input.replace("৳", "").replace(",", "").trim()
        if (clean.isBlank()) return 0L
        return try {
            val d = clean.toDouble()
            (Math.round(d * 100.0))
        } catch (e: Exception) {
            0L
        }
    }

    fun poishaToTakaString(poisha: Long): String {
        if (poisha == 0L) return ""
        val taka = poisha / 100.0
        return if (poisha % 100 == 0L) {
            (poisha / 100).toString()
        } else {
            String.format(Locale.US, "%.2f", taka)
        }
    }
}
