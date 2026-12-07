package com.example.waygofrontend.ui

import android.app.TimePickerDialog
import android.content.Context
import androidx.fragment.app.FragmentManager
import com.google.android.material.datepicker.CalendarConstraints
import com.google.android.material.datepicker.DateValidatorPointForward
import com.google.android.material.datepicker.MaterialDatePicker
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

object DateTimePickerHelper {

    const val DAY_MS = 86_400_000L

    private val ddMmYyyyFormatter = SimpleDateFormat("dd/MM/yyyy", Locale.forLanguageTag("vi-VN")).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    private val ddMmFormatter = SimpleDateFormat("dd/MM", Locale.forLanguageTag("vi-VN")).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }

    fun defaultTripDates(durationDays: Int = 3): Pair<Long, Long> {
        val start = MaterialDatePicker.todayInUtcMilliseconds()
        val end = start + durationDays.coerceAtLeast(1) * DAY_MS
        return start to end
    }

    fun computeDays(startMillis: Long, endMillis: Long): Int {
        return (((endMillis - startMillis) / DAY_MS).toInt() + 1).coerceIn(1, 30)
    }

    fun computeNights(startMillis: Long, endMillis: Long): Int {
        return ((endMillis - startMillis) / DAY_MS).toInt().coerceIn(1, 30)
    }

    fun formatDateDdMmYyyy(millis: Long): String = ddMmYyyyFormatter.format(Date(millis))

    fun formatShortDate(millis: Long): String = ddMmFormatter.format(Date(millis))

    fun formatTripRange(startMillis: Long, endMillis: Long): String {
        val calStart = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = startMillis }
        val calEnd = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = endMillis }
        val d1 = calStart.get(Calendar.DAY_OF_MONTH)
        val m1 = calStart.get(Calendar.MONTH) + 1
        val d2 = calEnd.get(Calendar.DAY_OF_MONTH)
        val m2 = calEnd.get(Calendar.MONTH) + 1
        return if (m1 == m2) {
            "$d1–$d2 tháng $m1"
        } else {
            "$d1/$m1 – $d2/$m2"
        }
    }

    fun formatShortRange(startMillis: Long, endMillis: Long): String {
        return "${formatShortDate(startMillis)}–${formatShortDate(endMillis)}"
    }

    fun showDateRangePicker(
        fragmentManager: FragmentManager,
        title: String,
        initialStartMillis: Long? = null,
        initialEndMillis: Long? = null,
        allowPastDates: Boolean = false,
        tag: String = "waygo_date_range",
        onSelected: (startMillis: Long, endMillis: Long, rangeText: String, days: Int) -> Unit
    ) {
        val today = MaterialDatePicker.todayInUtcMilliseconds()
        val (defStart, defEnd) = defaultTripDates()
        val rawStart = initialStartMillis ?: defStart
        val rawEnd = initialEndMillis ?: defEnd
        val safeStart = if (!allowPastDates && rawStart < today) today else rawStart
        val safeEnd = if (rawEnd < safeStart) safeStart + DAY_MS else rawEnd

        val builder = MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText(title)
            .setSelection(androidx.core.util.Pair(safeStart, safeEnd))

        if (!allowPastDates) {
            builder.setCalendarConstraints(
                CalendarConstraints.Builder()
                    .setValidator(DateValidatorPointForward.now())
                    .build()
            )
        }

        val picker = builder.build()
        picker.addOnPositiveButtonClickListener { selection ->
            val start = selection.first ?: return@addOnPositiveButtonClickListener
            val second = selection.second ?: start
            val end = if (second >= start) second else start
            onSelected(start, end, formatTripRange(start, end), computeDays(start, end))
        }
        picker.show(fragmentManager, tag)
    }

    fun showTimePicker(
        context: Context,
        currentTimeText: String?,
        defaultHour: Int = 9,
        defaultMinute: Int = 0,
        onSelected: (String) -> Unit
    ) {
        val match = Regex("(\\d{1,2}):(\\d{2})").find(currentTimeText.orEmpty())
        val hour = (match?.groupValues?.get(1)?.toIntOrNull() ?: defaultHour).coerceIn(0, 23)
        val minute = (match?.groupValues?.get(2)?.toIntOrNull() ?: defaultMinute).coerceIn(0, 59)

        TimePickerDialog(
            context,
            { _, h, m ->
                onSelected(String.format(Locale.US, "%02d:%02d", h, m))
            },
            hour,
            minute,
            true
        ).show()
    }

    fun currentTimeFormatted(): String {
        val cal = Calendar.getInstance()
        return String.format(
            Locale.US,
            "%02d:%02d",
            cal.get(Calendar.HOUR_OF_DAY),
            cal.get(Calendar.MINUTE)
        )
    }
}
