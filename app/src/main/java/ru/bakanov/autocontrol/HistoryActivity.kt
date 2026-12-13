package ru.bakanov.autocontrol

import android.os.Bundle
import android.view.Gravity
import android.widget.LinearLayout
import android.widget.TextView
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.isVisible
import ru.bakanov.autocontrol.databinding.ActivityHistoryBinding
import ru.bakanov.autocontrol.databinding.ItemHistoryBinding
import java.text.NumberFormat
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import kotlin.math.roundToInt

class HistoryActivity : AppCompatActivity() {

    private var _binding: ActivityHistoryBinding? = null
    private val binding get() = _binding!!

    private val numberFormat = NumberFormat.getIntegerInstance(Locale.forLanguageTag("ru-RU"))
    private val dateFormat = SimpleDateFormat("dd.MM.yyyy", Locale.forLanguageTag("ru-RU"))

    private var allRecords: List<ServiceRecord> = emptyList()
    private var selectedFilter: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        _binding = ActivityHistoryBinding.inflate(layoutInflater)
        setContentView(binding.root)

        binding.btnBack.setOnClickListener { finish() }

        val storage = CarStorage(this)
        val cars = storage.loadCars()
        val carId = intent.getStringExtra(EXTRA_CAR_ID) ?: storage.currentCarId()
        val car = cars.firstOrNull { it.id == carId } ?: cars.firstOrNull()
        if (car == null) {
            finish()
            return
        }

        bindCar(car)
    }

    private fun bindCar(car: Car) {
        binding.historyCarName.text = car.name
        binding.historyCarDetails.text = getString(
            R.string.garage_car_details,
            car.plate.ifBlank { getString(R.string.car_no_plate) },
            getString(R.string.mileage_value, formatNumber(car.mileage))
        )

        allRecords = car.history.sortedByDescending { it.dateMillis }
        binding.historyCount.text = getString(R.string.records_count, allRecords.size)
        renderFilters()
        renderRecords()
    }

    private fun renderFilters() {
        binding.historyFilterScroll.isVisible = allRecords.isNotEmpty()
        binding.historyFilters.removeAllViews()

        if (allRecords.isEmpty()) return

        addFilterChip(getString(R.string.filter_all), null)
        MaintenanceCatalog.tasks.forEach { task ->
            addFilterChip(getString(task.titleRes), task.key)
        }
    }

    private fun addFilterChip(label: String, key: String?) {
        val selected = selectedFilter == key
        val chip = TextView(this).apply {
            text = label
            textSize = 12f
            gravity = Gravity.CENTER
            setTextColor(
                ContextCompat.getColor(
                    this@HistoryActivity,
                    if (selected) R.color.white else R.color.text_secondary
                )
            )
            setBackgroundResource(
                if (selected) R.drawable.bg_filter_selected
                else R.drawable.bg_filter_unselected
            )
            setPadding(dp(12), dp(6), dp(12), dp(6))
            isClickable = true
            isFocusable = true
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.WRAP_CONTENT,
                LinearLayout.LayoutParams.WRAP_CONTENT
            ).apply {
                marginEnd = dp(8)
            }
            setOnClickListener {
                selectedFilter = key
                renderFilters()
                renderRecords()
            }
        }

        binding.historyFilters.addView(chip)
    }

    private fun renderRecords() {
        val records = if (selectedFilter == null) {
            allRecords
        } else {
            allRecords.filter { it.taskKey == selectedFilter }
        }

        binding.historyEmpty.isVisible = records.isEmpty()
        binding.historyList.isVisible = records.isNotEmpty()
        binding.historyList.removeAllViews()

        if (records.isEmpty()) {
            binding.historyEmptyTitle.text = if (selectedFilter == null) {
                getString(R.string.history_empty_title)
            } else {
                getString(R.string.history_empty_filter_title)
            }
            binding.historyEmptySubtitle.text = if (selectedFilter == null) {
                getString(R.string.history_empty_subtitle)
            } else {
                getString(R.string.history_empty_filter_subtitle)
            }
            return
        }

        records.forEach { record ->
            val item = ItemHistoryBinding.inflate(layoutInflater, binding.historyList, false)
            item.historyTitle.text = record.title.ifBlank { record.taskKey }
            item.historyDetails.text = getString(
                R.string.history_record_details,
                dateFormat.format(Date(record.dateMillis)),
                getString(R.string.mileage_value, formatNumber(record.mileage))
            )
            item.historyIcon.setImageResource(iconFor(record.taskKey))
            binding.historyList.addView(item.root)
        }
    }

    private fun iconFor(taskKey: String): Int = when (taskKey) {
        "oil" -> R.drawable.ic_oil
        "brakes" -> R.drawable.ic_brake
        "filter" -> R.drawable.ic_filter
        "tires" -> R.drawable.ic_tire
        "inspection" -> R.drawable.ic_inspection
        else -> R.drawable.ic_check_circle
    }

    private fun formatNumber(value: Int): String = numberFormat.format(value)

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }

    companion object {
        const val EXTRA_CAR_ID = "extra_car_id"
    }
}
