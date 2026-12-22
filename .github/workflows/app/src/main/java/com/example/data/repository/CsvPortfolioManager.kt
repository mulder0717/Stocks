package com.example.data.repository

import com.example.data.local.HoldingEntity
import java.io.BufferedReader
import java.io.StringReader

data class CsvImportResult(
    val holdings: List<HoldingEntity>,
    val skippedRows: Int
)

object CsvPortfolioManager {

    private const val HEADER = "market,symbol,name,shares,avg_cost"

    fun exportToCsv(holdings: List<HoldingEntity>): String {
        val sb = StringBuilder()
        // UTF-8 BOM for clean Excel Traditional Chinese compatibility
        sb.append('\uFEFF')
        sb.append(HEADER).append("\r\n")
        for (h in holdings) {
            sb.append(escapeCsv(h.market.uppercase()))
                .append(',')
                .append(escapeCsv(h.symbol.uppercase()))
                .append(',')
                .append(escapeCsv(h.name))
                .append(',')
                .append(formatNumberForCsv(h.shares))
                .append(',')
                .append(formatNumberForCsv(h.avgCost))
                .append("\r\n")
        }
        return sb.toString()
    }

    fun parseCsv(content: String): CsvImportResult {
        val cleanContent = content.removePrefix("\uFEFF")
        val reader = BufferedReader(StringReader(cleanContent))
        val parsed = mutableListOf<HoldingEntity>()
        var skipped = 0
        var isFirstNonEmpty = true
        val now = System.currentTimeMillis()

        reader.forEachLine { rawLine ->
            val line = rawLine.trim()
            if (line.isEmpty()) return@forEachLine

            val fields = parseCsvLine(line)
            if (isFirstNonEmpty) {
                isFirstNonEmpty = false
                if (fields.firstOrNull()?.equals("market", ignoreCase = true) == true) {
                    return@forEachLine
                }
            }

            if (fields.size < 5) {
                skipped++
                return@forEachLine
            }

            val market = fields[0].trim().uppercase()
            val symbol = fields[1].trim().uppercase()
            val name = fields[2].trim()
            val shares = fields[3].trim().replace(",", "").toDoubleOrNull()
            val avgCost = fields[4].trim().replace(",", "").toDoubleOrNull()

            if ((market != "TW" && market != "US") ||
                symbol.isBlank() ||
                shares == null || shares <= 0.0 ||
                avgCost == null || avgCost <= 0.0
            ) {
                skipped++
                return@forEachLine
            }

            parsed += HoldingEntity(
                symbol = symbol,
                name = name.ifBlank { symbol },
                market = market,
                shares = shares,
                avgCost = avgCost,
                createdAt = now,
                updatedAt = now
            )
        }

        return CsvImportResult(holdings = parsed, skippedRows = skipped)
    }

    private fun escapeCsv(value: String): String {
        val needsQuote = value.any { it == ',' || it == '"' || it == '\n' || it == '\r' }
        return if (needsQuote) {
            "\"${value.replace("\"", "\"\"")}\""
        } else {
            value
        }
    }

    private fun formatNumberForCsv(value: Double): String {
        return if (value % 1.0 == 0.0) {
            value.toLong().toString()
        } else {
            value.toBigDecimal().stripTrailingZeros().toPlainString()
        }
    }

    private fun parseCsvLine(line: String): List<String> {
        val result = mutableListOf<String>()
        val current = StringBuilder()
        var inQuotes = false
        var i = 0
        while (i < line.length) {
            val ch = line[i]
            if (inQuotes) {
                if (ch == '"') {
                    if (i + 1 < line.length && line[i + 1] == '"') {
                        current.append('"')
                        i++
                    } else {
                        inQuotes = false
                    }
                } else {
                    current.append(ch)
                }
            } else {
                when (ch) {
                    '"' -> inQuotes = true
                    ',' -> {
                        result += current.toString()
                        current.clear()
                    }
                    else -> current.append(ch)
                }
            }
            i++
        }
        result += current.toString()
        return result
    }
}
