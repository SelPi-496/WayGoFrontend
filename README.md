# WayGoFrontend

Ứng dụng Android lập kế hoạch & đặt dịch vụ du lịch **WayGo**, xây dựng bằng **Kotlin (MVVM + Repository Pattern + ViewBinding + Navigation Component)**, kết hợp **Room SQLite (Offline Cache)**, **Firebase Authentication**, **Spring Boot REST API (`WayGoBackend`)**, **Cloud Firestore** và **Google Gemini AI (`gemini-3.5-flash-lite`)**.

---

## 1. Thông tin dự án

- **Ngôn ngữ:** Kotlin
- **Min SDK:** 24 | **Compile SDK:** 37 | **Target SDK:** 34
- **Application ID:** `com.example.waygo` (khớp với `app/google-services.json`)
- **Namespace:** `com.example.waygofrontend`
- **Database local:** Room SQLite (`waygo_database`, `version = 4`, 5 bảng + `Converters`) & `SessionManager` (`SharedPreferences` lưu phiên đăng nhập)
- **Authentication:** Màn hình Đăng nhập / Đăng ký / Quên mật khẩu (`AuthFragment`) kết hợp Firebase Auth Client & xác thực PBKDF2 qua Backend (`/api/users/login`, `/api/users/register`)
- **Networking:** Retrofit 2 + OkHttp Logging Interceptor (timeout 20s–30s cho các tác vụ Gemini AI)
- **Backend:** `WayGoBackend` (cùng thư mục gốc với `WayGoFrontend`, chạy trên port `8080`)

---

## 2. Kiến trúc tổng thể

```text
UI Layer (14 Fragments + ViewModels + StateFlow)
      │
      ▼
RepositoryImpl (Single Source of Truth: Destination, Trip, Booking, User)
      ├── LocalDataSource (Room SQLite v3 — 5 bảng: users, destinations, trips, bookings, sync_status)
      ├── FirebaseAuthHelper (Firebase Auth Client)
      └── RemoteDataSource (Retrofit API → http://10.0.2.2:8080/api/)
            │
            ▼
      Spring Boot Backend (WayGoBackend — 9 Controllers)
            ├── FirebaseService ──► Cloud Firestore (8 Collections, 92 bản ghi mẫu)
            └── GeminiService   ──► Google Gemini API (gemini-3.5-flash-lite)
```

---

## 3. Cấu trúc các Module chính

| Package | Thành phần & Vai trò |
|---|---|
| `data/model/` | `Destination`, `Trip`, `Booking`, `User`, `Hotel`, `Activity`, `ServiceItem`, `Review`, `AuthRequests` (`LoginRequest`, `RegisterRequest`, `AuthResponse`), `AdminModels`, `ApiResponse`, `SyncStatus`, `Category`, `NoticeItem` |
| `data/local/` | `AppDatabase` (`version = 4`), `Converters` (`List<String>` ↔ CSV), `LocalDataSource`, `SessionManager`, và các DAO (`DestinationDao`, `TripDao`, `BookingDao`, `UserDao`, `SyncStatusDao`) |
| `data/firebase/` | `FirebaseAuthHelper` (đăng nhập, đăng ký, đăng xuất, gửi email quên mật khẩu, map `FirebaseUser` → `User`) |
| `data/remote/` | `RetrofitClient`, `AdminTokenStore`, `RemoteDataSource`, `api/WaygoApi` (đầy đủ endpoint cho 10 controllers) |
| `data/repository/` | `DestinationRepository`, `TripRepository`, `BookingRepository`, `UserRepository`, `RepositoryImpl` |
| `di/` | `AppContainer` (khởi tạo singleton), `ViewModelFactory` |
| `ui/state/` & `ui/viewmodel/` | Các lớp UI State (`ExploreUiState`, `DestinationsUiState`, `DestinationDetailUiState`, `TripsUiState`, `TripPlannerUiState`, `ItineraryUiState`, `BookingUiState`, `ProfileUiState`) và `ViewModel` tương ứng (`AuthViewModel`, `AdminViewModel`...) |
| `views/` | 16 Fragments: `AuthFragment`, `ExploreFragment`, `DestinationsFragment`, `DestinationDetailFragment`, `TripPlannerFragment`, `TripsFragment`, `ItineraryDetailFragment`, `AddActivityFragment`, `BookingListFragment`, `BookingDetailFragment`, `ServiceFragment`, `ProfileFragment`, `ProfileDetailFragment`, `AdminFragment`, `MapFragment`, `NotificationsFragment` |

---

## 4. Cơ sở dữ liệu (Room SQLite ↔ Cloud Firestore)

### 4.1. Room SQLite trên thiết bị Android (5 bảng — Offline Cache)
- `users`: thông tin tài khoản hiện tại, số điện thoại (`phone`), danh sách ID điểm đến & khách sạn yêu thích (`savedDestinationIds`, `savedHotelIds`).
- `destinations`: cache 8 điểm đến du lịch.
- `trips`: cache các chuyến đi của người dùng.
- `bookings`: cache các đơn đặt chỗ để xem lại khi ngoại tuyến.
- `sync_status`: đánh dấu trạng thái đồng bộ `SYNCED` / `PENDING` theo từng bảng và bản ghi.

### 4.2. Cloud Firestore thông qua Spring Boot API (8 Collections — 92 bản ghi mẫu)
- `destinations` (8), `users` (5), `trips` (6), `bookings` (8), `hotels` (19), `activities` (10), `services` (30), `reviews` (6).
- Mỗi điểm đến trong 8 `destinations` đều có khách sạn (`hotels`) và dịch vụ (`services`); đặt chỗ (`bookings`) gắn chặt theo `tripId` (chuyển/xóa kế hoạch đồng bộ đặt chỗ và cascade-delete).

---

## 5. Ba tính năng Google Gemini AI tích hợp

1. **WAYGO AI — Gợi ý 3 điểm đến phù hợp (`TripPlannerFragment`):**
   - Thu thập ngày đi/về, người đi cùng, ngân sách (`1–10` triệu), sở thích (`moods`) và câu mô tả tự nhiên (`note`).
   - Gọi `GET /api/destinations/recommend` → Backend gửi danh sách điểm đến kèm yêu cầu người dùng lên `gemini-3.5-flash-lite` → trả về Top 3 điểm đến kèm `% hợp` và lời giải thích riêng do Gemini viết.
2. **Gemini AI — Tự động sinh lịch trình hoạt động trong ngày (`ItineraryDetailFragment`, `AddActivityFragment`):**
   - Bấm **"✨ Nhờ Gemini AI tạo lịch trình ngày này"** (hoặc thẻ **"Gợi ý thông minh"** trong màn hình thêm hoạt động).
   - Gọi `POST /api/activities/generate-ai?destinationId=...&day=...` → Gemini tự tạo 3 hoạt động thực tế trong ngày (giờ, tên hoạt động, địa điểm, chi phí), lưu vào Firestore và hiển thị ngay lên timeline.
3. **Trợ lý Chat Du lịch Gemini AI (`ProfileDetailFragment` → *Trợ giúp & hỗ trợ*):**
   - Bấm **"Bắt đầu trò chuyện"** để mở hộp thoại chat hỏi đáp trực tiếp về điểm đến, ẩm thực, lịch trình, chi phí qua `POST /api/users/chat`.

---

## 6. Danh sách API Endpoints sử dụng

| Nhóm | Endpoints chính |
|---|---|
| **Destinations** | `GET /api/destinations?keyword=...`, `GET /api/destinations/recommend`, `GET /api/destinations/{id}` |
| **Trips** | `GET /api/trips?userId=...`, `GET /api/trips/{id}`, `POST /api/trips`, `PUT /api/trips/{id}`, `DELETE /api/trips/{id}` |
| **Activities** | `GET /api/activities?destinationId=...&day=...`, `POST /api/activities`, `POST /api/activities/generate-ai`, `PUT /api/activities/{id}`, `DELETE /api/activities/{id}` |
| **Hotels & Services** | `GET /api/hotels?destinationId=...`, `GET /api/hotels/{id}`, `GET /api/services?category=...&keyword=...` |
| **Bookings** | `GET /api/bookings?tripId=...`, `POST /api/bookings`, `PUT /api/bookings/{id}`, `DELETE /api/bookings/{id}` |
| **Reviews** | `GET /api/reviews?destinationId=...&userId=...`, `POST /api/reviews` |
| **Users, Auth & AI Chat** | `GET /api/users/{id}`, `POST /api/users`, `PUT /api/users/{id}`, `POST /api/users/login`, `POST /api/users/register`, `POST /api/users/{id}/favorites/destinations/{destId}`, `POST /api/users/{id}/favorites/hotels/{hotelId}`, `GET /api/users/{id}/favorites/destinations`, `POST /api/users/chat` |
| **Seed Demo** | `POST /api/seed?force=true` (Khôi phục 92 bản ghi mẫu chuẩn) |

---

## 7. Hướng dẫn cài đặt & chạy dự án

### Bước 1: Chạy Backend (`WayGoBackend`)
1. Mở thư mục dự án `WayGoBackend`.
2. Đảm bảo đã có file Firebase Admin SDK JSON tại `src/main/resources/waygo-firebase-admin.json`.
3. Copy `src/main/resources/application.properties.example` thành `src/main/resources/application.properties` *(đã được ignore khỏi Git)* và điền Google Gemini API Key của bạn:
   ```properties
   gemini.api.key=AIzaSy...
   ```
4. Khởi chạy Spring Boot server trên cổng `8080`:
   ```bash
   cd ../WayGoBackend
   ./gradlew bootRun
   ```

### Bước 2: Chạy Frontend (`WayGoFrontend`)
1. Mở dự án `WayGoFrontend` bằng **Android Studio**.
2. Kiểm tra `BASE_URL` trong [`RetrofitClient.kt`](app/src/main/java/com/example/waygofrontend/data/remote/RetrofitClient.kt):
   - **Android Emulator:** `http://10.0.2.2:8080/api/` *(đã cấu hình sẵn)*
   - **Thiết bị Android thật:** đổi thành `http://<IP_LAN_MAY_TINH>:8080/api/` và cho phép domain đó trong `res/xml/network_security_config.xml`.
3. Build & chạy app trên Emulator hoặc thiết bị thật (hoặc build APK qua `./gradlew assembleDebug`).

---

## 8. Kịch bản Demo Thuyết trình Báo cáo (7 bước)

1. **Reset dữ liệu mẫu trước khi demo:** Mở tab **Cá nhân → Cài đặt tài khoản → Khôi phục 92 bản ghi mẫu (Reset Demo)** để đảm bảo Firestore và Room SQLite về trạng thái chuẩn. Sau đó chọn/tạo **Kế hoạch (Trip)** hoặc dùng **Trip Picker** trên tab **Đặt chỗ** và nút **"Đặt khách sạn & dịch vụ cho chuyến này"** trong chi tiết lịch trình để đặt khách sạn/dịch vụ đúng theo điểm đến và số đêm của chuyến đi.
2. **Khám phá & Đánh giá cộng đồng:** Trên tab **Khám phá**, tìm kiếm điểm đến theo từ khóa, bấm tim lưu địa điểm yêu thích, vào chi tiết điểm đến để xem và gửi đánh giá mới.
3. **Gemini AI gợi ý chuyến đi:** Bấm banner **"Tìm chuyến đi hợp mood"** → chọn ngày, người đi cùng, ngân sách, sở thích → bấm **"Để Gemini tìm điểm đến"** để xem Top 3 điểm đến kèm lý do AI viết → tạo chuyến đi mới.
4. **Gemini AI tạo lịch trình & CRUD hoạt động:** Mở chuyến đi mới tạo, bấm **"✨ Nhờ Gemini AI tạo lịch trình ngày này"** để AI tự sinh 3 hoạt động, sau đó thử **Thêm / Sửa / Xóa** một hoạt động trên timeline.
5. **Đặt Khách sạn & Dịch vụ:** Vào tab **Đặt chỗ** (lọc theo giá, hồ bơi, thả tim) hoặc chọn từ 5 danh mục dịch vụ (*Khách sạn, Vé máy bay, Tour, Ẩm thực, Trải nghiệm ẩn*) để tạo đơn đặt chỗ mới.
6. **Quản lý Đơn đặt chỗ (Thanh toán / Hủy):** Ở ngay đầu tab **Đặt chỗ** hoặc **Cá nhân → Đơn đặt chỗ của tôi**, chạm vào một đơn để **Xác nhận thanh toán** (`PUT /api/bookings/{id}`) hoặc **Hủy đặt chỗ** (`DELETE /api/bookings/{id}`).
7. **Chat Trợ lý Gemini AI & Tài khoản:** Vào **Cá nhân → Trợ giúp & hỗ trợ → Bắt đầu trò chuyện** để hỏi đáp với Gemini AI; kiểm tra cập nhật số điện thoại trong **Cài đặt tài khoản** và tính năng **Đăng xuất / Đăng nhập**.

---

© 2026 WayGoFrontend

## 9. Đăng nhập & Chế độ Admin trong app

### Tài khoản Demo thuyết trình (nút điền nhanh ngay trên màn Đăng nhập)
- **Người dùng mẫu:** `khiem.nguyen@waygo.vn` / `WayGo@123`
- **Admin mẫu:** `admin@waygo.vn` / `Admin@123`

### Luồng hoạt động & Không gian Admin Console độc lập
1. Khi mở app lần đầu (hoặc sau khi **Đăng xuất**), app tự chuyển sang màn hình **Đăng nhập / Đăng ký / Quên mật khẩu** (`AuthFragment`).
2. `SessionManager` tự động ghi nhớ phiên đăng nhập và phân luồng theo `role`:
   - Tài khoản **User (`role = user`)**: vào thẳng giao diện người dùng (4 tab *Khám phá · Chuyến đi · Đặt chỗ · Cá nhân*), hoàn toàn không thấy bất kỳ mục Admin nào.
   - Tài khoản **Admin (`role = admin`)**: vào thẳng không gian **Admin Console** (`AdminFragment`) tách biệt hoàn toàn với người dùng — header Slate/Indigo riêng, thanh điều hướng 4 tab (**Thống kê · Danh mục · Đơn đặt · Người dùng**), không chứa chức năng đi đặt phòng/lịch trình của user.
3. Trong **Admin Console**:
   - **Thống kê:** thẻ doanh thu thực tế, lưới KPI bấm nhanh theo từng mục, biểu đồ thanh tỷ lệ trạng thái đơn & top điểm đến được lưu nhiều nhất, kèm nút **Khôi phục 92 bản ghi mẫu (Reset Demo)**.
   - **Danh mục:** quản lý **Điểm đến · Khách sạn · Dịch vụ** với tìm kiếm nhanh, thêm/sửa (form Material 3) và xóa.
   - **Đơn đặt:** lọc theo trạng thái đơn, tìm kiếm và duyệt/cập nhật trạng thái đơn.
   - **Người dùng:** lọc theo vai trò, cấp/hạ quyền Admin và xóa tài khoản.
4. Bấm nút **Đăng xuất** ở góc trên bên phải để đăng xuất và quay thẳng về `AuthFragment`.

Bước demo bổ sung: thử đăng nhập sai mật khẩu để kiểm tra báo lỗi; bấm **Admin mẫu** → **Đăng nhập** để xem giao diện **Admin Console** hoàn toàn riêng biệt, thêm một điểm đến mới ở tab **Danh mục**, sau đó đăng xuất và đăng nhập lại bằng **User mẫu** để thấy điểm đến mới hiển thị ở màn **Khám phá**.

Mã nguồn liên quan: `views/AuthFragment.kt`, `ui/viewmodel/AuthViewModel.kt`, `data/local/SessionManager.kt`, `views/AdminFragment.kt`, `ui/viewmodel/AdminViewModel.kt`, `data/remote/AdminTokenStore.kt`, `data/model/AdminModels.kt`.
