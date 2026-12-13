package ru.bakanov.autocontrol

import android.Manifest
import android.content.Intent
import android.content.pm.PackageManager
import android.content.res.ColorStateList
import android.graphics.Color
import android.graphics.drawable.ColorDrawable
import android.os.Build
import android.os.Bundle
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.view.inputmethod.EditorInfo
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.TextView
import android.widget.Toast
import androidx.activity.result.contract.ActivityResultContracts
import androidx.appcompat.app.AppCompatDialog
import androidx.appcompat.app.AppCompatActivity
import androidx.core.content.ContextCompat
import androidx.core.view.WindowCompat
import androidx.core.view.isVisible
import androidx.core.widget.ImageViewCompat
import ru.bakanov.autocontrol.databinding.ActivityMainBinding
import ru.bakanov.autocontrol.databinding.DialogAddCarBinding
import ru.bakanov.autocontrol.databinding.DialogGarageBinding
import ru.bakanov.autocontrol.databinding.DialogMileageBinding
import ru.bakanov.autocontrol.databinding.DialogReminderBinding
import ru.bakanov.autocontrol.databinding.ItemGarageCarBinding
import java.text.NumberFormat
import java.util.Locale
import java.util.UUID
import kotlin.math.roundToInt

class MainActivity : AppCompatActivity() {

    private var _binding: ActivityMainBinding? = null
    private val binding get() = _binding!!

    private lateinit var storage: CarStorage
    private val cars = mutableListOf<Car>()
    private lateinit var currentCar: Car
    private var mileage = MaintenanceCatalog.DEFAULT_MILEAGE
    private val tasks = mutableListOf<MaintenanceTask>()
    private val numberFormat = NumberFormat.getIntegerInstance(Locale.forLanguageTag("ru-RU"))
    private var firstResume = true

    private val notificationPermissionLauncher = registerForActivityResult(
        ActivityResultContracts.RequestPermission()
    ) { granted ->
        updateReminderCard()
        if (granted) {
            checkReminderAndNotify()
        } else {
            Toast.makeText(
                this,
                R.string.toast_notifications_denied,
                Toast.LENGTH_SHORT
            ).show()
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        _binding = ActivityMainBinding.inflate(layoutInflater)
        setContentView(binding.root)

        configureSystemBars()
        storage = CarStorage(this)

        loadState()
        bindListeners()
        updateUi()
        checkReminderAndNotify()
    }

    override fun onResume() {
        super.onResume()
        if (firstResume) {
            firstResume = false
            return
        }

        loadState()
        bindTaskListeners()
        updateUi()
        checkReminderAndNotify()
    }

    private fun configureSystemBars() {
        @Suppress("DEPRECATION")
        window.statusBarColor = ContextCompat.getColor(this, R.color.background)

        @Suppress("DEPRECATION")
        window.navigationBarColor = ContextCompat.getColor(this, R.color.background)

        val controller = WindowCompat.getInsetsController(window, window.decorView)
        controller.isAppearanceLightStatusBars = true
        controller.isAppearanceLightNavigationBars = true
    }

    private fun loadState() {
        cars.clear()
        cars.addAll(storage.loadCars())

        val savedCarId = storage.currentCarId()
        currentCar = cars.firstOrNull { it.id == savedCarId } ?: cars.first()

        mileage = currentCar.mileage
        tasks.clear()
        tasks.addAll(MaintenanceCatalog.tasksFor(currentCar))
    }

    private fun bindListeners() {
        binding.btnAuthor.setOnClickListener {
            startActivity(Intent(this, AuthorActivity::class.java))
        }

        binding.btnHistory.setOnClickListener {
            startActivity(Intent(this, HistoryActivity::class.java))
        }

        binding.btnUpdateMileage.setOnClickListener {
            showMileageDialog()
        }

        binding.btnReset.setOnClickListener {
            resetState()
        }

        binding.btnGarage.setOnClickListener {
            showGarageDialog()
        }

        binding.reminderCard.setOnClickListener {
            showReminderDialog()
        }

        bindTaskListeners()
    }

    private fun bindTaskListeners() {
        tasks.forEach { task ->
            viewsFor(task.key).row.setOnClickListener {
                completeTask(task)
            }
        }
    }

    private fun updateUi() {
        updateCarSummary()
        updateTaskRows()
        updateAlert()
        updateCounter()
        updateReminderCard()
    }

    private fun updateReminderCard() {
        val enabled = currentCar.reminderEnabled
        val permissionGranted = ReminderNotifier.hasNotificationPermission(this)

        binding.reminderSubtitle.text = when {
            !enabled -> getString(R.string.reminder_disabled)
            !permissionGranted -> getString(R.string.reminder_enabled_no_permission)
            else -> getString(
                R.string.reminder_enabled,
                formatNumber(currentCar.reminderThresholdKm)
            )
        }

        binding.reminderIcon.setBackgroundResource(
            if (enabled) R.drawable.bg_icon_soft else R.drawable.bg_icon_neutral
        )
        ImageViewCompat.setImageTintList(
            binding.reminderIcon,
            ColorStateList.valueOf(
                ContextCompat.getColor(
                    this,
                    if (enabled) R.color.blue_500 else R.color.text_secondary
                )
            )
        )
    }

    private fun updateCarSummary() {
        binding.carName.text = currentCar.name
        binding.carPlate.text = currentCar.plate.ifBlank {
            getString(R.string.car_no_plate)
        }

        val health = calculateHealth()
        binding.healthRing.setHealth(
            health,
            ContextCompat.getColor(this, R.color.blue_light)
        )

        binding.mileageValue.text = getString(
            R.string.mileage_value,
            formatNumber(mileage)
        )

        val nearestDue = tasks.minOfOrNull { it.dueInKm(mileage) } ?: 0
        binding.nextServiceValue.text = when {
            nearestDue < 0 ->
                getString(R.string.next_service_overdue, formatNumber(-nearestDue))

            nearestDue == 0 -> getString(R.string.next_service_today)
            else -> getString(R.string.next_service_value, formatNumber(nearestDue))
        }
    }

    private fun updateTaskRows() {
        tasks.forEach { task ->
            val views = viewsFor(task.key)
            val due = task.dueInKm(mileage)
            val status = task.status(mileage)

            views.due.text = when {
                status == MaintenanceStatus.OVERDUE ->
                    getString(R.string.due_overdue, formatNumber(-due))

                status == MaintenanceStatus.SOON && due == 0 ->
                    getString(R.string.due_today)

                status == MaintenanceStatus.SOON ->
                    getString(R.string.due_soon, formatNumber(due))

                else -> getString(R.string.due_ok, formatNumber(due))
            }

            views.status.setText(
                when (status) {
                    MaintenanceStatus.OVERDUE -> R.string.status_overdue
                    MaintenanceStatus.SOON -> R.string.status_soon
                    MaintenanceStatus.OK -> R.string.status_ok
                }
            )

            val (chipBackground, chipColor, iconBackground, iconColor) = when (status) {
                MaintenanceStatus.OVERDUE -> StatusPalette(
                    R.drawable.bg_chip_overdue,
                    R.color.white,
                    R.drawable.bg_icon_dark,
                    R.color.white
                )

                MaintenanceStatus.SOON -> StatusPalette(
                    R.drawable.bg_chip_soon,
                    R.color.blue_600,
                    R.drawable.bg_icon_soft,
                    R.color.blue_500
                )

                MaintenanceStatus.OK -> StatusPalette(
                    R.drawable.bg_chip_ok,
                    R.color.text_secondary,
                    R.drawable.bg_icon_neutral,
                    R.color.text_secondary
                )
            }

            views.status.setBackgroundResource(chipBackground)
            views.status.setTextColor(ContextCompat.getColor(this, chipColor))
            views.icon.setBackgroundResource(iconBackground)
            ImageViewCompat.setImageTintList(
                views.icon,
                ColorStateList.valueOf(ContextCompat.getColor(this, iconColor))
            )
        }
    }

    private fun updateAlert() {
        val overdue = tasks
            .filter { it.status(mileage) == MaintenanceStatus.OVERDUE }
            .minByOrNull { it.dueInKm(mileage) }

        val soon = tasks
            .filter { it.status(mileage) == MaintenanceStatus.SOON }
            .minByOrNull { it.dueInKm(mileage) }

        val focusTask = overdue ?: soon
        binding.alertCard.isVisible = focusTask != null
        binding.successCard.isVisible = focusTask == null

        if (focusTask == null) {
            binding.alertAction.setOnClickListener(null)
            return
        }

        val due = focusTask.dueInKm(mileage)
        val taskTitle = getString(focusTask.titleRes)
        val isOverdue = overdue != null
        val accentColor = ContextCompat.getColor(
            this,
            if (isOverdue) R.color.navy_700 else R.color.blue_500
        )
        val titleColor = ContextCompat.getColor(
            this,
            if (isOverdue) R.color.text_primary else R.color.blue_600
        )

        binding.alertCard.setBackgroundResource(
            if (isOverdue) R.drawable.bg_alert else R.drawable.bg_alert_warning
        )
        binding.alertTitle.setTextColor(titleColor)
        binding.alertSubtitle.setTextColor(
            ContextCompat.getColor(this, R.color.text_secondary)
        )
        binding.alertIcon.setBackgroundResource(R.drawable.bg_icon_soft)
        ImageViewCompat.setImageTintList(
            binding.alertIcon,
            ColorStateList.valueOf(accentColor)
        )
        binding.alertAction.setBackgroundResource(
            if (isOverdue) R.drawable.bg_button_dark else R.drawable.bg_button_primary
        )

        if (isOverdue) {
            binding.alertTitle.text =
                getString(R.string.alert_title_overdue, taskTitle)
            binding.alertSubtitle.text =
                getString(R.string.alert_subtitle_overdue, formatNumber(-due))
        } else {
            binding.alertTitle.text = getString(R.string.alert_title_soon)
            binding.alertSubtitle.text = if (due == 0) {
                getString(R.string.alert_subtitle_today, taskTitle)
            } else {
                getString(R.string.alert_subtitle_soon, taskTitle, formatNumber(due))
            }
        }

        binding.alertAction.setOnClickListener {
            completeTask(focusTask)
        }
    }

    private fun updateCounter() {
        val attentionCount = tasks.count { it.status(mileage) != MaintenanceStatus.OK }

        binding.attentionCounter.text = if (attentionCount == 0) {
            getString(R.string.counter_all_ok)
        } else {
            getString(R.string.counter_attention, attentionCount, tasks.size)
        }
        binding.attentionCounter.setBackgroundResource(R.drawable.bg_counter)
        binding.attentionCounter.setTextColor(
            ContextCompat.getColor(this, R.color.blue_600)
        )
    }

    private fun calculateHealth(): Int {
        if (tasks.isEmpty()) return 100

        val points = tasks.sumOf { task ->
            when (task.status(mileage)) {
                MaintenanceStatus.OK -> 2
                MaintenanceStatus.SOON -> 1
                MaintenanceStatus.OVERDUE -> 0
            }
        }
        return points * 100 / (tasks.size * 2)
    }

    private fun completeTask(task: MaintenanceTask) {
        task.lastServiceKm = mileage
        currentCar.history.add(
            0,
            ServiceRecord(
                id = UUID.randomUUID().toString(),
                carId = currentCar.id,
                taskKey = task.key,
                title = getString(task.titleRes),
                dateMillis = System.currentTimeMillis(),
                mileage = mileage
            )
        )
        saveState()
        updateUi()
        Toast.makeText(
            this,
            getString(R.string.toast_service_done, getString(task.titleRes)),
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun resetState() {
        tasks.forEach { it.lastServiceKm = mileage }
        saveState()
        updateUi()
        Toast.makeText(this, R.string.toast_reset, Toast.LENGTH_SHORT).show()
    }

    private fun showMileageDialog() {
        val dialogBinding = DialogMileageBinding.inflate(layoutInflater)
        dialogBinding.dialogMileageCurrent.text = getString(
            R.string.dialog_mileage_current,
            formatNumber(mileage)
        )

        val initialMileage = String.format(Locale.ROOT, "%d", mileage)
        dialogBinding.mileageInput.setText(initialMileage)
        dialogBinding.mileageInput.setSelection(0, initialMileage.length)

        val dialog = createBottomSheet(dialogBinding.root)

        dialogBinding.btnCloseMileage.setOnClickListener { dialog.dismiss() }
        dialogBinding.btnSaveMileage.setOnClickListener {
            val newMileage = dialogBinding.mileageInput.text
                .toString()
                .trim()
                .toIntOrNull()

            if (newMileage == null || newMileage !in 0..MAX_MILEAGE) {
                dialogBinding.mileageInput.error = getString(R.string.error_mileage)
                return@setOnClickListener
            }

            mileage = newMileage
            saveState()
            dialog.dismiss()
            updateUi()
            checkReminderAndNotify()
            Toast.makeText(
                this,
                R.string.toast_mileage_updated,
                Toast.LENGTH_SHORT
            ).show()
        }
        dialogBinding.mileageInput.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE) {
                dialogBinding.btnSaveMileage.performClick()
                true
            } else {
                false
            }
        }

        dialog.setOnDismissListener {
            dialogBinding.mileageInput.clearFocus()
        }

        dialog.show()
    }

    private fun showReminderDialog() {
        val dialogBinding = DialogReminderBinding.inflate(layoutInflater)
        val dialog = createBottomSheet(dialogBinding.root)
        var selectedThreshold = currentCar.reminderThresholdKm

        fun renderThresholds() {
            dialogBinding.thresholdChips.removeAllViews()

            listOf(500, 1_000, 2_000).forEach { threshold ->
                val selected = threshold == selectedThreshold
                val chip = TextView(this).apply {
                    text = getString(
                        R.string.reminder_threshold_value,
                        formatNumber(threshold)
                    )
                    textSize = 12f
                    gravity = Gravity.CENTER
                    setTextColor(
                        ContextCompat.getColor(
                            this@MainActivity,
                            if (selected) R.color.white else R.color.text_secondary
                        )
                    )
                    setBackgroundResource(
                        if (selected) R.drawable.bg_filter_selected
                        else R.drawable.bg_filter_unselected
                    )
                    setPadding(dp(14), dp(7), dp(14), dp(7))
                    isEnabled = dialogBinding.reminderSwitch.isChecked
                    alpha = if (dialogBinding.reminderSwitch.isChecked) 1f else 0.45f
                    layoutParams = LinearLayout.LayoutParams(
                        LinearLayout.LayoutParams.WRAP_CONTENT,
                        LinearLayout.LayoutParams.WRAP_CONTENT
                    ).apply {
                        marginEnd = dp(8)
                    }
                    setOnClickListener {
                        if (dialogBinding.reminderSwitch.isChecked) {
                            selectedThreshold = threshold
                            renderThresholds()
                        }
                    }
                }
                dialogBinding.thresholdChips.addView(chip)
            }
        }

        dialogBinding.reminderSwitch.isChecked = currentCar.reminderEnabled
        dialogBinding.reminderSwitch.setOnCheckedChangeListener { _, _ ->
            renderThresholds()
        }
        renderThresholds()

        dialogBinding.btnCloseReminder.setOnClickListener { dialog.dismiss() }
        dialogBinding.btnSaveReminder.setOnClickListener {
            currentCar.reminderEnabled = dialogBinding.reminderSwitch.isChecked
            currentCar.reminderThresholdKm = selectedThreshold
            saveState()
            updateReminderCard()
            dialog.dismiss()
            Toast.makeText(
                this,
                R.string.toast_reminder_saved,
                Toast.LENGTH_SHORT
            ).show()

            if (currentCar.reminderEnabled) {
                requestNotificationPermissionIfNeeded()
            } else {
                ReminderNotifier.cancel(this, currentCar)
            }
        }

        dialog.show()
    }

    private fun requestNotificationPermissionIfNeeded() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU &&
            ContextCompat.checkSelfPermission(
                this,
                Manifest.permission.POST_NOTIFICATIONS
            ) != PackageManager.PERMISSION_GRANTED
        ) {
            notificationPermissionLauncher.launch(Manifest.permission.POST_NOTIFICATIONS)
        } else {
            checkReminderAndNotify()
        }
    }

    private fun checkReminderAndNotify() {
        if (ReminderNotifier.notifyIfDue(this, currentCar, tasks)) {
            saveState()
        }
    }

    private fun showGarageDialog() {
        val sheetBinding = DialogGarageBinding.inflate(layoutInflater)
        val dialog = createBottomSheet(sheetBinding.root)

        sheetBinding.btnCloseGarage.setOnClickListener { dialog.dismiss() }
        sheetBinding.btnAddCar.setOnClickListener {
            dialog.dismiss()
            showAddCarDialog()
        }

        bindGarageList(
            container = sheetBinding.garageList,
            onSelected = { car ->
                selectCar(car)
                dialog.dismiss()
            },
            onEdit = { car ->
                dialog.dismiss()
                openCarProfile(car.id)
            }
        )

        dialog.show()
    }

    private fun bindGarageList(
        container: LinearLayout,
        onSelected: (Car) -> Unit,
        onEdit: (Car) -> Unit
    ) {
        container.removeAllViews()

        cars.forEach { car ->
            val item = ItemGarageCarBinding.inflate(layoutInflater, container, false)
            item.garageCarName.text = car.name

            val details = mutableListOf(
                car.plate.ifBlank { getString(R.string.car_no_plate) }
            )
            if (car.year > 0) details.add(car.year.toString())
            if (car.fuelType.isNotBlank()) details.add(car.fuelType)
            item.garageCarDetails.text = details.joinToString(" · ")
            item.garageCarMileage.text = getString(
                R.string.mileage_value,
                formatNumber(car.mileage)
            )

            val isSelected = car.id == currentCar.id
            item.root.setBackgroundResource(
                if (isSelected) R.drawable.bg_garage_item_selected
                else android.R.color.transparent
            )
            item.garageCarCheck.isVisible = isSelected
            item.root.setOnClickListener { onSelected(car) }
            item.garageCarEdit.setOnClickListener { onEdit(car) }
            container.addView(item.root)
        }
    }

    private fun openCarProfile(carId: String) {
        startActivity(
            Intent(this, CarProfileActivity::class.java)
                .putExtra(CarProfileActivity.EXTRA_CAR_ID, carId)
        )
    }

    private fun showAddCarDialog() {
        val dialogBinding = DialogAddCarBinding.inflate(layoutInflater)
        dialogBinding.addCarMileage.setText(String.format(Locale.ROOT, "%d", 0))
        val dialog = createBottomSheet(dialogBinding.root)

        dialogBinding.btnCloseAddCar.setOnClickListener { dialog.dismiss() }
        dialogBinding.btnSaveCar.setOnClickListener {
            val name = dialogBinding.addCarName.text.toString().trim()
            val plate = dialogBinding.addCarPlate.text
                .toString()
                .trim()
                .uppercase(Locale.getDefault())
            val newMileage = dialogBinding.addCarMileage.text
                .toString()
                .trim()
                .toIntOrNull()

            if (name.isEmpty()) {
                dialogBinding.addCarName.error = getString(R.string.error_car_name)
                return@setOnClickListener
            }
            if (newMileage == null || newMileage !in 0..MAX_MILEAGE) {
                dialogBinding.addCarMileage.error = getString(R.string.error_mileage)
                return@setOnClickListener
            }

            val car = Car(
                id = UUID.randomUUID().toString(),
                name = name,
                plate = plate.ifBlank { getString(R.string.car_no_plate) },
                mileage = newMileage,
                lastServiceKm = MaintenanceCatalog.tasks
                    .associate { it.key to newMileage }
                    .toMutableMap()
            )

            cars.add(car)
            selectCar(car)
            dialog.dismiss()
            Toast.makeText(
                this,
                R.string.toast_car_added,
                Toast.LENGTH_SHORT
            ).show()
        }

        dialog.show()
    }

    @Suppress("DEPRECATION")
    private fun createBottomSheet(content: View): AppCompatDialog {
        val dialog = AppCompatDialog(this, R.style.Theme_AutoControl_SheetDialog)
        dialog.setContentView(content)
        dialog.setCanceledOnTouchOutside(true)

        dialog.window?.apply {
            setBackgroundDrawable(ColorDrawable(Color.TRANSPARENT))
            setDimAmount(0.45f)
            setGravity(Gravity.BOTTOM)
            setWindowAnimations(R.style.Animation_AutoControl_Sheet)
            addFlags(WindowManager.LayoutParams.FLAG_DRAWS_SYSTEM_BAR_BACKGROUNDS)

            @Suppress("DEPRECATION")
            statusBarColor = ContextCompat.getColor(this@MainActivity, R.color.background)

            @Suppress("DEPRECATION")
            navigationBarColor = ContextCompat.getColor(this@MainActivity, R.color.background)

            setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE)
        }

        dialog.setOnShowListener {
            dialog.window?.setLayout(
                WindowManager.LayoutParams.MATCH_PARENT,
                WindowManager.LayoutParams.WRAP_CONTENT
            )
        }

        return dialog
    }

    private fun selectCar(car: Car) {
        if (car.id == currentCar.id) return

        saveState()
        currentCar = car
        mileage = car.mileage
        tasks.clear()
        tasks.addAll(MaintenanceCatalog.tasksFor(car))
        saveState()
        bindTaskListeners()
        updateUi()
        checkReminderAndNotify()
    }

    private fun saveState() {
        currentCar.mileage = mileage
        tasks.forEach { task ->
            currentCar.lastServiceKm[task.key] = task.lastServiceKm
        }

        storage.save(cars, currentCar.id)
    }

    private fun formatNumber(value: Int): String = numberFormat.format(value)

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).roundToInt()

    private fun viewsFor(key: String): TaskViews = when (key) {
        "oil" -> TaskViews(binding.rowOil, binding.oilDue, binding.oilStatus, binding.oilIcon)
        "brakes" -> TaskViews(
            binding.rowBrakes,
            binding.brakesDue,
            binding.brakesStatus,
            binding.brakesIcon
        )

        "filter" -> TaskViews(
            binding.rowFilter,
            binding.filterDue,
            binding.filterStatus,
            binding.filterIcon
        )

        "tires" -> TaskViews(
            binding.rowTires,
            binding.tiresDue,
            binding.tiresStatus,
            binding.tiresIcon
        )

        else -> TaskViews(
            binding.rowInspection,
            binding.inspectionDue,
            binding.inspectionStatus,
            binding.inspectionIcon
        )
    }

    override fun onDestroy() {
        super.onDestroy()
        _binding = null
    }

    private data class TaskViews(
        val row: View,
        val due: TextView,
        val status: TextView,
        val icon: ImageView
    )

    private data class StatusPalette(
        val chipBackground: Int,
        val chipColor: Int,
        val iconBackground: Int,
        val iconColor: Int
    )

    private companion object {
        const val MAX_MILEAGE = 999_999
    }
}
