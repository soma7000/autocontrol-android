package ru.bakanov.autocontrol

import org.json.JSONObject

data class ServiceRecord(
    val id: String,
    val carId: String,
    val taskKey: String,
    val title: String,
    val dateMillis: Long,
    val mileage: Int,
    val cost: Int = 0,
    val note: String = ""
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("carId", carId)
        put("taskKey", taskKey)
        put("title", title)
        put("dateMillis", dateMillis)
        put("mileage", mileage)
        put("cost", cost)
        put("note", note)
    }

    companion object {
        fun fromJson(json: JSONObject): ServiceRecord = ServiceRecord(
            id = json.optString("id"),
            carId = json.optString("carId"),
            taskKey = json.optString("taskKey"),
            title = json.optString("title"),
            dateMillis = json.optLong("dateMillis", 0L),
            mileage = json.optInt("mileage", 0),
            cost = json.optInt("cost", 0),
            note = json.optString("note")
        )
    }
}
