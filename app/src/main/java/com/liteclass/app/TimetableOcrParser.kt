package com.liteclass.app

import com.google.mlkit.vision.text.Text

object TimetableOcrParser {

    private val TIME_REGEX = Regex("(\\d{1,2})[:：.](\\d{2})")
    private val ROOM_REGEX = Regex("\\b\\d{1,3}-\\d{3,4}(?:-\\d+)?\\b")
    private val DAY_HEADERS = mapOf(
        "一" to 1, "MON" to 1, "週一" to 1, "星期一" to 1,
        "二" to 2, "TUE" to 2, "週二" to 2, "星期二" to 2,
        "三" to 3, "WED" to 3, "週三" to 3, "星期三" to 3,
        "四" to 4, "THU" to 4, "週四" to 4, "星期四" to 4,
        "五" to 5, "FRI" to 5, "週五" to 5, "星期五" to 5,
        "六" to 6, "SAT" to 6, "週六" to 6, "星期六" to 6,
        "日" to 7, "SUN" to 7, "週日" to 7, "星期日" to 7
    )

    fun parse(visionText: Text): List<Course> {
        val headerCols = mutableListOf<Pair<Int, Float>>()
        val contentBlocks = mutableListOf<Text.TextBlock>()

        for (block in visionText.textBlocks) {
            val box = block.boundingBox ?: continue
            val text = block.text.trim().uppercase()
            val matchedDay = DAY_HEADERS.entries.firstOrNull { (k, _) ->
                text == k || (text.length <= 4 && text.contains(k))
            }?.value

            if (matchedDay != null && text.length <= 6 && !TIME_REGEX.containsMatchIn(text)) {
                val existing = headerCols.indexOfFirst { it.first == matchedDay }
                if (existing == -1) {
                    headerCols.add(matchedDay to box.exactCenterX())
                }
            } else {
                contentBlocks.add(block)
            }
        }

        val parsed = mutableListOf<Course>()
        for (block in contentBlocks) {
            val box = block.boundingBox ?: continue
            val lines = block.lines.map { it.text.trim() }.filter { it.isNotBlank() }
            if (lines.isEmpty()) continue

            val joined = lines.joinToString(" ")
            val timeMatch = TIME_REGEX.find(joined) ?: continue
            val startRaw = timeMatch.value
            val startNorm = Course.normalizeTime(startRaw)
            val startMin = Course.parseMinutes(startNorm)
            val endMin = (startMin + 110).coerceAtMost(23 * 60 + 50)
            val endNorm = "%02d:%02d".format(endMin / 60, endMin % 60)

            val room = ROOM_REGEX.find(joined)?.value.orEmpty()

            val nameLine = lines.firstOrNull { line ->
                !TIME_REGEX.containsMatchIn(line) &&
                    !ROOM_REGEX.containsMatchIn(line) &&
                    line.any { it.isLetter() || it.code in 0x4E00..0x9FFF } &&
                    line.length >= 2
            } ?: continue

            val cleanName = nameLine
                .replace("...", "")
                .replace("…", "")
                .trim()

            val day = if (headerCols.isNotEmpty()) {
                headerCols.minByOrNull { kotlin.math.abs(it.second - box.exactCenterX()) }?.first ?: 1
            } else {
                1
            }

            parsed.add(
                Course(
                    name = cleanName,
                    room = room,
                    dayOfWeek = day,
                    startTime = startNorm,
                    endTime = endNorm,
                    colorHex = Course.PALETTE[(day - 1) % Course.PALETTE.size]
                )
            )
        }
        return parsed.sortedWith(compareBy({ it.dayOfWeek }, { it.startMinutes() }))
    }
}
