package com.example.waygofrontend.views

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.util.Pair
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.waygofrontend.MainActivity
import com.example.waygofrontend.R
import com.example.waygofrontend.data.WaygoData
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.model.Trip
import com.example.waygofrontend.databinding.FragmentTripPlannerBinding
import com.example.waygofrontend.databinding.ItemAdvisorDestinationBinding
import com.example.waygofrontend.di.AppContainer
import com.example.waygofrontend.di.ViewModelFactory
import com.example.waygofrontend.ui.viewmodel.TripPlannerViewModel
import com.google.android.material.chip.Chip
import com.google.android.material.datepicker.MaterialDatePicker
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.Calendar
import java.util.Date
import java.util.Locale
import java.util.TimeZone

class TripPlannerFragment : Fragment() {

    private var _binding: FragmentTripPlannerBinding? = null
    private val binding get() = _binding!!

    private val viewModel: TripPlannerViewModel by viewModels {
        ViewModelFactory {
            val repo = AppContainer.getRepository()
            TripPlannerViewModel(repo, repo, repo)
        }
    }

    private val dateFormatter = SimpleDateFormat("dd/MM/yyyy", Locale("vi", "VN")).apply {
        timeZone = TimeZone.getTimeZone("UTC")
    }
    private var startDateMillis: Long = 1754956800000L // 12/08/2025 UTC
    private var endDateMillis: Long = 1755216000000L   // 15/08/2025 UTC
    private var selectedIndex = 0
    private var awaitingRecommendation = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTripPlannerBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnClose.setOnClickListener { findNavController().navigateUp() }
        binding.btnCloseResults.setOnClickListener { findNavController().navigateUp() }
        binding.btnStartDate.setOnClickListener { pickDates() }
        binding.btnEndDate.setOnClickListener { pickDates() }

        binding.sliderBudget.addOnChangeListener { _, value, _ -> updateBudget(value) }
        updateBudget(binding.sliderBudget.value)

        binding.btnFind.setOnClickListener { startLoading() }
        binding.btnChange.setOnClickListener { showForm() }
        binding.btnChoose.setOnClickListener {
            val recs = viewModel.state.value.recommendations
            if (recs.isEmpty()) return@setOnClickListener
            val destination = recs[selectedIndex.coerceIn(recs.indices)]
            val newTrip = Trip(
                id = "trip_${System.currentTimeMillis()}",
                destinationId = destination.id,
                range = formatTripRange(),
                days = computeDays(),
                status = "Đang lên kế hoạch",
                userId = AppContainer.getRepository().currentUserId()
            )
            binding.btnChoose.isEnabled = false
            viewModel.createTrip(newTrip) { created ->
                _binding?.btnChoose?.isEnabled = true
                if (created != null) {
                    (requireActivity() as MainActivity).onTripCreated(destination.id, created.id)
                } else {
                    Toast.makeText(
                        requireContext(),
                        "Không thể lưu chuyến đi lên server, kiểm tra lại kết nối",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }

        observeViewModel()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.state.collect { state ->
                if (awaitingRecommendation && !state.isLoading) {
                    awaitingRecommendation = false
                    if (state.recommendations.isNotEmpty()) {
                        selectedIndex = 0
                        showResults(state.recommendations)
                    } else {
                        showForm()
                        Toast.makeText(
                            requireContext(),
                            state.error ?: "Không tìm thấy điểm đến phù hợp",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }

    private fun pickDates() {
        val picker = MaterialDatePicker.Builder.dateRangePicker()
            .setTitleText("Chọn ngày đi và ngày về")
            .setSelection(Pair(startDateMillis, endDateMillis))
            .build()
        picker.addOnPositiveButtonClickListener { selection ->
            val first = selection.first ?: return@addOnPositiveButtonClickListener
            val second = selection.second ?: first
            startDateMillis = first
            endDateMillis = if (second >= first) second else first
            binding.tvStartDate.text = dateFormatter.format(Date(startDateMillis))
            binding.tvEndDate.text = dateFormatter.format(Date(endDateMillis))
        }
        picker.show(parentFragmentManager, "trip_date_range")
    }

    private fun updateBudget(value: Float) {
        val maxM = value.toInt()
        val minM = (maxM - 3).coerceAtLeast(1)
        binding.tvBudget.text = "$minM–$maxM triệu / người"
    }

    private fun startLoading() {
        val budget = binding.sliderBudget.value.toInt()
        val companionChip = binding.chipGroupCompanion.findViewById<Chip>(binding.chipGroupCompanion.checkedChipId)
        val companion = companionChip?.text?.toString().orEmpty()
        val moods = binding.chipGroupMoods.checkedChipIds.mapNotNull { chipId ->
            binding.chipGroupMoods.findViewById<Chip>(chipId)?.text?.toString()
        }.joinToString(",")
        val note = binding.etNote.text?.toString()?.trim().orEmpty()

        awaitingRecommendation = true
        binding.formContainer.visibility = View.GONE
        binding.resultsContainer.visibility = View.GONE
        binding.loadingContainer.visibility = View.VISIBLE

        viewModel.recommendDestinations(budget, companion, moods, note)
    }

    private fun showForm() {
        awaitingRecommendation = false
        binding.loadingContainer.visibility = View.GONE
        binding.resultsContainer.visibility = View.GONE
        binding.formContainer.visibility = View.VISIBLE
    }

    private fun showResults(items: List<Destination>) {
        binding.loadingContainer.visibility = View.GONE
        binding.formContainer.visibility = View.GONE
        binding.resultsContainer.visibility = View.VISIBLE
        renderResults(items)
    }

    private fun renderResults(items: List<Destination>) {
        val container = binding.resultList
        container.removeAllViews()
        items.forEachIndexed { index, dest ->
            val cardBinding = ItemAdvisorDestinationBinding.inflate(layoutInflater, container, false)
            cardBinding.photo.setBackgroundResource(WaygoData.destinationImageRes(dest.id))
            cardBinding.tvName.text = dest.name
            cardBinding.tvMatch.text = getString(R.string.match_percent, dest.match)
            cardBinding.tvReason.text = dest.reason
            cardBinding.tvPrice.text = getString(R.string.price_from_label, dest.price)

            val isSelected = index == selectedIndex
            cardBinding.root.strokeColor = ContextCompat.getColor(
                requireContext(),
                if (isSelected) R.color.waygo_blue else R.color.waygo_outline
            )
            cardBinding.checkIcon.visibility = if (isSelected) View.VISIBLE else View.INVISIBLE
            cardBinding.root.setOnClickListener {
                selectedIndex = index
                renderResults(items)
            }
            container.addView(cardBinding.root)
        }

        val chosen = items.getOrNull(selectedIndex) ?: return
        binding.tvReason.text = "${getString(R.string.ai_reason_title, chosen.name)}\n${chosen.reason}"
        binding.btnChoose.text = getString(R.string.choose_and_plan, chosen.name)
    }

    private fun computeDays(): Int {
        val diff = ((endDateMillis - startDateMillis) / 86_400_000L).toInt() + 1
        return diff.coerceIn(1, 30)
    }

    private fun formatTripRange(): String {
        val calStart = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = startDateMillis }
        val calEnd = Calendar.getInstance(TimeZone.getTimeZone("UTC")).apply { timeInMillis = endDateMillis }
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

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
