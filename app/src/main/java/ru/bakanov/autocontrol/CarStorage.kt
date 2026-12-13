package ru.bakanov.autocontrol

import android.content.Context
import androidx.core.content.edit
import org.json.JSONArray

class CarStorage(context: Context) {

    private val appContext = context.applicationContext
    private val prefs = appContext.getSharedPreferences(PREFS_NAME, Context.MODE_PRIVATE)

    fun loadCars(): MutableList<Car> {
        val raw = prefs.getString(KEY_CARS, null)
            ?: return mutableListOf(MaintenanceCatalog.seedCar(appContext))

        return try {
            val json = JSONArray(raw)
            val cars = mutableListOf<Car>()
            for (index in 0 until json.length()) {
                cars.add(Car.fromJson(json.getJSONObject(index)))
            }
            cars.ifEmpty { mutableListOf(MaintenanceCatalog.seedCar(appContext)) }
        } catch (exception: Exception) {
            mutableListOf(MaintenanceCatalog.seedCar(appContext))
        }
    }

    fun currentCarId(): String? = prefs.getString(KEY_CURRENT_CAR, null)

    fun save(cars: List<Car>, currentCarId: String) {
        val json = JSONArray()
        cars.forEach { car ->
            json.put(car.toJson())
        }

        prefs.edit {
            putString(KEY_CARS, json.toString())
            putString(KEY_CURRENT_CAR, currentCarId)
        }
    }

    private companion object {
        const val PREFS_NAME = "auto_control_prefs"
        const val KEY_CARS = "cars_json"
        const val KEY_CURRENT_CAR = "current_car_id"
    }
}
