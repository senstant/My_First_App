package com.example.data

import android.content.Context
import androidx.datastore.core.DataStore
import androidx.datastore.preferences.core.Preferences
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import com.example.model.AppCurrency
import com.example.model.CartItem
import com.example.model.OrderRecord
import com.example.model.OrderStatus
import com.example.model.Product
import com.example.model.ProductReview
import com.example.model.ShippingAddress
import com.example.model.WishlistItem
import com.google.firebase.Timestamp
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import org.json.JSONArray
import org.json.JSONObject
import java.util.Date
import java.util.UUID
import kotlin.random.Random

private val Context.velouraDataStore: DataStore<Preferences> by preferencesDataStore(name = "veloura_guest_store")

class GuestLocalStore(private val context: Context) {

    private val ds = context.applicationContext.velouraDataStore

    private object Keys {
        val WISHLIST = stringPreferencesKey("guest_wishlist_json")
        val CART = stringPreferencesKey("guest_cart_json")
        val ADDRESSES = stringPreferencesKey("guest_addresses_json")
        val ORDERS = stringPreferencesKey("guest_orders_json")
        val RECENTLY_VIEWED = stringPreferencesKey("recently_viewed_ids")
        val CURRENCY = stringPreferencesKey("display_currency")
        val CUSTOM_REVIEWS = stringPreferencesKey("custom_reviews_json")
    }

    val currencyFlow: Flow<AppCurrency> = ds.data.map { prefs ->
        AppCurrency.fromCode(prefs[Keys.CURRENCY])
    }

    val recentlyViewedFlow: Flow<List<String>> = ds.data.map { prefs ->
        parseStringList(prefs[Keys.RECENTLY_VIEWED])
    }

    val wishlistFlow: Flow<List<WishlistItem>> = ds.data.map { prefs ->
        parseWishlist(prefs[Keys.WISHLIST])
    }

    val cartFlow: Flow<List<CartItem>> = ds.data.map { prefs ->
        parseCart(prefs[Keys.CART])
    }

    val addressesFlow: Flow<List<ShippingAddress>> = ds.data.map { prefs ->
        parseAddresses(prefs[Keys.ADDRESSES])
    }

    val ordersFlow: Flow<List<OrderRecord>> = ds.data.map { prefs ->
        parseOrders(prefs[Keys.ORDERS])
    }

    val customReviewsFlow: Flow<Map<String, List<ProductReview>>> = ds.data.map { prefs ->
        parseCustomReviews(prefs[Keys.CUSTOM_REVIEWS])
    }

    suspend fun setCurrency(currency: AppCurrency) {
        ds.edit { it[Keys.CURRENCY] = currency.code }
    }

    suspend fun recordRecentlyViewed(productId: String) {
        ds.edit { prefs ->
            val current = parseStringList(prefs[Keys.RECENTLY_VIEWED]).toMutableList()
            current.remove(productId)
            current.add(0, productId)
            val trimmed = current.take(8)
            prefs[Keys.RECENTLY_VIEWED] = JSONArray(trimmed).toString()
        }
    }

    suspend fun addCustomReview(productId: String, author: String, rating: Int, title: String, comment: String) {
        ds.edit { prefs ->
            val map = parseCustomReviews(prefs[Keys.CUSTOM_REVIEWS]).toMutableMap()
            val list = map[productId].orEmpty().toMutableList()
            list.add(
                0,
                ProductReview(
                    id = UUID.randomUUID().toString(),
                    author = author.trim().ifBlank { "Verified Client" },
                    rating = rating.coerceIn(1, 5),
                    title = title.trim().ifBlank { "Atelier Piece" },
                    comment = comment.trim(),
                    verifiedDate = "Just now"
                )
            )
            map[productId] = list
            prefs[Keys.CUSTOM_REVIEWS] = serializeCustomReviews(map)
        }
    }

    suspend fun toggleWishlist(product: Product): Boolean {
        var added = false
        ds.edit { prefs ->
            val items = parseWishlist(prefs[Keys.WISHLIST]).toMutableList()
            val idx = items.indexOfFirst { it.productId == product.id }
            if (idx >= 0) {
                items.removeAt(idx)
                added = false
            } else {
                items.add(
                    0,
                    WishlistItem(
                        id = product.id,
                        productId = product.id,
                        title = product.title,
                        subtitle = product.subtitle,
                        category = product.category.label,
                        imageKey = product.imageKey,
                        priceCents = product.priceCents,
                        createdAt = Timestamp.now()
                    )
                )
                added = true
            }
            prefs[Keys.WISHLIST] = serializeWishlist(items)
        }
        return added
    }

    suspend fun addToCart(product: Product, size: String, color: String) {
        val cleanSize = size.trim().ifBlank { product.sizes.firstOrNull() ?: "One Size" }
        val cleanColor = color.trim().ifBlank { product.colors.firstOrNull() ?: "Signature" }
        ds.edit { prefs ->
            val items = parseCart(prefs[Keys.CART]).toMutableList()
            val idx = items.indexOfFirst {
                it.productId == product.id && it.selectedSize == cleanSize && it.selectedColor == cleanColor
            }
            val now = Timestamp.now()
            if (idx >= 0) {
                val existing = items[idx]
                items[idx] = existing.copy(
                    quantity = (existing.quantity + 1L).coerceAtMost(20L),
                    updatedAt = now
                )
            } else {
                items.add(
                    0,
                    CartItem(
                        id = UUID.randomUUID().toString().replace("-", "").take(16),
                        productId = product.id,
                        title = product.title,
                        subtitle = product.subtitle,
                        imageKey = product.imageKey,
                        unitPriceCents = product.priceCents,
                        quantity = 1L,
                        selectedSize = cleanSize,
                        selectedColor = cleanColor,
                        createdAt = now,
                        updatedAt = now
                    )
                )
            }
            prefs[Keys.CART] = serializeCart(items)
        }
    }

    suspend fun updateCartQuantity(cartItemId: String, newQuantity: Long) {
        ds.edit { prefs ->
            val items = parseCart(prefs[Keys.CART]).toMutableList()
            if (newQuantity <= 0L) {
                items.removeAll { it.id == cartItemId }
            } else {
                val idx = items.indexOfFirst { it.id == cartItemId }
                if (idx >= 0) {
                    items[idx] = items[idx].copy(
                        quantity = newQuantity.coerceIn(1L, 20L),
                        updatedAt = Timestamp.now()
                    )
                }
            }
            prefs[Keys.CART] = serializeCart(items)
        }
    }

    suspend fun removeFromCart(cartItemId: String) {
        ds.edit { prefs ->
            val items = parseCart(prefs[Keys.CART]).filterNot { it.id == cartItemId }
            prefs[Keys.CART] = serializeCart(items)
        }
    }

    suspend fun saveAddress(
        label: String,
        fullName: String,
        street: String,
        city: String,
        postalCode: String,
        phone: String
    ): Result<String> {
        return try {
            val cleanLabel = label.trim().also { require(it.length in 1..30) { "Label must be 1–30 characters" } }
            val cleanName = fullName.trim().also { require(it.length in 2..80) { "Full name must be 2–80 characters" } }
            val cleanStreet = street.trim().also { require(it.length in 4..160) { "Street address must be 4–160 characters" } }
            val cleanCity = city.trim().also { require(it.length in 2..80) { "City must be 2–80 characters" } }
            val cleanPostal = postalCode.trim().also { require(it.length in 2..20) { "Postal code must be 2–20 characters" } }
            val cleanPhone = phone.trim().also { require(it.length in 5..25) { "Phone number must be 5–25 characters" } }
            val id = UUID.randomUUID().toString().replace("-", "").take(16)
            val now = Timestamp.now()
            ds.edit { prefs ->
                val list = parseAddresses(prefs[Keys.ADDRESSES]).toMutableList()
                list.add(
                    0,
                    ShippingAddress(
                        id = id,
                        label = cleanLabel,
                        fullName = cleanName,
                        street = cleanStreet,
                        city = cleanCity,
                        postalCode = cleanPostal,
                        phone = cleanPhone,
                        createdAt = now,
                        updatedAt = now
                    )
                )
                prefs[Keys.ADDRESSES] = serializeAddresses(list)
            }
            Result.success(id)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun deleteAddress(addressId: String) {
        ds.edit { prefs ->
            val list = parseAddresses(prefs[Keys.ADDRESSES]).filterNot { it.id == addressId }
            prefs[Keys.ADDRESSES] = serializeAddresses(list)
        }
    }

    suspend fun placeOrder(
        cartItems: List<CartItem>,
        shippingAddressLine: String,
        paymentLabel: String,
        promoCode: String?,
        subtotalCents: Long,
        discountCents: Long,
        shippingCents: Long,
        totalCents: Long
    ): Result<OrderRecord> {
        return try {
            require(cartItems.isNotEmpty()) { "Your shopping bag is empty" }
            val cleanAddress = shippingAddressLine.trim().take(260).also {
                require(it.length >= 5) { "Please select or add a shipping address" }
            }
            val now = Timestamp.now()
            val order = OrderRecord(
                id = UUID.randomUUID().toString().replace("-", "").take(16),
                orderNumber = "VLR-${Random.nextInt(100000, 999999)}",
                status = OrderStatus.CONFIRMED.rawValue,
                itemsSummary = cartItems.joinToString(" · ") { "${it.quantity}x ${it.title} (${it.selectedSize})" }.take(500),
                itemCount = cartItems.sumOf { it.quantity }.coerceIn(1L, 100L),
                subtotalCents = subtotalCents,
                discountCents = discountCents,
                shippingCents = shippingCents,
                totalCents = totalCents.coerceAtLeast(1L),
                shippingAddress = cleanAddress,
                paymentLabel = paymentLabel,
                promoCode = promoCode?.takeIf { it.isNotBlank() },
                createdAt = now,
                updatedAt = now
            )
            ds.edit { prefs ->
                val orders = parseOrders(prefs[Keys.ORDERS]).toMutableList()
                orders.add(0, order)
                prefs[Keys.ORDERS] = serializeOrders(orders)
                prefs[Keys.CART] = "[]"
            }
            Result.success(order)
        } catch (e: Exception) {
            Result.failure(e)
        }
    }

    suspend fun advanceOrderStatus(orderId: String, nextStatus: OrderStatus) {
        ds.edit { prefs ->
            val orders = parseOrders(prefs[Keys.ORDERS]).toMutableList()
            val idx = orders.indexOfFirst { it.id == orderId }
            if (idx >= 0) {
                orders[idx] = orders[idx].copy(
                    status = nextStatus.rawValue,
                    updatedAt = Timestamp.now()
                )
                prefs[Keys.ORDERS] = serializeOrders(orders)
            }
        }
    }

    suspend fun snapshotGuestState(): Triple<List<WishlistItem>, List<CartItem>, List<ShippingAddress>> {
        val prefs = ds.data.first()
        return Triple(
            parseWishlist(prefs[Keys.WISHLIST]),
            parseCart(prefs[Keys.CART]),
            parseAddresses(prefs[Keys.ADDRESSES])
        )
    }

    suspend fun clearGuestCommerceAfterSync() {
        ds.edit { prefs ->
            prefs.remove(Keys.WISHLIST)
            prefs.remove(Keys.CART)
            prefs.remove(Keys.ADDRESSES)
        }
    }

    private fun parseStringList(raw: String?): List<String> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).mapNotNull { arr.optString(it).takeIf { s -> s.isNotBlank() } }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun parseWishlist(raw: String?): List<WishlistItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                WishlistItem(
                    id = o.optString("id"),
                    productId = o.optString("productId"),
                    title = o.optString("title"),
                    subtitle = o.optString("subtitle"),
                    category = o.optString("category"),
                    imageKey = o.optString("imageKey"),
                    priceCents = o.optLong("priceCents"),
                    createdAt = Timestamp(Date(o.optLong("createdMs", System.currentTimeMillis())))
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeWishlist(items: List<WishlistItem>): String = JSONArray().apply {
        items.forEach {
            put(JSONObject().apply {
                put("id", it.id)
                put("productId", it.productId)
                put("title", it.title)
                put("subtitle", it.subtitle)
                put("category", it.category)
                put("imageKey", it.imageKey)
                put("priceCents", it.priceCents)
                put("createdMs", it.createdAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
    }.toString()

    private fun parseCart(raw: String?): List<CartItem> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                CartItem(
                    id = o.optString("id"),
                    productId = o.optString("productId"),
                    title = o.optString("title"),
                    subtitle = o.optString("subtitle"),
                    imageKey = o.optString("imageKey"),
                    unitPriceCents = o.optLong("unitPriceCents"),
                    quantity = o.optLong("quantity", 1L),
                    selectedSize = o.optString("selectedSize"),
                    selectedColor = o.optString("selectedColor"),
                    createdAt = Timestamp(Date(o.optLong("createdMs", System.currentTimeMillis()))),
                    updatedAt = Timestamp(Date(o.optLong("updatedMs", System.currentTimeMillis())))
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeCart(items: List<CartItem>): String = JSONArray().apply {
        items.forEach {
            put(JSONObject().apply {
                put("id", it.id)
                put("productId", it.productId)
                put("title", it.title)
                put("subtitle", it.subtitle)
                put("imageKey", it.imageKey)
                put("unitPriceCents", it.unitPriceCents)
                put("quantity", it.quantity)
                put("selectedSize", it.selectedSize)
                put("selectedColor", it.selectedColor)
                put("createdMs", it.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                put("updatedMs", it.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
    }.toString()

    private fun parseAddresses(raw: String?): List<ShippingAddress> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                ShippingAddress(
                    id = o.optString("id"),
                    label = o.optString("label"),
                    fullName = o.optString("fullName"),
                    street = o.optString("street"),
                    city = o.optString("city"),
                    postalCode = o.optString("postalCode"),
                    phone = o.optString("phone"),
                    createdAt = Timestamp(Date(o.optLong("createdMs", System.currentTimeMillis()))),
                    updatedAt = Timestamp(Date(o.optLong("updatedMs", System.currentTimeMillis())))
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeAddresses(items: List<ShippingAddress>): String = JSONArray().apply {
        items.forEach {
            put(JSONObject().apply {
                put("id", it.id)
                put("label", it.label)
                put("fullName", it.fullName)
                put("street", it.street)
                put("city", it.city)
                put("postalCode", it.postalCode)
                put("phone", it.phone)
                put("createdMs", it.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                put("updatedMs", it.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
    }.toString()

    private fun parseOrders(raw: String?): List<OrderRecord> {
        if (raw.isNullOrBlank()) return emptyList()
        return try {
            val arr = JSONArray(raw)
            (0 until arr.length()).map { i ->
                val o = arr.getJSONObject(i)
                OrderRecord(
                    id = o.optString("id"),
                    orderNumber = o.optString("orderNumber"),
                    status = o.optString("status", "confirmed"),
                    itemsSummary = o.optString("itemsSummary"),
                    itemCount = o.optLong("itemCount", 1L),
                    subtotalCents = o.optLong("subtotalCents"),
                    discountCents = o.optLong("discountCents"),
                    shippingCents = o.optLong("shippingCents"),
                    totalCents = o.optLong("totalCents"),
                    shippingAddress = o.optString("shippingAddress"),
                    paymentLabel = o.optString("paymentLabel"),
                    promoCode = o.optString("promoCode").takeIf { it.isNotBlank() },
                    createdAt = Timestamp(Date(o.optLong("createdMs", System.currentTimeMillis()))),
                    updatedAt = Timestamp(Date(o.optLong("updatedMs", System.currentTimeMillis())))
                )
            }
        } catch (_: Exception) {
            emptyList()
        }
    }

    private fun serializeOrders(items: List<OrderRecord>): String = JSONArray().apply {
        items.forEach {
            put(JSONObject().apply {
                put("id", it.id)
                put("orderNumber", it.orderNumber)
                put("status", it.status)
                put("itemsSummary", it.itemsSummary)
                put("itemCount", it.itemCount)
                put("subtotalCents", it.subtotalCents)
                put("discountCents", it.discountCents)
                put("shippingCents", it.shippingCents)
                put("totalCents", it.totalCents)
                put("shippingAddress", it.shippingAddress)
                put("paymentLabel", it.paymentLabel)
                put("promoCode", it.promoCode ?: "")
                put("createdMs", it.createdAt?.toDate()?.time ?: System.currentTimeMillis())
                put("updatedMs", it.updatedAt?.toDate()?.time ?: System.currentTimeMillis())
            })
        }
    }.toString()

    private fun parseCustomReviews(raw: String?): Map<String, List<ProductReview>> {
        if (raw.isNullOrBlank()) return emptyMap()
        return try {
            val obj = JSONObject(raw)
            val result = mutableMapOf<String, List<ProductReview>>()
            obj.keys().forEach { productId ->
                val arr = obj.getJSONArray(productId)
                val list = (0 until arr.length()).map { i ->
                    val r = arr.getJSONObject(i)
                    ProductReview(
                        id = r.optString("id"),
                        author = r.optString("author"),
                        rating = r.optInt("rating", 5),
                        title = r.optString("title"),
                        comment = r.optString("comment"),
                        verifiedDate = r.optString("verifiedDate", "Recent")
                    )
                }
                result[productId] = list
            }
            result
        } catch (_: Exception) {
            emptyMap()
        }
    }

    private fun serializeCustomReviews(map: Map<String, List<ProductReview>>): String {
        val root = JSONObject()
        map.forEach { (productId, reviews) ->
            val arr = JSONArray()
            reviews.forEach { r ->
                arr.put(JSONObject().apply {
                    put("id", r.id)
                    put("author", r.author)
                    put("rating", r.rating)
                    put("title", r.title)
                    put("comment", r.comment)
                    put("verifiedDate", r.verifiedDate)
                })
            }
            root.put(productId, arr)
        }
        return root.toString()
    }
}
