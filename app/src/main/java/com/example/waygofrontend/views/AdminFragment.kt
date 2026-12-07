package com.example.waygofrontend.views

import android.content.res.ColorStateList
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
import androidx.core.view.ViewCompat
import androidx.core.widget.doAfterTextChanged
import androidx.fragment.app.Fragment
import androidx.fragment.app.viewModels
import androidx.lifecycle.lifecycleScope
import com.example.waygofrontend.MainActivity
import com.example.waygofrontend.R
import com.example.waygofrontend.data.model.Destination
import com.example.waygofrontend.data.model.Hotel
import com.example.waygofrontend.data.model.ServiceItem
import com.example.waygofrontend.data.model.User
import com.example.waygofrontend.databinding.FragmentAdminBinding
import com.example.waygofrontend.databinding.ItemAdminBarBinding
import com.example.waygofrontend.databinding.ItemAdminKpiBinding
import com.example.waygofrontend.databinding.ItemAdminRowBinding
import com.example.waygofrontend.di.AppContainer
import com.example.waygofrontend.di.ViewModelFactory
import com.example.waygofrontend.ui.viewmodel.AdminSection
import com.example.waygofrontend.ui.viewmodel.AdminUiState
import com.example.waygofrontend.ui.viewmodel.AdminViewModel
import com.example.waygofrontend.ui.viewmodel.CatalogType
import com.google.android.material.button.MaterialButton
import com.google.android.material.card.MaterialCardView
import com.google.android.material.dialog.MaterialAlertDialogBuilder
import com.google.android.material.textfield.TextInputEditText
import com.google.android.material.textfield.TextInputLayout
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import java.text.Normalizer
import java.util.Locale

/**
 * Không gian quản trị độc lập (Admin Console):
 * 4 tab cố định (Thống kê · Danh mục · Đơn đặt · Người dùng), không có chức năng đặt chỗ của người dùng.
 */
class AdminFragment : Fragment() {

    private var _binding: FragmentAdminBinding? = null
    private val binding get() = _binding!!

    private val viewModel: AdminViewModel by viewModels {
        ViewModelFactory { AdminViewModel(AppContainer.getRemoteDataSource()) }
    }

    private var loginDialog: androidx.appcompat.app.AlertDialog? = null
    private var suppressBottomNavEvent = false
    private var suppressSearchWatcher = false

    private class FormField(
        val key: String,
        val label: String,
        val value: String = "",
        val numeric: Boolean = false,
        val enabled: Boolean = true
    )

    override fun onCreateView(
        inflater: LayoutInflater,
        container: ViewGroup?,
        savedInstanceState: Bundle?
    ): View {
        _binding = FragmentAdminBinding.inflate(inflater, container, false)
        return binding.root
    }

    override fun onViewCreated(view: View, savedInstanceState: Bundle?) {
        super.onViewCreated(view, savedInstanceState)

        setupHeader()
        setupBottomNav()
        setupCatalogSubTabs()
        setupSearch()
        observeState()

        if (viewModel.state.value.isAuthed) {
            viewModel.loadCurrent()
        }
    }

    override fun onResume() {
        super.onResume()
        updateThemeIcon()
    }

    // ---------- Setup ----------

    private fun setupHeader() {
        val email = AppContainer.getSessionManager().activeUserEmail().orEmpty()
        binding.tvAdminSub.text = if (email.isNotBlank()) "Quản trị viên · $email" else "Quản trị viên WayGo"

        binding.btnAdminRefresh.setOnClickListener { viewModel.refresh() }
        binding.btnAdminTheme.setOnClickListener {
            (requireActivity() as MainActivity).toggleTheme()
        }
        binding.btnAdminLogout.setOnClickListener { confirmAdminLogout() }
        binding.btnAdminAdd.setOnClickListener { onAddClicked() }
        updateThemeIcon()
    }

    private fun setupBottomNav() {
        binding.adminBottomNav.setOnItemSelectedListener { item ->
            if (suppressBottomNavEvent) return@setOnItemSelectedListener true
            val section = when (item.itemId) {
                R.id.admin_nav_dashboard -> AdminSection.DASHBOARD
                R.id.admin_nav_catalog -> AdminSection.CATALOG
                R.id.admin_nav_bookings -> AdminSection.BOOKINGS
                R.id.admin_nav_users -> AdminSection.USERS
                else -> return@setOnItemSelectedListener false
            }
            clearSearchField()
            viewModel.selectSection(section)
            true
        }
    }

    private fun setupCatalogSubTabs() {
        binding.subTabDestinations.setOnClickListener {
            clearSearchField()
            viewModel.selectCatalogType(CatalogType.DESTINATIONS)
        }
        binding.subTabHotels.setOnClickListener {
            clearSearchField()
            viewModel.selectCatalogType(CatalogType.HOTELS)
        }
        binding.subTabServices.setOnClickListener {
            clearSearchField()
            viewModel.selectCatalogType(CatalogType.SERVICES)
        }
    }

    private fun setupSearch() {
        binding.etAdminSearch.doAfterTextChanged { editable ->
            val q = editable?.toString().orEmpty()
            binding.btnClearSearch.visibility = if (q.isNotBlank()) View.VISIBLE else View.GONE
            if (!suppressSearchWatcher) {
                viewModel.setSearchQuery(q)
            }
        }
        binding.btnClearSearch.setOnClickListener {
            binding.etAdminSearch.setText("")
        }
    }

    private fun clearSearchField() {
        if (!binding.etAdminSearch.text.isNullOrEmpty()) {
            suppressSearchWatcher = true
            binding.etAdminSearch.setText("")
            suppressSearchWatcher = false
        }
        binding.btnClearSearch.visibility = View.GONE
    }

    private fun syncBottomNavSelection(section: AdminSection) {
        val targetId = when (section) {
            AdminSection.DASHBOARD -> R.id.admin_nav_dashboard
            AdminSection.CATALOG -> R.id.admin_nav_catalog
            AdminSection.BOOKINGS -> R.id.admin_nav_bookings
            AdminSection.USERS -> R.id.admin_nav_users
        }
        if (binding.adminBottomNav.selectedItemId != targetId) {
            suppressBottomNavEvent = true
            binding.adminBottomNav.selectedItemId = targetId
            suppressBottomNavEvent = false
        }
    }

    // ---------- Render ----------

    private fun observeState() {
        viewLifecycleOwner.lifecycleScope.launch {
            viewModel.state.collect { state -> render(state) }
        }
    }

    private fun render(state: AdminUiState) {
        syncBottomNavSelection(state.section)

        binding.tvAdminTitle.setText(
            when (state.section) {
                AdminSection.DASHBOARD -> R.string.admin_title_dashboard
                AdminSection.CATALOG -> R.string.admin_title_catalog
                AdminSection.BOOKINGS -> R.string.admin_title_bookings
                AdminSection.USERS -> R.string.admin_title_users
            }
        )

        binding.progressAdmin.visibility = if (state.loading) View.VISIBLE else View.GONE

        state.message?.let { Toast.makeText(requireContext(), it, Toast.LENGTH_SHORT).show() }
        state.error?.let { Toast.makeText(requireContext(), it, Toast.LENGTH_LONG).show() }
        if (state.message != null || state.error != null) {
            viewModel.consumeFeedback()
        }

        if (!state.isAuthed) {
            binding.catalogSubTabs.visibility = View.GONE
            binding.adminSearchSection.visibility = View.GONE
            binding.adminContent.removeAllViews()
            showLoginDialog()
            return
        }
        loginDialog?.dismiss()
        loginDialog = null

        val isDashboard = state.section == AdminSection.DASHBOARD
        binding.catalogSubTabs.visibility =
            if (state.section == AdminSection.CATALOG) View.VISIBLE else View.GONE
        binding.adminSearchSection.visibility = if (isDashboard) View.GONE else View.VISIBLE
        binding.btnAdminAdd.visibility =
            if (state.section == AdminSection.CATALOG) View.VISIBLE else View.GONE

        if (state.section == AdminSection.CATALOG) {
            renderCatalogSubTabs(state.catalogType)
        }
        renderFilterChips(state)
        renderContent(state)
    }

    private fun renderCatalogSubTabs(selected: CatalogType) {
        val ctx = requireContext()
        val mapping = listOf(
            binding.subTabDestinations to CatalogType.DESTINATIONS,
            binding.subTabHotels to CatalogType.HOTELS,
            binding.subTabServices to CatalogType.SERVICES
        )
        mapping.forEach { (tabView, type) ->
            if (type == selected) {
                tabView.setBackgroundResource(R.drawable.bg_rounded_12)
                tabView.setTextColor(ContextCompat.getColor(ctx, R.color.waygo_blue))
            } else {
                tabView.background = null
                tabView.setTextColor(ContextCompat.getColor(ctx, R.color.waygo_text_secondary))
            }
        }
    }

    private fun renderFilterChips(state: AdminUiState) {
        val container = binding.adminFilterChips
        container.removeAllViews()
        when (state.section) {
            AdminSection.BOOKINGS -> {
                binding.adminFilterScroll.visibility = View.VISIBLE
                val options = listOf(
                    "Tất cả", "Chờ xác nhận", "Chờ thanh toán",
                    "Đã xác nhận", "Đã thanh toán", "Đã hoàn thành", "Đã hủy"
                )
                options.forEach { opt ->
                    container.addView(buildFilterPill(opt, opt == state.bookingStatusFilter) {
                        viewModel.setBookingStatusFilter(opt)
                    })
                }
            }
            AdminSection.USERS -> {
                binding.adminFilterScroll.visibility = View.VISIBLE
                val options = listOf("Tất cả", "Admin", "Người dùng")
                options.forEach { opt ->
                    container.addView(buildFilterPill(opt, opt == state.userRoleFilter) {
                        viewModel.setUserRoleFilter(opt)
                    })
                }
            }
            else -> binding.adminFilterScroll.visibility = View.GONE
        }
    }

    private fun buildFilterPill(label: String, selected: Boolean, onClick: () -> Unit): TextView {
        val ctx = requireContext()
        return TextView(ctx).apply {
            text = label
            textSize = 12f
            isClickable = true
            isFocusable = true
            setPadding(dp(14), dp(7), dp(14), dp(7))
            setBackgroundResource(if (selected) R.drawable.bg_badge_blue else R.drawable.bg_badge_gray)
            setTextColor(ContextCompat.getColor(ctx, if (selected) R.color.waygo_blue else R.color.waygo_text_secondary))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.WRAP_CONTENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { marginEnd = dp(8) }
            setOnClickListener { onClick() }
        }
    }

    private fun renderContent(state: AdminUiState) {
        val container = binding.adminContent
        container.removeAllViews()
        val query = state.searchQuery.trim().lowercase(Locale.ROOT)

        when (state.section) {
            AdminSection.DASHBOARD -> renderDashboard(state)
            AdminSection.CATALOG -> when (state.catalogType) {
                CatalogType.DESTINATIONS -> {
                    val filtered = state.destinations.filter {
                        query.isEmpty() || containsQuery(query, it.name, it.place, it.id, it.topLabel)
                    }
                    binding.tvAdminCount.text = "Hiển thị ${filtered.size} / ${state.destinations.size} điểm đến"
                    filtered.forEach { d ->
                        addDataRow(
                            title = d.name,
                            sub = "${d.place} · Giá từ ${d.price}",
                            meta = "Mã: ${d.id}",
                            badge = "★ ${d.rating}",
                            badgeBg = R.drawable.bg_badge_blue,
                            badgeTextColor = R.color.waygo_blue,
                            primaryLabel = "Sửa",
                            onPrimary = { showDestinationForm(d) },
                            onDelete = { confirmDelete("điểm đến \"${d.name}\"") { viewModel.deleteDestination(d.id) } }
                        )
                    }
                }
                CatalogType.HOTELS -> {
                    val filtered = state.hotels.filter {
                        query.isEmpty() || containsQuery(query, it.name, it.area, it.destinationId, it.badge)
                    }
                    binding.tvAdminCount.text = "Hiển thị ${filtered.size} / ${state.hotels.size} khách sạn"
                    filtered.forEach { h ->
                        addDataRow(
                            title = h.name,
                            sub = "${h.area} · ${formatMoney(h.price)}/đêm",
                            meta = "Điểm đến: ${h.destinationId} · ${h.amenity}",
                            badge = "★ ${h.rating}",
                            badgeBg = R.drawable.bg_badge_amber,
                            badgeTextColor = R.color.waygo_warning,
                            primaryLabel = "Sửa",
                            onPrimary = { showHotelForm(h) },
                            onDelete = { confirmDelete("khách sạn \"${h.name}\"") { viewModel.deleteHotel(h.id) } }
                        )
                    }
                }
                CatalogType.SERVICES -> {
                    val filtered = state.services.filter {
                        query.isEmpty() || containsQuery(query, it.title, it.category, it.destinationId, it.note)
                    }
                    binding.tvAdminCount.text = "Hiển thị ${filtered.size} / ${state.services.size} dịch vụ"
                    filtered.forEach { s ->
                        addDataRow(
                            title = s.title,
                            sub = "${s.price} · ${s.note}",
                            meta = "Điểm đến: ${s.destinationId} · ★ ${s.rating}",
                            badge = s.category,
                            badgeBg = R.drawable.bg_badge_indigo,
                            badgeTextColor = R.color.cat_violet,
                            primaryLabel = "Sửa",
                            onPrimary = { showServiceForm(s) },
                            onDelete = { confirmDelete("dịch vụ \"${s.title}\"") { viewModel.deleteService(s.id) } }
                        )
                    }
                }
            }
            AdminSection.BOOKINGS -> {
                val filtered = state.bookings.filter { b ->
                    val matchFilter = state.bookingStatusFilter == "Tất cả" || b.status == state.bookingStatusFilter
                    val matchQuery = query.isEmpty() || containsQuery(query, b.service, b.tripId, b.status, b.id)
                    matchFilter && matchQuery
                }
                binding.tvAdminCount.text = "Hiển thị ${filtered.size} / ${state.bookings.size} đơn đặt chỗ"
                filtered.forEach { b ->
                    val (bg, fg) = bookingStatusColors(b.status)
                    addDataRow(
                        title = b.service,
                        sub = "Giá: ${b.price}",
                        meta = "Mã: ${b.id} · Chuyến: ${b.tripId}",
                        badge = b.status,
                        badgeBg = bg,
                        badgeTextColor = fg,
                        primaryLabel = "Cập nhật trạng thái",
                        onPrimary = { showStatusPicker(b.id, b.status) },
                        onDelete = null
                    )
                }
            }
            AdminSection.USERS -> {
                val filtered = state.users.filter { u ->
                    val isAdmin = u.role == "admin"
                    val matchFilter = when (state.userRoleFilter) {
                        "Admin" -> isAdmin
                        "Người dùng" -> !isAdmin
                        else -> true
                    }
                    val matchQuery = query.isEmpty() || containsQuery(query, u.displayName, u.email, u.id, u.phone)
                    matchFilter && matchQuery
                }
                binding.tvAdminCount.text = "Hiển thị ${filtered.size} / ${state.users.size} tài khoản"
                filtered.forEach { u -> addUserRow(u) }
            }
        }

        if (container.childCount == 0 && !state.loading) {
            container.addView(TextView(requireContext()).apply {
                text = "Không có dữ liệu phù hợp"
                setTextColor(ContextCompat.getColor(requireContext(), R.color.waygo_text_secondary))
                textSize = 13f
                setPadding(dp(4), dp(16), dp(4), dp(16))
            })
        }
    }

    // ---------- Dashboard ----------

    private fun renderDashboard(state: AdminUiState) {
        val s = state.stats ?: return
        val ctx = requireContext()

        // 1. Revenue Hero Banner
        val revenueCard = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setBackgroundResource(R.drawable.bg_admin_revenue)
            setPadding(dp(20), dp(18), dp(20), dp(18))
        }
        revenueCard.addView(TextView(ctx).apply {
            text = "DOANH THU THỰC TẾ"
            textSize = 11f
            letterSpacing = 0.08f
            setTextColor(0xFFE0E7FF.toInt())
        })
        revenueCard.addView(TextView(ctx).apply {
            text = formatMoney(s.revenue)
            textSize = 30f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(ContextCompat.getColor(ctx, R.color.white))
            setPadding(0, dp(4), 0, dp(4))
        })
        revenueCard.addView(TextView(ctx).apply {
            text = "Tính từ đơn đã thanh toán & hoàn thành · Tổng ${s.bookings} đơn đặt chỗ"
            textSize = 12f
            setTextColor(0xFFE0F2FE.toInt())
        })
        binding.adminContent.addView(revenueCard)

        // 2. KPI 2-column Grid
        val row1 = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        row1.addView(
            createKpiCard(
                label = "Điểm đến",
                value = s.destinations,
                iconRes = R.drawable.ic_map,
                iconTint = R.color.waygo_blue,
                iconBgTint = R.color.waygo_blue_soft
            ) {
                clearSearchField()
                viewModel.selectCatalogType(CatalogType.DESTINATIONS)
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        )
        row1.addView(
            createKpiCard(
                label = "Khách sạn",
                value = s.hotels,
                iconRes = R.drawable.ic_hotel,
                iconTint = R.color.cat_orange,
                iconBgTint = R.color.cat_orange_bg
            ) {
                clearSearchField()
                viewModel.selectCatalogType(CatalogType.HOTELS)
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(6) }
        )
        binding.adminContent.addView(row1)

        val row2 = LinearLayout(ctx).apply {
            orientation = LinearLayout.HORIZONTAL
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        }
        row2.addView(
            createKpiCard(
                label = "Dịch vụ",
                value = s.services,
                iconRes = R.drawable.ic_sparkle,
                iconTint = R.color.cat_violet,
                iconBgTint = R.color.cat_violet_bg
            ) {
                clearSearchField()
                viewModel.selectCatalogType(CatalogType.SERVICES)
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginEnd = dp(6) }
        )
        row2.addView(
            createKpiCard(
                label = "Người dùng",
                value = s.users,
                iconRes = R.drawable.ic_person,
                iconTint = R.color.waygo_success,
                iconBgTint = R.color.waygo_success_soft
            ) {
                clearSearchField()
                viewModel.selectSection(AdminSection.USERS)
            },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f).apply { marginStart = dp(6) }
        )
        binding.adminContent.addView(row2)

        binding.adminContent.addView(
            createKpiCard(
                label = "Đơn đặt chỗ cần quản lý",
                value = s.bookings,
                iconRes = R.drawable.ic_ticket,
                iconTint = R.color.waygo_coral,
                iconBgTint = R.color.waygo_coral_soft
            ) {
                clearSearchField()
                viewModel.selectSection(AdminSection.BOOKINGS)
            },
            LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(10) }
        )

        // 3. Booking Status Progress Bars Card
        val statusCard = createSectionCard("Trạng thái đơn đặt chỗ") { inner ->
            val total = s.bookings.coerceAtLeast(1)
            if (s.bookingsByStatus.isEmpty()) {
                inner.addView(mutedNote("Chưa có đơn đặt chỗ nào"))
            } else {
                s.bookingsByStatus.forEach { (status, count) ->
                    val pct = (count * 100 / total).coerceIn(0, 100)
                    val (_, colorRes) = bookingStatusColors(status)
                    val bar = ItemAdminBarBinding.inflate(layoutInflater, inner, false)
                    bar.tvBarLabel.text = status
                    bar.tvBarValue.text = "$count ($pct%)"
                    bar.barProgress.progress = pct
                    bar.barProgress.progressTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, colorRes))
                    inner.addView(bar.root)
                }
            }
        }
        binding.adminContent.addView(statusCard)

        // 4. Top Saved Destinations Card
        val topCard = createSectionCard("Điểm đến được lưu nhiều nhất") { inner ->
            if (s.topDestinations.isEmpty()) {
                inner.addView(mutedNote("Chưa có lượt lưu nào"))
            } else {
                val maxSaves = s.topDestinations.maxOf { it.saves }.coerceAtLeast(1)
                s.topDestinations.forEachIndexed { index, dest ->
                    val pct = (dest.saves * 100 / maxSaves).coerceIn(0, 100)
                    val bar = ItemAdminBarBinding.inflate(layoutInflater, inner, false)
                    bar.tvBarLabel.text = "#${index + 1} · ${dest.name}"
                    bar.tvBarValue.text = "${dest.saves} lượt lưu"
                    bar.barProgress.progress = pct
                    bar.barProgress.progressTintList = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.cat_violet))
                    inner.addView(bar.root)
                }
            }
        }
        binding.adminContent.addView(topCard)

        // 5. System Tools (Reset Demo)
        val systemCard = createSectionCard("Công cụ hệ thống") { inner ->
            inner.addView(mutedNote("Khôi phục toàn bộ dữ liệu mẫu trên Firestore (8 collections, 92 bản ghi) khi cần chạy lại kịch bản thuyết trình."))
            val btnReset = MaterialButton(ctx, null, com.google.android.material.R.attr.materialButtonOutlinedStyle).apply {
                text = getString(R.string.admin_reset_demo)
                isAllCaps = false
                setTextColor(ContextCompat.getColor(ctx, R.color.waygo_blue))
                strokeColor = ColorStateList.valueOf(ContextCompat.getColor(ctx, R.color.waygo_blue))
                strokeWidth = dp(1)
                cornerRadius = dp(24)
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { topMargin = dp(12) }
                setOnClickListener { confirmResetDemo() }
            }
            inner.addView(btnReset)
        }
        binding.adminContent.addView(systemCard)
    }

    private fun createKpiCard(
        label: String,
        value: Int,
        iconRes: Int,
        iconTint: Int,
        iconBgTint: Int,
        onClick: () -> Unit
    ): View {
        val ctx = requireContext()
        val kpi = ItemAdminKpiBinding.inflate(layoutInflater)
        kpi.tvKpiValue.text = value.toString()
        kpi.tvKpiLabel.text = label
        kpi.kpiIcon.setImageResource(iconRes)
        kpi.kpiIcon.setColorFilter(ContextCompat.getColor(ctx, iconTint))
        ViewCompat.setBackgroundTintList(kpi.kpiIconBg, ContextCompat.getColorStateList(ctx, iconBgTint))
        kpi.root.setOnClickListener { onClick() }
        return kpi.root
    }

    private fun createSectionCard(title: String, populate: (LinearLayout) -> Unit): MaterialCardView {
        val ctx = requireContext()
        val card = MaterialCardView(ctx).apply {
            radius = dp(18).toFloat()
            cardElevation = 0f
            strokeWidth = dp(1)
            strokeColor = ContextCompat.getColor(ctx, R.color.waygo_outline)
            setCardBackgroundColor(ContextCompat.getColor(ctx, R.color.waygo_surface))
            layoutParams = LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT,
                ViewGroup.LayoutParams.WRAP_CONTENT
            ).apply { topMargin = dp(12) }
        }
        val inner = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(14), dp(16), dp(14))
        }
        inner.addView(TextView(ctx).apply {
            text = title
            textSize = 15f
            setTypeface(typeface, android.graphics.Typeface.BOLD)
            setTextColor(ContextCompat.getColor(ctx, R.color.waygo_text_primary))
            setPadding(0, 0, 0, dp(8))
        })
        populate(inner)
        card.addView(inner)
        return card
    }

    private fun mutedNote(textValue: String): TextView = TextView(requireContext()).apply {
        text = textValue
        textSize = 12f
        setTextColor(ContextCompat.getColor(requireContext(), R.color.waygo_text_secondary))
    }

    // ---------- Row builders ----------

    private fun addUserRow(u: User) {
        val isAdmin = u.role == "admin"
        val name = u.displayName?.takeIf { it.isNotBlank() } ?: u.email
        addDataRow(
            title = name,
            sub = u.email,
            meta = "Mã: ${u.id}${u.phone?.let { " · SĐT: $it" }.orEmpty()}",
            badge = if (isAdmin) "ADMIN" else "USER",
            badgeBg = if (isAdmin) R.drawable.bg_badge_indigo else R.drawable.bg_badge_gray,
            badgeTextColor = if (isAdmin) R.color.cat_violet else R.color.waygo_text_secondary,
            avatarInitials = initialsFor(name),
            primaryLabel = if (isAdmin) "Hạ xuống user" else "Cấp quyền admin",
            onPrimary = { viewModel.setRole(u.id, if (isAdmin) "user" else "admin") },
            onDelete = { confirmDelete("người dùng \"${u.email}\"") { viewModel.deleteUser(u.id) } }
        )
    }

    private fun addDataRow(
        title: String,
        sub: String,
        meta: String? = null,
        badge: String? = null,
        badgeBg: Int = R.drawable.bg_badge_blue,
        badgeTextColor: Int = R.color.waygo_blue,
        avatarInitials: String? = null,
        primaryLabel: String?,
        onPrimary: (() -> Unit)?,
        onDelete: (() -> Unit)?
    ) {
        val ctx = requireContext()
        val row = ItemAdminRowBinding.inflate(layoutInflater, binding.adminContent, false)
        row.tvRowTitle.text = title
        row.tvRowSub.text = sub

        if (!meta.isNullOrBlank()) {
            row.tvRowMeta.visibility = View.VISIBLE
            row.tvRowMeta.text = meta
        }
        if (!avatarInitials.isNullOrBlank()) {
            row.tvRowAvatar.visibility = View.VISIBLE
            row.tvRowAvatar.text = avatarInitials
        }
        if (!badge.isNullOrBlank()) {
            row.tvRowBadge.visibility = View.VISIBLE
            row.tvRowBadge.text = badge
            row.tvRowBadge.setBackgroundResource(badgeBg)
            row.tvRowBadge.setTextColor(ContextCompat.getColor(ctx, badgeTextColor))
        }

        if (primaryLabel != null && onPrimary != null) {
            row.btnRowPrimary.text = primaryLabel
            row.btnRowPrimary.setOnClickListener { onPrimary() }
        } else {
            row.btnRowPrimary.visibility = View.GONE
        }

        if (onDelete != null) {
            row.btnRowDanger.setOnClickListener { onDelete() }
        } else {
            row.btnRowDanger.visibility = View.GONE
        }

        if (row.btnRowPrimary.visibility == View.GONE && row.btnRowDanger.visibility == View.GONE) {
            row.rowActions.visibility = View.GONE
        }
        binding.adminContent.addView(row.root)
    }

    // ---------- Re-auth & Logout ----------

    private fun showLoginDialog() {
        if (loginDialog?.isShowing == true) return
        val emailInput = EditText(requireContext()).apply {
            hint = "Email admin"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_EMAIL_ADDRESS
        }
        val passwordInput = EditText(requireContext()).apply {
            hint = "Mật khẩu admin"
            inputType = InputType.TYPE_CLASS_TEXT or InputType.TYPE_TEXT_VARIATION_PASSWORD
        }
        val layout = LinearLayout(requireContext()).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(24), dp(8), dp(24), 0)
            addView(emailInput)
            addView(passwordInput)
        }
        viewLifecycleOwner.lifecycleScope.launch {
            val savedEmail = AppContainer.getSessionManager().activeUserEmail().orEmpty()
            val repo = AppContainer.getRepository()
            val current = repo.getUserById(repo.currentUserId()).first()
            if (emailInput.text.isNullOrBlank()) {
                emailInput.setText(current?.email?.takeIf { it.isNotBlank() } ?: savedEmail)
            }
        }
        val dialog = MaterialAlertDialogBuilder(requireContext())
            .setTitle("Xác thực lại phiên Admin")
            .setMessage("Phiên quản trị đã hết hạn hoặc bị đóng. Vui lòng nhập mật khẩu admin để tiếp tục.")
            .setView(layout)
            .setCancelable(false)
            .setPositiveButton("Tiếp tục", null)
            .setNegativeButton("Đăng xuất") { _, _ ->
                AppContainer.getRepository().logout()
                (requireActivity() as MainActivity).onLoggedOut()
            }
            .create()
        dialog.setOnShowListener {
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val email = emailInput.text.toString().trim()
                val password = passwordInput.text.toString()
                if (email.isBlank() || password.isBlank()) {
                    Toast.makeText(requireContext(), "Nhập đủ email và mật khẩu", Toast.LENGTH_SHORT).show()
                } else {
                    viewModel.login(email, password)
                }
            }
        }
        loginDialog = dialog
        dialog.show()
    }

    private fun confirmAdminLogout() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Đăng xuất quản trị")
            .setMessage("Bạn muốn đăng xuất khỏi tài khoản Admin?")
            .setPositiveButton("Đăng xuất") { _, _ ->
                AppContainer.getRepository().logout()
                Toast.makeText(requireContext(), "Đã đăng xuất tài khoản", Toast.LENGTH_SHORT).show()
                (requireActivity() as MainActivity).onLoggedOut()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun confirmResetDemo() {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Khôi phục dữ liệu mẫu")
            .setMessage("Xóa các thay đổi tạm thời trên Firestore và khôi phục lại 92 bản ghi mẫu chuẩn?")
            .setPositiveButton("Khôi phục") { _, _ -> viewModel.resetDemoData() }
            .setNegativeButton("Hủy", null)
            .show()
    }

    // ---------- Forms ----------

    private fun onAddClicked() {
        when (viewModel.state.value.catalogType) {
            CatalogType.DESTINATIONS -> showDestinationForm(null)
            CatalogType.HOTELS -> showHotelForm(null)
            CatalogType.SERVICES -> showServiceForm(null)
        }
    }

    private fun showDestinationForm(item: Destination?) {
        showForm(
            title = if (item == null) "Thêm điểm đến" else "Sửa điểm đến",
            fields = listOf(
                FormField("id", "Mã (để trống sẽ tự tạo từ tên)", item?.id.orEmpty(), enabled = item == null),
                FormField("name", "Tên điểm đến", item?.name.orEmpty()),
                FormField("place", "Địa điểm (tỉnh/thành)", item?.place.orEmpty()),
                FormField("rating", "Đánh giá (vd 4.8)", item?.rating ?: "4.5"),
                FormField("price", "Giá (vd 3.5tr)", item?.price.orEmpty()),
                FormField("match", "Độ phù hợp (vd 92%)", item?.match.orEmpty()),
                FormField("reason", "Lý do gợi ý", item?.reason.orEmpty()),
                FormField("topLabel", "Nhãn nổi bật", item?.topLabel.orEmpty()),
                FormField("imageUrl", "Link ảnh (không bắt buộc)", item?.imageUrl.orEmpty())
            )
        ) { v ->
            if (v["name"].isNullOrBlank() || v["place"].isNullOrBlank()) return@showForm "Tên và địa điểm là bắt buộc"
            val id = item?.id ?: v["id"].orEmpty().ifBlank { slugify(v["name"].orEmpty()) }
            val dest = (item ?: Destination(
                id = id, name = "", place = "", rating = "", price = "", match = "", reason = "", topLabel = ""
            )).copy(
                id = id,
                name = v["name"].orEmpty(),
                place = v["place"].orEmpty(),
                rating = v["rating"].orEmpty(),
                price = v["price"].orEmpty(),
                match = v["match"].orEmpty(),
                reason = v["reason"].orEmpty(),
                topLabel = v["topLabel"].orEmpty(),
                imageUrl = v["imageUrl"]?.ifBlank { null }
            )
            viewModel.saveDestination(dest, item == null)
            null
        }
    }

    private fun showHotelForm(item: Hotel?) {
        showForm(
            title = if (item == null) "Thêm khách sạn" else "Sửa khách sạn",
            fields = listOf(
                FormField("destinationId", "Mã điểm đến (vd danang)", item?.destinationId.orEmpty()),
                FormField("name", "Tên khách sạn", item?.name.orEmpty()),
                FormField("area", "Khu vực", item?.area.orEmpty()),
                FormField("rating", "Đánh giá (vd 4.7)", item?.rating ?: "4.5"),
                FormField("reviews", "Số đánh giá (vd 1.2k)", item?.reviews.orEmpty()),
                FormField("price", "Giá / đêm (VND)", item?.price?.toString().orEmpty(), numeric = true),
                FormField("oldPrice", "Giá gốc (VND)", item?.oldPrice?.toString().orEmpty(), numeric = true),
                FormField("badge", "Nhãn (vd Ưu đãi)", item?.badge.orEmpty()),
                FormField("amenity", "Tiện nghi", item?.amenity.orEmpty())
            )
        ) { v ->
            if (v["name"].isNullOrBlank()) return@showForm "Tên khách sạn là bắt buộc"
            val price = v["price"]?.toLongOrNull() ?: return@showForm "Giá phải là số"
            val oldPrice = v["oldPrice"]?.toLongOrNull() ?: price
            val hotel = (item ?: Hotel(
                id = "hotel_${System.currentTimeMillis()}", name = "", area = "", rating = "", reviews = "",
                price = 0, oldPrice = 0, badge = "", amenity = ""
            )).copy(
                destinationId = v["destinationId"].orEmpty(),
                name = v["name"].orEmpty(),
                area = v["area"].orEmpty(),
                rating = v["rating"].orEmpty(),
                reviews = v["reviews"].orEmpty(),
                price = price,
                oldPrice = oldPrice,
                badge = v["badge"].orEmpty(),
                amenity = v["amenity"].orEmpty()
            )
            viewModel.saveHotel(hotel, item == null)
            null
        }
    }

    private fun showServiceForm(item: ServiceItem?) {
        showForm(
            title = if (item == null) "Thêm dịch vụ" else "Sửa dịch vụ",
            fields = listOf(
                FormField("category", "Danh mục (Khách sạn/Vé máy bay/Tour/Ẩm thực/Trải nghiệm ẩn)", item?.category.orEmpty()),
                FormField("destinationId", "Mã điểm đến (vd danang)", item?.destinationId.orEmpty()),
                FormField("title", "Tên dịch vụ", item?.title.orEmpty()),
                FormField("note", "Mô tả ngắn", item?.note.orEmpty()),
                FormField("price", "Giá (vd 790.000đ)", item?.price.orEmpty()),
                FormField("rating", "Đánh giá", item?.rating ?: "4.8"),
                FormField("imageUrl", "Link ảnh (không bắt buộc)", item?.imageUrl.orEmpty())
            )
        ) { v ->
            if (v["title"].isNullOrBlank() || v["category"].isNullOrBlank()) {
                return@showForm "Danh mục và tên dịch vụ là bắt buộc"
            }
            val service = (item ?: ServiceItem(
                id = "service_${System.currentTimeMillis()}", title = "", note = "", price = ""
            )).copy(
                category = v["category"].orEmpty(),
                destinationId = v["destinationId"].orEmpty(),
                title = v["title"].orEmpty(),
                note = v["note"].orEmpty(),
                price = v["price"].orEmpty(),
                rating = v["rating"].orEmpty(),
                imageUrl = v["imageUrl"]?.ifBlank { null }
            )
            viewModel.saveService(service, item == null)
            null
        }
    }

    /** Hộp thoại form Material 3 OutlinedBox. onSubmit trả về thông báo lỗi hoặc null nếu hợp lệ. */
    private fun showForm(title: String, fields: List<FormField>, onSubmit: (Map<String, String>) -> String?) {
        val ctx = requireContext()
        val inputs = LinkedHashMap<String, EditText>()
        val layout = LinearLayout(ctx).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(20), dp(8), dp(20), dp(4))
        }
        val radius = dp(14).toFloat()
        fields.forEach { f ->
            val til = TextInputLayout(ctx).apply {
                boxBackgroundMode = TextInputLayout.BOX_BACKGROUND_OUTLINE
                setBoxCornerRadii(radius, radius, radius, radius)
                hint = f.label
                layoutParams = LinearLayout.LayoutParams(
                    ViewGroup.LayoutParams.MATCH_PARENT,
                    ViewGroup.LayoutParams.WRAP_CONTENT
                ).apply { bottomMargin = dp(10) }
            }
            val input = TextInputEditText(til.context).apply {
                setText(f.value)
                isEnabled = f.enabled
                textSize = 14f
                inputType = if (f.numeric) InputType.TYPE_CLASS_NUMBER else InputType.TYPE_CLASS_TEXT
            }
            til.addView(input)
            inputs[f.key] = input
            layout.addView(til)
        }
        val scroll = ScrollView(ctx).apply { addView(layout) }
        val dialog = MaterialAlertDialogBuilder(ctx)
            .setTitle(title)
            .setView(scroll)
            .setPositiveButton("Lưu", null)
            .setNegativeButton("Hủy", null)
            .create()
        dialog.setOnShowListener {
            dialog.getButton(androidx.appcompat.app.AlertDialog.BUTTON_POSITIVE).setOnClickListener {
                val values = inputs.mapValues { it.value.text.toString().trim() }
                val error = onSubmit(values)
                if (error == null) {
                    dialog.dismiss()
                } else {
                    Toast.makeText(ctx, error, Toast.LENGTH_SHORT).show()
                }
            }
        }
        dialog.show()
    }

    private fun showStatusPicker(bookingId: String, current: String) {
        val statuses = arrayOf("Chờ xác nhận", "Chờ thanh toán", "Đã xác nhận", "Đã thanh toán", "Đã hoàn thành", "Đã hủy")
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Cập nhật trạng thái đơn")
            .setSingleChoiceItems(statuses, statuses.indexOf(current)) { dialog, which ->
                viewModel.updateBookingStatus(bookingId, statuses[which])
                dialog.dismiss()
            }
            .setNegativeButton("Hủy", null)
            .show()
    }

    private fun confirmDelete(what: String, onConfirm: () -> Unit) {
        MaterialAlertDialogBuilder(requireContext())
            .setTitle("Xác nhận xóa")
            .setMessage("Bạn chắc chắn muốn xóa $what?")
            .setPositiveButton("Xóa") { _, _ -> onConfirm() }
            .setNegativeButton("Hủy", null)
            .show()
    }

    // ---------- Helpers ----------

    private fun updateThemeIcon() {
        val isNight = (requireActivity() as MainActivity).isNightMode()
        binding.btnAdminTheme.setImageResource(if (isNight) R.drawable.ic_sun else R.drawable.ic_moon)
    }

    private fun bookingStatusColors(status: String): Pair<Int, Int> = when {
        status.equals("Đã thanh toán", true) || status.equals("Đã hoàn thành", true) ->
            R.drawable.bg_badge_green to R.color.waygo_success
        status.equals("Đã xác nhận", true) ->
            R.drawable.bg_badge_blue to R.color.waygo_blue
        status.equals("Đã hủy", true) ->
            R.drawable.bg_badge_coral to R.color.waygo_danger
        else ->
            R.drawable.bg_badge_amber to R.color.waygo_warning
    }

    private fun containsQuery(query: String, vararg values: String?): Boolean =
        values.any { it?.lowercase(Locale.ROOT)?.contains(query) == true }

    private fun initialsFor(name: String): String {
        val parts = name.trim().split("\\s+".toRegex()).filter { it.isNotBlank() }
        return when {
            parts.isEmpty() -> "WG"
            parts.size == 1 -> parts.first().take(2).uppercase()
            else -> "${parts.first().first()}${parts.last().first()}".uppercase()
        }
    }

    private fun dp(value: Int): Int = (value * resources.displayMetrics.density).toInt()

    private fun formatMoney(value: Long): String =
        String.format(Locale.US, "%,d", value).replace(',', '.') + "đ"

    private fun slugify(name: String): String {
        val noAccent = Normalizer.normalize(name, Normalizer.Form.NFD)
            .replace("\\p{InCombiningDiacriticalMarks}+".toRegex(), "")
            .replace('đ', 'd').replace('Đ', 'D')
        return noAccent.lowercase(Locale.ROOT).replace("[^a-z0-9]+".toRegex(), "")
            .ifBlank { "dest_${System.currentTimeMillis()}" }
    }

    override fun onDestroyView() {
        loginDialog?.dismiss()
        loginDialog = null
        super.onDestroyView()
        _binding = null
    }
}
