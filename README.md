# WayGoFrontend

Ứng dụng Android lập kế hoạch & đặt dịch vụ du lịch **WayGo**, xây dựng bằng **Kotlin (MVVM + Repository Pattern + ViewBinding + Navigation Component)**, kết hợp **Room SQLite (Offline Cache)**, **Firebase Authentication**, **Spring Boot REST API (`WayGoBackend`)**, **Cloud Firestore** và **Google Gemini AI (`gemini-2.5-flash`)**.

---

## 1. Thông tin dự án

- **Ngôn ngữ:** Kotlin
- **Min SDK:** 24 | **Compile SDK:** 37 | **Target SDK:** 34
- **Application ID:** `com.example.waygo` (khớp với `app/google-services.json`)
- **Namespace:** `com.example.waygofrontend`
- **Database local:** Room SQLite (`waygo_database`, `version = 3`, 5 bảng + `Converters`)
- **Authentication:** Firebase Auth client (Email/Password) + fallback đồng bộ qua Backend Firestore (`/api/users/login`, `/api/users/register`)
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
            ├── FirebaseService ──► Cloud Firestore (8 Collections, 66 bản ghi mẫu)
            └── GeminiService   ──► Google Gemini API (gemini-2.5-flash)
```

---

## 3. Cấu trúc các Module chính

| Package | Thành phần & Vai trò |
|---|---|
| `data/model/` | `Destination`, `Trip`, `Booking`, `User`, `Hotel`, `Activity`, `ServiceItem`, `Review`, `AuthRequests` (`LoginRequest`, `RegisterRequest`), `ApiResponse`, `SyncStatus`, `Category`, `NoticeItem` |
| `data/local/` | `AppDatabase` (`version = 3`), `Converters` (`List<String>` ↔ CSV), `LocalDataSource`, và các DAO (`DestinationDao`, `TripDao`, `BookingDao`, `UserDao`, `SyncStatusDao`) |
| `data/firebase/` | `FirebaseAuthHelper` (đăng nhập, đăng ký, đăng xuất, map `FirebaseUser` → `User`) |
| `data/remote/` | `RetrofitClient`, `RemoteDataSource`, `api/WaygoApi` (đầy đủ endpoint cho 9 controllers) |
| `data/repository/` | `DestinationRepository`, `TripRepository`, `BookingRepository`, `UserRepository`, `RepositoryImpl` |
| `di/` | `AppContainer` (khởi tạo singleton), `ViewModelFactory` |
| `ui/state/` & `ui/viewmodel/` | Các lớp UI State (`ExploreUiState`, `DestinationsUiState`, `DestinationDetailUiState`, `TripsUiState`, `TripPlannerUiState`, `ItineraryUiState`, `BookingUiState`, `ProfileUiState`) và `ViewModel` tương ứng |
| `views/` | 14 Fragments: `ExploreFragment`, `DestinationsFragment`, `DestinationDetailFragment`, `TripPlannerFragment`, `TripsFragment`, `ItineraryDetailFragment`, `AddActivityFragment`, `BookingListFragment`, `BookingDetailFragment`, `ServiceFragment`, `ProfileFragment`, `ProfileDetailFragment`, `MapFragment`, `NotificationsFragment` |

---

## 4. Cơ sở dữ liệu (Room SQLite ↔ Cloud Firestore)

### 4.1. Room SQLite trên thiết bị Android (5 bảng — Offline Cache)
- `users`: thông tin tài khoản hiện tại, số điện thoại (`phone`), danh sách ID điểm đến & khách sạn yêu thích (`savedDestinationIds`, `savedHotelIds`).
- `destinations`: cache 8 điểm đến du lịch.
- `trips`: cache các chuyến đi của người dùng.
- `bookings`: cache các đơn đặt chỗ để xem lại khi ngoại tuyến.
- `sync_status`: đánh dấu trạng thái đồng bộ `SYNCED` / `PENDING` theo từng bảng và bản ghi.

### 4.2. Cloud Firestore thông qua Spring Boot API (8 Collections — 66 bản ghi mẫu)
- `destinations` (8), `users` (4), `trips` (6), `bookings` (8), `hotels` (9), `activities` (10), `services` (15), `reviews` (6).

---

## 5. Ba tính năng Google Gemini AI tích hợp

1. **WAYGO AI — Gợi ý 3 điểm đến phù hợp (`TripPlannerFragment`):**
   - Thu thập ngày đi/về, người đi cùng, ngân sách (`1–10` triệu), sở thích (`moods`) và câu mô tả tự nhiên (`note`).
   - Gọi `GET /api/destinations/recommend` → Backend gửi danh sách điểm đến kèm yêu cầu người dùng lên `gemini-2.5-flash` → trả về Top 3 điểm đến kèm `% hợp` và lời giải thích riêng do Gemini viết.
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
| **Seed Demo** | `POST /api/seed?force=true` (Khôi phục 66 bản ghi mẫu chuẩn) |

---

## 7. Hướng dẫn cài đặt & chạy dự án

### Bước 1: Chạy Backend (`WayGoBackend`)
1. Mở thư mục dự án `WayGoBackend`.
2. Đảm bảo đã có file Firebase Admin SDK JSON tại `src/main/resources/waygo-9ff8d-firebase-adminsdk-fbsvc-5bd09fdac3.json`.
3. Mở file `src/main/resources/application-local.properties` *(đã được ignore khỏi Git)* và điền Google Gemini API Key của bạn:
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

1. **Reset dữ liệu mẫu trước khi demo:** Mở tab **Cá nhân → Cài đặt tài khoản → Khôi phục 66 bản ghi mẫu (Reset Demo)** để đảm bảo Firestore và Room SQLite về trạng thái chuẩn.
2. **Khám phá & Đánh giá cộng đồng:** Trên tab **Khám phá**, tìm kiếm điểm đến theo từ khóa, bấm tim lưu địa điểm yêu thích, vào chi tiết điểm đến để xem và gửi đánh giá mới.
3. **Gemini AI gợi ý chuyến đi:** Bấm banner **"Tìm chuyến đi hợp mood"** → chọn ngày, người đi cùng, ngân sách, sở thích → bấm **"Để Gemini tìm điểm đến"** để xem Top 3 điểm đến kèm lý do AI viết → tạo chuyến đi mới.
4. **Gemini AI tạo lịch trình & CRUD hoạt động:** Mở chuyến đi mới tạo, bấm **"✨ Nhờ Gemini AI tạo lịch trình ngày này"** để AI tự sinh 3 hoạt động, sau đó thử **Thêm / Sửa / Xóa** một hoạt động trên timeline.
5. **Đặt Khách sạn & Dịch vụ:** Vào tab **Đặt chỗ** (lọc theo giá, hồ bơi, thả tim) hoặc chọn từ 5 danh mục dịch vụ (*Khách sạn, Vé máy bay, Tour, Ẩm thực, Trải nghiệm ẩn*) để tạo đơn đặt chỗ mới.
6. **Quản lý Đơn đặt chỗ (Thanh toán / Hủy):** Ở ngay đầu tab **Đặt chỗ** hoặc **Cá nhân → Đơn đặt chỗ của tôi**, chạm vào một đơn để **Xác nhận thanh toán** (`PUT /api/bookings/{id}`) hoặc **Hủy đặt chỗ** (`DELETE /api/bookings/{id}`).
7. **Chat Trợ lý Gemini AI & Tài khoản:** Vào **Cá nhân → Trợ giúp & hỗ trợ → Bắt đầu trò chuyện** để hỏi đáp với Gemini AI; kiểm tra cập nhật số điện thoại trong **Cài đặt tài khoản** và tính năng **Đăng xuất / Đăng nhập**.

---

© 2026 WayGoFrontend
