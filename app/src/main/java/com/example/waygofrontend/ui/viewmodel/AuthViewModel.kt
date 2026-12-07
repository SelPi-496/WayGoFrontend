package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.model.User
import com.example.waygofrontend.data.repository.UserRepository
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class AuthMode {
    LOGIN,
    REGISTER
}

data class AuthUiState(
    val mode: AuthMode = AuthMode.LOGIN,
    val isLoading: Boolean = false,
    val errorMessage: String? = null,
    val infoMessage: String? = null,
    val authenticatedUser: User? = null
)

class AuthViewModel(private val userRepository: UserRepository) : BaseViewModel() {

    private val _state = MutableStateFlow(AuthUiState())
    val state: StateFlow<AuthUiState> = _state.asStateFlow()

    fun setMode(mode: AuthMode) {
        if (_state.value.isLoading) return
        _state.value = _state.value.copy(
            mode = mode,
            errorMessage = null,
            infoMessage = null
        )
    }

    fun clearMessages() {
        if (_state.value.errorMessage != null || _state.value.infoMessage != null) {
            _state.value = _state.value.copy(errorMessage = null, infoMessage = null)
        }
    }

    fun consumeInfoMessage() {
        _state.value = _state.value.copy(infoMessage = null)
    }

    fun login(email: String, password: String) {
        if (_state.value.isLoading) return
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, errorMessage = null, infoMessage = null)
            val result = userRepository.login(email.trim(), password)
            if (result.success && result.data != null) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    authenticatedUser = result.data,
                    errorMessage = null
                )
            } else {
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = result.message ?: "Đăng nhập thất bại"
                )
            }
        }
    }

    fun register(fullName: String, email: String, password: String) {
        if (_state.value.isLoading) return
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, errorMessage = null, infoMessage = null)
            val result = userRepository.register(email.trim(), password, fullName.trim())
            if (result.success && result.data != null) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    authenticatedUser = result.data,
                    errorMessage = null
                )
            } else {
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = result.message ?: "Đăng ký thất bại"
                )
            }
        }
    }

    fun resetPassword(email: String) {
        if (_state.value.isLoading) return
        viewModelScope.launch {
            _state.value = _state.value.copy(isLoading = true, errorMessage = null, infoMessage = null)
            val result = userRepository.sendPasswordReset(email.trim())
            if (result.success) {
                _state.value = _state.value.copy(
                    isLoading = false,
                    infoMessage = result.message ?: "Đã gửi email đặt lại mật khẩu"
                )
            } else {
                _state.value = _state.value.copy(
                    isLoading = false,
                    errorMessage = result.message ?: "Không thể đặt lại mật khẩu"
                )
            }
        }
    }
}
