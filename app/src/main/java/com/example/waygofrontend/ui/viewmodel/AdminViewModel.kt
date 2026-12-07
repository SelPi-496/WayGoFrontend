package com.example.waygofrontend.ui.viewmodel

import androidx.lifecycle.viewModelScope
import com.example.waygofrontend.data.local.SessionManager
import com.example.waygofrontend.data.model.AdminStats
import com.example.waygofrontend.data.model.ApiResponse
import com.example.waygofrontend.data.model.Booking
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.model.Hotel
import com.example.waygofrontend.data.model.ServiceItem
import com.example.waygofrontend.data.model.User
import com.example.waygofrontend.data.remote.AdminTokenStore
import com.example.waygofrontend.data.remote.RemoteDataSource
import com.example.waygofrontend.di.AppContainer
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.launch

enum class AdminSection {
    DASHBOARD,
    CATALOG,
    BOOKINGS,
    USERS
}

enum class CatalogType(val label: String) {
    DESTINATIONS("Điểm đến"),
    HOTELS("Khách sạn"),
    SERVICES("Dịch vụ")
}

data class AdminUiState(
    val isAuthed: Boolean = AdminTokenStore.token != null,
    val loading: Boolean = false,
    val message: String? = null,
    val error: String? = null,
    val section: AdminSection = AdminSection.DASHBOARD,
    val catalogType: CatalogType = CatalogType.DESTINATIONS,
    val searchQuery: String = "",
    val bookingStatusFilter: String = "Tất cả",
    val userRoleFilter: String = "Tất cả",
    val stats: AdminStats? = null,
    val destinations: List<Destination> = emptyList(),
    val hotels: List<Hotel> = emptyList(),
    val services: List<ServiceItem> = emptyList(),
    val bookings: List<Booking> = emptyList(),
    val users: List<User> = emptyList()
)

class AdminViewModel(
    private val remote: RemoteDataSource,
    private val sessionManager: SessionManager = AppContainer.getSessionManager()
) : BaseViewModel() {

    private val _state = MutableStateFlow(AdminUiState())
    val state: StateFlow<AdminUiState> = _state.asStateFlow()

    fun consumeFeedback() {
        _state.value = _state.value.copy(message = null, error = null)
    }

    fun login(email: String, password: String) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            val result = remote.adminLogin(email, password)
            if (result.success && result.data != null) {
                sessionManager.saveAdminToken(result.data.token)
                _state.value = _state.value.copy(
                    isAuthed = true,
                    loading = false,
                    message = "Đăng nhập admin thành công"
                )
                loadCurrent()
            } else {
                _state.value = _state.value.copy(
                    loading = false,
                    error = result.message ?: "Đăng nhập admin thất bại"
                )
            }
        }
    }

    fun logoutAdminToken() {
        sessionManager.saveAdminToken(null)
        _state.value = AdminUiState(isAuthed = false)
    }

    fun selectSection(section: AdminSection) {
        val resetSearch = if (_state.value.section != section) "" else _state.value.searchQuery
        _state.value = _state.value.copy(section = section, searchQuery = resetSearch)
        loadCurrent()
    }

    fun selectCatalogType(type: CatalogType) {
        _state.value = _state.value.copy(
            section = AdminSection.CATALOG,
            catalogType = type,
            searchQuery = ""
        )
        loadCurrent()
    }

    fun setSearchQuery(query: String) {
        if (_state.value.searchQuery != query) {
            _state.value = _state.value.copy(searchQuery = query)
        }
    }

    fun setBookingStatusFilter(status: String) {
        _state.value = _state.value.copy(bookingStatusFilter = status)
    }

    fun setUserRoleFilter(role: String) {
        _state.value = _state.value.copy(userRoleFilter = role)
    }

    fun refresh() = loadCurrent()

    fun loadCurrent() {
        val currentSection = _state.value.section
        val currentCatalog = _state.value.catalogType
        _state.value = _state.value.copy(loading = true, error = null)
        viewModelScope.launch {
            when (currentSection) {
                AdminSection.DASHBOARD -> handle(remote.adminStats()) {
                    _state.value = _state.value.copy(stats = it)
                }
                AdminSection.CATALOG -> when (currentCatalog) {
                    CatalogType.DESTINATIONS -> handle(remote.getDestinations()) {
                        _state.value = _state.value.copy(destinations = it)
                    }
                    CatalogType.HOTELS -> handle(remote.getHotels()) {
                        _state.value = _state.value.copy(hotels = it)
                    }
                    CatalogType.SERVICES -> handle(remote.getServices()) {
                        _state.value = _state.value.copy(services = it)
                    }
                }
                AdminSection.BOOKINGS -> handle(remote.adminBookings()) {
                    _state.value = _state.value.copy(bookings = it)
                }
                AdminSection.USERS -> handle(remote.adminUsers()) {
                    _state.value = _state.value.copy(users = it)
                }
            }
            _state.value = _state.value.copy(loading = false)
        }
    }

    // --- Điểm đến ---
    fun saveDestination(item: Destination, isNew: Boolean) = mutate("Đã lưu điểm đến") {
        if (isNew) remote.createDestination(item) else remote.updateDestination(item.id, item)
    }

    fun deleteDestination(id: String) = mutate("Đã xóa điểm đến") { remote.deleteDestination(id) }

    // --- Khách sạn ---
    fun saveHotel(item: Hotel, isNew: Boolean) = mutate("Đã lưu khách sạn") {
        if (isNew) remote.saveHotel(item) else remote.updateHotel(item.id, item)
    }

    fun deleteHotel(id: String) = mutate("Đã xóa khách sạn") { remote.deleteHotel(id) }

    // --- Dịch vụ ---
    fun saveService(item: ServiceItem, isNew: Boolean) = mutate("Đã lưu dịch vụ") {
        if (isNew) remote.saveService(item) else remote.updateService(item.id, item)
    }

    fun deleteService(id: String) = mutate("Đã xóa dịch vụ") { remote.deleteService(id) }

    // --- Đặt chỗ ---
    fun updateBookingStatus(id: String, status: String) =
        mutate("Đã cập nhật trạng thái đặt chỗ") { remote.adminUpdateBookingStatus(id, status) }

    // --- Người dùng ---
    fun setRole(id: String, role: String) = mutate("Đã cập nhật vai trò") { remote.adminSetRole(id, role) }

    fun deleteUser(id: String) = mutate("Đã xóa người dùng") { remote.adminDeleteUser(id) }

    // --- Hệ thống ---
    fun resetDemoData() = mutate("Đã khôi phục 92 bản ghi mẫu chuẩn") { remote.seedData(true) }

    private fun <T> mutate(successMessage: String, block: suspend () -> ApiResponse<T>) {
        viewModelScope.launch {
            _state.value = _state.value.copy(loading = true, error = null)
            val result = block()
            if (result.success) {
                _state.value = _state.value.copy(message = successMessage)
                loadCurrent()
            } else {
                handleFailure(result.message)
                _state.value = _state.value.copy(loading = false)
            }
        }
    }

    private fun <T> handle(result: ApiResponse<T>, onSuccess: (T) -> Unit) {
        val data = result.data
        if (result.success && data != null) {
            onSuccess(data)
        } else {
            handleFailure(result.message)
        }
    }

    private fun handleFailure(message: String?) {
        val text = message ?: "Có lỗi xảy ra"
        if (text.contains("token admin", ignoreCase = true)) {
            // Token hết hạn hoặc không hợp lệ: buộc xác thực lại quyền admin
            sessionManager.saveAdminToken(null)
            _state.value = _state.value.copy(isAuthed = false, error = text)
        } else {
            _state.value = _state.value.copy(error = text)
        }
    }
}
