package com.example.ui.screens

import android.widget.Toast
import androidx.compose.animation.*
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import coil.compose.AsyncImage
import com.example.data.database.InventoryLogEntity
import com.example.data.database.OrderItemEntity
import com.example.data.database.ProductEntity
import com.example.data.database.VendorEntity
import com.example.ui.MarketViewModel
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun AdminScreen(
    viewModel: MarketViewModel,
    modifier: Modifier = Modifier
) {
    val user by viewModel.currentUser.collectAsState()
    val vendors by viewModel.vendors.collectAsState()
    val activeVendor by viewModel.selectedVendorForAdmin.collectAsState()

    var activeTab by remember { mutableIntStateOf(0) } // 0 = Stock Control, 1 = Analytics, 2 = Audit Logs

    var showAddProductDialog by remember { mutableStateOf(false) }
    var productToRestock by remember { mutableStateOf<ProductEntity?>(null) }
    var productToEdit by remember { mutableStateOf<ProductEntity?>(null) }

    val context = LocalContext.current

    Scaffold(
        modifier = modifier.fillMaxSize(),
        topBar = {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .background(MaterialTheme.colorScheme.surfaceContainer)
            ) {
                TopAppBar(
                    title = {
                        Column {
                            Text(
                                "Vendor Admin Panel",
                                fontWeight = FontWeight.Black,
                                style = MaterialTheme.typography.titleMedium
                            )
                            Text(
                                "Logged in: ${user?.username ?: ""}",
                                style = MaterialTheme.typography.bodySmall,
                                color = MaterialTheme.colorScheme.primary
                            )
                        }
                    },
                    actions = {
                        IconButton(onClick = { viewModel.logout() }) {
                            Icon(imageVector = Icons.Default.Logout, contentDescription = "Log out")
                        }
                    },
                    colors = TopAppBarDefaults.topAppBarColors(
                        containerColor = Color.Transparent
                    )
                )

                // Multi-vendor Horizontal Chip Selector
                Text(
                    text = "Active Merchant Profile (Switch to track dynamic stock levels):",
                    style = MaterialTheme.typography.labelSmall,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 2.dp)
                )

                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .horizontalScroll(rememberScrollState())
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    vendors.forEach { v ->
                        val isSelected = activeVendor?.vendorId == v.vendorId
                        InputChip(
                            selected = isSelected,
                            onClick = { viewModel.selectAdminVendor(v) },
                            label = { Text(v.vendorName) },
                            leadingIcon = if (isSelected) {
                                { Icon(Icons.Default.Store, contentDescription = null, modifier = Modifier.size(16.dp)) }
                            } else null,
                            modifier = Modifier.testTag("admin_vendor_chip_${v.vendorId}")
                        )
                    }
                }
            }
        },
        bottomBar = {
            NavigationBar {
                NavigationBarItem(
                    selected = activeTab == 0,
                    onClick = { activeTab = 0 },
                    icon = { Icon(Icons.Default.Inventory, contentDescription = "Stock Control") },
                    label = { Text("Inventory") },
                    modifier = Modifier.testTag("admin_nav_inventory")
                )
                NavigationBarItem(
                    selected = activeTab == 1,
                    onClick = { activeTab = 1 },
                    icon = { Icon(Icons.Default.BarChart, contentDescription = "Analytics") },
                    label = { Text("Analytics") },
                    modifier = Modifier.testTag("admin_nav_analytics")
                )
                NavigationBarItem(
                    selected = activeTab == 2,
                    onClick = { activeTab = 2 },
                    icon = { Icon(Icons.Default.History, contentDescription = "Audit Logs") },
                    label = { Text("Audit Trail") },
                    modifier = Modifier.testTag("admin_nav_logs")
                )
            }
        },
        floatingActionButton = {
            if (activeTab == 0) {
                FloatingActionButton(
                    onClick = { showAddProductDialog = true },
                    containerColor = MaterialTheme.colorScheme.primary,
                    contentColor = MaterialTheme.colorScheme.onPrimary,
                    modifier = Modifier.testTag("add_product_fab")
                ) {
                    Icon(imageVector = Icons.Default.Add, contentDescription = "Add Product")
                }
            }
        }
    ) { innerPadding ->
        Box(
            modifier = Modifier
                .fillMaxSize()
                .padding(innerPadding)
        ) {
            if (activeVendor == null) {
                Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
                    CircularProgressIndicator()
                }
            } else {
                when (activeTab) {
                    0 -> InventoryTab(
                        viewModel = viewModel,
                        activeVendor = activeVendor!!,
                        onRestock = { productToRestock = it },
                        onEdit = { productToEdit = it }
                    )
                    1 -> AnalyticsTab(
                        viewModel = viewModel,
                        activeVendor = activeVendor!!,
                        onRestock = { productToRestock = it }
                    )
                    2 -> AuditLogsTab(
                        viewModel = viewModel
                    )
                }
            }

            // Dialogs
            if (showAddProductDialog) {
                AddEditProductDialog(
                    onDismiss = { showAddProductDialog = false },
                    onSave = { title, desc, price, img, category, stock ->
                        viewModel.addProductByAdmin(title, desc, price, img, category, stock)
                        showAddProductDialog = false
                        Toast.makeText(context, "Product listed successfully", Toast.LENGTH_SHORT).show()
                    }
                )
            }

            productToRestock?.let { prod ->
                RestockDialog(
                    product = prod,
                    onDismiss = { productToRestock = null },
                    onConfirm = { amount ->
                        viewModel.restockProductByAdmin(prod.productId, amount)
                        productToRestock = null
                        Toast.makeText(context, "Stock levels updated successfully", Toast.LENGTH_SHORT).show()
                    }
                )
            }

            productToEdit?.let { prod ->
                AddEditProductDialog(
                    product = prod,
                    onDismiss = { productToEdit = null },
                    onSave = { title, desc, price, img, category, stock ->
                        viewModel.updateProductByAdmin(
                            prod.copy(
                                title = title,
                                description = desc,
                                price = price,
                                imageUrl = img,
                                category = category,
                                stockCount = stock
                            )
                        )
                        productToEdit = null
                        Toast.makeText(context, "Product saved successfully", Toast.LENGTH_SHORT).show()
                    },
                    onDelete = {
                        viewModel.deleteProductByAdmin(prod)
                        productToEdit = null
                        Toast.makeText(context, "Product removed from marketplace", Toast.LENGTH_SHORT).show()
                    }
                )
            }
        }
    }
}

@Composable
fun InventoryTab(
    viewModel: MarketViewModel,
    activeVendor: VendorEntity,
    onRestock: (ProductEntity) -> Unit,
    onEdit: (ProductEntity) -> Unit
) {
    val allProducts by viewModel.products.collectAsState()
    val vendorProducts = allProducts.filter { it.vendorId == activeVendor.vendorId }

    if (vendorProducts.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.Inventory2,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = MaterialTheme.colorScheme.onSurfaceVariant.copy(alpha = 0.5f)
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text("This vendor doesn't have any products listed.", color = MaterialTheme.colorScheme.onSurfaceVariant)
                Text("Click the + button to add products.", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
            }
        }
    } else {
        LazyColumn(
            modifier = Modifier
                .fillMaxSize()
                .padding(horizontal = 16.dp),
            verticalArrangement = Arrangement.spacedBy(12.dp),
            contentPadding = PaddingValues(top = 16.dp, bottom = 80.dp)
        ) {
            items(vendorProducts) { product ->
                AdminProductCard(
                    product = product,
                    onRestockClick = { onRestock(product) },
                    onEditClick = { onEdit(product) }
                )
            }
        }
    }
}

@Composable
fun AdminProductCard(
    product: ProductEntity,
    onRestockClick: () -> Unit,
    onEditClick: () -> Unit
) {
    val isCritical = product.stockCount < 10

    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag("admin_product_card_${product.productId}"),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(
            containerColor = if (isCritical) {
                MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.2f)
            } else {
                MaterialTheme.colorScheme.surfaceContainerLow
            }
        ),
        border = if (isCritical) {
            BoxBorder(1.dp, MaterialTheme.colorScheme.errorContainer)
        } else null
    ) {
        Column(modifier = Modifier.padding(16.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                Box(
                    modifier = Modifier
                        .size(64.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(MaterialTheme.colorScheme.surfaceVariant)
                ) {
                    AsyncImage(
                        model = product.imageUrl,
                        contentDescription = product.title,
                        modifier = Modifier.fillMaxSize(),
                        contentScale = ContentScale.Crop
                    )
                }

                Spacer(modifier = Modifier.width(16.dp))

                Column(modifier = Modifier.weight(1f)) {
                    Text(
                        text = product.title,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.titleMedium
                    )
                    Text(
                        text = "Category: ${product.category}",
                        style = MaterialTheme.typography.bodySmall,
                        color = MaterialTheme.colorScheme.onSurfaceVariant
                    )
                    Text(
                        text = "\$${String.format("%.2f", product.price)}",
                        style = MaterialTheme.typography.titleMedium,
                        fontWeight = FontWeight.ExtraBold,
                        color = MaterialTheme.colorScheme.primary
                    )
                }

                Column(horizontalAlignment = Alignment.End) {
                    Text("Stock Count", style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                    Text(
                        text = "${product.stockCount}",
                        style = MaterialTheme.typography.headlineSmall.copy(
                            fontWeight = FontWeight.Black,
                            color = if (isCritical) MaterialTheme.colorScheme.error else Color(0xFF2E7D32)
                        )
                    )
                    if (isCritical) {
                        Text(
                            "CRITICAL!",
                            style = MaterialTheme.typography.labelSmall,
                            color = MaterialTheme.colorScheme.error,
                            fontWeight = FontWeight.Bold
                        )
                    }
                }
            }

            Spacer(modifier = Modifier.height(12.dp))

            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                OutlinedButton(
                    onClick = onEditClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("edit_product_button_${product.productId}"),
                    shape = RoundedCornerShape(8.dp)
                ) {
                    Icon(imageVector = Icons.Default.Edit, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Details / Price")
                }

                Button(
                    onClick = onRestockClick,
                    modifier = Modifier
                        .weight(1f)
                        .testTag("restock_product_button_${product.productId}"),
                    shape = RoundedCornerShape(8.dp),
                    colors = ButtonDefaults.buttonColors(
                        containerColor = if (isCritical) MaterialTheme.colorScheme.error else MaterialTheme.colorScheme.secondary
                    )
                ) {
                    Icon(imageVector = Icons.Default.AddBusiness, contentDescription = null, modifier = Modifier.size(16.dp))
                    Spacer(modifier = Modifier.width(4.dp))
                    Text("Add Stock")
                }
            }
        }
    }
}

// Custom border helper
@Composable
fun BoxBorder(width: androidx.compose.ui.unit.Dp, color: Color) =
    androidx.compose.foundation.BorderStroke(width, color)

@Composable
fun AnalyticsTab(
    viewModel: MarketViewModel,
    activeVendor: VendorEntity,
    onRestock: (ProductEntity) -> Unit
) {
    val allProducts by viewModel.products.collectAsState()
    val allOrderItems by viewModel.adminOrderItems.collectAsState()

    val vendorProducts = allProducts.filter { it.vendorId == activeVendor.vendorId }
    val vendorOrderItems = allOrderItems.filter { it.vendorId == activeVendor.vendorId }

    // Aggregate metrics
    val totalRevenue = activeVendor.totalSales
    val itemsSold = vendorOrderItems.sumOf { it.quantity }
    val uniqueOrders = vendorOrderItems.map { it.orderId }.distinct().size
    val averageOrderValue = if (uniqueOrders > 0) totalRevenue / uniqueOrders else 0.0

    val criticalStockProducts = vendorProducts.filter { it.stockCount < 10 }

    Column(
        modifier = Modifier
            .fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(16.dp)
    ) {
        Text(
            text = "Real-Time Sales Metrics",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        // 2x2 Grid of metrics cards
        Row(modifier = Modifier.fillMaxWidth()) {
            MetricCard(
                title = "Total Revenue",
                value = "\$${String.format("%.2f", totalRevenue)}",
                icon = Icons.Default.AttachMoney,
                color = Color(0xFF2E7D32),
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(10.dp))
            MetricCard(
                title = "Units Sold",
                value = "$itemsSold units",
                icon = Icons.Default.Inventory,
                color = Color(0xFF1565C0),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(10.dp))

        Row(modifier = Modifier.fillMaxWidth()) {
            MetricCard(
                title = "Orders Placed",
                value = "$uniqueOrders",
                icon = Icons.Default.ReceiptLong,
                color = Color(0xFFAD1457),
                modifier = Modifier.weight(1f)
            )
            Spacer(modifier = Modifier.width(10.dp))
            MetricCard(
                title = "Avg Ticket Size",
                value = "\$${String.format("%.2f", averageOrderValue)}",
                icon = Icons.Default.TrendingUp,
                color = Color(0xFFE65100),
                modifier = Modifier.weight(1f)
            )
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Custom Dynamic Compose Bar Chart
        Text(
            text = "Current Stock Level Chart",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        if (vendorProducts.isEmpty()) {
            Text("No product inventory found to graph.", color = Color.Gray)
        } else {
            Card(
                modifier = Modifier.fillMaxWidth(),
                shape = RoundedCornerShape(16.dp),
                colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLow)
            ) {
                Column(modifier = Modifier.padding(16.dp)) {
                    StockBarChart(products = vendorProducts)
                    Spacer(modifier = Modifier.height(12.dp))
                    Text(
                        "Bar heights scale dynamically in real-time as sales deplete stock or restocks occur.",
                        style = MaterialTheme.typography.bodySmall,
                        color = Color.Gray,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.fillMaxWidth()
                    )
                }
            }
        }

        Spacer(modifier = Modifier.height(24.dp))

        // Low stock indicators pane
        Text(
            text = "Critical Stock Alerts",
            style = MaterialTheme.typography.titleLarge,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.padding(bottom = 12.dp)
        )

        if (criticalStockProducts.isEmpty()) {
            Surface(
                color = Color(0xFFE8F5E9),
                shape = RoundedCornerShape(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.CheckCircle, contentDescription = null, tint = Color(0xFF2E7D32))
                    Spacer(modifier = Modifier.width(8.dp))
                    Text(
                        "All products have healthy stock levels. (No immediate restock required)",
                        color = Color(0xFF2E7D32),
                        style = MaterialTheme.typography.bodyMedium
                    )
                }
            }
        } else {
            Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
                criticalStockProducts.forEach { p ->
                    Surface(
                        color = MaterialTheme.colorScheme.errorContainer.copy(alpha = 0.4f),
                        shape = RoundedCornerShape(12.dp),
                        modifier = Modifier.fillMaxWidth()
                    ) {
                        Row(
                            modifier = Modifier
                                .fillMaxWidth()
                                .padding(12.dp),
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.SpaceBetween
                        ) {
                            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                                Icon(imageVector = Icons.Default.Warning, contentDescription = null, tint = MaterialTheme.colorScheme.error)
                                Spacer(modifier = Modifier.width(8.dp))
                                Column {
                                    Text(
                                        p.title,
                                        fontWeight = FontWeight.Bold,
                                        style = MaterialTheme.typography.bodyLarge,
                                        maxLines = 1,
                                        overflow = TextOverflow.Ellipsis
                                    )
                                    Text("Only ${p.stockCount} units remaining!", style = MaterialTheme.typography.bodySmall, color = MaterialTheme.colorScheme.error)
                                }
                            }

                            Button(
                                onClick = { onRestock(p) },
                                colors = ButtonDefaults.buttonColors(containerColor = MaterialTheme.colorScheme.error),
                                contentPadding = PaddingValues(horizontal = 12.dp, vertical = 4.dp),
                                shape = RoundedCornerShape(6.dp)
                            ) {
                                Text("Restock", style = MaterialTheme.typography.bodySmall)
                            }
                        }
                    }
                }
            }
        }

        Spacer(modifier = Modifier.height(80.dp))
    }
}

@Composable
fun MetricCard(
    title: String,
    value: String,
    icon: androidx.compose.ui.graphics.vector.ImageVector,
    color: Color,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier,
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
    ) {
        Column(modifier = Modifier.padding(14.dp)) {
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Text(title, style = MaterialTheme.typography.bodySmall, color = Color.Gray)
                Icon(imageVector = icon, contentDescription = null, tint = color, modifier = Modifier.size(20.dp))
            }
            Spacer(modifier = Modifier.height(10.dp))
            Text(
                text = value,
                style = MaterialTheme.typography.titleLarge.copy(
                    fontWeight = FontWeight.Black,
                    fontFamily = FontFamily.SansSerif
                ),
                color = MaterialTheme.colorScheme.onSurface
            )
        }
    }
}

// Custom Draw Chart showing Stock levels
@Composable
fun StockBarChart(
    products: List<ProductEntity>,
    modifier: Modifier = Modifier
) {
    val barColor = MaterialTheme.colorScheme.primary
    val warningColor = MaterialTheme.colorScheme.error

    Canvas(
        modifier = modifier
            .fillMaxWidth()
            .height(180.dp)
    ) {
        val width = size.width
        val height = size.height

        val totalBars = products.size
        if (totalBars == 0) return@Canvas

        val maxStock = products.maxOf { it.stockCount }.coerceAtLeast(10).toFloat()

        val barSpacing = 20.dp.toPx()
        val sidePadding = 16.dp.toPx()
        val availableWidth = width - (sidePadding * 2) - (barSpacing * (totalBars - 1))
        val barWidth = availableWidth / totalBars

        // Baseline
        drawLine(
            color = Color.Gray,
            start = Offset(0f, height - 30.dp.toPx()),
            end = Offset(width, height - 30.dp.toPx()),
            strokeWidth = 1.dp.toPx()
        )

        products.forEachIndexed { index, product ->
            val barHeightRatio = product.stockCount.toFloat() / maxStock
            val barHeight = barHeightRatio * (height - 60.dp.toPx())
            val x = sidePadding + index * (barWidth + barSpacing)
            val y = height - 30.dp.toPx() - barHeight

            val isLow = product.stockCount < 10

            // Draw Bar Rect
            drawRect(
                color = if (isLow) warningColor else barColor,
                topLeft = Offset(x, y),
                size = Size(barWidth, barHeight)
            )

            // Draw Stock Number Text
            // For simple Compose canvas, we can draw a circle or coordinate or write numbers directly.
            // As text rendering requires native paint inside canvas, we can draw a secondary indicator
            // or we can rely on label layout below, but drawing a small line for units is standard.
            val indicatorY = y - 4.dp.toPx()
            // Just drawing a small accent dot on top
            drawCircle(
                color = if (isLow) warningColor else Color.Gray,
                radius = 3.dp.toPx(),
                center = Offset(x + barWidth / 2, indicatorY)
            )
        }
    }

    // Horizontal Labels
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(top = 4.dp),
        horizontalArrangement = Arrangement.SpaceBetween
    ) {
        products.forEach { p ->
            Column(
                horizontalAlignment = Alignment.CenterHorizontally,
                modifier = Modifier.width(50.dp)
            ) {
                Text(
                    text = p.title.take(6) + "..",
                    style = MaterialTheme.typography.labelSmall,
                    maxLines = 1,
                    fontWeight = FontWeight.Bold,
                    overflow = TextOverflow.Clip
                )
                Text(
                    text = "(${p.stockCount})",
                    style = MaterialTheme.typography.labelSmall,
                    color = if (p.stockCount < 10) MaterialTheme.colorScheme.error else Color.Gray,
                    fontWeight = FontWeight.ExtraBold
                )
            }
        }
    }
}

@Composable
fun AuditLogsTab(
    viewModel: MarketViewModel
) {
    val logs by viewModel.inventoryLogs.collectAsState()

    if (logs.isEmpty()) {
        Box(modifier = Modifier.fillMaxSize(), contentAlignment = Alignment.Center) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                Icon(
                    imageVector = Icons.Default.HistoryToggleOff,
                    contentDescription = null,
                    modifier = Modifier.size(64.dp),
                    tint = Color.LightGray
                )
                Spacer(modifier = Modifier.height(16.dp))
                Text("No inventory actions have been logged yet.", color = Color.Gray)
            }
        }
    } else {
        Column(modifier = Modifier.fillMaxSize()) {
            Surface(
                color = MaterialTheme.colorScheme.surfaceVariant.copy(alpha = 0.3f),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Icon(imageVector = Icons.Default.Shield, contentDescription = null, tint = MaterialTheme.colorScheme.primary, modifier = Modifier.size(18.dp))
                    Spacer(modifier = Modifier.width(6.dp))
                    Text(
                        "Immutable Cryptographic Audit Ledger",
                        style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                        color = MaterialTheme.colorScheme.primary
                    )
                }
            }

            LazyColumn(
                modifier = Modifier
                    .fillMaxSize()
                    .padding(horizontal = 16.dp),
                verticalArrangement = Arrangement.spacedBy(8.dp),
                contentPadding = PaddingValues(top = 12.dp, bottom = 80.dp)
            ) {
                items(logs) { log ->
                    AuditLogItemRow(log = log)
                }
            }
        }
    }
}

@Composable
fun AuditLogItemRow(log: InventoryLogEntity) {
    val dateFormat = SimpleDateFormat("HH:mm:ss   MMM dd", Locale.getDefault())
    val formattedDate = dateFormat.format(Date(log.timestamp))

    val isAddition = log.changeAmount > 0
    val amountText = if (isAddition) "+${log.changeAmount}" else "${log.changeAmount}"

    val icon = when (log.reason) {
        "SALE" -> Icons.Default.TrendingDown
        "RESTOCK" -> Icons.Default.Publish
        else -> Icons.Default.FiberNew
    }

    val themeColor = when (log.reason) {
        "SALE" -> MaterialTheme.colorScheme.error
        "RESTOCK" -> Color(0xFF2E7D32)
        else -> MaterialTheme.colorScheme.primary
    }

    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(8.dp),
        colors = CardDefaults.cardColors(containerColor = MaterialTheme.colorScheme.surfaceContainerLowest)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(12.dp),
            verticalAlignment = Alignment.CenterVertically,
            horizontalArrangement = Arrangement.SpaceBetween
        ) {
            Row(verticalAlignment = Alignment.CenterVertically, modifier = Modifier.weight(1f)) {
                Box(
                    modifier = Modifier
                        .size(36.dp)
                        .clip(RoundedCornerShape(8.dp))
                        .background(themeColor.copy(alpha = 0.1f)),
                    contentAlignment = Alignment.Center
                ) {
                    Icon(
                        imageVector = icon,
                        contentDescription = null,
                        tint = themeColor,
                        modifier = Modifier.size(18.dp)
                    )
                }

                Spacer(modifier = Modifier.width(12.dp))

                Column {
                    Text(
                        text = log.productTitle,
                        fontWeight = FontWeight.Bold,
                        style = MaterialTheme.typography.bodyMedium,
                        maxLines = 1,
                        overflow = TextOverflow.Ellipsis
                    )
                    Text(
                        text = "Reason: ${log.reason}  |  $formattedDate",
                        style = MaterialTheme.typography.labelSmall,
                        color = Color.Gray
                    )
                }
            }

            Surface(
                color = themeColor.copy(alpha = 0.1f),
                shape = RoundedCornerShape(6.dp)
            ) {
                Text(
                    text = "$amountText stock",
                    style = MaterialTheme.typography.labelSmall.copy(fontWeight = FontWeight.Bold),
                    color = themeColor,
                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                )
            }
        }
    }
}

@Composable
fun AddEditProductDialog(
    product: ProductEntity? = null,
    onDismiss: () -> Unit,
    onSave: (String, String, Double, String, String, Int) -> Unit,
    onDelete: (() -> Unit)? = null
) {
    var title by remember { mutableStateOf(product?.title ?: "") }
    var description by remember { mutableStateOf(product?.description ?: "") }
    var priceText by remember { mutableStateOf(product?.price?.toString() ?: "") }
    var imageUrl by remember { mutableStateOf(product?.imageUrl ?: "") }
    var category by remember { mutableStateOf(product?.category ?: "Electronics") }
    var stockText by remember { mutableStateOf(product?.stockCount?.toString() ?: "10") }

    val categories = listOf("Electronics", "Apparel", "Home")
    var categoryExpanded by remember { mutableStateOf(false) }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(20.dp),
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Text(
                    text = if (product == null) "Add New Product" else "Edit Product Specifications",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold,
                    modifier = Modifier.padding(bottom = 16.dp)
                )

                OutlinedTextField(
                    value = title,
                    onValueChange = { title = it },
                    label = { Text("Product Title") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("form_title")
                )

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = description,
                    onValueChange = { description = it },
                    label = { Text("Product Description") },
                    maxLines = 3,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("form_desc")
                )

                Spacer(modifier = Modifier.height(10.dp))

                Row(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = priceText,
                        onValueChange = { priceText = it },
                        label = { Text("Price (\$ USD)") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Decimal),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("form_price")
                    )
                    Spacer(modifier = Modifier.width(10.dp))
                    OutlinedTextField(
                        value = stockText,
                        onValueChange = { if (it.all { char -> char.isDigit() }) stockText = it },
                        label = { Text("Initial Stock") },
                        keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                        singleLine = true,
                        modifier = Modifier
                            .weight(1f)
                            .testTag("form_stock")
                    )
                }

                Spacer(modifier = Modifier.height(10.dp))

                // Custom Category Spinner
                Box(modifier = Modifier.fillMaxWidth()) {
                    OutlinedTextField(
                        value = category,
                        onValueChange = {},
                        label = { Text("Category") },
                        readOnly = true,
                        trailingIcon = {
                            IconButton(onClick = { categoryExpanded = true }) {
                                Icon(Icons.Default.ArrowDropDown, contentDescription = null)
                            }
                        },
                        modifier = Modifier
                            .fillMaxWidth()
                            .clickable { categoryExpanded = true }
                            .testTag("form_category")
                    )
                    DropdownMenu(
                        expanded = categoryExpanded,
                        onDismissRequest = { categoryExpanded = false }
                    ) {
                        categories.forEach { cat ->
                            DropdownMenuItem(
                                text = { Text(cat) },
                                onClick = {
                                    category = cat
                                    categoryExpanded = false
                                }
                            )
                        }
                    }
                }

                Spacer(modifier = Modifier.height(10.dp))

                OutlinedTextField(
                    value = imageUrl,
                    onValueChange = { imageUrl = it },
                    label = { Text("Product Image URL") },
                    placeholder = { Text("https://example.com/image.jpg") },
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("form_image_url")
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    if (product != null && onDelete != null) {
                        IconButton(
                            onClick = onDelete,
                            modifier = Modifier
                                .background(
                                    MaterialTheme.colorScheme.errorContainer,
                                    RoundedCornerShape(8.dp)
                                )
                                .testTag("form_delete_button")
                        ) {
                            Icon(
                                imageVector = Icons.Default.Delete,
                                contentDescription = "Delete Product",
                                tint = MaterialTheme.colorScheme.onErrorContainer
                            )
                        }
                    }

                    OutlinedButton(
                        onClick = onDismiss,
                        modifier = Modifier.weight(1f)
                    ) {
                        Text("Cancel")
                    }

                    Button(
                        onClick = {
                            val price = priceText.toDoubleOrNull() ?: 0.0
                            val stock = stockText.toIntOrNull() ?: 0
                            if (title.isNotBlank() && price > 0) {
                                onSave(title, description, price, imageUrl, category, stock)
                            }
                        },
                        modifier = Modifier
                            .weight(1.5f)
                            .testTag("form_save_button")
                    ) {
                        Text("Save")
                    }
                }
            }
        }
    }
}

@Composable
fun RestockDialog(
    product: ProductEntity,
    onDismiss: () -> Unit,
    onConfirm: (Int) -> Unit
) {
    var amountText by remember { mutableStateOf("10") }

    Dialog(onDismissRequest = onDismiss) {
        Surface(
            modifier = Modifier
                .fillMaxWidth()
                .padding(16.dp),
            shape = RoundedCornerShape(16.dp),
            tonalElevation = 4.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(20.dp)
            ) {
                Text(
                    text = "Add Stock Inventory",
                    style = MaterialTheme.typography.titleLarge,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "Product: ${product.title}",
                    style = MaterialTheme.typography.bodyMedium,
                    color = MaterialTheme.colorScheme.primary,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.padding(vertical = 4.dp)
                )
                Text(
                    text = "Current stock level is ${product.stockCount} units.",
                    style = MaterialTheme.typography.bodySmall,
                    color = Color.Gray
                )

                Spacer(modifier = Modifier.height(16.dp))

                OutlinedTextField(
                    value = amountText,
                    onValueChange = { if (it.all { char -> char.isDigit() }) amountText = it },
                    label = { Text("Restock Quantity") },
                    keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                    singleLine = true,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag("restock_amount_input")
                )

                Spacer(modifier = Modifier.height(24.dp))

                Row(
                    modifier = Modifier.fillMaxWidth(),
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    OutlinedButton(onClick = onDismiss, modifier = Modifier.weight(1f)) {
                        Text("Cancel")
                    }
                    Button(
                        onClick = {
                            val amount = amountText.toIntOrNull() ?: 0
                            if (amount > 0) {
                                onConfirm(amount)
                            }
                        },
                        modifier = Modifier
                            .weight(1f)
                            .testTag("confirm_restock_button")
                    ) {
                        Text("Add to Stock")
                    }
                }
            }
        }
    }
}
