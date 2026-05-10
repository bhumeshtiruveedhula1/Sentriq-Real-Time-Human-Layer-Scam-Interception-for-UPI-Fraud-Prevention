package com.upiscamshield.data.local.converter

import androidx.room.TypeConverter
import com.upiscamshield.domain.model.RiskLevel
import com.upiscamshield.domain.model.ScamCategory
import org.json.JSONArray

class Converters {

    @TypeConverter
    fun riskLevelToString(level: RiskLevel): String = level.name

    @TypeConverter
    fun stringToRiskLevel(value: String): RiskLevel = RiskLevel.valueOf(value)

    @TypeConverter
    fun scamCategoryToString(cat: ScamCategory): String = cat.name

    @TypeConverter
    fun stringToScamCategory(value: String): ScamCategory =
        ScamCategory.valueOf(value)

    @TypeConverter
    fun reasonsToJson(reasons: List<String>): String {
        val arr = JSONArray()
        reasons.forEach { arr.put(it) }
        return arr.toString()
    }

    @TypeConverter
    fun jsonToReasons(json: String): List<String> {
        val arr = JSONArray(json)
        return (0 until arr.length()).map { arr.getString(it) }
    }
}
