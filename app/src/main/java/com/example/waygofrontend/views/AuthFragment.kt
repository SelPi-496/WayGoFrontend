package com.example.waygofrontend.views

import android.os.Bundle
import android.text.InputType
import android.util.Patterns
import android.view.LayoutInflater
import android.view.View
import android.view.ViewGroup
import android.view.inputmethod.EditorInfo
import android.widget.EditText
import android.widget.LinearLayout
import android.widget.Toast
import androidx.core.content.ContextCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.example.waygofrontend.MainActivity
import com.example.waygofrontend.R
import com.example.waygofrontend.databinding.FragmentAuthBinding
import com.example.waygofrontend.di.AppContainer
import com.example.waygofrontend.di.ViewModelFactory
import com.example.waygofrontend.ui.viewmodel.AuthMode
import com.example.waygofrontend.ui.viewmodel.AuthUiState
import com.example.waygofrontend.ui.viewmodel.AuthViewModel
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import kotlinx.coroutines.launch

class AuthFragment : Fragment() {

    private var _binding: FragmentAuthBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AuthViewModel by viewModels {
        ViewModelFactory { AuthViewModel(AppContainer.getRepository()) }
    }

    private var navigatedAfterAuth = false

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAuthBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        updateThemeIcon()
        setupListeners()
        observeState()
    }

    override fun onResume() {
        super.onResume()
        updateThemeIcon()
    }

    private fun setupListeners() {
        binding.btnAuthThemeToggle.setOnClickListener {
            (requireActivity() as MainActivity).toggleTheme()
        }

        binding.tabLogin.setOnClickListener { switchMode(AuthMode.LOGIN) }
        binding.tabRegister.setOnClickListener { switchMode(AuthMode.REGISTER) }
        binding.tvSwitchAction.setOnClickListener {
            val next = if (viewModel.state.value.mode == AuthMode.LOGIN) {
                AuthMode.REGISTER
            } else {
                AuthMode.LOGIN
            }
            switchMode(next)
        }

        binding.etFullName.doAfterTextChanged {
            binding.tilFullName.error = null
            viewModel.clearMessages()
        }
        binding.etEmail.doAfterTextChanged {
            binding.tilEmail.error = null
            viewModel.clearMessages()
        }
        binding.etPassword.doAfterTextChanged {
            binding.tilPassword.error = null
            viewModel.clearMessages()
        }
        binding.etConfirmPassword.doAfterTextChanged {
            binding.tilConfirmPassword.error = null
            viewModel.clearMessages()
        }

        binding.etPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE && viewModel.state.value.mode == AuthMode.LOGIN) {
                submitForm()
                true
            } else {
                false
            }
        }
        binding.etConfirmPassword.setOnEditorActionListener { _, actionId, _ ->
            if (actionId == EditorInfo.IME_ACTION_DONE && viewModel.state.value.mode == AuthMode.REGISTER) {
                submitForm()
                true
            } else {
                false
            }
        }

        binding.btnSubmit.setOnClickListener { submitForm() }
        binding.tvForgotPassword.setOnClickListener { showForgotPasswordDialog() }

        binding.btnDemoUser.setOnClickListener {
            fillDemoCredentials("khiem.nguyen@waygo.vn", "WayGo@123", "User mẫu")
        }
        binding.btnDemoAdmin.setOnClickListener {
            fillDemoCredentials("admin@waygo.vn", "Admin@123", "Admin mẫu")
        }
    }

    private fun switchMode(mode: AuthMode) {
        clearFieldErrors()
        viewModel.setMode(mode)
    }

    private fun fillDemoCredentials(email: String, password: String, label: String) {
        switchMode(AuthMode.LOGIN)
        binding.etEmail.setText(email)
        binding.etPassword.setText(password)
        binding.etPassword.setSelection(password.length)
        Toast.makeText(
            requireContext(),
            "Đã điền tài khoản $label — bấm Đăng nhập",
            Toast.LENGTH_SHORT
        ).show()
    }

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.state.collect { state -> renderState(state) }
        }
    }

    private fun renderState(state: AuthUiState) {
        val isRegister = state.mode == AuthMode.REGISTER
        val ctx = requireContext()

        if (isRegister) {
            binding.tabRegister.setBackgroundResource(R.drawable.bg_rounded_12)
            binding.tabRegister.setTextColor(ContextCompat.getColor(ctx, R.color.waygo_blue))
            binding.tabLogin.background = null
            binding.tabLogin.setTextColor(ContextCompat.getColor(ctx, R.color.waygo_text_secondary))
        } else {
            binding.tabLogin.setBackgroundResource(R.drawable.bg_rounded_12)
            binding.tabLogin.setTextColor(ContextCompat.getColor(ctx, R.color.waygo_blue))
            binding.tabRegister.background = null
            binding.tabRegister.setTextColor(ContextCompat.getColor(ctx, R.color.waygo_text_secondary))
        }

        binding.tvAuthTitle.setText(
            if (isRegister) R.string.auth_register_title else R.string.auth_login_title
        )
        binding.tvAuthSubtitle.setText(
            if (isRegister) R.string.auth_register_subtitle else R.string.auth_login_subtitle
        )
        binding.tilFullName.visibility = if (isRegister) View.VISIBLE else View.GONE
        binding.tilConfirmPassword.visibility = if (isRegister) View.VISIBLE else View.GONE
        binding.tvForgotPassword.visibility = if (isRegister) View.GONE else View.VISIBLE
        binding.etPassword.imeOptions =
            if (isRegister) EditorInfo.IME_ACTION_NEXT else EditorInfo.IME_ACTION_DONE

        binding.tvSwitchPrompt.setText(
            if (isRegister) R.string.auth_switch_to_login_prompt else R.string.auth_switch_to_register_prompt
        )
        binding.tvSwitchAction.setText(
            if (isRegister) R.string.auth_switch_to_login_action else R.string.auth_switch_to_register_action
        )

        binding.btnSubmit.isEnabled = !state.isLoading
        binding.progressAuth.visibility = if (state.isLoading) View.VISIBLE else View.GONE
        binding.btnSubmit.setText(
            when {
                state.isLoading && isRegister -> R.string.auth_loading_register
                state.isLoading -> R.string.auth_loading_login
                isRegister -> R.string.auth_submit_register
                else -> R.string.auth_submit_login
            }
        )

        if (!state.errorMessage.isNullOrBlank()) {
            binding.tvAuthError.visibility = View.VISIBLE
            binding.tvAuthError.text = state.errorMessage
        } else {
            binding.tvAuthError.visibility = View.GONE
        }

        state.infoMessage?.let { msg ->
            Toast.makeText(ctx, msg, Toast.LENGTH_LONG).show()
            viewModel.consumeInfoMessage()
        }

        state.authenticatedUser?.let { user ->
            if (!navigatedAfterAuth) {
                navigatedAfterAuth = true
                val display = user.displayName?.takeIf { it.isNotBlank() } ?: user.email
                Toast.makeText(ctx, "Xin chào $display!", Toast.LENGTH_SHORT).show()
                (requireActivity() as MainActivity).onAuthSuccess()
            }
        }
    }

    private fun submitForm() {
        clearFieldErrors()
        viewModel.clearMessages()

        val mode = viewModel.state.value.mode
        val fullName = binding.etFullName.text?.toString()?.trim().orEmpty()
        val email = binding.etEmail.text?.toString()?.trim().orEmpty()
        val password = binding.etPassword.text?.toString().orEmpty()
        val confirmPassword = binding.etConfirmPassword.text?.toString().orEmpty()

        var valid = true
        if (mode == AuthMode.REGISTER && fullName.isBlank()) {
            binding.tilFullName.error = "Vui lòng nhập họ và tên"
            valid = false
        }
        if (email.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(email).matches()) {
            binding.tilEmail.error = "Địa chỉ email không hợp lệ"
            valid = false
        }
        if (mode == AuthMode.LOGIN && password.isBlank()) {
            binding.tilPassword.error = "Vui lòng nhập mật khẩu"
            valid = false
        } else if (mode == AuthMode.REGISTER && password.length < 6) {
            binding.tilPassword.error = "Mật khẩu phải có ít nhất 6 ký tự"
            valid = false
        }
        if (mode == AuthMode.REGISTER && confirmPassword != password) {
            binding.tilConfirmPassword.error = "Mật khẩu xác nhận không khớp"
            valid = false
        }

        if (!valid) return

        if (mode == AuthMode.LOGIN) {
            viewModel.login(email, password)
        } else {
            viewModel.register(fullName, email, password)
        }
    }

    private fun showForgotPasswordDialog() {
        val density = resources.displayMetrics.density
        val padH = (24 * density).toInt()
        val padTop = (8 * density).toInt()
        val etResetEmail = EditText(requireContext()).apply {
            hint = "Nhập email tài khoản của bạn"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
            setText(binding.etEmail.text?.toString()?.trim().orEmpty())
        }
        val container = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(padH, padTop, padH, 0)
            addView(etResetEmail)
        }

        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Khôi phục mật khẩu")
            .setMessage("Nhập email bạn đã đăng ký để nhận liên kết đặt lại mật khẩu.")
            .setView(container)
            .setPositiveButton("Gửi yêu cầu", null)
            .setNegativeButton("Hủy", null)
            .create()

        dialog.setOnShowListener {
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val resetEmail = etResetEmail.text?.toString()?.trim().orEmpty()
                if (resetEmail.isBlank() || !Patterns.EMAIL_ADDRESS.matcher(resetEmail).matches()) {
                    etResetEmail.error = "Email không hợp lệ"
                } else {
                    dialog.dismiss()
                    viewModel.resetPassword(resetEmail)
                }
            }
        }
        dialog.show()
    }

    private fun clearFieldErrors() {
        binding.tilFullName.error = null
        binding.tilEmail.error = null
        binding.tilPassword.error = null
        binding.tilConfirmPassword.error = null
    }

    private fun updateThemeIcon() {
        val isNight = (requireActivity() as MainActivity).isNightMode()
        binding.btnAuthThemeToggle.setImageResource(if (isNight) R.drawable.ic_sun else R.drawable.ic_moon)
    }

    override fun onDestroyView() {
        super.onDestroyView()
        _binding = null
    }
}
