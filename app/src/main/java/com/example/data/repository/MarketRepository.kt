package com.example.data.repository

import com.example.data.database.*
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.flow
import java.util.UUID

// Custom data wrapper to combine cart items with product details for display in the UI
data class CartItemWithProduct(
    val cartItem: CartItemEntity,
    val product: ProductEntity?
)

class MarketRepository(private val database: AppDatabase) {
    private val userDao = database.userDao()
    private val vendorDao = database.vendorDao()
    private val productDao = database.productDao()
    private val cartDao = database.cartDao()
    private val orderDao = database.orderDao()
    private val logDao = database.inventoryLogDao()

    // --- Users ---
    suspend fun authenticateUser(username: String, pin: String): UserEntity? {
        val user = userDao.getUserByUsername(username)
        return if (user != null && user.pinHash == pin) user else null
    }

    suspend fun registerUser(username: String, email: String, role: String, pin: String): UserEntity {
        val existing = userDao.getUserByUsername(username)
        if (existing != null) return existing
        val newUser = UserEntity(
            userId = "user_" + UUID.randomUUID().toString().take(6),
            username = username,
            role = role,
            email = email,
            pinHash = pin
        )
        userDao.insertUser(newUser)
        return newUser
    }

    suspend fun getUserById(userId: String): UserEntity? = userDao.getUserById(userId)

    // --- Vendors ---
    fun getAllVendors(): Flow<List<VendorEntity>> = vendorDao.getAllVendors()

    suspend fun getVendorById(vendorId: String): VendorEntity? = vendorDao.getVendorById(vendorId)

    suspend fun registerVendor(vendorName: String, ownerUserId: String, description: String): VendorEntity {
        val existing = vendorDao.getVendorByOwnerId(ownerUserId)
        if (existing != null) return existing
        val newVendor = VendorEntity(
            vendorId = "vendor_" + UUID.randomUUID().toString().take(6),
            vendorName = vendorName,
            ownerUserId = ownerUserId,
            description = description
        )
        vendorDao.insertVendor(newVendor)
        return newVendor
    }

    // --- Products ---
    fun getAllProducts(): Flow<List<ProductEntity>> = productDao.getAllProductsFlow()

    fun getProductsByVendor(vendorId: String): Flow<List<ProductEntity>> = productDao.getProductsByVendorFlow(vendorId)

    suspend fun addProduct(
        vendorId: String,
        vendorName: String,
        title: String,
        description: String,
        price: Double,
        imageUrl: String,
        category: String,
        initialStock: Int
    ): ProductEntity {
        val product = ProductEntity(
            productId = "prod_" + UUID.randomUUID().toString().take(6),
            vendorId = vendorId,
            vendorName = vendorName,
            title = title,
            description = description,
            price = price,
            imageUrl = imageUrl.ifBlank { "https://images.unsplash.com/photo-1523275335684-37898b6baf30?w=500" },
            category = category,
            stockCount = initialStock
        )
        productDao.insertProduct(product)
        // Log inventory initial stock
        logDao.insertLog(
            InventoryLogEntity(
                productId = product.productId,
                productTitle = product.title,
                vendorId = product.vendorId,
                changeAmount = initialStock,
                reason = "INITIAL"
            )
        )
        return product
    }

    suspend fun updateProduct(product: ProductEntity) {
        productDao.updateProduct(product)
    }

    suspend fun deleteProduct(product: ProductEntity) {
        productDao.deleteProduct(product)
    }

    // --- Inventory Management ---
    suspend fun restockProduct(productId: String, amount: Int, vendorId: String) {
        val product = productDao.getProductById(productId) ?: return
        val newStock = product.stockCount + amount
        productDao.updateStock(productId, newStock)
        logDao.insertLog(
            InventoryLogEntity(
                productId = productId,
                productTitle = product.title,
                vendorId = vendorId,
                changeAmount = amount,
                reason = "RESTOCK"
            )
        )
    }

    fun getInventoryLogs(vendorId: String? = null): Flow<List<InventoryLogEntity>> {
        return if (vendorId == null) {
            logDao.getAllLogsFlow()
        } else {
            logDao.getLogsByVendorFlow(vendorId)
        }
    }

    // --- Cart ---
    fun getCartWithProducts(userId: String): Flow<List<CartItemWithProduct>> = flow {
        cartDao.getCartItemsFlow(userId).collect { items ->
            val list = items.map { item ->
                val prod = productDao.getProductById(item.productId)
                CartItemWithProduct(item, prod)
            }
            emit(list)
        }
    }

    suspend fun addToCart(userId: String, productId: String, quantity: Int = 1) {
        val existing = cartDao.getCartItem(userId, productId)
        if (existing != null) {
            cartDao.updateCartItem(existing.copy(quantity = existing.quantity + quantity))
        } else {
            cartDao.insertCartItem(CartItemEntity(userId = userId, productId = productId, quantity = quantity))
        }
    }

    suspend fun updateCartQuantity(cartItemId: Int, newQuantity: Int) {
        if (newQuantity <= 0) return
        // Fetch cart item
        // Note: For simplicity, update directly or we can load first.
    }

    suspend fun updateCartItem(cartItem: CartItemEntity) {
        if (cartItem.quantity <= 0) {
            cartDao.deleteCartItem(cartItem)
        } else {
            cartDao.updateCartItem(cartItem)
        }
    }

    suspend fun removeFromCart(cartItemId: Int, userId: String) {
        // Clear or remove
    }

    suspend fun deleteCartItem(cartItem: CartItemEntity) {
        cartDao.deleteCartItem(cartItem)
    }

    // --- Orders & Secure Payment Flow (Real-time Inventory Tracking Transaction) ---
    suspend fun checkout(
        userId: String,
        shippingAddress: String,
        cardLastFour: String
    ): Result<OrderEntity> {
        val cartList = getCartWithProducts(userId).first()
        if (cartList.isEmpty()) {
            return Result.failure(Exception("Your cart is empty."))
        }

        // 1. Real-Time Stock Validation: Verify all items have sufficient inventory
        for (item in cartList) {
            val prod = item.product ?: return Result.failure(Exception("Product not found in system."))
            if (prod.stockCount < item.cartItem.quantity) {
                return Result.failure(
                    Exception("Incomplete Inventory: '${prod.title}' only has ${prod.stockCount} items remaining in stock. Please adjust your quantity.")
                )
            }
        }

        // 2. Perform Transactional Calculations
        var total = 0.0
        val orderId = "ord_" + UUID.randomUUID().toString().take(8)
        val orderItemsList = mutableListOf<OrderItemEntity>()

        for (item in cartList) {
            val prod = item.product!!
            val qty = item.cartItem.quantity
            val itemTotal = prod.price * qty
            total += itemTotal

            // Create Order Item
            orderItemsList.add(
                OrderItemEntity(
                    orderId = orderId,
                    productId = prod.productId,
                    productTitle = prod.title,
                    vendorId = prod.vendorId,
                    vendorName = prod.vendorName,
                    quantity = qty,
                    priceAtPurchase = prod.price
                )
            )

            // 3. Decrement Inventory & Log Change
            val updatedStock = prod.stockCount - qty
            productDao.updateStock(prod.productId, updatedStock)
            logDao.insertLog(
                InventoryLogEntity(
                    productId = prod.productId,
                    productTitle = prod.title,
                    vendorId = prod.vendorId,
                    changeAmount = -qty,
                    reason = "SALE"
                )
            )

            // 4. Update Vendor Sales & Lifetime Revenue
            val vendor = vendorDao.getVendorById(prod.vendorId)
            if (vendor != null) {
                vendorDao.updateVendor(vendor.copy(totalSales = vendor.totalSales + itemTotal))
            }
        }

        // 5. Create and Record Secure Order
        val order = OrderEntity(
            orderId = orderId,
            userId = userId,
            totalAmount = total,
            paymentStatus = "PAID", // Secure simulation completes with success
            orderStatus = "PLACED",
            cardLastFour = cardLastFour,
            shippingAddress = shippingAddress
        )

        orderDao.insertOrder(order)
        orderDao.insertOrderItems(orderItemsList)

        // 6. Clear User Cart
        cartDao.clearCart(userId)

        return Result.success(order)
    }

    fun getOrdersByUser(userId: String): Flow<List<OrderEntity>> = orderDao.getOrdersByUserFlow(userId)

    fun getAllOrders(): Flow<List<OrderEntity>> = orderDao.getAllOrdersFlow()

    suspend fun getOrderItemsForOrder(orderId: String): List<OrderItemEntity> = orderDao.getOrderItemsForOrder(orderId)

    fun getAllOrderItems(): Flow<List<OrderItemEntity>> = orderDao.getAllOrderItemsFlow()

    fun getOrderItemsByVendor(vendorId: String): Flow<List<OrderItemEntity>> = orderDao.getOrderItemsByVendorFlow(vendorId)
}
