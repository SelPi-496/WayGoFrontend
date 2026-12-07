package com.example.waygofrontend.views

import android.os.Bundle
import android.text.Editable
import android.text.TextWatcher
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.waygofrontend.MainActivity
import com.example.waygofrontend.R
import com.example.waygofrontend.data.WaygoData
import com.example.waygofrontend.data.model.ServiceItem
import com.example.waygofrontend.databinding.FragmentServiceBinding
import com.example.waygofrontend.databinding.ItemServiceBinding
import com.example.waygofrontend.di.AppContainer
import com.example.waygofrontend.di.ViewModelFactory
import com.example.waygofrontend.ui.loadWaygoPhoto
import com.example.waygofrontend.ui.viewmodel.ServiceUiState
import com.example.waygofrontend.ui.viewmodel.ServiceViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class ServiceFragment : Fragment() {

    private var _binding: FragmentServiceBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ServiceViewModel by viewModels {
        ViewModelFactory {
            val repo = AppContainer.getRepository()
            ServiceViewModel(repo, repo, repo, repo)
        }
    }

    private var categoryLabel: String = ""

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentServiceBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        categoryLabel = arguments?.getString(ExploreFragment.ARG_CATEGORY) ?: WaygoData.categories[0].label
        val category = WaygoData.categories.firstOrNull { it.label == categoryLabel } ?: WaygoData.categories[0]
        val content = WaygoData.service(categoryLabel)

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.tvTitle.text = category.label
        binding.etSearch.hint = getString(R.string.service_search_hint, category.label.lowercase())
        binding.tvSubtitle.text = content.subtitle
        binding.icon.setImageResource(category.iconRes)
        binding.icon.setColorFilter(ContextCompat.getColor(requireContext(), R.color.white))

        binding.serviceTripBar.setOnClickListener { showTripPicker() }
        binding.tvChangeServiceTrip.setOnClickListener { showTripPicker() }
        binding.chipServiceThisTrip.setOnClickListener { viewModel.setFilterByTrip(true) }
        binding.chipServiceAll.setOnClickListener { viewModel.setFilterByTrip(false) }

        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val query = s?.toString()?.trim().orEmpty()
                viewModel.loadServices(category.label, query)
            }
        })

        observeViewModel()
        val preferredTripId = (requireActivity() as? MainActivity)?.selectedTripId()
        viewModel.initAndLoad(category.label, preferredTripId)
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.state.collect { state -> renderState(state) }
        }
    }

    private fun renderState(state: ServiceUiState) {
        val ctx = requireContext()
        val trip = state.selectedTrip
        if (trip != null) {
            val destName = state.destinationsMap[trip.destinationId]?.name ?: trip.destinationId
            binding.tvServiceTripText.text = "Gắn vào kế hoạch: $destName · ${trip.range}"
            binding.tvChangeServiceTrip.text = if (state.trips.size > 1) "Đổi" else "Kế hoạch"
            binding.chipServiceThisTrip.visibility = View.VISIBLE
            binding.chipServiceThisTrip.text = "Tại $destName"
        } else {
            binding.tvServiceTripText.text = "Chưa có kế hoạch — chạm để tạo trước"
            binding.tvChangeServiceTrip.text = "Tạo mới"
            binding.chipServiceThisTrip.visibility = View.GONE
        }

        val byTrip = state.filterByTripDestination && trip != null
        binding.chipServiceThisTrip.setBackgroundResource(
            if (byTrip) R.drawable.bg_badge_blue else R.drawable.bg_badge_gray
        )
        binding.chipServiceThisTrip.setTextColor(
            ContextCompat.getColor(ctx, if (byTrip) R.color.waygo_blue else R.color.waygo_text_secondary)
        )
        binding.chipServiceAll.setBackgroundResource(
            if (!byTrip) R.drawable.bg_badge_blue else R.drawable.bg_badge_gray
        )
        binding.chipServiceAll.setTextColor(
            ContextCompat.getColor(ctx, if (!byTrip) R.color.waygo_blue else R.color.waygo_text_secondary)
        )

        renderServices(state.services, state.bookedServiceKeys, state)
    }

    private fun renderServices(
        items: List<ServiceItem>,
        bookedKeys: Set<String>,
        state: ServiceUiState
    ) {
        if (items.isEmpty() && !state.isLoading) {
            binding.tvServiceEmpty.visibility = View.VISIBLE
            binding.tvServiceEmpty.text = "Không có $categoryLabel cho điểm đến này. Chạm \"Tất cả điểm đến\" để xem thêm."
        } else {
            binding.tvServiceEmpty.visibility = View.GONE
        }

        val container = binding.serviceList
        container.removeAllViews()
        items.forEachIndexed { index, service ->
            val item = ItemServiceBinding.inflate(layoutInflater, container, false)
            item.photo.loadWaygoPhoto(service.imageUrl, WaygoData.serviceImageRes(service.category, index))
            item.tvTitle.text = service.title
            item.tvNote.text = service.note
            item.tvPrice.text = service.price
            item.tvRating.text = "\u2605 ${service.rating.ifBlank { "4.9" }}"

            val key = service.id.ifBlank { service.title }
            val chosen = bookedKeys.contains(key)
            item.btnChoose.setText(if (chosen) R.string.service_chosen else R.string.service_view)
            item.btnChoose.backgroundTintList = ContextCompat.getColorStateList(
                requireContext(),
                if (chosen) R.color.waygo_success else R.color.waygo_coral
            )
            item.btnChoose.setOnClickListener {
                if (chosen) return@setOnClickListener
                val trip = state.selectedTrip
                if (trip == null) {
                    promptCreateTripFirst()
                    return@setOnClickListener
                }
                val destName = state.destinationsMap[trip.destinationId]?.name ?: trip.destinationId
                viewModel.bookService(service) { ok ->
                    Toast.makeText(
                        requireContext(),
                        if (ok) "Đã đặt ${service.title} vào kế hoạch $destName" else "Không thể đặt dịch vụ",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            container.addView(item.root)
        }
    }

    private fun showTripPicker() {
        val state = viewModel.state.value
        val trips = state.trips
        if (trips.isEmpty()) {
            promptCreateTripFirst()
            return
        }
        val labels = trips.map { trip ->
            val destName = state.destinationsMap[trip.destinationId]?.name ?: trip.destinationId
            "$destName · ${trip.range} (${trip.days} ngày)"
        }.toTypedArray()
        val currentIdx = trips.indexOfFirst { it.id == state.selectedTrip?.id }.coerceAtLeast(0)
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Chọn kế hoạch để gắn dịch vụ")
            .setSingleChoiceItems(labels, currentIdx) { dialog, which ->
                val chosen = trips[which]
                (requireActivity() as? MainActivity)?.setSelectedTrip(chosen.destinationId, chosen.id)
                viewModel.selectTrip(chosen)
                dialog.dismiss()
            }
            .setNeutralButton("+ Tạo kế hoạch mới") { _, _ ->
                findNavController().navigate(R.id.tripPlannerFragment)
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    private fun promptCreateTripFirst() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Cần tạo kế hoạch trước")
            .setMessage("Bạn chưa có chuyến đi nào để gắn dịch vụ. Hãy tạo một kế hoạch du lịch trước nhé.")
            .setPositiveButton("Tạo kế hoạch ngay") { _, _ ->
                findNavController().navigate(R.id.tripPlannerFragment)
            }
            .setNegativeButton("Để sau", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
