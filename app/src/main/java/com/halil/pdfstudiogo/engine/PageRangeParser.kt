package com.halil.pdfstudiogo.engine

object PageRangeParser {

    fun parse(expression: String, totalPages: Int): Result<List<Int>> {
        if (totalPages <= 0) {
            return Result.failure(IllegalArgumentException("Document has no pages."))
        }
        val trimmed = expression.trim()
        if (trimmed.isEmpty()) {
            return Result.success((0 until totalPages).toList())
        }

        val pages = LinkedHashSet<Int>()
        val tokens = trimmed.split(",")
        for (rawToken in tokens) {
            val token = rawToken.trim()
            if (token.isEmpty()) continue
            if (token.contains("-")) {
                val parts = token.split("-")
                if (parts.size != 2) {
                    return Result.failure(IllegalArgumentException("Invalid range \"$token\"."))
                }
                val start = parts[0].trim().toIntOrNull()
                val end = parts[1].trim().toIntOrNull()
                if (start == null || end == null) {
                    return Result.failure(IllegalArgumentException("Invalid numbers in \"$token\"."))
                }
                if (start < 1 || end < 1 || start > totalPages || end > totalPages) {
                    return Result.failure(
                        IllegalArgumentException("Range \"$token\" is outside 1–$totalPages.")
                    )
                }
                if (start <= end) {
                    for (p in start..end) pages.add(p - 1)
                } else {
                    for (p in start downTo end) pages.add(p - 1)
                }
            } else {
                val single = token.toIntOrNull()
                    ?: return Result.failure(IllegalArgumentException("Invalid page number \"$token\"."))
                if (single < 1 || single > totalPages) {
                    return Result.failure(
                        IllegalArgumentException("Page $single is outside 1–$totalPages.")
                    )
                }
                pages.add(single - 1)
            }
        }

        if (pages.isEmpty()) {
            return Result.failure(IllegalArgumentException("No pages selected."))
        }
        return Result.success(pages.toList())
    }
}
