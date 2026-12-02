package com.example.viewmodel

import android.util.Log
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.GuestLocalStore
import com.example.data.ProductCatalog
import com.example.data.ShopRepository
import com.example.model.AppCurrency
import com.example.model.CartItem
import com.example.model.OrderRecord
import com.example.model.OrderStatus
import com.example.model.PriceFilter
import com.example.model.Product
import com.example.model.ProductCategory
import com.example.model.ProductReview
import com.example.model.ShippingAddress
import com.example.model.SortOption
import com.example.model.UiState
import com.example.model.WishlistItem
import com.google.firebase.firestore.FirebaseFirestoreException
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.SharingStarted
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.catch
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.stateIn
import kotlinx.coroutines.launch

data class BagPricing(
    val subtotalCents: Long = 0L,
    val discountCents: Long = 0L,
    val shippingCents: Long = 0L,
    val totalCents: Long = 0L,
    val itemCount: Long = 0L,
    val freeShippingRemainingCents: Long = 30000L
)

class ShopViewModel(
    private val repository: ShopRepository?,
    private val guestStore: GuestLocalStore,
    private val currentUserId: String?
) : ViewModel() {

    val isSignedIn: Boolean = !currentUserId.isNullOrBlank() && repository != null

    init {
        if (isSignedIn && repository != null) {
            viewModelScope.launch {
                val (guestWish, guestCart, guestAddr) = guestStore.snapshotGuestState()
                if (guestWish.isNotEmpty() || guestCart.isNotEmpty() || guestAddr.isNotEmpty()) {
                    repository.importGuestData(guestWish, guestCart, guestAddr)
                        .onSuccess {
                            guestStore.clearGuestCommerceAfterSync()
                            _snackbarMessage.value = "Synced your saved bag & wishlist to cloud"
                        }
                }
            }
        }
    }

    val wishlistState: StateFlow<UiState<List<WishlistItem>>> =
        if (repository != null && currentUserId != null) {
            repository.observeWishlist(currentUserId).toUiStateFlow("wishlist")
        } else {
            guestStore.wishlistFlow.map<List<WishlistItem>, UiState<List<WishlistItem>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
        }

    val cartState: StateFlow<UiState<List<CartItem>>> =
        if (repository != null && currentUserId != null) {
            repository.observeCart(currentUserId).toUiStateFlow("cart")
        } else {
            guestStore.cartFlow.map<List<CartItem>, UiState<List<CartItem>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
        }

    val addressesState: StateFlow<UiState<List<ShippingAddress>>> =
        if (repository != null && currentUserId != null) {
            repository.observeAddresses(currentUserId).toUiStateFlow("addresses")
        } else {
            guestStore.addressesFlow.map<List<ShippingAddress>, UiState<List<ShippingAddress>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
        }

    val ordersState: StateFlow<UiState<List<OrderRecord>>> =
        if (repository != null && currentUserId != null) {
            repository.observeOrders(currentUserId).toUiStateFlow("orders")
        } else {
            guestStore.ordersFlow.map<List<OrderRecord>, UiState<List<OrderRecord>>> { UiState.Success(it) }
                .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), UiState.Loading)
        }

    val currency: StateFlow<AppCurrency> = guestStore.currencyFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), AppCurrency.USD)

    val recentlyViewedProducts: StateFlow<List<Product>> = guestStore.recentlyViewedFlow
        .map { ids -> ids.mapNotNull { ProductCatalog.findById(it) } }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyList())

    val customReviews: StateFlow<Map<String, List<ProductReview>>> = guestStore.customReviewsFlow
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), emptyMap())

    private val _selectedCategory = MutableStateFlow(ProductCategory.ALL)
    val selectedCategory: StateFlow<ProductCategory> = _selectedCategory.asStateFlow()

    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _sortOption = MutableStateFlow(SortOption.FEATURED)
    val sortOption: StateFlow<SortOption> = _sortOption.asStateFlow()

    private val _priceFilter = MutableStateFlow(PriceFilter.ALL)
    val priceFilter: StateFlow<PriceFilter> = _priceFilter.asStateFlow()

    private val _promoInput = MutableStateFlow("")
    val promoInput: StateFlow<String> = _promoInput.asStateFlow()

    private val _appliedPromo = MutableStateFlow<String?>(null)
    val appliedPromo: StateFlow<String?> = _appliedPromo.asStateFlow()

    private val _expressShipping = MutableStateFlow(false)
    val expressShipping: StateFlow<Boolean> = _expressShipping.asStateFlow()

    private val _selectedPaymentLabel = MutableStateFlow("Google Pay Express")
    val selectedPaymentLabel: StateFlow<String> = _selectedPaymentLabel.asStateFlow()

    private val _selectedAddressId = MutableStateFlow<String?>(null)
    val selectedAddressId: StateFlow<String?> = _selectedAddressId.asStateFlow()

    private val _isPlacingOrder = MutableStateFlow(false)
    val isPlacingOrder: StateFlow<Boolean> = _isPlacingOrder.asStateFlow()

    private val _lastConfirmedOrder = MutableStateFlow<OrderRecord?>(null)
    val lastConfirmedOrder: StateFlow<OrderRecord?> = _lastConfirmedOrder.asStateFlow()

    private val _snackbarMessage = MutableStateFlow<String?>(null)
    val snackbarMessage: StateFlow<String?> = _snackbarMessage.asStateFlow()

    val discoverProducts: StateFlow<List<Product>> = _selectedCategory
        .map { category ->
            if (category == ProductCategory.ALL) ProductCatalog.products
            else ProductCatalog.products.filter { it.category == category }
        }
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ProductCatalog.products)

    val exploreProducts: StateFlow<List<Product>> = combine(
        _searchQuery,
        _selectedCategory,
        _sortOption,
        _priceFilter
    ) { query, category, sort, price ->
        val q = query.trim().lowercase()
        val filtered = ProductCatalog.products.filter { product ->
            val matchesCat = category == ProductCategory.ALL || product.category == category
            val matchesQuery = q.isEmpty() ||
                product.title.lowercase().contains(q) ||
                product.subtitle.lowercase().contains(q) ||
                product.description.lowercase().contains(q) ||
                product.category.label.lowercase().contains(q)
            val matchesPrice = when (price) {
                PriceFilter.ALL -> true
                PriceFilter.UNDER_250 -> product.priceCents < 25000L
                PriceFilter.MID_250_600 -> product.priceCents in 25000L..60000L
                PriceFilter.LUXURY_600_PLUS -> product.priceCents > 60000L
            }
            matchesCat && matchesQuery && matchesPrice
        }
        when (sort) {
            SortOption.FEATURED -> filtered.sortedByDescending { it.featured }
            SortOption.PRICE_LOW -> filtered.sortedBy { it.priceCents }
            SortOption.PRICE_HIGH -> filtered.sortedByDescending { it.priceCents }
            SortOption.TOP_RATED -> filtered.sortedByDescending { it.rating }
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), ProductCatalog.products)

    val bagPricing: StateFlow<BagPricing> = combine(
        cartState,
        _appliedPromo,
        _expressShipping
    ) { cartUi, promo, express ->
        val items = (cartUi as? UiState.Success)?.data ?: emptyList()
        val subtotal = items.sumOf { it.unitPriceCents * it.quantity }
        val count = items.sumOf { it.quantity }
        val discountRate = when (promo?.uppercase()) {
            "ATELIER15" -> 0.15
            "WELCOME10" -> 0.10
            "VELOURA20" -> 0.20
            else -> 0.0
        }
        val discount = (subtotal * discountRate).toLong()
        val discountedSubtotal = (subtotal - discount).coerceAtLeast(0L)
        val shipping = when {
            items.isEmpty() -> 0L
            express -> 2500L
            discountedSubtotal >= FREE_SHIPPING_THRESHOLD_CENTS -> 0L
            else -> 1800L
        }
        val total = (discountedSubtotal + shipping).coerceAtLeast(0L)
        val remaining = (FREE_SHIPPING_THRESHOLD_CENTS - discountedSubtotal).coerceAtLeast(0L)
        BagPricing(
            subtotalCents = subtotal,
            discountCents = discount,
            shippingCents = shipping,
            totalCents = total,
            itemCount = count,
            freeShippingRemainingCents = remaining
        )
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS), BagPricing())

    fun selectCategory(category: ProductCategory) {
        _selectedCategory.value = category
    }

    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectSortOption(sort: SortOption) {
        _sortOption.value = sort
    }

    fun selectPriceFilter(filter: PriceFilter) {
        _priceFilter.value = filter
    }

    fun resetExploreFilters() {
        _searchQuery.value = ""
        _selectedCategory.value = ProductCategory.ALL
        _sortOption.value = SortOption.FEATURED
        _priceFilter.value = PriceFilter.ALL
    }

    fun setCurrency(newCurrency: AppCurrency) {
        viewModelScope.launch {
            guestStore.setCurrency(newCurrency)
            _snackbarMessage.value = "Prices switched to ${newCurrency.code} (${newCurrency.symbol})"
        }
    }

    fun recordProductView(productId: String) {
        viewModelScope.launch {
            guestStore.recordRecentlyViewed(productId)
        }
    }

    fun submitProductReview(productId: String, author: String, rating: Int, title: String, comment: String) {
        if (comment.isBlank()) {
            _snackbarMessage.value = "Please enter your review comment"
            return
        }
        viewModelScope.launch {
            guestStore.addCustomReview(productId, author, rating, title, comment)
            _snackbarMessage.value = "Thank you for sharing your review"
        }
    }

    fun updatePromoInput(code: String) {
        _promoInput.value = code.uppercase()
    }

    fun applyFlashPromo() {
        _promoInput.value = "ATELIER15"
        _appliedPromo.value = "ATELIER15"
        _snackbarMessage.value = "15% Off code ATELIER15 applied to your bag"
    }

    fun applyPromoCode() {
        val code = _promoInput.value.trim().uppercase()
        when (code) {
            "ATELIER15", "WELCOME10", "VELOURA20" -> {
                _appliedPromo.value = code
                _snackbarMessage.value = "Promo $code applied to your bag"
            }
            "" -> {
                _appliedPromo.value = null
            }
            else -> {
                _snackbarMessage.value = "Try ATELIER15, WELCOME10, or VELOURA20"
            }
        }
    }

    fun clearPromoCode() {
        _appliedPromo.value = null
        _promoInput.value = ""
    }

    fun setExpressShipping(express: Boolean) {
        _expressShipping.value = express
    }

    fun selectPaymentMethod(label: String) {
        _selectedPaymentLabel.value = label
    }

    fun selectAddress(addressId: String) {
        _selectedAddressId.value = addressId
    }

    fun consumeSnackbar() {
        _snackbarMessage.value = null
    }

    fun dismissOrderConfirmation() {
        _lastConfirmedOrder.value = null
    }

    fun toggleWishlist(product: Product) {
        val currentIds = (wishlistState.value as? UiState.Success)?.data
            ?.map { it.productId }?.toSet() ?: emptySet()
        val isSaved = currentIds.contains(product.id)
        viewModelScope.launch {
            if (isSignedIn && repository != null) {
                repository.toggleWishlist(product, isSaved)
                    .onSuccess { added ->
                        _snackbarMessage.value = if (added) {
                            "Saved ${product.title} to Wishlist"
                        } else {
                            "Removed ${product.title} from Wishlist"
                        }
                    }
                    .onFailure { err ->
                        _snackbarMessage.value = err.localizedMessage ?: "Unable to update wishlist"
                    }
            } else {
                val added = guestStore.toggleWishlist(product)
                _snackbarMessage.value = if (added) {
                    "Saved ${product.title} to Wishlist"
                } else {
                    "Removed ${product.title} from Wishlist"
                }
            }
        }
    }

    fun addToBag(product: Product, size: String? = null, color: String? = null) {
        val currentItems = (cartState.value as? UiState.Success)?.data ?: emptyList()
        val chosenSize = size ?: product.sizes.firstOrNull() ?: "One Size"
        val chosenColor = color ?: product.colors.firstOrNull() ?: "Signature"
        viewModelScope.launch {
            if (isSignedIn && repository != null) {
                repository.addToCart(product, chosenSize, chosenColor, currentItems)
                    .onSuccess { _snackbarMessage.value = "${product.title} added to bag" }
                    .onFailure { err ->
                        _snackbarMessage.value = err.localizedMessage ?: "Unable to add item to bag"
                    }
            } else {
                guestStore.addToCart(product, chosenSize, chosenColor)
                _snackbarMessage.value = "${product.title} added to bag"
            }
        }
    }

    fun moveWishlistItemToBag(item: WishlistItem) {
        val product = ProductCatalog.findById(item.productId) ?: return
        addToBag(product)
    }

    fun updateQuantity(cartItemId: String, newQuantity: Long) {
        viewModelScope.launch {
            if (isSignedIn && repository != null) {
                repository.updateCartQuantity(cartItemId, newQuantity)
                    .onFailure { err ->
                        _snackbarMessage.value = err.localizedMessage ?: "Could not update quantity"
                    }
            } else {
                guestStore.updateCartQuantity(cartItemId, newQuantity)
            }
        }
    }

    fun removeFromBag(cartItemId: String) {
        viewModelScope.launch {
            if (isSignedIn && repository != null) {
                repository.removeFromCart(cartItemId)
                    .onSuccess { _snackbarMessage.value = "Item removed from bag" }
                    .onFailure { err ->
                        _snackbarMessage.value = err.localizedMessage ?: "Could not remove item"
                    }
            } else {
                guestStore.removeFromCart(cartItemId)
                _snackbarMessage.value = "Item removed from bag"
            }
        }
    }

    fun saveNewAddress(
        label: String,
        fullName: String,
        street: String,
        city: String,
        postalCode: String,
        phone: String,
        onSaved: () -> Unit = {}
    ) {
        viewModelScope.launch {
            val result = if (isSignedIn && repository != null) {
                repository.saveAddress(label, fullName, street, city, postalCode, phone)
            } else {
                guestStore.saveAddress(label, fullName, street, city, postalCode, phone)
            }
            result.onSuccess { newId ->
                _selectedAddressId.value = newId
                _snackbarMessage.value = "Shipping address saved"
                onSaved()
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Please check all address fields"
            }
        }
    }

    fun deleteAddress(addressId: String) {
        viewModelScope.launch {
            if (isSignedIn && repository != null) {
                repository.deleteAddress(addressId)
                    .onSuccess {
                        if (_selectedAddressId.value == addressId) _selectedAddressId.value = null
                        _snackbarMessage.value = "Address removed"
                    }
                    .onFailure { err ->
                        _snackbarMessage.value = err.localizedMessage ?: "Could not delete address"
                    }
            } else {
                guestStore.deleteAddress(addressId)
                if (_selectedAddressId.value == addressId) _selectedAddressId.value = null
                _snackbarMessage.value = "Address removed"
            }
        }
    }

    fun placeOrder(shippingAddressLine: String, onOrderComplete: () -> Unit) {
        val currentItems = (cartState.value as? UiState.Success)?.data ?: emptyList()
        if (currentItems.isEmpty()) {
            _snackbarMessage.value = "Your shopping bag is empty"
            return
        }
        val pricing = bagPricing.value
        viewModelScope.launch {
            _isPlacingOrder.value = true
            val result = if (isSignedIn && repository != null) {
                repository.placeOrder(
                    cartItems = currentItems,
                    shippingAddressLine = shippingAddressLine,
                    paymentLabel = _selectedPaymentLabel.value,
                    promoCode = _appliedPromo.value,
                    subtotalCents = pricing.subtotalCents,
                    discountCents = pricing.discountCents,
                    shippingCents = pricing.shippingCents,
                    totalCents = pricing.totalCents
                )
            } else {
                guestStore.placeOrder(
                    cartItems = currentItems,
                    shippingAddressLine = shippingAddressLine,
                    paymentLabel = _selectedPaymentLabel.value,
                    promoCode = _appliedPromo.value,
                    subtotalCents = pricing.subtotalCents,
                    discountCents = pricing.discountCents,
                    shippingCents = pricing.shippingCents,
                    totalCents = pricing.totalCents
                )
            }
            _isPlacingOrder.value = false
            result.onSuccess { order ->
                _appliedPromo.value = null
                _promoInput.value = ""
                _lastConfirmedOrder.value = order
                onOrderComplete()
            }.onFailure { err ->
                _snackbarMessage.value = err.localizedMessage ?: "Unable to place order"
            }
        }
    }

    fun advanceOrderStatus(order: OrderRecord) {
        val current = OrderStatus.fromRaw(order.status)
        val next = current.nextStatus() ?: return
        viewModelScope.launch {
            if (isSignedIn && repository != null) {
                repository.advanceOrderStatus(order.id, next)
                    .onSuccess { _snackbarMessage.value = "Order ${order.orderNumber} updated to ${next.displayLabel}" }
                    .onFailure { err -> _snackbarMessage.value = err.localizedMessage ?: "Could not update order" }
            } else {
                guestStore.advanceOrderStatus(order.id, next)
                _snackbarMessage.value = "Order ${order.orderNumber} updated to ${next.displayLabel}"
            }
        }
    }

    private fun <T> Flow<List<T>>.toUiStateFlow(label: String): StateFlow<UiState<List<T>>> =
        this.map<List<T>, UiState<List<T>>> { UiState.Success(it) }
            .catch { error ->
                val firestoreError = generateSequence(error) { it.cause }
                    .filterIsInstance<FirebaseFirestoreException>()
                    .firstOrNull()
                if (firestoreError == null && error is CancellationException) throw error
                val rootError = firestoreError ?: error
                Log.w(TAG, "Error observing $label", rootError)
                emit(UiState.Error(rootError.message ?: "Failed to load $label"))
            }
            .stateIn(
                scope = viewModelScope,
                started = SharingStarted.WhileSubscribed(STOP_TIMEOUT_MILLIS),
                initialValue = UiState.Loading
            )

    private companion object {
        const val TAG = "ShopViewModel"
        const val STOP_TIMEOUT_MILLIS = 5000L
        const val FREE_SHIPPING_THRESHOLD_CENTS = 30000L
    }
}
