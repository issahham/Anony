package com.example.data.database

import android.content.Context
import androidx.room.Database
import androidx.room.Room
import androidx.room.RoomDatabase
import androidx.sqlite.db.SupportSQLiteDatabase
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch

@Database(
    entities = [
        UserEntity::class,
        VendorEntity::class,
        ProductEntity::class,
        CartItemEntity::class,
        OrderEntity::class,
        OrderItemEntity::class,
        InventoryLogEntity::class
    ],
    version = 1,
    exportSchema = false
)
abstract class AppDatabase : RoomDatabase() {
    abstract fun userDao(): UserDao
    abstract fun vendorDao(): VendorDao
    abstract fun productDao(): ProductDao
    abstract fun cartDao(): CartDao
    abstract fun orderDao(): OrderDao
    abstract fun inventoryLogDao(): InventoryLogDao

    companion object {
        @Volatile
        private var INSTANCE: AppDatabase? = null

        fun getDatabase(context: Context, scope: CoroutineScope): AppDatabase {
            return INSTANCE ?: synchronized(this) {
                val instance = Room.databaseBuilder(
                    context.applicationContext,
                    AppDatabase::class.java,
                    "market_database"
                )
                .addCallback(AppDatabaseCallback(scope))
                .build()
                INSTANCE = instance
                instance
            }
        }
    }

    private class AppDatabaseCallback(
        private val scope: CoroutineScope
    ) : RoomDatabase.Callback() {
        override fun onCreate(db: SupportSQLiteDatabase) {
            super.onCreate(db)
            INSTANCE?.let { database ->
                scope.launch(Dispatchers.IO) {
                    populateDatabase(database)
                }
            }
        }

        suspend fun populateDatabase(db: AppDatabase) {
            val userDao = db.userDao()
            val vendorDao = db.vendorDao()
            val productDao = db.productDao()
            val logDao = db.inventoryLogDao()

            // 1. Seed Logins (Customer: user/1111, Admin: admin/2222)
            val customerUser = UserEntity(
                userId = "user_101",
                username = "user",
                role = "CUSTOMER",
                email = "user@example.com",
                pinHash = "1111"
            )
            val adminUser = UserEntity(
                userId = "admin_101",
                username = "admin",
                role = "ADMIN",
                email = "admin@example.com",
                pinHash = "2222"
            )
            userDao.insertUser(customerUser)
            userDao.insertUser(adminUser)

            // 2. Seed Vendors
            val v1 = VendorEntity(
                vendorId = "vendor_tech",
                vendorName = "TechWorld Electronics",
                ownerUserId = "admin_101",
                description = "Cutting-edge gadgets, premium smartwatches, and headphones.",
                logoUrl = "https://images.unsplash.com/photo-1531297484001-80022131f5a1?w=200",
                rating = 4.8
            )
            val v2 = VendorEntity(
                vendorId = "vendor_apparel",
                vendorName = "AeroWear Clothing",
                ownerUserId = "admin_101",
                description = "Modern streetwear, comfortable windbreakers, and minimalist style.",
                logoUrl = "https://images.unsplash.com/photo-1483985988355-763728e1935b?w=200",
                rating = 4.6
            )
            val v3 = VendorEntity(
                vendorId = "vendor_home",
                vendorName = "HomeHeavens",
                ownerUserId = "admin_101",
                description = "Premium soy candles, elegant ceramics, and interior accents.",
                logoUrl = "https://images.unsplash.com/photo-1513519245088-0e12902e5a38?w=200",
                rating = 4.5
            )
            vendorDao.insertVendor(v1)
            vendorDao.insertVendor(v2)
            vendorDao.insertVendor(v3)

            // 3. Seed Products
            val products = listOf(
                ProductEntity(
                    productId = "prod_headphones",
                    vendorId = v1.vendorId,
                    vendorName = v1.vendorName,
                    title = "Quantum Headphone X",
                    description = "Experience rich, active noise-cancelling sound with custom bass boost and lightweight composite design. Up to 40 hours of battery life on a single charge.",
                    price = 149.99,
                    imageUrl = "https://images.unsplash.com/photo-1505740420928-5e560c06d30e?w=500",
                    category = "Electronics",
                    stockCount = 18
                ),
                ProductEntity(
                    productId = "prod_smartwatch",
                    vendorId = v1.vendorId,
                    vendorName = v1.vendorName,
                    title = "Ultra Watch Series 4",
                    description = "Stay connected with custom heart rate sensors, continuous workout logs, and an ambient OLED always-on display. Water-resistant up to 50 meters.",
                    price = 249.99,
                    imageUrl = "https://images.unsplash.com/photo-1523275335684-37898b6baf30?w=500",
                    category = "Electronics",
                    stockCount = 12
                ),
                ProductEntity(
                    productId = "prod_cotton_tee",
                    vendorId = v2.vendorId,
                    vendorName = v2.vendorName,
                    title = "Minimalist Cotton Tee",
                    description = "Pre-shrunk ultra-soft combed cotton tee. A structured heavy-knit crewneck that maintains its shape after multiple washes.",
                    price = 29.99,
                    imageUrl = "https://images.unsplash.com/photo-1521572267360-ee0c2909d518?w=500",
                    category = "Apparel",
                    stockCount = 45
                ),
                ProductEntity(
                    productId = "prod_windbreaker",
                    vendorId = v2.vendorId,
                    vendorName = v2.vendorName,
                    title = "Shield Windbreaker Jacket",
                    description = "Ripstop lightweight outer shell with waterproof zippers. Features an adjustable hood and a ventilated mesh back for dynamic outdoor comfort.",
                    price = 89.99,
                    imageUrl = "https://images.unsplash.com/photo-1551028719-00167b16eac5?w=500",
                    category = "Apparel",
                    stockCount = 15
                ),
                ProductEntity(
                    productId = "prod_soy_candle",
                    vendorId = v3.vendorId,
                    vendorName = v3.vendorName,
                    title = "Aromatic Soy Wax Candle",
                    description = "Scented with organic lavender and high-grade essential oils. Hand-poured in a recycled glass jar with a lead-free slow-burn wood wick.",
                    price = 19.99,
                    imageUrl = "https://images.unsplash.com/photo-1508615070457-7baebe4003ab?w=500",
                    category = "Home",
                    stockCount = 35
                ),
                ProductEntity(
                    productId = "prod_flower_vase",
                    vendorId = v3.vendorId,
                    vendorName = v3.vendorName,
                    title = "Ceramic Textured Vase",
                    description = "Individually hand-glazed abstract ceramic vessel. A unique sculptural centerpiece suitable for dried foliage or simple fresh florals.",
                    price = 34.99,
                    imageUrl = "https://images.unsplash.com/photo-1578500494198-246f612d3b3d?w=500",
                    category = "Home",
                    stockCount = 8
                )
            )

            for (p in products) {
                productDao.insertProduct(p)
                // Initial inventory logs
                logDao.insertLog(
                    InventoryLogEntity(
                        productId = p.productId,
                        productTitle = p.title,
                        vendorId = p.vendorId,
                        changeAmount = p.stockCount,
                        reason = "INITIAL"
                    )
                )
            }
        }
    }
}
