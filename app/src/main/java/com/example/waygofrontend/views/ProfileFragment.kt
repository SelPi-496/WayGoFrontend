package com.example.waygofrontend.views

import android.os.Bundle
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.waygofrontend.MainActivity
import com.example.waygofrontend.R
import com.example.waygofrontend.databinding.FragmentProfileBinding
import com.example.waygofrontend.di.AppContainer
import com.example.waygofrontend.di.ViewModelFactory
import com.example.waygofrontend.ui.viewmodel.ProfileViewModel
import kotlinx.coroutines.launch

class ProfileFragment : Fragment() {

    private var _binding: FragmentProfileBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ProfileViewModel by viewModels {
        ViewModelFactory {
            val repo = AppContainer.getRepository()
            ProfileViewModel(repo, repo, repo, repo)
        }
    }

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        binding.btnToggleTheme.setOnClickListener {
            (requireActivity() as MainActivity).toggleTheme()
        }

        binding.rowSaved.setOnClickListener { openPage(getString(R.string.saved_places)) }
        binding.rowBookings.setOnClickListener { openPage(PAGE_MY_BOOKINGS) }
        binding.rowSettings.setOnClickListener { openPage(getString(R.string.account_settings)) }
        binding.rowHelp.setOnClickListener { openPage(getString(R.string.help_support)) }
        binding.rowLogout.setOnClickListener { openPage(getString(R.string.logout)) }

        observeViewModel()
        viewModel.loadProfile()
    }

    override fun onResume() {
        super.onResume()
        val isNight = (requireActivity() as MainActivity).isNightMode()
        binding.btnToggleTheme.setImageResource(if (isNight) R.drawable.ic_sun else R.drawable.ic_moon)
        viewModel.loadProfile()
    }

    private fun observeViewModel() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.state.collect { state ->
                val user = state.user
                if (user != null) {
                    val fullName = user.displayName?.takeIf { it.isNotBlank() }
                        ?: getString(R.string.profile_full_name)
                    binding.tvFullName.text = fullName
                    binding.tvHeaderName.text = fullName.split(" ").lastOrNull() ?: fullName
                    binding.tvEmail.text = user.email.ifBlank { getString(R.string.profile_email) }
                    binding.tvAvatarInitials.text = initialsFor(fullName)
                }
                binding.tvStatTrips.text = state.tripsCount.toString()
                binding.tvStatSaved.text = state.savedCount.toString()
                binding.tvStatReviews.text = state.reviewsCount.toString()
                binding.tvRowSavedCount.text = state.savedCount.toString()
                binding.tvRowBookingsCount.text = state.bookingsCount.toString()
            }
        }
    }

    private fun initialsFor(name: String): String {
        val parts = name.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "WG"
            parts.size == 1 -> parts.first().take(2).uppercase()
            else -> "${parts.first().first()}${parts.last().first()}".uppercase()
        }
    }

    private fun openPage(title: String) {
        val args = Bundle().apply { putString(ProfileDetailFragment.ARG_TITLE, title) }
        findNavController().navigate(R.id.action_profile_to_detail, args)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val PAGE_MY_BOOKINGS = "Đơn đặt chỗ của tôi"
    }
}
