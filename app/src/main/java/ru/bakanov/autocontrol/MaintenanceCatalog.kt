package ru.bakanov.autocontrol

import android.content.Context

object MaintenanceCatalog {
    const val DEFAULT_MILEAGE = 48_250
    const val SEED_CAR_ID = "car-lada-vesta"

    val tasks: List<MaintenanceTask> = listOf(
        MaintenanceTask(
            key = "oil",
            titleRes = R.string.service_oil,
            intervalKm = 10_000,
            defaultLastServiceKm = 38_000
        ),
        MaintenanceTask(
            key = "brakes",
            titleRes = R.string.service_brakes,
            intervalKm = 10_000,
            defaultLastServiceKm = 42_000
        ),
        MaintenanceTask(
            key = "filter",
            titleRes = R.string.service_filter,
            intervalKm = 20_000,
            defaultLastServiceKm = 35_000
        ),
        MaintenanceTask(
            key = "tires",
            titleRes = R.string.service_tires,
            intervalKm = 20_000,
            defaultLastServiceKm = 40_000
        ),
        MaintenanceTask(
            key = "inspection",
            titleRes = R.string.service_inspection,
            intervalKm = 10_000,
            defaultLastServiceKm = 40_000
        )
    )

    fun seedCar(context: Context): Car = Car(
        id = SEED_CAR_ID,
        name = context.getString(R.string.car_name),
        plate = context.getString(R.string.car_plate),
        mileage = DEFAULT_MILEAGE,
        year = 2018,
        vin = context.getString(R.string.seed_vin),
        engine = context.getString(R.string.seed_engine),
        transmission = context.getString(R.string.seed_transmission),
        fuelType = context.getString(R.string.seed_fuel),
        color = context.getString(R.string.seed_color),
        lastServiceKm = tasks
            .associate { it.key to it.defaultLastServiceKm }
            .toMutableMap()
    )

    fun tasksFor(car: Car): List<MaintenanceTask> = tasks.map { task ->
        task.copy(lastServiceKm = car.lastServiceKm[task.key] ?: car.mileage)
    }
}
