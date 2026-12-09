package com.example.util

import com.example.model.ParsedProductDraft
import com.example.model.VoucherCategory
import java.util.UUID

object VoucherImportParser {

    fun parse(
        rawInput: String,
        defaultMarginPercent: Long = 10L,
        defaultLowStockThreshold: Long = 10L
    ): List<ParsedProductDraft> {
        val trimmed = rawInput.trim()
        if (trimmed.isBlank()) return emptyList()

        // 1. Try JSON first if it starts with [ or {
        if (trimmed.startsWith("[") || trimmed.startsWith("{")) {
            val jsonDrafts = tryParseJson(trimmed, defaultMarginPercent, defaultLowStockThreshold)
            if (jsonDrafts.isNotEmpty()) return jsonDrafts
        }

        // 2. If HTML content, extract table rows or readable text lines
        val normalizedText = if (looksLikeHtml(trimmed)) {
            extractLinesFromHtml(trimmed)
        } else {
            trimmed
        }

        val lines = normalizedText
            .lines()
            .map { it.trim() }
            .filter { it.isNotBlank() && !isHeaderOrSeparatorLine(it) }

        val results = mutableListOf<ParsedProductDraft>()
        for (line in lines) {
            val draft = parseSingleLine(line, defaultMarginPercent, defaultLowStockThreshold)
            if (draft != null) {
                results.add(draft)
            }
        }
        return results
    }

    fun detectCategory(text: String): VoucherCategory {
        val lower = text.lowercase()
        if (lower.contains("bulanan") || lower.contains("monthly") || lower.contains("1 bulan") ||
            lower.contains("2 bulan") || lower.contains("3 bulan")
        ) {
            return VoucherCategory.BULANAN
        }
        if (lower.contains("mingguan") || lower.contains("weekly") || lower.contains("1 minggu") ||
            lower.contains("2 minggu")
        ) {
            return VoucherCategory.MINGGUAN
        }
        if (lower.contains("harian") || lower.contains("daily") || lower.contains("24 jam")) {
            return VoucherCategory.HARIAN
        }

        val dayRegex = Regex("""(\d{1,3})\s*(hari|hr|h|day|days|d)\b""")
        val dayMatch = dayRegex.find(lower)
        if (dayMatch != null) {
            val days = dayMatch.groupValues[1].toIntOrNull() ?: 30
            return when {
                days in 1..6 -> VoucherCategory.HARIAN
                days in 7..20 -> VoucherCategory.MINGGUAN
                else -> VoucherCategory.BULANAN
            }
        }

        val monthRegex = Regex("""(\d{1,2})\s*(bulan|bln|b|mo|month|months)\b""")
        if (monthRegex.containsMatchIn(lower)) {
            return VoucherCategory.BULANAN
        }

        val weekRegex = Regex("""(\d{1,2})\s*(minggu|mgg|wk|week|weeks)\b""")
        val weekMatch = weekRegex.find(lower)
        if (weekMatch != null) {
            val weeks = weekMatch.groupValues[1].toIntOrNull() ?: 1
            return if (weeks >= 4) VoucherCategory.BULANAN else VoucherCategory.MINGGUAN
        }

        return VoucherCategory.BULANAN
    }

    fun detectProvider(text: String): String {
        val lower = text.lowercase()
        return when {
            lower.contains("telkomsel") || lower.contains("tsel") || lower.contains("simpati") ||
                lower.contains("as ") || lower.contains("by.u") || lower.contains("byu") -> "Telkomsel"
            lower.contains("indosat") || lower.contains("isat") || lower.contains("im3") ||
                lower.contains("ooredoo") || lower.contains("freedom") -> "Indosat"
            lower.contains("axis") || lower.contains("aigo") || lower.contains("bronet") ||
                lower.contains("owsem") -> "Axis"
            lower.contains("xl") || lower.contains("xtra") || lower.contains("hotrod") -> "XL"
            lower.contains("smartfren") || lower.contains("smart") || lower.contains("sf ") -> "Smartfren"
            lower.contains("tri ") || lower.contains("three") || lower.contains("3 ") ||
                lower.startsWith("3 ") || lower.contains("happy") || lower.contains("aon") -> "Tri"
            else -> "Lainnya"
        }
    }

    private fun tryParseJson(
        jsonRaw: String,
        defaultMarginPercent: Long,
        defaultLowStockThreshold: Long
    ): List<ParsedProductDraft> {
        return try {
            val objects = extractJsonObjects(jsonRaw)
            val list = mutableListOf<ParsedProductDraft>()
            for (item in objects) {
                val name = item.optFirstString("name", "nama", "produk", "product", "title", "voucher")
                if (name.isBlank()) continue
                val cost = item.optFirstLong("costPrice", "cost", "modal", "harga_modal", "harga_beli", "beli", "hpp")
                val sell = item.optFirstLong("sellPrice", "sell", "jual", "harga_jual", "harga", "price")
                val wholesale = item.optFirstLong("wholesalePrice", "grosir", "harga_grosir", "wholesale")
                val minQty = item.optFirstLong("wholesaleMinQty", "min_grosir", "minQty").let { if (it > 0) it else 10L }
                val stock = item.optFirstLong("stock", "stok", "qty", "jumlah").let { if (it >= 0) it else 20L }
                val threshold = item.optFirstLong("lowStockThreshold", "min_stok").let { if (it >= 0) it else defaultLowStockThreshold }
                val sku = item.optFirstString("sku", "kode", "code")
                val rawCat = item.optFirstString("category", "kategori", "masa_aktif")
                val category = if (rawCat.isNotBlank()) detectCategory("$rawCat $name") else detectCategory(name)
                val rawProvider = item.optFirstString("provider", "operator", "brand")
                val provider = if (rawProvider.isNotBlank()) rawProvider else detectProvider(name)

                val finalCost = if (cost > 0L) cost else sell
                val finalSell = when {
                    sell > 0L -> sell
                    finalCost > 0L -> computeDefaultSell(finalCost, defaultMarginPercent)
                    else -> 0L
                }

                list.add(
                    ParsedProductDraft(
                        tempId = UUID.randomUUID().toString(),
                        name = name.take(120),
                        provider = provider.take(40),
                        category = category,
                        sku = sku.take(40),
                        costPrice = finalCost,
                        sellPrice = finalSell,
                        wholesalePrice = wholesale,
                        wholesaleMinQty = minQty,
                        stock = stock,
                        lowStockThreshold = threshold
                    )
                )
            }
            list
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun extractJsonObjects(jsonRaw: String): List<Map<String, String>> {
        // Pure-Kotlin flat JSON object extractor for both Android runtime and pure JVM unit tests
        val objPattern = Regex("""\{([^{}]*)\}""")
        val pairPattern = Regex(""""([^"]+)"\s*:\s*(?:"((?:[^"\\]|\\.)*)"|(-?\d+(?:\.\d+)?|true|false|null))""")
        val result = mutableListOf<Map<String, String>>()
        for (objMatch in objPattern.findAll(jsonRaw)) {
            val body = objMatch.groupValues[1]
            val map = mutableMapOf<String, String>()
            for (pair in pairPattern.findAll(body)) {
                val key = pair.groupValues[1].trim()
                val strVal = pair.groupValues[2]
                val litVal = pair.groupValues[3]
                val value = if (strVal.isNotEmpty() || body.contains("\"$key\"\\s*:\\s*\"\"")) strVal else litVal
                if (value != "null") {
                    map[key] = value
                }
            }
            if (map.isNotEmpty()) result.add(map)
        }
        return result
    }

    private fun parseSingleLine(
        rawLine: String,
        defaultMarginPercent: Long,
        defaultLowStockThreshold: Long
    ): ParsedProductDraft? {
        val cleaned = rawLine
            .replace("*", "")
            .replace("•", "")
            .replace("▪", "")
            .trim()
        if (cleaned.length < 3) return null

        val delimiter = when {
            cleaned.contains("|") -> "|"
            cleaned.contains("\t") -> "\t"
            cleaned.contains(";") -> ";"
            cleaned.count { it == ',' } >= 2 -> ","
            else -> null
        }

        if (delimiter != null) {
            val cols = cleaned.split(delimiter).map { it.trim() }.filter { it.isNotEmpty() }
            if (cols.size >= 2) {
                return parseDelimitedColumns(cols, defaultMarginPercent, defaultLowStockThreshold)
            }
        }

        return parseFreeformLine(cleaned, defaultMarginPercent, defaultLowStockThreshold)
    }

    private fun parseDelimitedColumns(
        cols: List<String>,
        defaultMarginPercent: Long,
        defaultLowStockThreshold: Long
    ): ParsedProductDraft? {
        val textCols = mutableListOf<String>()
        val numericValues = mutableListOf<Long>()

        val trailingPricePattern = Regex("""^(.*?)\s*(?:=|-|:)\s*(?:rp\.?\s*)?([\d.,]+k?)$""", RegexOption.IGNORE_CASE)

        for (col in cols) {
            val price = parseRupiahNumber(col)
            if (price != null && !looksLikeProductTitle(col)) {
                numericValues.add(price)
            } else {
                val trailingMatch = trailingPricePattern.find(col)
                val trailingPrice = trailingMatch?.groupValues?.get(2)?.let { parseRupiahNumber(it) }
                if (trailingMatch != null && trailingPrice != null && trailingPrice >= 500L) {
                    val namePart = trailingMatch.groupValues[1].trim()
                    if (namePart.isNotBlank()) textCols.add(namePart)
                    numericValues.add(trailingPrice)
                } else {
                    textCols.add(col)
                }
            }
        }

        val name = textCols.maxByOrNull { it.length }?.trim() ?: return null
        if (name.length < 2 || numericValues.isEmpty()) return null

        val sku = textCols.firstOrNull { it != name && it.length <= 20 && !it.contains(" ") } ?: ""
        val combinedMeta = textCols.joinToString(" ")

        var cost = numericValues[0]
        var sell = 0L
        var wholesale = 0L
        var stock = 20L

        when (numericValues.size) {
            1 -> {
                sell = computeDefaultSell(cost, defaultMarginPercent)
            }
            2 -> {
                val second = numericValues[1]
                if (second >= 500L) {
                    sell = second
                } else {
                    sell = computeDefaultSell(cost, defaultMarginPercent)
                    stock = second
                }
            }
            3 -> {
                sell = numericValues[1]
                val third = numericValues[2]
                if (third >= 500L && third <= sell) {
                    wholesale = third
                } else {
                    stock = third
                }
            }
            else -> {
                sell = numericValues[1]
                val third = numericValues[2]
                val fourth = numericValues[3]
                if (third >= 500L) {
                    wholesale = third
                    stock = fourth
                } else {
                    stock = third
                }
            }
        }

        if (sell < cost && numericValues.size >= 2 && cost < 500L) {
            cost = numericValues[1]
            sell = computeDefaultSell(cost, defaultMarginPercent)
        }

        return ParsedProductDraft(
            tempId = UUID.randomUUID().toString(),
            name = name.take(120),
            provider = detectProvider(combinedMeta),
            category = detectCategory(combinedMeta),
            sku = sku.take(40),
            costPrice = cost.coerceAtLeast(0L),
            sellPrice = sell.coerceAtLeast(0L),
            wholesalePrice = wholesale.coerceAtLeast(0L),
            wholesaleMinQty = 10L,
            stock = stock.coerceAtLeast(0L),
            lowStockThreshold = defaultLowStockThreshold
        )
    }

    private fun parseFreeformLine(
        line: String,
        defaultMarginPercent: Long,
        defaultLowStockThreshold: Long
    ): ParsedProductDraft? {
        val stockMatch = Regex("""(?i)(?:stok|stock|qty|sisa)\s*[:=]?\s*(\d{1,5})""").find(line)
        val modalMatch = Regex("""(?i)(?:modal|beli|hpp)\s*[:=]?\s*(?:rp\.?\s*)?([\d.,]+k?)""").find(line)
        val jualMatch = Regex("""(?i)(?:jual|harga|ecer)\s*[:=]?\s*(?:rp\.?\s*)?([\d.,]+k?)""").find(line)
        val grosirMatch = Regex("""(?i)(?:grosir|partai)\s*[:=]?\s*(?:rp\.?\s*)?([\d.,]+k?)""").find(line)

        var working = line
        val explicitStock = stockMatch?.groupValues?.get(1)?.toLongOrNull()
        if (stockMatch != null) working = working.replace(stockMatch.value, " ")

        val explicitModal = modalMatch?.groupValues?.get(1)?.let { parseRupiahNumber(it) }
        if (modalMatch != null) working = working.replace(modalMatch.value, " ")

        val explicitJual = jualMatch?.groupValues?.get(1)?.let { parseRupiahNumber(it) }
        if (jualMatch != null) working = working.replace(jualMatch.value, " ")

        val explicitGrosir = grosirMatch?.groupValues?.get(1)?.let { parseRupiahNumber(it) }
        if (grosirMatch != null) working = working.replace(grosirMatch.value, " ")

        val bracketStockMatch = Regex("""[\[(]\s*(\d{1,5})\s*(?:pcs|bh|bj)?\s*[])]""").find(working)
        val bracketStock = bracketStockMatch?.groupValues?.get(1)?.toLongOrNull()
        if (bracketStockMatch != null) working = working.replace(bracketStockMatch.value, " ")

        val priceRegex = Regex("""(?i)(?:rp\.?\s*)(\d[\d.,]*k?)|(?<!\d)(\d{1,3}(?:[.,]\d{3})+|\d{4,7}|\d+(?:[.,]\d+)?k)(?!\s*(?:gb|mb|hari|hr|h|bulan|bln|minggu|mgg|pcs))""")
        val foundPrices = mutableListOf<Long>()
        val firstPriceStart = mutableListOf<Int>()

        for (match in priceRegex.findAll(working)) {
            val token = match.groupValues[1].ifBlank { match.groupValues[2] }
            val parsed = parseRupiahNumber(token)
            if (parsed != null && parsed >= 500L) {
                foundPrices.add(parsed)
                firstPriceStart.add(match.range.first)
            }
        }

        val costPrice: Long
        val sellPrice: Long
        val wholesalePrice: Long = explicitGrosir ?: 0L
        val stock = explicitStock ?: bracketStock ?: 20L

        if (explicitModal != null || explicitJual != null) {
            costPrice = explicitModal ?: explicitJual ?: 0L
            sellPrice = explicitJual ?: computeDefaultSell(costPrice, defaultMarginPercent)
        } else if (foundPrices.isNotEmpty()) {
            costPrice = foundPrices[0]
            sellPrice = if (foundPrices.size >= 2) foundPrices[1] else computeDefaultSell(costPrice, defaultMarginPercent)
        } else {
            return null
        }

        val cutIndex = listOfNotNull(
            firstPriceStart.firstOrNull(),
            working.indexOf('=').takeIf { it > 2 },
            working.indexOf(" - ").takeIf { it > 2 }
        ).minOrNull() ?: working.length

        val rawName = working.substring(0, cutIndex)
            .replace(Regex("""[:=\-|/]+$"""), "")
            .replace(Regex("""\s+"""), " ")
            .trim()

        if (rawName.length < 2) return null

        return ParsedProductDraft(
            tempId = UUID.randomUUID().toString(),
            name = rawName.take(120),
            provider = detectProvider(rawName),
            category = detectCategory(rawName),
            sku = "",
            costPrice = costPrice,
            sellPrice = sellPrice,
            wholesalePrice = wholesalePrice,
            wholesaleMinQty = 10L,
            stock = stock,
            lowStockThreshold = defaultLowStockThreshold
        )
    }

    private fun computeDefaultSell(cost: Long, marginPercent: Long): Long {
        if (cost <= 0L) return 0L
        val raw = cost + (cost * marginPercent) / 100L
        return ((raw + 99L) / 100L) * 100L
    }

    private fun parseRupiahNumber(token: String): Long? {
        val clean = token.trim().lowercase()
            .replace("rp", "")
            .replace("idr", "")
            .replace(" ", "")
        if (clean.isBlank()) return null

        if (clean.endsWith("k") || clean.endsWith("rb")) {
            val numStr = clean.removeSuffix("rb").removeSuffix("k").replace(",", ".")
            val value = numStr.toDoubleOrNull() ?: return null
            return (value * 1000.0).toLong()
        }

        val digitsOnly = clean.replace(".", "").replace(",", "")
        return digitsOnly.toLongOrNull()
    }

    private fun looksLikeProductTitle(col: String): Boolean {
        val lower = col.lowercase()
        return lower.any { it.isLetter() } &&
            !lower.startsWith("rp") &&
            !lower.endsWith("k") &&
            !lower.endsWith("rb") &&
            !lower.endsWith("pcs")
    }

    private fun looksLikeHtml(text: String): Boolean =
        text.contains("<html", ignoreCase = true) ||
            text.contains("<table", ignoreCase = true) ||
            text.contains("<tr", ignoreCase = true) ||
            text.contains("<div", ignoreCase = true) ||
            text.contains("<li", ignoreCase = true)

    private fun extractLinesFromHtml(html: String): String {
        var cleaned = html
            .replace(Regex("(?is)<script.*?>.*?</script>"), " ")
            .replace(Regex("(?is)<style.*?>.*?</style>"), " ")
            .replace(Regex("(?i)</t[dh]>"), " | ")
            .replace(Regex("(?i)</tr>|</p>|</div>|</li>|<br\\s*/?>"), "\n")
            .replace(Regex("<[^>]+>"), " ")
            .replace("&nbsp;", " ")
            .replace("&amp;", "&")
            .replace("&quot;", "\"")
            .replace("&#39;", "'")
        cleaned = cleaned.replace(Regex("[ \\t]+"), " ")
        return cleaned
    }

    private fun isHeaderOrSeparatorLine(line: String): Boolean {
        val lower = line.lowercase()
        val hasHeaderWords = (lower.contains("nama") && (lower.contains("harga") || lower.contains("modal"))) ||
            (lower.contains("produk") && lower.contains("stok"))
        val isDivider = line.all { it == '-' || it == '=' || it == '_' || it == '|' || it == ' ' }
        return hasHeaderWords || isDivider
    }

    private fun Map<String, String>.optFirstString(vararg keys: String): String {
        for (k in keys) {
            val v = this[k]?.trim()
            if (!v.isNullOrEmpty() && !v.equals("null", ignoreCase = true)) return v
        }
        return ""
    }

    private fun Map<String, String>.optFirstLong(vararg keys: String): Long {
        for (k in keys) {
            val raw = this[k] ?: continue
            raw.toDoubleOrNull()?.toLong()?.let { return it }
            parseRupiahNumber(raw)?.let { return it }
        }
        return -1L
    }
}
