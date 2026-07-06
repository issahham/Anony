package com.example.data.database

import androidx.room.Entity
import androidx.room.PrimaryKey

@Entity(tableName = "users")
data class UserEntity(
    @PrimaryKey val userId: String,
    val username: String,
    val role: String, // "CUSTOMER", "ADMIN", "VENDOR"
    val email: String,
    val pinHash: String // Simple lock PIN or password
)

@Entity(tableName = "vendors")
data class VendorEntity(
    @PrimaryKey val vendorId: String,
    val vendorName: String,
    val ownerUserId: String,
    val description: String,
    val totalSales: Double = 0.0,
    val rating: Double = 4.5,
    val logoUrl: String = ""
)

@Entity(tableName = "products")
data class ProductEntity(
    @PrimaryKey val productId: String,
    val vendorId: String,
    val vendorName: String,
    val title: String,
    val description: String,
    val price: Double,
    val imageUrl: String,
    val category: String,
    val stockCount: Int
)

@Entity(tableName = "cart_items")
data class CartItemEntity(
    @PrimaryKey(autoGenerate = true) val cartItemId: Int = 0,
    val userId: String,
    val productId: String,
    val quantity: Int
)

@Entity(tableName = "orders")
data class OrderEntity(
    @PrimaryKey val orderId: String,
    val userId: String,
    val totalAmount: Double,
    val paymentStatus: String, // "PAID", "PENDING", "FAILED"
    val orderStatus: String, // "PLACED", "PROCESSING", "SHIPPED", "DELIVERED"
    val timestamp: Long = System.currentTimeMillis(),
    val cardLastFour: String = "",
    val shippingAddress: String = ""
)

@Entity(tableName = "order_items")
data class OrderItemEntity(
    @PrimaryKey(autoGenerate = true) val orderItemId: Int = 0,
    val orderId: String,
    val productId: String,
    val productTitle: String,
    val vendorId: String,
    val vendorName: String,
    val quantity: Int,
    val priceAtPurchase: Double
)

@Entity(tableName = "inventory_logs")
data class InventoryLogEntity(
    @PrimaryKey(autoGenerate = true) val logId: Int = 0,
    val productId: String,
    val productTitle: String,
    val vendorId: String,
    val changeAmount: Int, // e.g. -2 for sale, +10 for restock
    val reason: String, // "SALE", "RESTOCK", "INITIAL"
    val timestamp: Long = System.currentTimeMillis()
)
