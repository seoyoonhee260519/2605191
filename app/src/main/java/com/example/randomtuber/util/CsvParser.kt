package com.example.randomtuber.util

object CsvParser {
    fun parse(csv: String): List<List<String>> {
        val rows = mutableListOf<List<String>>()
        var i = 0
        val n = csv.length
        while (i < n) {
            val (row, next) = parseRow(csv, i)
            if (row.isNotEmpty() || row.singleOrNull()?.isNotEmpty() == true) rows.add(row)
            i = next
        }
        return rows
    }

    private fun parseRow(csv: String, start: Int): Pair<List<String>, Int> {
        val cells = mutableListOf<String>()
        val cell = StringBuilder()
        var i = start
        var inQuotes = false
        val n = csv.length
        while (i < n) {
            val c = csv[i]
            when {
                inQuotes && c == '"' && i + 1 < n && csv[i + 1] == '"' -> {
                    cell.append('"')
                    i += 2
                }

                c == '"' -> {
                    inQuotes = !inQuotes
                    i++
                }

                !inQuotes && c == ',' -> {
                    cells.add(cell.toString())
                    cell.clear()
                    i++
                }

                !inQuotes && (c == '\n' || c == '\r') -> {
                    if (c == '\r' && i + 1 < n && csv[i + 1] == '\n') i++
                    i++
                    cells.add(cell.toString())
                    return cells to i
                }

                else -> {
                    cell.append(c)
                    i++
                }
            }
        }
        cells.add(cell.toString())
        return cells to i
    }
}
