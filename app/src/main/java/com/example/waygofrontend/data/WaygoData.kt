package com.example.waygofrontend.data

import androidx.annotation.ColorRes
import androidx.annotation.DrawableRes
import com.example.waygofrontend.R

object WaygoData {

    data class Destination(
        val id: String,
        val name: String,
        val place: String,
        val rating: String,
        val price: String,
        val match: String,
        val reason: String,
        val topLabel: String,
        @DrawableRes val imageRes: Int
    )

    data class Category(
        val label: String,
        @DrawableRes val iconRes: Int,
        @ColorRes val tintRes: Int,
        @ColorRes val backgroundRes: Int
    )

    data class Trip(
        val destination: Destination,
        val range: String,
        val days: Int,
        val status: String
    )

    data class Activity(
        val id: Int,
        val time: String,
        val title: String,
        val place: String,
        val cost: String,
        @ColorRes val dotColor: Int
    )

    data class Hotel(
        val id: Int,
        val name: String,
        val area: String,
        val rating: String,
        val reviews: String,
        val price: Long,
        val oldPrice: Long,
        val badge: String,
        val amenity: String,
        @DrawableRes val imageRes: Int
    )

    data class Service(
        val title: String,
        val note: String,
        val price: String,
        @DrawableRes val imageRes: Int
    )

    data class ServiceContent(
        val subtitle: String,
        val items: List<Service>
    )

    data class Notice(
        val title: String,
        val note: String,
        @DrawableRes val iconRes: Int,
        @ColorRes val tintRes: Int,
        @ColorRes val backgroundRes: Int,
        val hoursAgo: Int
    )

    val destinations = listOf(
        Destination(
            id = "danang",
            name = "Đà Nẵng",
            place = "Thành phố biển đáng sống",
            rating = "4.9",
            price = "1.290.000đ",
            match = "96%",
            reason = "Biển đẹp · Ẩm thực phong phú · Đúng ngân sách",
            topLabel = "Đang thịnh hành",
            imageRes = R.drawable.bg_photo_beach
        ),
        Destination(
            id = "hoian",
            name = "Hội An",
            place = "Phố cổ rực rỡ sắc màu",
            rating = "4.8",
            price = "890.000đ",
            match = "91%",
            reason = "Văn hóa đặc sắc · Không gian lãng mạn",
            topLabel = "Phù hợp cặp đôi",
            imageRes = R.drawable.bg_photo_sunset
        ),
        Destination(
            id = "halong",
            name = "Vịnh Hạ Long",
            place = "Kỳ quan giữa biển trời",
            rating = "4.9",
            price = "1.650.000đ",
            match = "87%",
            reason = "Thiên nhiên kỳ vĩ · Trải nghiệm thư giãn",
            topLabel = "Kỳ quan thiên nhiên",
            imageRes = R.drawable.bg_photo_teal
        )
    )

    val categories = listOf(
        Category("Khách sạn", R.drawable.ic_hotel, R.color.cat_blue, R.color.cat_blue_bg),
        Category("Vé máy bay", R.drawable.ic_flight, R.color.cat_orange, R.color.cat_orange_bg),
        Category("Tour", R.drawable.ic_tour, R.color.cat_cyan, R.color.cat_cyan_bg),
        Category("Ẩm thực", R.drawable.ic_food, R.color.cat_amber, R.color.cat_amber_bg),
        Category("Trải nghiệm ẩn", R.drawable.ic_sparkle, R.color.cat_violet, R.color.cat_violet_bg)
    )

    val trips = plannedTrips()

    fun destination(id: String?): Destination =
        destinations.firstOrNull { it.id == id } ?: destinations[0]

    fun plannedTrips(selectedDestinationId: String? = null): List<Trip> {
        val ordered = if (selectedDestinationId == null) {
            destinations
        } else {
            val selected = destination(selectedDestinationId)
            listOf(selected) + destinations.filter { it.id != selected.id }
        }
        val meta = listOf(
            Triple("13–15 tháng 8", 3, "Sắp tới"),
            Triple("23–27 tháng 8", 5, "Đang lên kế hoạch"),
            Triple("05–08 tháng 9", 4, "Bản nháp")
        )
        return ordered.mapIndexed { index, destination ->
            val (range, days, status) = meta[index]
            Trip(destination, range, days, status)
        }
    }

    fun tripFor(id: String?, selectedDestinationId: String? = null): Trip =
        plannedTrips(selectedDestinationId).firstOrNull { it.destination.id == id }
            ?: plannedTrips(selectedDestinationId).first()

    fun activities(day: Int): List<Activity> = when (day) {
        2 -> listOf(
            Activity(21, "08:30", "Dạo phố cổ buổi sáng", "Chùa Cầu, Hội An", "80.000đ", R.color.cat_amber),
            Activity(22, "11:30", "Thưởng thức cao lầu", "Chợ Hội An", "180.000đ", R.color.cat_orange),
            Activity(23, "16:30", "Thả hoa đăng", "Sông Hoài", "150.000đ", R.color.cat_violet)
        )
        3 -> listOf(
            Activity(31, "07:30", "Khởi hành lên Bà Nà", "Cáp treo Bà Nà Hills", "900.000đ", R.color.cat_blue),
            Activity(32, "10:00", "Check-in Cầu Vàng", "Vườn Thiên Thai", "Đã gồm vé", R.color.cat_amber),
            Activity(33, "14:00", "Khám phá làng Pháp", "French Village", "350.000đ", R.color.cat_cyan)
        )
        4 -> listOf(
            Activity(41, "08:00", "Ăn sáng & mua đặc sản", "Chợ Hàn", "450.000đ", R.color.cat_orange),
            Activity(42, "11:00", "Trả phòng khách sạn", "Khu vực Mỹ Khê", "Đã thanh toán", R.color.waygo_success),
            Activity(43, "13:30", "Di chuyển ra sân bay", "Sân bay Quốc tế Đà Nẵng", "120.000đ", R.color.waygo_text_secondary)
        )
        else -> listOf(
            Activity(1, "08:00", "Cà phê buổi sáng", "43 Factory Coffee Roaster", "120.000đ", R.color.cat_orange),
            Activity(2, "10:30", "Khám phá bán đảo Sơn Trà", "Chùa Linh Ứng · 8,4 km", "Miễn phí", R.color.cat_blue),
            Activity(3, "15:00", "Tắm biển Mỹ Khê", "Bãi biển Mỹ Khê", "200.000đ", R.color.cat_cyan),
            Activity(4, "19:00", "Ăn tối bên sông Hàn", "Nhà hàng Madame Lân", "550.000đ", R.color.cat_violet)
        )
    }

    fun hotels(destinationId: String?): List<Hotel> {
        val names: Map<String, List<String>> = mapOf(
            "danang" to listOf("Sala Beach Hotel", "Naman Retreat", "The Ocean Suites"),
            "hoian" to listOf("Anantara Hội An", "La Siesta Resort", "Silk Sense River Resort"),
            "halong" to listOf("Oakwood Hạ Long", "Vinpearl Resort & Spa", "Citadines Marina")
        )
        val areas: Map<String, List<String>> = mapOf(
            "danang" to listOf("Mỹ Khê · Cách biển 120 m", "Ngũ Hành Sơn · Cách 4,2 km", "Sơn Trà · Cách biển 350 m"),
            "hoian" to listOf("Ven sông Thu Bồn · Cách 800 m", "Phố cổ · Cách 1,1 km", "Cẩm An · Cách biển 600 m"),
            "halong" to listOf("Bãi Cháy · Hướng vịnh", "Đảo Rều · Bãi biển riêng", "Hùng Thắng · Gần bến du thuyền")
        )
        val hotelNames = names[destinationId] ?: names.getValue("danang")
        val hotelAreas = areas[destinationId] ?: areas.getValue("danang")
        val images = listOf(R.drawable.bg_photo_beach, R.drawable.bg_photo_sunset, R.drawable.bg_photo_indigo)
        return hotelNames.mapIndexed { index, name ->
            Hotel(
                id = index,
                name = name,
                area = hotelAreas[index],
                rating = listOf("4.9", "4.8", "4.7")[index],
                reviews = listOf("1.284", "896", "642")[index],
                price = listOf(1_890_000L, 2_450_000L, 1_320_000L)[index],
                oldPrice = listOf(2_300_000L, 2_900_000L, 1_650_000L)[index],
                badge = listOf("Được yêu thích", "Nghỉ dưỡng cao cấp", "Giá tốt hôm nay")[index],
                amenity = listOf("Hồ bơi vô cực · Ăn sáng", "Bãi biển riêng · Spa", "View biển · Xe đưa đón")[index],
                imageRes = images[index]
            )
        }
    }

    val serviceContent: Map<String, ServiceContent> = mapOf(
        "Khách sạn" to ServiceContent(
            subtitle = "Nơi nghỉ được yêu thích",
            items = listOf(
                Service("Sala Beach Hotel", "Mỹ Khê · Hồ bơi vô cực", "1.890.000đ", R.drawable.bg_photo_beach),
                Service("Naman Retreat", "Bãi biển riêng · Spa", "2.450.000đ", R.drawable.bg_photo_sunset),
                Service("The Ocean Suites", "View biển · Ăn sáng", "1.320.000đ", R.drawable.bg_photo_indigo)
            )
        ),
        "Vé máy bay" to ServiceContent(
            subtitle = "Chuyến bay giá tốt hôm nay",
            items = listOf(
                Service("Hà Nội → Đà Nẵng", "08:15 – 09:40 · Bay thẳng", "1.290.000đ", R.drawable.bg_photo_beach),
                Service("TP.HCM → Đà Nẵng", "10:30 – 11:55 · Bay thẳng", "990.000đ", R.drawable.bg_photo_indigo),
                Service("Hà Nội → Hội An", "14:10 – 15:35 · Đến Đà Nẵng", "1.450.000đ", R.drawable.bg_photo_sunset)
            )
        ),
        "Tour" to ServiceContent(
            subtitle = "Hành trình được chọn nhiều",
            items = listOf(
                Service("Sơn Trà & Ngũ Hành Sơn", "8 giờ · Nhóm tối đa 10 khách", "790.000đ", R.drawable.bg_photo_beach),
                Service("Một ngày làm người Hội An", "6 giờ · Có hướng dẫn viên", "650.000đ", R.drawable.bg_photo_sunset),
                Service("Du thuyền kỳ quan Hạ Long", "2 ngày 1 đêm · Trọn gói", "2.890.000đ", R.drawable.bg_photo_teal)
            )
        ),
        "Ẩm thực" to ServiceContent(
            subtitle = "Hương vị không nên bỏ lỡ",
            items = listOf(
                Service("Food tour Đà Nẵng", "4 điểm ăn · 3 giờ", "490.000đ", R.drawable.bg_photo_beach),
                Service("Lớp nấu cao lầu", "Chợ Hội An · Bao gồm nguyên liệu", "620.000đ", R.drawable.bg_photo_sunset),
                Service("Bữa tối hải sản bên vịnh", "Set menu · 2 khách", "890.000đ", R.drawable.bg_photo_teal)
            )
        ),
        "Trải nghiệm ẩn" to ServiceContent(
            subtitle = "Những góc riêng chỉ Waygo biết",
            items = listOf(
                Service("Ngắm bình minh cùng ngư dân", "05:00 · Bãi biển Mân Thái", "350.000đ", R.drawable.bg_photo_beach),
                Service("Đạp xe xuyên làng rau", "07:30 · Trà Quế, Hội An", "280.000đ", R.drawable.bg_photo_sunset),
                Service("Chèo kayak qua hang Luồn", "15:00 · Vịnh Hạ Long", "450.000đ", R.drawable.bg_photo_teal)
            )
        )
    )

    fun service(label: String): ServiceContent =
        serviceContent[label] ?: serviceContent.getValue("Tour")

    val notices = listOf(
        Notice(
            "Giá khách sạn vừa giảm",
            "Sala Beach Hotel đang giảm 18% cho ngày bạn đã chọn.",
            R.drawable.ic_hotel,
            R.color.waygo_coral,
            R.color.waygo_coral_soft,
            1
        ),
        Notice(
            "Lịch trình đã sẵn sàng",
            "Waygo đã tối ưu lộ trình ngày 2 tại Hội An.",
            R.drawable.ic_sparkle,
            R.color.waygo_blue,
            R.color.waygo_blue_soft,
            2
        ),
        Notice(
            "Sắp đến giờ khởi hành",
            "Chuyến bay tới Đà Nẵng còn 2 ngày nữa.",
            R.drawable.ic_flight,
            R.color.waygo_blue,
            R.color.waygo_blue_soft,
            3
        )
    )

    fun formatPrice(value: Long): String {
        val digits = value.toString()
        val builder = StringBuilder()
        digits.forEachIndexed { index, c ->
            if (index > 0 && (digits.length - index) % 3 == 0) builder.append('.')
            builder.append(c)
        }
        return builder.append('đ').toString()
    }

    fun parsePrice(price: String?): Long {
        if (price.isNullOrBlank()) return 0L
        val digits = price.filter { it.isDigit() }
        if (digits.isEmpty() || digits.length > 15) return 0L
        return digits.toLongOrNull() ?: 0L
    }

    fun nightsForTrip(days: Int?): Int = ((days ?: 3) - 1).coerceAtLeast(1)

    fun checkInOutFromRange(range: String?): Pair<String, String> {
        val clean = range?.trim().orEmpty()
        if (clean.isEmpty()) return "Theo kế hoạch · 14:00" to "Ngày cuối · 12:00"
        val sep = when {
            clean.contains('–') -> '–'
            clean.contains('-') -> '-'
            else -> return "$clean · 14:00" to "Ngày cuối · 12:00"
        }
        val parts = clean.split(sep, limit = 2)
        if (parts.size < 2) return "$clean · 14:00" to "Ngày cuối · 12:00"
        val start = parts[0].trim()
        val end = parts[1].trim()
        val startFormatted = if (!start.contains("tháng", true) && !start.contains('/')) {
            val monthIndex = end.indexOf("tháng", ignoreCase = true)
            if (monthIndex >= 0) "$start ${end.substring(monthIndex).trim()}" else start
        } else {
            start
        }
        return "$startFormatted · 14:00" to "$end · 12:00"
    }

    @DrawableRes
    fun destinationImageRes(id: String?): Int = when (id) {
        "danang", "phuquoc", "nhatrang" -> R.drawable.bg_photo_beach
        "hoian", "hue" -> R.drawable.bg_photo_sunset
        "halong", "sapa" -> R.drawable.bg_photo_teal
        "dalat" -> R.drawable.bg_photo_indigo
        else -> R.drawable.bg_photo_beach
    }

    @DrawableRes
    fun hotelImageRes(id: String?, index: Int = 0): Int {
        val images = listOf(
            R.drawable.bg_photo_beach,
            R.drawable.bg_photo_sunset,
            R.drawable.bg_photo_indigo
        )
        val numericSuffix = id?.filter { it.isDigit() }?.toIntOrNull()
        val resolvedIndex = if (numericSuffix != null && numericSuffix > 0) {
            (numericSuffix - 1) % images.size
        } else {
            index.coerceAtLeast(0) % images.size
        }
        return images[resolvedIndex]
    }

    @ColorRes
    fun activityDotColor(index: Int): Int {
        val colors = listOf(
            R.color.cat_orange,
            R.color.cat_blue,
            R.color.cat_cyan,
            R.color.cat_violet,
            R.color.cat_amber,
            R.color.waygo_success
        )
        return colors[index.coerceAtLeast(0) % colors.size]
    }

    @DrawableRes
    fun serviceImageRes(category: String?, index: Int): Int {
        val images = listOf(
            R.drawable.bg_photo_beach,
            R.drawable.bg_photo_sunset,
            R.drawable.bg_photo_teal,
            R.drawable.bg_photo_indigo
        )
        return images[index.coerceAtLeast(0) % images.size]
    }

    fun bookingImageUrl(serviceText: String?): String? {
        val s = serviceText?.trim()?.lowercase().orEmpty()
        if (s.isEmpty()) return null
        return when {
            s.contains("sala") -> "/images/hotel_01.jpg"
            s.contains("naman") -> "/images/hotel_02.jpg"
            s.contains("ocean suites") -> "/images/hotel_03.jpg"
            s.contains("anantara") -> "/images/hotel_04.jpg"
            s.contains("la siesta") -> "/images/hotel_05.jpg"
            s.contains("silk sense") -> "/images/hotel_06.jpg"
            s.contains("oakwood") -> "/images/hotel_07.jpg"
            s.contains("vinpearl") -> "/images/hotel_08.jpg"
            s.contains("citadines") -> "/images/hotel_09.jpg"
            s.contains("ana mandara") -> "/images/hotel_10.jpg"
            s.contains("merperle") -> "/images/hotel_11.jpg"
            s.contains("jw marriott") -> "/images/hotel_12.jpg"
            s.contains("seashells") -> "/images/hotel_13.jpg"
            s.contains("coupole") -> "/images/hotel_14.jpg"
            s.contains("topas") -> "/images/hotel_15.jpg"
            s.contains("intercontinental") -> "/images/hotel_16.jpg"
            s.contains("amiana") -> "/images/hotel_17.jpg"
            s.contains("azerai") -> "/images/hotel_18.jpg"
            s.contains("indochine palace") -> "/images/hotel_19.jpg"

            (s.contains("vé máy bay") || s.contains("bay thẳng")) &&
                (s.contains("phú quốc") || (s.contains("tp.hcm") && s.contains("đà nẵng"))) -> "/images/srv_flight_island.jpg"
            (s.contains("vé máy bay") || s.contains("bay thẳng")) &&
                (s.contains("đà lạt") || s.contains("huế")) -> "/images/srv_flight_highland.jpg"
            s.contains("vé máy bay") || s.contains("bay thẳng") -> "/images/srv_flight_coast.jpg"

            s.contains("ngũ hành sơn") || s.contains("sơn trà") -> "/images/srv_07.jpg"
            s.contains("làm người hội an") -> "/images/srv_08.jpg"
            s.contains("du thuyền") -> "/images/srv_09.jpg"
            s.contains("food tour đà nẵng") -> "/images/srv_10.jpg"
            s.contains("cao lầu") -> "/images/srv_11.jpg"
            s.contains("hải sản bên vịnh") -> "/images/srv_12.jpg"
            s.contains("ngư dân") || s.contains("mân thái") -> "/images/srv_13.jpg"
            s.contains("làng rau") || s.contains("trà quế") -> "/images/srv_14.jpg"
            s.contains("kayak") || s.contains("hang luồn") -> "/images/srv_15.jpg"
            s.contains("săn mây") || s.contains("cầu đất") -> "/images/srv_17.jpg"
            s.contains("lẩu gà lá é") || s.contains("bánh căn") -> "/images/srv_18.jpg"
            s.contains("hòn thơm") || s.contains("cano 4 đảo") -> "/images/srv_20.jpg"
            s.contains("sunset sanato") || s.contains("câu mực") -> "/images/srv_21.jpg"
            s.contains("fansipan") -> "/images/srv_22.jpg"
            s.contains("cá hồi") || s.contains("thắng cố") -> "/images/srv_23.jpg"
            s.contains("tả van") || s.contains("lá thuốc") -> "/images/srv_24.jpg"
            s.contains("hòn mun") || s.contains("san hô") -> "/images/srv_26.jpg"
            s.contains("i-resort") || s.contains("tắm bùn") -> "/images/srv_27.jpg"
            s.contains("thiên mụ") || s.contains("đại nội") -> "/images/srv_29.jpg"
            s.contains("cung đình") || s.contains("ca huế") -> "/images/srv_30.jpg"

            s.contains("đà nẵng") -> "/images/dest_danang.jpg"
            s.contains("hội an") -> "/images/dest_hoian.jpg"
            s.contains("hạ long") -> "/images/dest_halong.jpg"
            s.contains("đà lạt") -> "/images/dest_dalat.jpg"
            s.contains("phú quốc") -> "/images/dest_phuquoc.jpg"
            s.contains("sapa") || s.contains("sa pa") -> "/images/dest_sapa.jpg"
            s.contains("nha trang") -> "/images/dest_nhatrang.jpg"
            s.contains("huế") -> "/images/dest_hue.jpg"
            else -> null
        }
    }
}
