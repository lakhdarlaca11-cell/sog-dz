package com.example.data.model

import androidx.annotation.DrawableRes
import androidx.annotation.Keep
import com.example.R
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.util.Locale

@Keep
@IgnoreExtraProperties
data class UserProfile(
    @DocumentId val id: String = "",
    val userId: String = "",
    val displayName: String = "",
    val email: String = "",
    val phone: String = "",
    val wilayaCode: Int = 16,
    val wilayaName: String = "الجزائر",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Listing(
    @DocumentId val id: String = "",
    val userId: String = "",
    val sellerName: String = "",
    val title: String = "",
    val description: String = "",
    val priceDzd: Long = 0L,
    val negotiable: Boolean = true,
    val category: String = ListingCategory.OTHER.wireValue,
    val condition: String = ItemCondition.USED.wireValue,
    val wilayaCode: Int = 16,
    val wilayaName: String = "الجزائر",
    val commune: String = "",
    val contactPhone: String = "",
    val imagePreset: String = ImagePreset.NONE.wireValue,
    val status: String = ListingStatus.ACTIVE.wireValue,
    val viewsCount: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class FavoriteItem(
    @DocumentId val id: String = "",
    val listingId: String = "",
    val title: String = "",
    val priceDzd: Long = 0L,
    val category: String = ListingCategory.OTHER.wireValue,
    val wilayaCode: Int = 16,
    val wilayaName: String = "الجزائر",
    val imagePreset: String = ImagePreset.NONE.wireValue,
    val sellerName: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class Inquiry(
    @DocumentId val id: String = "",
    val listingId: String = "",
    val listingTitle: String = "",
    val buyerId: String = "",
    val buyerName: String = "",
    val sellerId: String = "",
    val message: String = "",
    val offerDzd: Long? = null,
    @ServerTimestamp val createdAt: Timestamp? = null
)

enum class ListingCategory(
    val wireValue: String,
    val labelAr: String,
    val defaultPreset: ImagePreset
) {
    CARS("cars", "سيارات", ImagePreset.CAR),
    REALESTATE("realestate", "عقارات", ImagePreset.APARTMENT),
    ELECTRONICS("electronics", "إلكترونيات", ImagePreset.ELECTRONICS),
    FASHION("fashion", "أزياء", ImagePreset.NONE),
    HOME("home", "منزل وديكور", ImagePreset.APARTMENT),
    SERVICES("services", "خدمات", ImagePreset.NONE),
    OTHER("other", "متنوع", ImagePreset.NONE);

    companion object {
        fun fromWire(raw: String): ListingCategory =
            entries.firstOrNull { it.wireValue == raw } ?: OTHER
    }
}

enum class ItemCondition(val wireValue: String, val labelAr: String) {
    NEW("new", "جديد"),
    LIKE_NEW("like_new", "شبه جديد"),
    USED("used", "مستعمل");

    companion object {
        fun fromWire(raw: String): ItemCondition =
            entries.firstOrNull { it.wireValue == raw } ?: USED
    }
}

enum class ListingStatus(val wireValue: String, val labelAr: String) {
    ACTIVE("active", "نشط"),
    SOLD("sold", "تم البيع"),
    ARCHIVED("archived", "مؤرشف");

    companion object {
        fun fromWire(raw: String): ListingStatus =
            entries.firstOrNull { it.wireValue == raw } ?: ACTIVE
    }
}

enum class ImagePreset(val wireValue: String, val labelAr: String) {
    CAR("car", "صورة سيارة"),
    APARTMENT("apartment", "صورة عقار"),
    ELECTRONICS("electronics", "صورة إلكترونيات"),
    NONE("none", "بدون صورة");

    companion object {
        fun fromWire(raw: String): ImagePreset =
            entries.firstOrNull { it.wireValue == raw } ?: NONE
    }
}

@DrawableRes
fun drawableForPreset(preset: String): Int? = when (ImagePreset.fromWire(preset)) {
    ImagePreset.CAR -> R.drawable.img_listing_car
    ImagePreset.APARTMENT -> R.drawable.img_listing_apartment
    ImagePreset.ELECTRONICS -> R.drawable.img_listing_electronics
    ImagePreset.NONE -> null
}

fun formatPriceDzd(amount: Long): String {
    if (amount <= 0L) return "للسوم / عند التواصل"
    val formatter = NumberFormat.getIntegerInstance(Locale.US)
    val spaced = formatter.format(amount).replace(',', ' ')
    return "$spaced د.ج"
}

data class Wilaya(val code: Int, val nameAr: String) {
    val displayLabel: String get() = "${code.toString().padStart(2, '0')} - $nameAr"
}

val ALGERIAN_WILAYAS: List<Wilaya> = listOf(
    Wilaya(1, "أدرار"),
    Wilaya(2, "الشلف"),
    Wilaya(3, "الأغواط"),
    Wilaya(4, "أم البواقي"),
    Wilaya(5, "باتنة"),
    Wilaya(6, "بجاية"),
    Wilaya(7, "بسكرة"),
    Wilaya(8, "بشار"),
    Wilaya(9, "البليدة"),
    Wilaya(10, "البويرة"),
    Wilaya(11, "تمنراست"),
    Wilaya(12, "تبسة"),
    Wilaya(13, "تلمسان"),
    Wilaya(14, "تيارت"),
    Wilaya(15, "تيزي وزو"),
    Wilaya(16, "الجزائر"),
    Wilaya(17, "الجلفة"),
    Wilaya(18, "جيجل"),
    Wilaya(19, "سطيف"),
    Wilaya(20, "سعيدة"),
    Wilaya(21, "سكيكدة"),
    Wilaya(22, "سيدي بلعباس"),
    Wilaya(23, "عنابة"),
    Wilaya(24, "قالمة"),
    Wilaya(25, "قسنطينة"),
    Wilaya(26, "المدية"),
    Wilaya(27, "مستغانم"),
    Wilaya(28, "المسيلة"),
    Wilaya(29, "معسكر"),
    Wilaya(30, "ورقلة"),
    Wilaya(31, "وهران"),
    Wilaya(32, "البيض"),
    Wilaya(33, "إليزي"),
    Wilaya(34, "برج بوعريريج"),
    Wilaya(35, "بومرداس"),
    Wilaya(36, "الطارف"),
    Wilaya(37, "تندوف"),
    Wilaya(38, "تيسمسيلت"),
    Wilaya(39, "الوادي"),
    Wilaya(40, "خنشلة"),
    Wilaya(41, "سوق أهراس"),
    Wilaya(42, "تيبازة"),
    Wilaya(43, "ميلة"),
    Wilaya(44, "عين الدفلى"),
    Wilaya(45, "النعامة"),
    Wilaya(46, "عين تموشنت"),
    Wilaya(47, "غرداية"),
    Wilaya(48, "غليزان"),
    Wilaya(49, "تيميمون"),
    Wilaya(50, "برج باجي مختار"),
    Wilaya(51, "أولاد جلال"),
    Wilaya(52, "بني عباس"),
    Wilaya(53, "عين صالح"),
    Wilaya(54, "عين قزام"),
    Wilaya(55, "تقرت"),
    Wilaya(56, "جانت"),
    Wilaya(57, "المغير"),
    Wilaya(58, "المنيعة")
)
