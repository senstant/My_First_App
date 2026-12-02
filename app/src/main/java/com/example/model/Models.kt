package com.example.model

import androidx.annotation.Keep
import androidx.compose.ui.graphics.Color
import com.google.firebase.Timestamp
import com.google.firebase.firestore.DocumentId
import com.google.firebase.firestore.IgnoreExtraProperties
import com.google.firebase.firestore.ServerTimestamp
import java.text.NumberFormat
import java.util.Locale
import kotlin.math.roundToLong

enum class ProductCategory(val label: String) {
    ALL("All"),
    OUTERWEAR("Outerwear"),
    LEATHER("Leather Goods"),
    TIMEPIECES("Timepieces"),
    OBJECTS("Home & Objects")
}

enum class SortOption(val label: String) {
    FEATURED("Featured"),
    PRICE_LOW("Price: Low–High"),
    PRICE_HIGH("Price: High–Low"),
    TOP_RATED("Top Rated")
}

enum class PriceFilter(val label: String) {
    ALL("All Prices"),
    UNDER_250("Under $250"),
    MID_250_600("$250 – $600"),
    LUXURY_600_PLUS("$600+")
}

enum class AppCurrency(
    val code: String,
    val symbol: String,
    val rateFromUsd: Double
) {
    USD("USD", "$", 1.0),
    BDT("BDT", "৳", 119.5),
    EUR("EUR", "€", 0.92),
    GBP("GBP", "£", 0.79);

    companion object {
        fun fromCode(code: String?): AppCurrency =
            entries.firstOrNull { it.code == code } ?: USD
    }
}

data class ProductReview(
    val id: String,
    val author: String,
    val rating: Int,
    val title: String,
    val comment: String,
    val verifiedDate: String
)

data class Product(
    val id: String,
    val title: String,
    val subtitle: String,
    val category: ProductCategory,
    val priceCents: Long,
    val originalPriceCents: Long? = null,
    val rating: Double,
    val reviewCount: Int,
    val imageKey: String,
    val description: String,
    val craftsmanshipNotes: List<String>,
    val sizes: List<String>,
    val colors: List<String>,
    val badge: String? = null,
    val featured: Boolean = false
)

@Keep
@IgnoreExtraProperties
data class WishlistItem(
    @DocumentId val id: String = "",
    val productId: String = "",
    val title: String = "",
    val subtitle: String = "",
    val category: String = "",
    val imageKey: String = "",
    val priceCents: Long = 0L,
    @ServerTimestamp val createdAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class CartItem(
    @DocumentId val id: String = "",
    val productId: String = "",
    val title: String = "",
    val subtitle: String = "",
    val imageKey: String = "",
    val unitPriceCents: Long = 0L,
    val quantity: Long = 1L,
    val selectedSize: String = "",
    val selectedColor: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

@Keep
@IgnoreExtraProperties
data class ShippingAddress(
    @DocumentId val id: String = "",
    val label: String = "",
    val fullName: String = "",
    val street: String = "",
    val city: String = "",
    val postalCode: String = "",
    val phone: String = "",
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
) {
    fun formattedLine(): String = "$fullName · $street, $city $postalCode · $phone"
}

enum class OrderStatus(val rawValue: String, val displayLabel: String, val stepIndex: Int) {
    CONFIRMED("confirmed", "Confirmed", 0),
    PREPARING("preparing", "Atelier Prep", 1),
    SHIPPED("shipped", "In Transit", 2),
    DELIVERED("delivered", "Delivered", 3);

    fun nextStatus(): OrderStatus? = when (this) {
        CONFIRMED -> PREPARING
        PREPARING -> SHIPPED
        SHIPPED -> DELIVERED
        DELIVERED -> null
    }

    companion object {
        fun fromRaw(raw: String): OrderStatus =
            entries.firstOrNull { it.rawValue == raw } ?: CONFIRMED
    }
}

@Keep
@IgnoreExtraProperties
data class OrderRecord(
    @DocumentId val id: String = "",
    val orderNumber: String = "",
    val status: String = OrderStatus.CONFIRMED.rawValue,
    val itemsSummary: String = "",
    val itemCount: Long = 1L,
    val subtotalCents: Long = 0L,
    val discountCents: Long = 0L,
    val shippingCents: Long = 0L,
    val totalCents: Long = 0L,
    val shippingAddress: String = "",
    val paymentLabel: String = "",
    val promoCode: String? = null,
    @ServerTimestamp val createdAt: Timestamp? = null,
    @ServerTimestamp val updatedAt: Timestamp? = null
)

sealed interface UiState<out T> {
    data object Loading : UiState<Nothing>
    data class Success<T>(val data: T) : UiState<T>
    data class Error(val message: String) : UiState<Nothing>
}

fun formatUsd(cents: Long, currency: AppCurrency = AppCurrency.USD): String {
    val usdAmount = cents / 100.0
    val converted = usdAmount * currency.rateFromUsd
    return when (currency) {
        AppCurrency.BDT -> {
            val formatted = NumberFormat.getIntegerInstance(Locale.US).format(converted.roundToLong())
            "৳$formatted"
        }
        AppCurrency.USD -> {
            val formatter = NumberFormat.getCurrencyInstance(Locale.US)
            formatter.maximumFractionDigits = if (cents % 100L == 0L) 0 else 2
            formatter.format(converted)
        }
        AppCurrency.EUR, AppCurrency.GBP -> {
            val rounded = converted.roundToLong()
            "${currency.symbol}${NumberFormat.getIntegerInstance(Locale.US).format(rounded)}"
        }
    }
}

fun swatchColorForName(colorName: String): Color {
    val lower = colorName.lowercase()
    return when {
        "camel" in lower -> Color(0xFFC19A6B)
        "cognac" in lower -> Color(0xFF9C522B)
        "espresso" in lower || "obsidian" in lower || "midnight" in lower -> Color(0xFF2B211B)
        "ivory" in lower || "chalk" in lower -> Color(0xFFF3EDE2)
        "oatmeal" in lower || "sand" in lower || "travertine" in lower -> Color(0xFFD8CBB8)
        "champagne" in lower || "gold" in lower -> Color(0xFFD8B57C)
        "silver" in lower -> Color(0xFFC4C7CE)
        "charcoal" in lower -> Color(0xFF45464A)
        "tortoise" in lower -> Color(0xFF7B4828)
        else -> Color(0xFFB59D84)
    }
}
