package com.example.waygofrontend.views

import android.app.AlertDialog
import android.os.Bundle
import android.text.InputType
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import androidx.navigation.fragment.findNavController
import com.example.waygofrontend.R
import com.example.waygofrontend.data.WaygoData
import com.example.waygofrontend.data.model.Booking
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.databinding.FragmentProfileDetailBinding
import com.example.waygofrontend.databinding.ItemSavedPlaceBinding
import com.example.waygofrontend.di.AppContainer
import com.example.waygofrontend.di.ViewModelFactory
import com.example.waygofrontend.ui.viewmodel.ProfileDetailViewModel
import kotlinx.coroutines.launch

class ProfileDetailFragment : Fragment() {

    private var _binding: FragmentProfileDetailBinding? = null
    private val binding get() = _binding!!

    private val viewModel: ProfileDetailViewModel by viewModels {
        ViewModelFactory {
            val repo = AppContainer.getRepository()
            ProfileDetailViewModel(repo, repo)
        }
    }

    private var settingsPopulated = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentProfileDetailBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        val title = arguments?.getString(ARG_TITLE) ?: getString(R.string.saved_places)
        binding.tvTitle.text = title
        binding.btnBack.setOnClickListener { findNavController().navigateUp() }

        observeViewModel(title)

        when (title) {
            getString(R.string.saved_places) -> showSaved()
            ProfileFragment.PAGE_MY_BOOKINGS -> showBookings()
            getString(R.string.account_settings) -> showSettings()
            else -> showState(title)
        }
    }

    private fun observeViewModel(title: String) {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.state.collect { state ->
                when (title) {
                    getString(R.string.saved_places) -> renderSavedDestinations(state.savedDestinations)
                    ProfileFragment.PAGE_MY_BOOKINGS -> renderBookings(state.bookings)
                    getString(R.string.account_settings) -> {
                        if (!settingsPopulated) {
                            state.user?.let { user ->
                                settingsPopulated = true
                                binding.etFullName.setText(user.displayName.orEmpty())
                                binding.etEmail.setText(user.email)
                                binding.etPhone.setText(user.phone.orEmpty())
                            }
                        }
                    }
                }
            }
        }
    }

    private fun showSaved() {
        binding.savedContainer.visibility = View.VISIBLE
        viewModel.loadSavedDestinations()
    }

    private fun showBookings() {
        binding.savedContainer.visibility = View.VISIBLE
        viewModel.loadBookings()
    }

    private fun renderSavedDestinations(destinations: List<Destination>) {
        val container = binding.savedContainer
        container.removeAllViews()
        if (destinations.isEmpty()) {
            val emptyView = TextView(requireContext()).apply {
                text = "Chưa có địa điểm yêu thích nào."
                setPadding(16, 32, 16, 32)
            }
            container.addView(emptyView)
            return
        }
        destinations.forEach { destination ->
            val item = ItemSavedPlaceBinding.inflate(layoutInflater, container, false)
            item.photo.setBackgroundResource(WaygoData.destinationImageRes(destination.id))
            item.tvName.text = destination.name
            item.tvPlace.text = destination.place
            item.root.setOnClickListener {
                val args = Bundle().apply { putString(ExploreFragment.ARG_DESTINATION, destination.id) }
                findNavController().navigate(R.id.destinationDetailFragment, args)
            }
            item.root.setOnLongClickListener {
                AlertDialog.Builder(requireContext())
                    .setTitle("Bỏ lưu địa điểm")
                    .setMessage("Xóa ${destination.name} khỏi danh sách đã lưu?")
                    .setPositiveButton("Xóa") { _, _ ->
                        viewModel.removeFavoriteDestination(destination.id)
                    }
                    .setNegativeButton("Hủy", null)
                    .show()
                true
            }
            container.addView(item.root)
        }
    }

    private fun renderBookings(bookings: List<Booking>) {
        val container = binding.savedContainer
        container.removeAllViews()
        if (bookings.isEmpty()) {
            val emptyView = TextView(requireContext()).apply {
                text = "Chưa có đơn đặt chỗ nào."
                setPadding(16, 32, 16, 32)
            }
            container.addView(emptyView)
            return
        }
        bookings.forEachIndexed { index, booking ->
            val item = ItemSavedPlaceBinding.inflate(layoutInflater, container, false)
            item.photo.setBackgroundResource(WaygoData.serviceImageRes(booking.service, index))
            item.tvName.text = booking.service
            item.tvPlace.text = "${booking.price} · Mã: ${booking.id.uppercase()}"
            item.tvBadge.text = booking.status
            val isPaid = booking.status.contains("thanh toán", ignoreCase = true)
            item.tvBadge.setTextColor(
                ContextCompat.getColor(
                    requireContext(),
                    if (isPaid) R.color.waygo_success else R.color.waygo_coral
                )
            )
            item.root.setOnClickListener { showBookingActionDialog(booking) }
            container.addView(item.root)
        }
    }

    private fun showBookingActionDialog(booking: Booking) {
        val builder = AlertDialog.Builder(requireContext())
            .setTitle(booking.service)
            .setMessage("Giá: ${booking.price}\nTrạng thái hiện tại: ${booking.status}\nMã đặt chỗ: ${booking.id}")
            .setNegativeButton("Hủy đặt chỗ") { _, _ ->
                viewModel.cancelBooking(booking.id) { ok ->
                    Toast.makeText(
                        requireContext(),
                        if (ok) "Đã hủy đơn đặt chỗ" else "Không thể hủy đơn",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
            .setNeutralButton("Đóng", null)
        if (!booking.status.equals("Đã thanh toán", ignoreCase = true)) {
            builder.setPositiveButton("Xác nhận thanh toán") { _, _ ->
                viewModel.confirmBookingPayment(booking) { ok ->
                    Toast.makeText(
                        requireContext(),
                        if (ok) "Đã cập nhật trạng thái: Đã thanh toán" else "Không thể cập nhật thanh toán",
                        Toast.LENGTH_SHORT
                    ).show()
                }
            }
        }
        builder.show()
    }

    private fun showSettings() {
        binding.settingsContainer.visibility = View.VISIBLE
        viewModel.loadAccountSettings()
        binding.btnSave.setOnClickListener {
            val fullName = binding.etFullName.text?.toString()?.trim().orEmpty()
            val email = binding.etEmail.text?.toString()?.trim().orEmpty()
            val phone = binding.etPhone.text?.toString()?.trim().orEmpty()
            viewModel.saveAccountSettings(fullName, email, phone) { ok, message ->
                Toast.makeText(
                    requireContext(),
                    message ?: if (ok) "Đã lưu thay đổi lên hệ thống" else "Lỗi lưu thông tin",
                    Toast.LENGTH_SHORT
                ).show()
            }
        }
        binding.btnResetSeed.setOnClickListener {
            AlertDialog.Builder(requireContext())
                .setTitle("Khôi phục dữ liệu mẫu")
                .setMessage("Xóa các thay đổi tạm thời trên Firestore và khôi phục lại 66 bản ghi mẫu chuẩn phục vụ demo?")
                .setPositiveButton("Khôi phục") { _, _ ->
                    binding.btnResetSeed.isEnabled = false
                    binding.btnResetSeed.text = "Đang khôi phục..."
                    viewModel.resetDemoData { ok, msg ->
                        _binding?.btnResetSeed?.isEnabled = true
                        _binding?.btnResetSeed?.text = "Khôi phục 66 bản ghi mẫu (Reset Demo)"
                        settingsPopulated = false
                        Toast.makeText(
                            requireContext(),
                            msg ?: if (ok) "Khôi phục thành công" else "Lỗi khôi phục",
                            Toast.LENGTH_LONG
                        ).show()
                    }
                }
                .setNegativeButton("Hủy", null)
                .show()
        }
    }

    private fun showState(title: String) {
        binding.stateContainer.visibility = View.VISIBLE
        val isLogout = title == getString(R.string.logout)
        binding.imgState.setImageResource(
            if (isLogout) R.drawable.ic_logout else R.drawable.ic_help
        )
        if (isLogout) {
            binding.tvStateTitle.setText(R.string.logout_question)
            binding.tvStateNote.setText(R.string.logout_note)
            binding.btnStateAction.setText(R.string.confirm_logout)
        } else {
            binding.tvStateTitle.text = "Trợ lý du lịch WayGo Gemini AI"
            binding.tvStateNote.text = "Hỏi đáp trực tiếp về điểm đến, lịch trình, ẩm thực và kinh nghiệm du lịch Việt Nam."
            binding.btnStateAction.setText(R.string.start_chat)
        }
        binding.btnStateAction.setOnClickListener {
            if (isLogout) {
                viewModel.logout()
                Toast.makeText(requireContext(), "Đã đăng xuất tài khoản", Toast.LENGTH_SHORT).show()
                showAuthDialog()
            } else {
                showGeminiChatDialog()
            }
        }
    }

    private fun showGeminiChatDialog() {
        val transcript = StringBuilder(
            "Gemini AI: Xin chào! Tôi là trợ lý du lịch WayGo AI. Bạn muốn hỏi gì về điểm đến, lịch trình hay chi phí?"
        )
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }
        val tvTranscript = TextView(requireContext()).apply {
            text = transcript.toString()
            textSize = 13f
            setPadding(0, 0, 0, 24)
        }
        val scrollView = ScrollView(requireContext()).apply {
            addView(tvTranscript)
            layoutParams = LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                420
            )
        }
        val etMessage = EditText(requireContext()).apply {
            hint = "Nhập câu hỏi (VD: Đi Đà Nẵng 3 ngày ăn gì ngon?)..."
            minLines = 2
        }
        container.addView(scrollView)
        container.addView(etMessage)

        val dialog = AlertDialog.Builder(requireContext())
            .setTitle("Trò chuyện với WayGo Gemini AI")
            .setView(container)
            .setPositiveButton("Gửi câu hỏi", null)
            .setNegativeButton("Đóng", null)
            .create()

        dialog.setOnShowListener {
            val sendBtn = dialog.getButton(AlertDialog.BUTTON_POSITIVE)
            sendBtn.setOnClickListener {
                val question = etMessage.text?.toString()?.trim().orEmpty()
                if (question.isEmpty()) return@setOnClickListener

                etMessage.setText("")
                transcript.append("\n\nBạn: ").append(question)
                transcript.append("\nGemini AI: Đang suy nghĩ...")
                tvTranscript.text = transcript.toString()
                scrollView.post { scrollView.fullScroll(View.FOCUS_DOWN) }

                sendBtn.isEnabled = false
                viewModel.chatWithAi(question) { reply ->
                    val current = transcript.toString().removeSuffix("\nGemini AI: Đang suy nghĩ...")
                    transcript.setLength(0)
                    transcript.append(current).append("\nGemini AI: ").append(reply)
                    tvTranscript.text = transcript.toString()
                    scrollView.post { scrollView.fullScroll(View.FOCUS_DOWN) }
                    sendBtn.isEnabled = true
                }
            }
        }
        dialog.show()
    }

    private fun showAuthDialog() {
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(48, 24, 48, 12)
        }
        val etEmail = EditText(requireContext()).apply {
            hint = "Email (VD: khiem.nguyen@waygo.vn)"
            inputType = InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        }
        val etPassword = EditText(requireContext()).apply {
            hint = "Mật khẩu"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val etName = EditText(requireContext()).apply {
            hint = "Họ và tên (khi đăng ký mới)"
        }
        container.addView(etEmail)
        container.addView(etPassword)
        container.addView(etName)

        AlertDialog.Builder(requireContext())
            .setTitle("Đăng nhập / Đăng ký Waygo")
            .setView(container)
            .setPositiveButton("Đăng nhập") { _, _ ->
                val email = etEmail.text?.toString()?.trim().orEmpty()
                val password = etPassword.text?.toString().orEmpty()
                if (email.isNotEmpty()) {
                    viewModel.login(email, password) { ok, msg ->
                        Toast.makeText(
                            requireContext(),
                            msg ?: if (ok) "Đăng nhập thành công" else "Đăng nhập thất bại",
                            Toast.LENGTH_SHORT
                        ).show()
                        if (ok) findNavController().navigateUp()
                    }
                }
            }
            .setNeutralButton("Đăng ký") { _, _ ->
                val email = etEmail.text?.toString()?.trim().orEmpty()
                val password = etPassword.text?.toString().orEmpty()
                val name = etName.text?.toString()?.trim()?.takeIf { it.isNotEmpty() }
                if (email.isNotEmpty()) {
                    viewModel.register(email, password, name) { ok, msg ->
                        Toast.makeText(
                            requireContext(),
                            msg ?: if (ok) "Đăng ký thành công" else "Đăng ký thất bại",
                            Toast.LENGTH_SHORT
                        ).show()
                        if (ok) findNavController().navigateUp()
                    }
                }
            }
            .setNegativeButton("Đóng") { _, _ ->
                findNavController().navigateUp()
            }
            .show()
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }

    companion object {
        const val ARG_TITLE = "profile_page_title"
    }
}
