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
import com.example.waygofrontend.ui.viewmodel.ServiceViewModel
import kotlinx.coroutines.launch

class ServiceFragment : Fragment() {

    private var _binding: FragmentServiceBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ServiceViewModel by viewModels {
        ViewModelFactory { ServiceViewModel(AppContainer.getRepository()) }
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

        binding.etSearch.addTextChangedListener(object : TextWatcher {
            override fun beforeTextChanged(s: CharSequence?, start: Int, count: Int, after: Int) = Unit
            override fun onTextChanged(s: CharSequence?, start: Int, before: Int, count: Int) = Unit
            override fun afterTextChanged(s: Editable?) {
                val query = s?.toString()?.trim().orEmpty()
                viewModel.loadServices(category.label, query)
            }
        })

        observeViewModel()
        viewModel.loadServices(category.label)
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.state.collect { state ->
                render(state.services, state.bookedServiceKeys)
            }
        }
    }

    private fun render(items: List<ServiceItem>, bookedKeys: Set<String>) {
        val container = binding.serviceList
        container.removeAllViews()
        items.forEachIndexed { index, service ->
            val item = ItemServiceBinding.inflate(layoutInflater, container, false)
            item.photo.setBackgroundResource(WaygoData.serviceImageRes(service.category, index))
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
                val tripId = (requireActivity() as? MainActivity)?.selectedTripId() ?: "trip_01"
                viewModel.bookService(tripId, service) { ok ->
                    Toast.makeText(
                        requireContext(),
                        if (ok) "Đã đặt ${service.title} vào chuyến đi" else "Không thể đặt dịch vụ",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            container.addView(item.root)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
