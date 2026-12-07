package com.example.waygofrontend.views

import android.app.AlertDialog
import android.content.Intent
import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.waygofrontend.MainActivity
import com.example.waygofrontend.R
import com.example.waygofrontend.data.WaygoData
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.model.Review
import com.example.waygofrontend.databinding.FragmentDestinationDetailBinding
import com.example.waygofrontend.di.AppContainer
import com.example.waygofrontend.di.ViewModelFactory
import com.example.waygofrontend.ui.DateTimePickerHelper
import com.example.waygofrontend.ui.loadWaygoPhoto
import com.example.waygofrontend.ui.viewmodel.DestinationDetailViewModel
import kotlinx.coroutines.launch

class DestinationDetailFragment : Fragment() {

    private var _binding: FragmentDestinationDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: DestinationDetailViewModel by viewModels {
        ViewModelFactory {
            val repo = AppContainer.getRepository()
            DestinationDetailViewModel(repo, repo, repo)
        }
    }

    private var currentDestination: Destination? = null

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentDestinationDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val destinationId = arguments?.getString(ExploreFragment.ARG_DESTINATION)
        if (destinationId != null) {
            observeViewModel()
            viewModel.loadDestination(destinationId)
        }

        binding.btnBack.setOnClickListener { findNavController().navigateUp() }
        binding.btnShare.setOnClickListener { shareDestination() }
        binding.tvOpenMap.setOnClickListener { findNavController().navigate(R.id.action_detail_to_map) }
        binding.cardLocationMap.setOnClickListener { findNavController().navigate(R.id.action_detail_to_map) }
        binding.tvSeeReviews.setOnClickListener { showReviewsDialog() }

        binding.btnFavorite.setOnClickListener {
            destinationId?.let { viewModel.toggleFavorite(it) }
        }
        binding.btnSaveBottom.setOnClickListener {
            destinationId?.let { viewModel.toggleFavorite(it) }
        }
        binding.btnAddItinerary.setOnClickListener {
            val dest = currentDestination ?: return@setOnClickListener
            if (viewModel.state.value.tripCreated != null) {
                Toast.makeText(requireContext(), R.string.added_to_itinerary, Toast.LENGTH_SHORT).show()
                return@setOnClickListener
            }
            DateTimePickerHelper.showDateRangePicker(
                fragmentManager = parentFragmentManager,
                title = "Chọn ngày đi ${dest.name}",
                allowPastDates = false,
                tag = "dest_add_trip_dates"
            ) { _, _, range, days ->
                viewModel.addToItinerary(dest, range, days) { created ->
                    if (created != null) {
                        (requireActivity() as? MainActivity)?.onTripAdded(dest.id, created.id)
                        Toast.makeText(
                            requireContext(),
                            "Đã thêm ${dest.name} ($range) vào lịch trình",
                            Toast.LENGTH_SHORT
                        ).show()
                    } else {
                        Toast.makeText(
                            requireContext(),
                            "Không thể tạo lịch trình, vui lòng kiểm tra kết nối",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
        }
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.state.collect { state ->
                state.destination?.let { destination ->
                    currentDestination = destination
                    bindDestination(destination)
                }
                bindFavoriteState(state.isFavorite)
                bindReviews(state.reviews)
                bindItineraryButton(state.tripCreated != null)
            }
        }
    }

    private fun bindDestination(destination: Destination) {
        binding.photo.loadWaygoPhoto(destination.imageUrl, WaygoData.destinationImageRes(destination.id))
        binding.tvName.text = destination.name
        binding.tvLocation.text = getString(R.string.destination_location, destination.place)
        binding.tvTopLabel.text = destination.topLabel
        binding.tvStatRating.text = "\u2605 ${destination.rating}"
        binding.tvStatTicket.text = destination.price
        binding.tvAboutBody.text = "${destination.place}. ${destination.reason}."
        binding.tvLocationPinName.text = "Trung tâm ${destination.name}"
        binding.tvLocationPinDesc.text = destination.place
    }

    private fun bindReviews(reviews: List<Review>) {
        binding.tvStatReviews.text = "${reviews.size} đánh giá"
        binding.tvSeeReviews.text = if (reviews.isEmpty()) {
            "Viết đánh giá"
        } else {
            "Xem ${reviews.size} đánh giá"
        }
        val first = reviews.firstOrNull()
        if (first != null) {
            binding.tvReviewAuthor.text = first.authorName
            binding.tvReviewTime.text = first.timeAgo
            binding.tvReviewRating.text = "\u2605 ${first.rating}"
            binding.tvReviewBody.text = first.comment
        }
    }

    private fun bindFavoriteState(saved: Boolean) {
        val icon = if (saved) R.drawable.ic_heart_filled else R.drawable.ic_heart
        val tint = if (saved) R.color.waygo_coral else R.color.waygo_text_primary
        binding.btnFavorite.setImageResource(icon)
        binding.btnFavorite.imageTintList = ContextCompat.getColorStateList(requireContext(), tint)
        binding.btnSaveBottom.setImageResource(icon)
        binding.btnSaveBottom.imageTintList = ContextCompat.getColorStateList(
            requireContext(),
            if (saved) R.color.waygo_coral else R.color.waygo_text_secondary
        )
        binding.btnSaveBottom.backgroundTintList = ContextCompat.getColorStateList(
            requireContext(),
            if (saved) R.color.waygo_coral_soft else R.color.waygo_blue_soft
        )
    }

    private fun bindItineraryButton(added: Boolean) {
        if (added) {
            binding.btnAddItinerary.setText(R.string.added_to_itinerary)
            binding.btnAddItinerary.backgroundTintList = ContextCompat.getColorStateList(
                requireContext(), R.color.waygo_success
            )
            binding.btnAddItinerary.setIconResource(R.drawable.ic_check)
        } else {
            binding.btnAddItinerary.setText(R.string.add_to_itinerary)
            binding.btnAddItinerary.backgroundTintList = ContextCompat.getColorStateList(
                requireContext(), R.color.waygo_blue
            )
            binding.btnAddItinerary.setIconResource(R.drawable.ic_plus)
        }
    }

    private fun shareDestination() {
        val dest = currentDestination ?: return
        val shareText = "Khám phá ${dest.name} (${dest.place}) cùng Waygo! Chỉ từ ${dest.price} · ★ ${dest.rating}"
        val intent = Intent(Intent.ACTION_SEND).apply {
            type = "text/plain"
            putExtra(Intent.EXTRA_SUBJECT, "Gợi ý du lịch: ${dest.name}")
            putExtra(Intent.EXTRA_TEXT, shareText)
        }
        startActivity(Intent.createChooser(intent, "Chia sẻ điểm đến"))
    }

    private fun showReviewsDialog() {
        val dest = currentDestination ?: return
        val reviews = viewModel.state.value.reviews
        val reviewText = if (reviews.isEmpty()) {
            "Chưa có đánh giá nào. Hãy là người đầu tiên chia sẻ trải nghiệm!"
        } else {
            reviews.joinToString("\n\n") { r ->
                "★ ${r.rating} · ${r.authorName} (${r.timeAgo})\n${r.comment}"
            }
        }

        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }
        val etComment = EditText(requireContext()).apply {
            hint = "Nhập đánh giá của bạn về ${dest.name}..."
            minLines = 2
        }
        container.addView(etComment)

        AlertDialog.Builder(requireContext())
            .setTitle("Đánh giá về ${dest.name}")
            .setMessage(reviewText)
            .setView(container)
            .setPositiveButton("Gửi đánh giá") { _, _ ->
                val comment = etComment.text?.toString()?.trim().orEmpty()
                if (comment.isNotEmpty()) {
                    viewModel.addReview(dest.id, "5.0", comment) { ok ->
                        Toast.makeText(
                            requireContext(),
                            if (ok) "Đã gửi đánh giá" else "Không thể gửi đánh giá",
                            Toast.LENGTH_SHORT
                        ).show()
                    }
                }
            }
            .setNegativeButton("Đóng", null)
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
