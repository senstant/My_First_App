package com.example.data

import com.example.model.CartItem
import com.example.model.OrderRecord
import com.example.model.OrderStatus
import com.example.model.Product
import com.example.model.ShippingAddress
import com.example.model.WishlistItem
import com.google.firebase.Firebase
import com.google.firebase.auth.FirebaseAuth
import com.google.firebase.auth.auth
import com.google.firebase.firestore.DocumentSnapshot
import com.google.firebase.firestore.FieldValue
import com.google.firebase.firestore.FirebaseFirestore
import com.google.firebase.firestore.FirebaseFirestoreException
import com.google.firebase.firestore.Query
import com.google.firebase.firestore.snapshots
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.emitAll
import kotlinx.coroutines.flow.flow
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.tasks.await
import kotlin.random.Random

class ShopRepository(
    private val db: FirebaseFirestore,
    private val auth: FirebaseAuth = Firebase.auth
) {
    private fun requireUserId(): String {
        return auth.currentUser?.uid
            ?: throw IllegalStateException("User must be signed in with Google before accessing Firestore.")
    }

    private fun <T> observeUserCollection(
        userId: String,
        collectionName: String,
        clazz: Class<T>,
        orderByField: String? = "createdAt",
        descending: Boolean = true
    ): Flow<List<T>> = flow {
        val uid = requireUserId()
        check(uid == userId) { "Signed-in user mismatch" }
        val path = "users/$uid/$collectionName"
        val baseRef = db.collection("users").document(uid).collection(collectionName)
        val query: Query = if (orderByField != null) {
            baseRef.orderBy(
                orderByField,
                if (descending) Query.Direction.DESCENDING else Query.Direction.ASCENDING
            )
        } else {
            baseRef
        }
        emitAll(
            query.snapshots()
                .map { snapshot ->
                    snapshot.toObjects(clazz, DocumentSnapshot.ServerTimestampBehavior.ESTIMATE)
                }
                .catch { error ->
                    val firestoreError = generateSequence(error) { it.cause }
                        .filterIsInstance<FirebaseFirestoreException>()
                        .firstOrNull()
                    if (firestoreError == null && error is CancellationException) throw error
                    val exceptionToLog = firestoreError ?: (error as? Exception)
                    if (exceptionToLog != null && auth.currentUser?.uid == uid) {
                        handleFirestoreError(exceptionToLog, OperationType.LIST, path)
                    }
                    throw error
                }
        )
    }

    fun observeWishlist(userId: String): Flow<List<WishlistItem>> =
        observeUserCollection(userId, "wishlist", WishlistItem::class.java)

    fun observeCart(userId: String): Flow<List<CartItem>> =
        observeUserCollection(userId, "cart", CartItem::class.java)

    fun observeAddresses(userId: String): Flow<List<ShippingAddress>> =
        observeUserCollection(userId, "addresses", ShippingAddress::class.java)

    fun observeOrders(userId: String): Flow<List<OrderRecord>> =
        observeUserCollection(userId, "orders", OrderRecord::class.java)

    suspend fun toggleWishlist(product: Product, currentlyWishlisted: Boolean): Result<Boolean> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/wishlist/${product.id}"
        return try {
            val uid = requireUserId()
            require(product.id.isNotBlank()) { "Product ID must not be blank" }
            val docRef = db.collection("users").document(uid)
                .collection("wishlist").document(product.id)
            docPath = docRef.path
            if (currentlyWishlisted) {
                docRef.delete().await()
                Result.success(false)
            } else {
                val payload = mapOf(
                    "productId" to product.id.take(64),
                    "title" to product.title.take(120),
                    "subtitle" to product.subtitle.take(120),
                    "category" to product.category.label.take(40),
                    "imageKey" to product.imageKey.take(64),
                    "priceCents" to product.priceCents.coerceIn(1L, 10000000L),
                    "createdAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
                Result.success(true)
            }
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, if (currentlyWishlisted) OperationType.DELETE else OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun addToCart(
        product: Product,
        selectedSize: String,
        selectedColor: String,
        existingItems: List<CartItem>
    ): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cart"
        return try {
            val uid = requireUserId()
            val cleanSize = selectedSize.trim().ifBlank { product.sizes.firstOrNull() ?: "One Size" }.take(20)
            val cleanColor = selectedColor.trim().ifBlank { product.colors.firstOrNull() ?: "Signature" }.take(40)
            val existing = existingItems.firstOrNull {
                it.productId == product.id &&
                    it.selectedSize == cleanSize &&
                    it.selectedColor == cleanColor
            }
            if (existing != null && existing.id.isNotBlank()) {
                val docRef = db.collection("users").document(uid)
                    .collection("cart").document(existing.id)
                docPath = docRef.path
                val nextQty = (existing.quantity + 1L).coerceAtMost(20L)
                docRef.update(
                    mapOf(
                        "quantity" to nextQty,
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            } else {
                val docRef = db.collection("users").document(uid)
                    .collection("cart").document()
                docPath = docRef.path
                val payload = mapOf(
                    "productId" to product.id.take(64),
                    "title" to product.title.take(120),
                    "subtitle" to product.subtitle.take(120),
                    "imageKey" to product.imageKey.take(64),
                    "unitPriceCents" to product.priceCents.coerceIn(1L, 10000000L),
                    "quantity" to 1L,
                    "selectedSize" to cleanSize,
                    "selectedColor" to cleanColor,
                    "createdAt" to FieldValue.serverTimestamp(),
                    "updatedAt" to FieldValue.serverTimestamp()
                )
                docRef.set(payload).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }

    suspend fun updateCartQuantity(cartItemId: String, newQuantity: Long): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cart/$cartItemId"
        return try {
            val uid = requireUserId()
            require(cartItemId.isNotBlank()) { "Cart item ID must not be blank" }
            val docRef = db.collection("users").document(uid)
                .collection("cart").document(cartItemId)
            docPath = docRef.path
            if (newQuantity <= 0L) {
                docRef.delete().await()
            } else {
                docRef.update(
                    mapOf(
                        "quantity" to newQuantity.coerceIn(1L, 20L),
                        "updatedAt" to FieldValue.serverTimestamp()
                    )
                ).await()
            }
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun removeFromCart(cartItemId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/cart/$cartItemId"
        return try {
            val uid = requireUserId()
            require(cartItemId.isNotBlank()) { "Cart item ID must not be blank" }
            val docRef = db.collection("users").document(uid)
                .collection("cart").document(cartItemId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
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
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/addresses"
        return try {
            val uid = requireUserId()
            val cleanLabel = label.trim().also {
                require(it.length in 1..30) { "Label must be 1–30 characters" }
            }
            val cleanName = fullName.trim().also {
                require(it.length in 2..80) { "Full name must be 2–80 characters" }
            }
            val cleanStreet = street.trim().also {
                require(it.length in 4..160) { "Street address must be 4–160 characters" }
            }
            val cleanCity = city.trim().also {
                require(it.length in 2..80) { "City must be 2–80 characters" }
            }
            val cleanPostal = postalCode.trim().also {
                require(it.length in 2..20) { "Postal code must be 2–20 characters" }
            }
            val cleanPhone = phone.trim().also {
                require(it.length in 5..25) { "Phone number must be 5–25 characters" }
            }

            val docRef = db.collection("users").document(uid)
                .collection("addresses").document()
            docPath = docRef.path
            val payload = mapOf(
                "label" to cleanLabel,
                "fullName" to cleanName,
                "street" to cleanStreet,
                "city" to cleanCity,
                "postalCode" to cleanPostal,
                "phone" to cleanPhone,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            )
            docRef.set(payload).await()
            Result.success(docRef.id)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun deleteAddress(addressId: String): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/addresses/$addressId"
        return try {
            val uid = requireUserId()
            require(addressId.isNotBlank()) { "Address ID must not be blank" }
            val docRef = db.collection("users").document(uid)
                .collection("addresses").document(addressId)
            docPath = docRef.path
            docRef.delete().await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.DELETE, docPath)
            Result.failure(e)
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
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/orders"
        return try {
            val uid = requireUserId()
            require(cartItems.isNotEmpty()) { "Your shopping bag is empty" }
            val cleanAddress = shippingAddressLine.trim().take(260).also {
                require(it.length >= 5) { "Please select or add a valid shipping address" }
            }
            val cleanPayment = paymentLabel.trim().take(60).also {
                require(it.length >= 2) { "Please select a payment method" }
            }
            val orderNumber = "VLR-${Random.nextInt(100000, 999999)}"
            val summary = cartItems.joinToString(" · ") { item ->
                "${item.quantity}x ${item.title} (${item.selectedSize})"
            }.take(500).ifBlank { "Curated Veloura Order" }
            val totalItemCount = cartItems.sumOf { it.quantity }.coerceIn(1L, 100L)
            val safeSubtotal = subtotalCents.coerceIn(0L, 100000000L)
            val safeDiscount = discountCents.coerceIn(0L, 100000000L)
            val safeShipping = shippingCents.coerceIn(0L, 1000000L)
            val safeTotal = totalCents.coerceIn(1L, 100000000L)
            val cleanPromo = promoCode?.trim()?.take(30)?.takeIf { it.isNotEmpty() }

            val orderRef = db.collection("users").document(uid)
                .collection("orders").document()
            docPath = orderRef.path

            val orderPayload = mapOf<String, Any?>(
                "orderNumber" to orderNumber,
                "status" to OrderStatus.CONFIRMED.rawValue,
                "itemsSummary" to summary,
                "itemCount" to totalItemCount,
                "subtotalCents" to safeSubtotal,
                "discountCents" to safeDiscount,
                "shippingCents" to safeShipping,
                "totalCents" to safeTotal,
                "shippingAddress" to cleanAddress,
                "paymentLabel" to cleanPayment,
                "promoCode" to cleanPromo,
                "createdAt" to FieldValue.serverTimestamp(),
                "updatedAt" to FieldValue.serverTimestamp()
            ).filterValues { it != null } as Map<String, Any>

            db.runBatch { batch ->
                batch.set(orderRef, orderPayload)
                cartItems.forEach { cartItem ->
                    if (cartItem.id.isNotBlank()) {
                        val cartRef = db.collection("users").document(uid)
                            .collection("cart").document(cartItem.id)
                        batch.delete(cartRef)
                    }
                }
            }.await()

            Result.success(
                OrderRecord(
                    id = orderRef.id,
                    orderNumber = orderNumber,
                    status = OrderStatus.CONFIRMED.rawValue,
                    itemsSummary = summary,
                    itemCount = totalItemCount,
                    subtotalCents = safeSubtotal,
                    discountCents = safeDiscount,
                    shippingCents = safeShipping,
                    totalCents = safeTotal,
                    shippingAddress = cleanAddress,
                    paymentLabel = cleanPayment,
                    promoCode = cleanPromo
                )
            )
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.CREATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun advanceOrderStatus(orderId: String, nextStatus: OrderStatus): Result<Unit> {
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}/orders/$orderId"
        return try {
            val uid = requireUserId()
            require(orderId.isNotBlank()) { "Order ID must not be blank" }
            val docRef = db.collection("users").document(uid).collection("orders").document(orderId)
            docPath = docRef.path
            docRef.update(
                mapOf(
                    "status" to nextStatus.rawValue,
                    "updatedAt" to FieldValue.serverTimestamp()
                )
            ).await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.UPDATE, docPath)
            Result.failure(e)
        }
    }

    suspend fun importGuestData(
        wishlist: List<WishlistItem>,
        cart: List<CartItem>,
        addresses: List<ShippingAddress>
    ): Result<Unit> {
        if (wishlist.isEmpty() && cart.isEmpty() && addresses.isEmpty()) return Result.success(Unit)
        var docPath = "users/${auth.currentUser?.uid ?: "unauthenticated"}"
        return try {
            val uid = requireUserId()
            docPath = "users/$uid"
            db.runBatch { batch ->
                wishlist.forEach { w ->
                    if (w.productId.isNotBlank()) {
                        val ref = db.collection("users").document(uid).collection("wishlist").document(w.productId.take(64))
                        batch.set(
                            ref,
                            mapOf(
                                "productId" to w.productId.take(64),
                                "title" to w.title.take(120),
                                "subtitle" to w.subtitle.take(120),
                                "category" to w.category.take(40),
                                "imageKey" to w.imageKey.take(64),
                                "priceCents" to w.priceCents.coerceIn(1L, 10000000L),
                                "createdAt" to FieldValue.serverTimestamp()
                            )
                        )
                    }
                }
                cart.forEach { c ->
                    val ref = db.collection("users").document(uid).collection("cart").document()
                    batch.set(
                        ref,
                        mapOf(
                            "productId" to c.productId.take(64),
                            "title" to c.title.take(120),
                            "subtitle" to c.subtitle.take(120),
                            "imageKey" to c.imageKey.take(64),
                            "unitPriceCents" to c.unitPriceCents.coerceIn(1L, 10000000L),
                            "quantity" to c.quantity.coerceIn(1L, 20L),
                            "selectedSize" to c.selectedSize.ifBlank { "One Size" }.take(20),
                            "selectedColor" to c.selectedColor.ifBlank { "Signature" }.take(40),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
                addresses.forEach { a ->
                    val ref = db.collection("users").document(uid).collection("addresses").document()
                    batch.set(
                        ref,
                        mapOf(
                            "label" to a.label.take(30),
                            "fullName" to a.fullName.take(80),
                            "street" to a.street.take(160),
                            "city" to a.city.take(80),
                            "postalCode" to a.postalCode.take(20),
                            "phone" to a.phone.take(25),
                            "createdAt" to FieldValue.serverTimestamp(),
                            "updatedAt" to FieldValue.serverTimestamp()
                        )
                    )
                }
            }.await()
            Result.success(Unit)
        } catch (e: CancellationException) {
            throw e
        } catch (e: Exception) {
            handleFirestoreError(e, OperationType.WRITE, docPath)
            Result.failure(e)
        }
    }
}
