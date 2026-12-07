package com.example.waygofrontend.views

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.waygofrontend.R
import com.example.waygofrontend.data.WaygoData
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.databinding.FragmentMapBinding
import com.example.waygofrontend.di.AppContainer
import com.example.waygofrontend.di.ViewModelFactory
import com.example.waygofrontend.ui.loadWaygoPhoto
import com.example.waygofrontend.ui.viewmodel.MapViewModel
import kotlinx.coroutines.launch

class MapFragment : Fragment() {

    private var _binding: FragmentMapBinding? = null
    private val binding get() = _binding!!

    private val viewModel: MapViewModel by viewModels {
        ViewModelFactory { MapViewModel(AppContainer.getRepository()) }
    }

    private var destinations: List<Destination> = emptyList()
    private var selectedPosition = 0

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentMapBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.btnPin1.setOnClickListener { select(0) }
        binding.btnPin2.setOnClickListener { select(1) }
        binding.btnPin3.setOnClickListener { select(2) }

        observeViewModel()
        viewModel.loadDestinations()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.state.collect { state ->
                if (state.destinations.isNotEmpty()) {
                    destinations = state.destinations
                    select(selectedPosition)
                }
            }
        }
    }

    private fun select(position: Int) {
        selectedPosition = position
        val pins = listOf(binding.btnPin1, binding.btnPin2, binding.btnPin3)
        pins.forEachIndexed { index, pin ->
            pin.setBackgroundResource(
                if (index == position) R.drawable.bg_circle_coral_solid else R.drawable.bg_circle_blue
            )
        }
        val dest = destinations.getOrNull(position) ?: destinations.firstOrNull()
        if (dest != null) {
            binding.imgMapPhoto.loadWaygoPhoto(dest.imageUrl, WaygoData.destinationImageRes(dest.id))
            binding.tvMapName.text = dest.name
            binding.tvMapPlace.text = dest.place
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
