package com.liteclass.app

import org.json.JSONArray
import org.json.JSONObject
import java.util.UUID

data class Course(
    val id: String = UUID.randomUUID().toString(),
    val name: String,
    val room: String,
    val dayOfWeek: Int, // 1=Mon, 2=Tue, 3=Wed, 4=Thu, 5=Fri, 6=Sat, 7=Sun
    val startTime: String, // "HH:mm"
    val endTime: String,   // "HH:mm"
    val colorHex: String = "#5B9DFF"
) {
    fun startMinutes(): Int = parseMinutes(startTime)
    fun endMinutes(): Int = parseMinutes(endTime)

    fun dayLabel(): String = when (dayOfWeek) {
        1 -> "週一"
        2 -> "週二"
        3 -> "週三"
        4 -> "週四"
        5 -> "週五"
        6 -> "週六"
        else -> "週日"
    }

    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("room", room)
        put("day", dayOfWeek)
        put("start", startTime)
        put("end", endTime)
        put("color", colorHex)
    }

    companion object {
        val PALETTE = listOf(
            "#F472B6", "#60A5FA", "#34D399", "#A78BFA", "#38BDF8", "#2DD4BF", "#FBBF24"
        )

        fun parseMinutes(hhmm: String): Int {
            val parts = hhmm.trim().split(":")
            if (parts.size != 2) return 0
            val h = parts[0].toIntOrNull() ?: 0
            val m = parts[1].toIntOrNull() ?: 0
            return h * 60 + m
        }

        fun fromJson(obj: JSONObject): Course {
            val day = obj.optInt("day", 1).coerceIn(1, 7)
            return Course(
                id = obj.optString("id").ifBlank { UUID.randomUUID().toString() },
                name = obj.optString("name", "未命名課程").trim(),
                room = obj.optString("room", "").trim(),
                dayOfWeek = day,
                startTime = normalizeTime(obj.optString("start", "09:10")),
                endTime = normalizeTime(obj.optString("end", "11:00")),
                colorHex = obj.optString("color").ifBlank { PALETTE[(day - 1) % PALETTE.size] }
            )
        }

        fun normalizeTime(raw: String): String {
            val cleaned = raw.trim().replace("：", ":").replace(".", ":")
            val parts = cleaned.split(":")
            if (parts.size != 2) return "09:10"
            val h = (parts[0].toIntOrNull() ?: 9).coerceIn(0, 23)
            val m = (parts[1].toIntOrNull() ?: 10).coerceIn(0, 59)
            return "%02d:%02d".format(h, m)
        }

        fun listToJson(list: List<Course>): String {
            val arr = JSONArray()
            list.forEach { arr.put(it.toJson()) }
            return arr.toString(2)
        }

        fun listFromJson(json: String): List<Course> {
            val arr = JSONArray(json)
            val result = mutableListOf<Course>()
            for (i in 0 until arr.length()) {
                result.add(fromJson(arr.getJSONObject(i)))
            }
            return result
        }
    }
}
