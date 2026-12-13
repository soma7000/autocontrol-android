package ru.bakanov.autocontrol

import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import androidx.appcompat.app.AppCompatActivity
import androidx.core.view.isVisible
import ru.bakanov.autocontrol.databinding.ActivityCarProfileBinding
import java.text.NumberFormat
import java.util.Locale

class CarProfileActivity : AppCompatActivity() {

    private var _binding: ActivityCarProfileBinding? = null
    private val binding get() = _binding!!

    private lateinit var storage: CarStorage
    private val cars = mutableListOf<Car>()
    private lateinit var car: Car
    private var currentCarId: String? = null
    private val numberFormat = NumberFormat.getIntegerInstance(Locale.forLanguageTag("ru-RU"))

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        _binding = ActivityCarProfileBinding.inflate(layoutInflater)
        setContentView(binding.root)

        storage = CarStorage(this)
        cars.addAll(storage.loadCars())
        currentCarId = storage.currentCarId()

        val carId = intent.getStringExtra(EXTRA_CAR_ID) ?: currentCarId
        val foundCar = cars.firstOrNull { it.id == carId }
        if (foundCar == null) {
            finish()
            return
        }
        car = foundCar

        bindProfile()

        binding.btnBack.setOnClickListener { finish() }
        binding.btnSaveProfile.setOnClickListener { saveProfile() }
        binding.btnProfileHistory.setOnClickListener {
            startActivity(
                Intent(this, HistoryActivity::class.java)
                    .putExtra(HistoryActivity.EXTRA_CAR_ID, car.id)
            )
        }
    }

    private fun bindProfile() {
        binding.profileSummaryName.text = car.name
        binding.profileSummaryDetails.text = listOfNotNull(
            car.plate.ifBlank { getString(R.string.car_no_plate) },
            car.year.takeIf { it > 0 }?.let { String.format(Locale.ROOT, "%d", it) },
            car.fuelType.takeIf { it.isNotBlank() }
        ).joinToString(" · ")

        binding.profileMileageValue.text = getString(
            R.string.mileage_value,
            formatNumber(car.mileage)
        )
        binding.profileRecordsValue.text = String.format(Locale.ROOT, "%d", car.history.size)
        binding.profileCurrentBadge.isVisible = car.id == currentCarId

        binding.profileNameInput.setText(car.name)
        binding.profilePlateInput.setText(car.plate)
        binding.profileYearInput.setText(
            car.year.takeIf { it > 0 }?.let { String.format(Locale.ROOT, "%d", it) }.orEmpty()
        )
        binding.profileVinInput.setText(car.vin)
        binding.profileMileageInput.setText(String.format(Locale.ROOT, "%d", car.mileage))
        binding.profileEngineInput.setText(car.engine)
        binding.profileTransmissionInput.setText(car.transmission)
        binding.profileFuelInput.setText(car.fuelType)
        binding.profileColorInput.setText(car.color)
    }

    private fun saveProfile() {
        val name = binding.profileNameInput.text.toString().trim()
        val plate = binding.profilePlateInput.text
            .toString()
            .trim()
            .uppercase(Locale.getDefault())
        val yearText = binding.profileYearInput.text.toString().trim()
        val year = yearText.toIntOrNull()
        val newMileage = binding.profileMileageInput.text
            .toString()
            .trim()
            .toIntOrNull()

        if (name.isEmpty()) {
            binding.profileNameInput.error = getString(R.string.error_car_name)
            return
        }
        if (yearText.isNotEmpty() && (year == null || year !in 1900..2100)) {
            binding.profileYearInput.error = getString(R.string.error_car_year)
            return
        }
        if (newMileage == null || newMileage !in 0..MAX_MILEAGE) {
            binding.profileMileageInput.error = getString(R.string.error_mileage)
            return
        }

        car.name = name
        car.plate = plate.ifBlank { getString(R.string.car_no_plate) }
        car.year = year ?: 0
        car.vin = binding.profileVinInput.text
            .toString()
            .trim()
            .uppercase(Locale.getDefault())
        car.engine = binding.profileEngineInput.text.toString().trim()
        car.transmission = binding.profileTransmissionInput.text.toString().trim()
        car.fuelType = binding.profileFuelInput.text.toString().trim()
        car.color = binding.profileColorInput.text.toString().trim()
        car.mileage = newMileage

        storage.save(cars, currentCarId ?: car.id)
        Toast.makeText(this, R.string.toast_profile_saved, Toast.LENGTH_SHORT).show()
        finish()
    }

    private fun formatNumber(value: Int): String = numberFormat.format(value)

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }

    companion object {
        const val EXTRA_CAR_ID = "extra_car_id"
        private const val MAX_MILEAGE = 999_999
    }
}
