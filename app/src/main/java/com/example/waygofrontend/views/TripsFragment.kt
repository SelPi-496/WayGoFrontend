package com.example.waygofrontend.views

import android.app.AlertDialog
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.Toast
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.waygofrontend.MainActivity
import com.example.waygofrontend.R
import com.example.waygofrontend.data.WaygoData
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.model.Trip
import com.example.waygofrontend.databinding.FragmentTripsBinding
import com.example.waygofrontend.databinding.ItemTripBinding
import com.example.waygofrontend.di.AppContainer
import com.example.waygofrontend.di.ViewModelFactory
import com.example.waygofrontend.ui.loadWaygoPhoto
import com.example.waygofrontend.ui.viewmodel.TripsViewModel
import kotlinx.coroutines.launch

class TripsFragment : Fragment() {

    private var _binding: FragmentTripsBinding? = null
    private val binding get() = _binding!!

    private var lastRenderedTrips: List<Trip>? = null
    private var lastRenderedDestinations: Map<String, Destination>? = null

    private val viewModel: TripsViewModel by viewModels {
        ViewModelFactory {
            val repo = AppContainer.getRepository()
            TripsViewModel(repo, repo, repo)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentTripsBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        observeViewModel()

        binding.btnAddTrip.setOnClickListener {
            findNavController().navigate(R.id.action_trips_to_planner)
        }
    }

    override fun onResume() {
        super.onResume()
        viewModel.loadTrips()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.state.collect { state ->
                if (state.trips != lastRenderedTrips || state.destinationsMap != lastRenderedDestinations) {
                    lastRenderedTrips = state.trips
                    lastRenderedDestinations = state.destinationsMap
                    renderTrips(state.trips, state.destinationsMap)
                }
            }
        }
    }

    private fun renderTrips(trips: List<Trip>, destinationsMap: Map<String, Destination>) {
        val container = binding.tripList
        container.removeAllViews()
        val inflater = layoutInflater
        trips.forEach { trip ->
            val item = ItemTripBinding.inflate(inflater, container, false)
            val destName = destinationsMap[trip.destinationId]?.name ?: trip.destinationId
            item.photo.loadWaygoPhoto(destinationsMap[trip.destinationId]?.imageUrl, WaygoData.destinationImageRes(trip.destinationId))
            item.tvName.text = destName
            item.tvStatus.text = trip.status
            item.tvDates.text = "${trip.range} · ${trip.days} ngày"
            item.root.setOnClickListener {
                (requireActivity() as? MainActivity)?.setSelectedTrip(trip.destinationId, trip.id)
                val args = Bundle().apply {
                    putString(ItineraryDetailFragment.ARG_DESTINATION, trip.destinationId)
                    putString(ItineraryDetailFragment.ARG_TRIP_ID, trip.id)
                }
                findNavController().navigate(R.id.action_trips_to_itinerary, args)
            }
            item.root.setOnLongClickListener {
                AlertDialog.Builder(requireContext())
                    .setTitle("Xóa chuyến đi")
                    .setMessage("Bạn có chắc muốn xóa chuyến đi $destName (${trip.range})?")
                    .setPositiveButton("Xóa") { _, _ ->
                        viewModel.deleteTrip(trip.id) { ok ->
                            if (ok) {
                                (requireActivity() as? MainActivity)?.refreshUserTripsState()
                            }
                            Toast.makeText(
                                requireContext(),
                                if (ok) "Đã xóa chuyến đi" else "Không thể xóa chuyến đi",
                                Toast.LENGTH_SHORT
                            ).show()
                        }
                    }
                    .setNegativeButton("Hủy", null)
                    .show()
                true
            }
            container.addView(item.root)
        }
    }

    override fun onDestroyView() {
        super.onDestroyView()
        lastRenderedTrips = null
        lastRenderedDestinations = null
        _binding = null
    }
}
