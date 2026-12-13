package ru.bakanov.autocontrol

import org.json.JSONArray
import org.json.JSONObject

data class Car(
    val id: String,
    var name: String,
    var plate: String,
    var mileage: Int,
    var year: Int = 0,
    var vin: String = "",
    var engine: String = "",
    var transmission: String = "",
    var fuelType: String = "",
    var color: String = "",
    var reminderEnabled: Boolean = false,
    var reminderThresholdKm: Int = 1_000,
    var lastReminderAt: Long = 0L,
    var history: MutableList<ServiceRecord> = mutableListOf(),
    val lastServiceKm: MutableMap<String, Int> = mutableMapOf()
) {
    fun toJson(): JSONObject = JSONObject().apply {
        put("id", id)
        put("name", name)
        put("plate", plate)
        put("mileage", mileage)
        put("year", year)
        put("vin", vin)
        put("engine", engine)
        put("transmission", transmission)
        put("fuelType", fuelType)
        put("color", color)
        put("reminderEnabled", reminderEnabled)
        put("reminderThresholdKm", reminderThresholdKm)
        put("lastReminderAt", lastReminderAt)

        val service = JSONObject()
        lastServiceKm.forEach { (taskKey, km) ->
            service.put(taskKey, km)
        }
        put("service", service)

        val historyJson = JSONArray()
        history.forEach { record ->
            historyJson.put(record.toJson())
        }
        put("history", historyJson)
    }

    companion object {
        fun fromJson(json: JSONObject): Car {
            val serviceJson = json.optJSONObject("service") ?: JSONObject()
            val service = mutableMapOf<String, Int>()
            val serviceKeys = serviceJson.keys()
            while (serviceKeys.hasNext()) {
                val key = serviceKeys.next()
                service[key] = serviceJson.optInt(key)
            }

            val historyJson = json.optJSONArray("history") ?: JSONArray()
            val history = mutableListOf<ServiceRecord>()
            for (index in 0 until historyJson.length()) {
                history.add(ServiceRecord.fromJson(historyJson.getJSONObject(index)))
            }

            return Car(
                id = json.getString("id"),
                name = json.getString("name"),
                plate = json.optString("plate"),
                mileage = json.getInt("mileage"),
                year = json.optInt("year", 0),
                vin = json.optString("vin"),
                engine = json.optString("engine"),
                transmission = json.optString("transmission"),
                fuelType = json.optString("fuelType"),
                color = json.optString("color"),
                reminderEnabled = json.optBoolean("reminderEnabled", false),
                reminderThresholdKm = json.optInt("reminderThresholdKm", 1_000),
                lastReminderAt = json.optLong("lastReminderAt", 0L),
                history = history,
                lastServiceKm = service
            )
        }
    }
}
