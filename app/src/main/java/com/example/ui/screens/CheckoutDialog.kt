package com.example.ui.screens

import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.text.input.PasswordVisualTransformation
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.example.ui.CheckoutUiState
import com.example.ui.MarketViewModel

@Composable
fun CheckoutDialog(
    viewModel: MarketViewModel,
    onDismiss: () -> Unit
) {
    val state by viewModel.checkoutState.collectAsState()
    val cartTotal by viewModel.cartTotal.collectAsState()

    // Form inputs
    var cardName by remember { mutableStateOf("") }
    var cardNumber by remember { mutableStateOf("") }
    var cardExpiry by remember { mutableStateOf("") }
    var cardCvv by remember { mutableStateOf("") }
    var shippingAddress by remember { mutableStateOf("") }

    // Validation warning state
    var localError by remember { mutableStateOf<String?>(null) }

    Dialog(
        onDismissRequest = {
            if (state !is CheckoutUiState.ProcessingPayment) {
                onDismiss()
                viewModel.resetCheckout()
            }
        },
        properties = DialogProperties(usePlatformDefaultWidth = false)
    ) {
        Surface(
            modifier = Modifier
                .fillMaxWidth(0.95f)
                .wrapContentHeight()
                .padding(16.dp)
                .testTag("checkout_dialog_container"),
            shape = RoundedCornerShape(24.dp),
            tonalElevation = 6.dp
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(24.dp)
            ) {
                // Secure header
                Row(
                    modifier = Modifier.fillMaxWidth(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.SpaceBetween
                ) {
                    Row(verticalAlignment = Alignment.CenterVertically) {
                        Icon(
                            imageVector = Icons.Default.Https,
                            contentDescription = "Secure Payment Icon",
                            tint = MaterialTheme.colorScheme.primary,
                            modifier = Modifier.size(24.dp)
                        )
                        Spacer(modifier = Modifier.width(8.dp))
                        Text(
                            text = "Secure Checkout",
                            style = MaterialTheme.typography.titleMedium.copy(fontWeight = FontWeight.Bold)
                        )
                    }
                    IconButton(
                        onClick = {
                            onDismiss()
                            viewModel.resetCheckout()
                        },
                        enabled = state !is CheckoutUiState.ProcessingPayment
                    ) {
                        Icon(imageVector = Icons.Default.Close, contentDescription = "Close Checkout")
                    }
                }

                HorizontalDivider(modifier = Modifier.padding(vertical = 12.dp))

                when (val currentStatus = state) {
                    is CheckoutUiState.PaymentSuccess -> {
                        PaymentSuccessView(orderId = currentStatus.order.orderId) {
                            onDismiss()
                            viewModel.resetCheckout()
                        }
                    }

                    is CheckoutUiState.ProcessingPayment -> {
                        ProcessingPaymentView()
                    }

                    else -> {
                        // Display entering details or error
                        Text(
                            text = "Amount to Pay: \$${String.format("%.2f", cartTotal)}",
                            style = MaterialTheme.typography.titleLarge.copy(
                                fontWeight = FontWeight.Black,
                                color = MaterialTheme.colorScheme.primary
                            ),
                            modifier = Modifier.padding(bottom = 16.dp)
                        )

                        if (currentStatus is CheckoutUiState.PaymentError) {
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp)
                            ) {
                                Row(
                                    modifier = Modifier.padding(12.dp),
                                    verticalAlignment = Alignment.CenterVertically
                                ) {
                                    Icon(
                                        imageVector = Icons.Default.ErrorOutline,
                                        contentDescription = "Error",
                                        tint = MaterialTheme.colorScheme.error
                                    )
                                    Spacer(modifier = Modifier.width(8.dp))
                                    Text(
                                        text = currentStatus.message,
                                        color = MaterialTheme.colorScheme.onErrorContainer,
                                        style = MaterialTheme.typography.bodySmall
                                    )
                                }
                            }
                        }

                        localError?.let { err ->
                            Surface(
                                color = MaterialTheme.colorScheme.errorContainer,
                                shape = RoundedCornerShape(12.dp),
                                modifier = Modifier
                                    .fillMaxWidth()
                                    .padding(bottom = 16.dp)
                            ) {
                                Text(
                                    text = err,
                                    color = MaterialTheme.colorScheme.onErrorContainer,
                                    style = MaterialTheme.typography.bodySmall,
                                    modifier = Modifier.padding(12.dp)
                                )
                            }
                        }

                        // Input fields
                        OutlinedTextField(
                            value = shippingAddress,
                            onValueChange = { shippingAddress = it },
                            label = { Text("Shipping Address") },
                            leadingIcon = { Icon(Icons.Default.Home, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("shipping_address_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = cardName,
                            onValueChange = { cardName = it },
                            label = { Text("Cardholder Name") },
                            leadingIcon = { Icon(Icons.Default.Person, contentDescription = null) },
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("cardholder_name_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        OutlinedTextField(
                            value = cardNumber,
                            onValueChange = { if (it.length <= 16 && it.all { char -> char.isDigit() }) cardNumber = it },
                            label = { Text("Credit Card Number (16-digits)") },
                            leadingIcon = { Icon(Icons.Default.CreditCard, contentDescription = null) },
                            keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                            singleLine = true,
                            modifier = Modifier
                                .fillMaxWidth()
                                .testTag("card_number_input")
                        )

                        Spacer(modifier = Modifier.height(10.dp))

                        Row(modifier = Modifier.fillMaxWidth()) {
                            OutlinedTextField(
                                value = cardExpiry,
                                onValueChange = {
                                    // Custom expiry formatter e.g. MM/YY
                                    var text = it
                                    if (text.length == 2 && !text.contains("/") && !cardExpiry.contains("/")) {
                                        text += "/"
                                    }
                                    if (text.length <= 5) cardExpiry = text
                                },
                                label = { Text("Expiry (MM/YY)") },
                                placeholder = { Text("12/28") },
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("card_expiry_input")
                            )
                            Spacer(modifier = Modifier.width(10.dp))
                            OutlinedTextField(
                                value = cardCvv,
                                onValueChange = { if (it.length <= 3 && it.all { char -> char.isDigit() }) cardCvv = it },
                                label = { Text("CVV") },
                                visualTransformation = PasswordVisualTransformation(),
                                keyboardOptions = KeyboardOptions(keyboardType = KeyboardType.Number),
                                singleLine = true,
                                modifier = Modifier
                                    .weight(1f)
                                    .testTag("card_cvv_input")
                            )
                        }

                        Spacer(modifier = Modifier.height(24.dp))

                        Button(
                            onClick = {
                                localError = null
                                when {
                                    shippingAddress.isBlank() -> localError = "Shipping Address is required."
                                    cardName.isBlank() -> localError = "Cardholder Name is required."
                                    cardNumber.length < 16 -> localError = "A valid 16-digit Card Number is required."
                                    cardExpiry.length < 5 -> localError = "A valid expiry date (MM/YY) is required."
                                    cardCvv.length < 3 -> localError = "A valid 3-digit CVV is required."
                                    else -> {
                                        viewModel.submitPayment(
                                            cardName = cardName,
                                            cardNumber = cardNumber,
                                            cardExpiry = cardExpiry,
                                            cardCvv = cardCvv,
                                            shippingAddress = shippingAddress
                                        )
                                    }
                                }
                            },
                            modifier = Modifier
                                .fillMaxWidth()
                                .height(50.dp)
                                .testTag("confirm_payment_button"),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Icon(imageVector = Icons.Default.Lock, contentDescription = null)
                            Spacer(modifier = Modifier.width(8.dp))
                            Text("Authorize Secure Payment", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun ProcessingPaymentView() {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        CircularProgressIndicator(modifier = Modifier.size(56.dp))
        Spacer(modifier = Modifier.height(20.dp))
        Text(
            text = "Establishing TLS Gateway Session...",
            style = MaterialTheme.typography.titleMedium,
            fontWeight = FontWeight.Bold,
            color = MaterialTheme.colorScheme.onSurface
        )
        Text(
            text = "Verifying multi-vendor database inventory, locks, and banking authorization. Please do not close.",
            style = MaterialTheme.typography.bodySmall,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(top = 8.dp)
        )
    }
}

@Composable
fun PaymentSuccessView(
    orderId: String,
    onDone: () -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxWidth()
            .padding(16.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Box(
            modifier = Modifier
                .size(72.dp)
                .clip(RoundedCornerShape(36.dp))
                .background(Color(0xFF2E7D32)), // Dark green
            contentAlignment = Alignment.Center
        ) {
            Icon(
                imageVector = Icons.Default.CheckCircle,
                contentDescription = "Success Checkmark",
                tint = Color.White,
                modifier = Modifier.size(48.dp)
            )
        }

        Spacer(modifier = Modifier.height(20.dp))

        Text(
            text = "Authorized Successfully!",
            style = MaterialTheme.typography.titleLarge.copy(fontWeight = FontWeight.Black),
            color = Color(0xFF2E7D32)
        )

        Spacer(modifier = Modifier.height(10.dp))

        Text(
            text = "Order Code: $orderId",
            style = MaterialTheme.typography.bodyLarge.copy(
                fontWeight = FontWeight.Bold,
                fontFamily = FontFamily.Monospace
            ),
            textAlign = TextAlign.Center
        )

        Text(
            text = "Your secure simulated card was successfully processed. Multi-vendor stock levels have updated automatically in real-time.",
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            textAlign = TextAlign.Center,
            modifier = Modifier.padding(vertical = 12.dp)
        )

        Spacer(modifier = Modifier.height(16.dp))

        Button(
            onClick = onDone,
            modifier = Modifier
                .fillMaxWidth()
                .testTag("success_done_button")
        ) {
            Text("Back to Storefront", fontWeight = FontWeight.Bold)
        }
    }
}
