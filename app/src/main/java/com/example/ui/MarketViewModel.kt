package com.example.ui

import android.app.Application
import androidx.lifecycle.AndroidViewModel
import androidx.lifecycle.viewModelScope
import com.example.data.database.AppDatabase
import com.example.data.database.CartItemEntity
import com.example.data.database.InventoryLogEntity
import com.example.data.database.OrderEntity
import com.example.data.database.OrderItemEntity
import com.example.data.database.ProductEntity
import com.example.data.database.UserEntity
import com.example.data.database.VendorEntity
import com.example.data.repository.CartItemWithProduct
import com.example.data.repository.MarketRepository
import kotlinx.coroutines.flow.*
import kotlinx.coroutines.launch

class MarketViewModel(application: Application) : AndroidViewModel(application) {
    private val repository: MarketRepository

    init {
        val database = AppDatabase.getDatabase(application, viewModelScope)
        repository = MarketRepository(database)
    }

    // --- Authentication State ---
    private val _currentUser = MutableStateFlow<UserEntity?>(null)
    val currentUser: StateFlow<UserEntity?> = _currentUser.asStateFlow()

    private val _selectedVendorForAdmin = MutableStateFlow<VendorEntity?>(null)
    val selectedVendorForAdmin: StateFlow<VendorEntity?> = _selectedVendorForAdmin.asStateFlow()

    private val _loginError = MutableStateFlow<String?>(null)
    val loginError: StateFlow<String?> = _loginError.asStateFlow()

    // --- Customer Navigation / Shopping State ---
    private val _searchQuery = MutableStateFlow("")
    val searchQuery: StateFlow<String> = _searchQuery.asStateFlow()

    private val _selectedCategory = MutableStateFlow("All")
    val selectedCategory: StateFlow<String> = _selectedCategory.asStateFlow()

    // Combined Products Flow with Search & Category filters
    val products: StateFlow<List<ProductEntity>> = combine(
        repository.getAllProducts(),
        _searchQuery,
        _selectedCategory
    ) { allProducts, query, category ->
        allProducts.filter { product ->
            val matchesQuery = product.title.contains(query, ignoreCase = true) ||
                    product.description.contains(query, ignoreCase = true) ||
                    product.vendorName.contains(query, ignoreCase = true)
            val matchesCategory = category == "All" || product.category.equals(category, ignoreCase = true)
            matchesQuery && matchesCategory
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val vendors: StateFlow<List<VendorEntity>> = repository.getAllVendors()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Cart Flow (Reactive to current logged-in user) ---
    val cartItems: StateFlow<List<CartItemWithProduct>> = _currentUser.flatMapLatest { user ->
        if (user != null) {
            repository.getCartWithProducts(user.userId)
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val cartTotal: StateFlow<Double> = cartItems.map { items ->
        items.sumOf { (it.product?.price ?: 0.0) * it.cartItem.quantity }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), 0.0)

    // --- Orders Flow ---
    val customerOrders: StateFlow<List<OrderEntity>> = _currentUser.flatMapLatest { user ->
        if (user != null) {
            repository.getOrdersByUser(user.userId)
        } else {
            flowOf(emptyList())
        }
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val adminOrders: StateFlow<List<OrderEntity>> = repository.getAllOrders()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    val adminOrderItems: StateFlow<List<OrderItemEntity>> = repository.getAllOrderItems()
        .stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Inventory Logs Flow (Reactive to active Admin Vendor) ---
    val inventoryLogs: StateFlow<List<InventoryLogEntity>> = _selectedVendorForAdmin.flatMapLatest { vendor ->
        repository.getInventoryLogs(vendor?.vendorId)
    }.stateIn(viewModelScope, SharingStarted.WhileSubscribed(5000), emptyList())

    // --- Checkout state ---
    private val _checkoutState = MutableStateFlow<CheckoutUiState>(CheckoutUiState.Idle)
    val checkoutState: StateFlow<CheckoutUiState> = _checkoutState.asStateFlow()

    // --- Auth Actions ---
    fun login(username: String, pin: String) {
        viewModelScope.launch {
            _loginError.value = null
            val user = repository.authenticateUser(username, pin)
            if (user != null) {
                _currentUser.value = user
                // If user is Admin or Vendor, auto-select their owned vendor, or fallback to the first vendor
                if (user.role == "ADMIN" || user.role == "VENDOR") {
                    val userVendor = vendors.value.find { it.ownerUserId == user.userId }
                    _selectedVendorForAdmin.value = userVendor ?: vendors.value.firstOrNull()
                }
            } else {
                _loginError.value = "Invalid username or security PIN. (Try user/1111 or admin/2222)"
            }
        }
    }

    fun register(
        username: String,
        email: String,
        role: String,
        pin: String,
        vendorName: String = "",
        vendorDescription: String = ""
    ) {
        viewModelScope.launch {
            _loginError.value = null
            if (username.isBlank() || email.isBlank() || pin.length < 4) {
                _loginError.value = "Please fill all fields and provide a 4-digit PIN."
                return@launch
            }
            val newUser = repository.registerUser(username, email, role, pin)
            _currentUser.value = newUser
            if (role == "ADMIN" || role == "VENDOR") {
                // Register a custom vendor automatically for custom Admin/Vendor
                val finalVendorName = if (vendorName.isNotBlank()) vendorName else "${username.replaceFirstChar { it.uppercase() }}'s Store"
                val finalVendorDesc = if (vendorDescription.isNotBlank()) vendorDescription else "Custom vendor registered by administrator $username."
                val vendor = repository.registerVendor(
                    vendorName = finalVendorName,
                    ownerUserId = newUser.userId,
                    description = finalVendorDesc
                )
                _selectedVendorForAdmin.value = vendor
            }
        }
    }

    fun logout() {
        _currentUser.value = null
        _selectedVendorForAdmin.value = null
        _checkoutState.value = CheckoutUiState.Idle
        _searchQuery.value = ""
        _selectedCategory.value = "All"
    }

    fun selectAdminVendor(vendor: VendorEntity) {
        _selectedVendorForAdmin.value = vendor
    }

    // --- Search & Category actions ---
    fun updateSearchQuery(query: String) {
        _searchQuery.value = query
    }

    fun selectCategory(category: String) {
        _selectedCategory.value = category
    }

    // --- Cart Actions ---
    fun addToCart(productId: String, quantity: Int = 1) {
        val userId = _currentUser.value?.userId ?: return
        viewModelScope.launch {
            repository.addToCart(userId, productId, quantity)
        }
    }

    fun updateCartItemQuantity(cartItem: CartItemEntity, change: Int) {
        viewModelScope.launch {
            val targetQty = cartItem.quantity + change
            repository.updateCartItem(cartItem.copy(quantity = targetQty))
        }
    }

    fun removeCartItem(cartItem: CartItemEntity) {
        viewModelScope.launch {
            repository.deleteCartItem(cartItem)
        }
    }

    // --- Admin Product & Inventory Actions ---
    fun addProductByAdmin(
        title: String,
        description: String,
        price: Double,
        imageUrl: String,
        category: String,
        stockCount: Int
    ) {
        val currentVendor = _selectedVendorForAdmin.value ?: return
        viewModelScope.launch {
            repository.addProduct(
                vendorId = currentVendor.vendorId,
                vendorName = currentVendor.vendorName,
                title = title,
                description = description,
                price = price,
                imageUrl = imageUrl,
                category = category,
                initialStock = stockCount
            )
        }
    }

    fun updateProductByAdmin(product: ProductEntity) {
        viewModelScope.launch {
            repository.updateProduct(product)
        }
    }

    fun deleteProductByAdmin(product: ProductEntity) {
        viewModelScope.launch {
            repository.deleteProduct(product)
        }
    }

    fun restockProductByAdmin(productId: String, restockQty: Int) {
        val currentVendor = _selectedVendorForAdmin.value ?: return
        if (restockQty <= 0) return
        viewModelScope.launch {
            repository.restockProduct(productId, restockQty, currentVendor.vendorId)
        }
    }

    // --- Checkout Flow (Secure Payment Integration Simulation) ---
    fun startCheckout() {
        _checkoutState.value = CheckoutUiState.EnteringDetails
    }

    fun submitPayment(
        cardName: String,
        cardNumber: String,
        cardExpiry: String,
        cardCvv: String,
        shippingAddress: String
    ) {
        val user = _currentUser.value ?: return
        viewModelScope.launch {
            _checkoutState.value = CheckoutUiState.ProcessingPayment

            // Simulate credit card validations
            if (cardName.isBlank() || cardNumber.length < 16 || cardExpiry.length < 5 || cardCvv.length < 3) {
                _checkoutState.value = CheckoutUiState.PaymentError("Secure Validation Failed: Invalid card details.")
                return@launch
            }

            if (shippingAddress.isBlank()) {
                _checkoutState.value = CheckoutUiState.PaymentError("Secure Validation Failed: Shipping address is required.")
                return@launch
            }

            // Secure simulated authorization lag
            kotlinx.coroutines.delay(1800)

            val lastFour = cardNumber.takeLast(4)
            val result = repository.checkout(user.userId, shippingAddress, lastFour)

            result.fold(
                onSuccess = { order ->
                    _checkoutState.value = CheckoutUiState.PaymentSuccess(order)
                },
                onFailure = { error ->
                    _checkoutState.value = CheckoutUiState.PaymentError(error.message ?: "Transaction cancelled by banking system.")
                }
            )
        }
    }

    fun resetCheckout() {
        _checkoutState.value = CheckoutUiState.Idle
    }
}

sealed interface CheckoutUiState {
    object Idle : CheckoutUiState
    object EnteringDetails : CheckoutUiState
    object ProcessingPayment : CheckoutUiState
    data class PaymentSuccess(val order: OrderEntity) : CheckoutUiState
    data class PaymentError(val message: String) : CheckoutUiState
}
