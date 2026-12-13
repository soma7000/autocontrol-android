package ru.bakanov.autocontrol

import androidx.annotation.StringRes

enum class MaintenanceStatus {
    OVERDUE,
    SOON,
    OK
}

data class MaintenanceTask(
    val key: String,
    @param:StringRes val titleRes: Int,
    val intervalKm: Int,
    val defaultLastServiceKm: Int,
    var lastServiceKm: Int = defaultLastServiceKm
) {
    fun dueInKm(currentMileage: Int): Int = lastServiceKm + intervalKm - currentMileage

    fun status(currentMileage: Int): MaintenanceStatus {
        val due = dueInKm(currentMileage)
        return when {
            due < 0 -> MaintenanceStatus.OVERDUE
            due <= SOON_THRESHOLD_KM -> MaintenanceStatus.SOON
            else -> MaintenanceStatus.OK
        }
    }

    companion object {
        const val SOON_THRESHOLD_KM = 4_000
    }
}
