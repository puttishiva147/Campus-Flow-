package com.example.ui.screens

import android.content.Context
import androidx.compose.animation.*
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.example.data.*
import com.example.ui.components.AppleHapticFeedback
import com.example.ui.components.HapticImpact
import com.example.ui.components.HapticNotification
import com.example.ui.components.PremiumFeedback
import com.example.ui.components.ChimeType
import com.example.ui.theme.*
import com.example.ui.viewmodel.CampusFlowViewModel
import kotlinx.coroutines.launch
import java.text.SimpleDateFormat
import java.util.*

@OptIn(ExperimentalMaterial3Api::class)
@Composable
fun SubscriptionScreen(
    viewModel: CampusFlowViewModel,
    onNavigateBack: () -> Unit,
    modifier: Modifier = Modifier
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()

    val plans by viewModel.subscriptionPlans.collectAsState()
    val subscription by viewModel.currentUserSubscription.collectAsState()
    val usage by viewModel.userUsage.collectAsState()
    val invoices by viewModel.userInvoices.collectAsState()
    val studentVerification by viewModel.studentVerification.collectAsState()
    val paymentGatewayConfig by viewModel.paymentGatewayConfig.collectAsState()

    var selectedTabIndex by remember { mutableStateOf(0) }
    var selectedBillingCycle by remember { mutableStateOf("Monthly") } // Monthly, Yearly
    var couponInputCode by remember { mutableStateOf("") }
    var couponMessage by remember { mutableStateOf("") }
    var appliedDiscountAmount by remember { mutableStateOf(0.0) }

    var selectedPlanForCheckout by remember { mutableStateOf<SubscriptionPlan?>(null) }
    var showPaymentGatewayModal by remember { mutableStateOf(false) }
    var selectedPaymentMethod by remember { mutableStateOf("UPI / Instant Transfer") }
    var transactionUtrInput by remember { mutableStateOf("") }
    var isProcessingPayment by remember { mutableStateOf(false) }
    var checkoutErrorMessage by remember { mutableStateOf("") }

    var selectedInvoiceForDetails by remember { mutableStateOf<SubscriptionInvoice?>(null) }

    val tabs = listOf(
        "Plans & Upgrade",
        "My Membership",
        "Usage & Quotas",
        "Invoices & Billing",
        "Student ID"
    )

    Column(
        modifier = modifier
            .fillMaxSize()
            .background(AppleBackground)
    ) {
        // Header Banner
        Surface(
            color = AppleSurface,
            tonalElevation = 2.dp,
            modifier = Modifier.fillMaxWidth()
        ) {
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .padding(horizontal = 20.dp, vertical = 12.dp)
            ) {
                Text(
                    text = "Membership & Plans",
                    fontWeight = FontWeight.Bold,
                    fontSize = 18.sp,
                    color = AppleTextPrimary
                )
                Text(
                    text = "Manage subscription, daily quotas & billing",
                    fontSize = 12.sp,
                    color = AppleSecondary
                )
            }
        }

        HorizontalDivider(color = AppleBorderLight)

        // Scrollable Tab Row
        ScrollableTabRow(
            selectedTabIndex = selectedTabIndex,
            containerColor = AppleSurface,
            contentColor = ApplePrimary,
            edgePadding = 16.dp,
            divider = { HorizontalDivider(color = AppleBorderLight) }
        ) {
            tabs.forEachIndexed { index, title ->
                Tab(
                    selected = selectedTabIndex == index,
                    onClick = {
                        AppleHapticFeedback.impact(context, HapticImpact.LIGHT)
                        selectedTabIndex = index
                    },
                    text = {
                        Text(
                            text = title,
                            fontWeight = if (selectedTabIndex == index) FontWeight.Bold else FontWeight.Medium,
                            fontSize = 13.sp
                        )
                    }
                )
            }
        }

        Spacer(modifier = Modifier.height(12.dp))

        Box(
            modifier = Modifier
                .fillMaxWidth()
                .weight(1f)
        ) {
            when (selectedTabIndex) {
                0 -> PlansTab(
                    plans = plans,
                    currentSubscription = subscription,
                    billingCycle = selectedBillingCycle,
                    onBillingCycleChange = { selectedBillingCycle = it },
                    couponCode = couponInputCode,
                    onCouponCodeChange = { couponInputCode = it },
                    couponMessage = couponMessage,
                    onApplyCoupon = {
                        scope.launch {
                            val (success, disc) = viewModel.applyCouponCode(couponInputCode, 7.99)
                            if (success) {
                                appliedDiscountAmount = disc
                                couponMessage = "Coupon applied! Discount: $${String.format("%.2f", disc)}"
                                AppleHapticFeedback.notification(context, HapticNotification.SUCCESS)
                            } else {
                                couponMessage = "Invalid or expired coupon code."
                                AppleHapticFeedback.notification(context, HapticNotification.ERROR)
                            }
                        }
                    },
                    onSelectPlan = { plan ->
                        selectedPlanForCheckout = plan
                        showPaymentGatewayModal = true
                    }
                )
                1 -> MembershipTab(
                    subscription = subscription,
                    plans = plans,
                    onCancel = {
                        viewModel.cancelUserSubscription()
                        AppleHapticFeedback.notification(context, HapticNotification.WARNING)
                    },
                    onResume = {
                        viewModel.resumeUserSubscription()
                        AppleHapticFeedback.notification(context, HapticNotification.SUCCESS)
                    }
                )
                2 -> UsageTab(usage = usage, subscription = subscription, plans = plans)
                3 -> InvoicesTab(
                    invoices = invoices,
                    onSelectInvoice = { selectedInvoiceForDetails = it }
                )
                4 -> StudentVerificationTab(
                    studentVerification = studentVerification,
                    onSubmitVerification = { email, college, doc ->
                        viewModel.submitStudentVerification(email, college, doc)
                        AppleHapticFeedback.notification(context, HapticNotification.SUCCESS)
                    }
                )
            }
        }
    }

    // --- PAYMENT GATEWAY MODAL SHEET ---
    if (showPaymentGatewayModal && selectedPlanForCheckout != null) {
        val plan = selectedPlanForCheckout!!
        val config = paymentGatewayConfig ?: PaymentGatewayConfig()
        val basePrice = if (selectedBillingCycle == "Yearly") plan.yearlyPrice else plan.monthlyPrice
        val finalPrice = (basePrice - appliedDiscountAmount).coerceAtLeast(0.0)
        val currencySymbol = config.currency

        AlertDialog(
            onDismissRequest = { if (!isProcessingPayment) showPaymentGatewayModal = false },
            title = {
                Column(horizontalAlignment = Alignment.CenterHorizontally, modifier = Modifier.fillMaxWidth()) {
                    Icon(Icons.Default.AccountBalanceWallet, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(36.dp))
                    Spacer(modifier = Modifier.height(8.dp))
                    Text(config.provider, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                    Text("Merchant: ${config.merchantName}", fontSize = 12.sp, color = AppleSecondary)
                }
            },
            text = {
                LazyColumn(
                    modifier = Modifier.fillMaxWidth().heightIn(max = 450.dp),
                    verticalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    item {
                        // Order Summary
                        Surface(
                            color = AppleSurface,
                            shape = RoundedCornerShape(12.dp),
                            border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Column(modifier = Modifier.padding(12.dp)) {
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text(plan.name, fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                                    Text("$currencySymbol${String.format("%.2f", basePrice)}", fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                                }
                                if (appliedDiscountAmount > 0) {
                                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                        Text("Coupon Discount", fontSize = 12.sp, color = ApplePrimary)
                                        Text("-$currencySymbol${String.format("%.2f", appliedDiscountAmount)}", fontSize = 12.sp, color = ApplePrimary)
                                    }
                                }
                                HorizontalDivider(modifier = Modifier.padding(vertical = 8.dp), color = AppleBorderLight)
                                Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                                    Text("Payable Amount", fontWeight = FontWeight.ExtraBold, color = ApplePrimary)
                                    Text("$currencySymbol${String.format("%.2f", finalPrice)}", fontWeight = FontWeight.ExtraBold, fontSize = 16.sp, color = ApplePrimary)
                                }
                            }
                        }
                    }

                    item {
                        Text("Select Payment Gateway Channel:", fontSize = 13.sp, fontWeight = FontWeight.SemiBold, color = AppleTextPrimary)
                    }

                    val availableMethods = mutableListOf<Pair<String, androidx.compose.ui.graphics.vector.ImageVector>>()
                    if (config.isUpiEnabled || config.isGooglePayEnabled || config.isPhonePeEnabled || config.isPaytmEnabled) {
                        availableMethods.add("UPI / Instant Transfer" to Icons.Default.QrCode)
                    }
                    if (config.isCardsEnabled) {
                        availableMethods.add("Credit / Debit Card" to Icons.Default.CreditCard)
                    }
                    if (config.isNetBankingEnabled) {
                        availableMethods.add("Net Banking" to Icons.Default.AccountBalance)
                    }

                    items(availableMethods) { (method, icon) ->
                        Surface(
                            onClick = { selectedPaymentMethod = method },
                            shape = RoundedCornerShape(12.dp),
                            color = if (selectedPaymentMethod == method) ApplePrimary.copy(alpha = 0.15f) else AppleSurface,
                            border = androidx.compose.foundation.BorderStroke(
                                1.dp,
                                if (selectedPaymentMethod == method) ApplePrimary else AppleBorderLight
                            ),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Row(
                                modifier = Modifier.padding(12.dp),
                                verticalAlignment = Alignment.CenterVertically,
                                horizontalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                Icon(icon, contentDescription = null, tint = if (selectedPaymentMethod == method) ApplePrimary else AppleSecondary)
                                Text(method, fontSize = 13.sp, fontWeight = FontWeight.Medium, color = AppleTextPrimary, modifier = Modifier.weight(1f))
                                if (selectedPaymentMethod == method) {
                                    Icon(Icons.Default.CheckCircle, contentDescription = "Selected", tint = ApplePrimary)
                                }
                            }
                        }
                    }

                    if (selectedPaymentMethod.startsWith("UPI")) {
                        item {
                            Surface(
                                color = AppleSurface,
                                shape = RoundedCornerShape(12.dp),
                                border = androidx.compose.foundation.BorderStroke(1.dp, ApplePrimary.copy(alpha = 0.4f)),
                                modifier = Modifier.fillMaxWidth()
                            ) {
                                Column(modifier = Modifier.padding(12.dp), horizontalAlignment = Alignment.CenterHorizontally) {
                                    Text("Official Merchant UPI VPA:", fontSize = 12.sp, color = AppleSecondary)
                                    Text(config.upiVpa, fontSize = 16.sp, fontWeight = FontWeight.ExtraBold, color = ApplePrimary)
                                    
                                    Spacer(modifier = Modifier.height(8.dp))
                                    Row(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                                        Button(
                                            onClick = {
                                                try {
                                                    val upiUri = android.net.Uri.parse("upi://pay?pa=${config.upiVpa}&pn=${config.merchantName}&am=$finalPrice&cu=INR&tn=${plan.name} Subscription")
                                                    val intent = android.content.Intent(android.content.Intent.ACTION_VIEW, upiUri)
                                                    context.startActivity(android.content.Intent.createChooser(intent, "Pay via UPI App"))
                                                } catch (e: Exception) {
                                                    android.widget.Toast.makeText(context, "No UPI apps found. Please copy UPI ID: ${config.upiVpa}", android.widget.Toast.LENGTH_LONG).show()
                                                }
                                            },
                                            colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color.Black),
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.OpenInNew, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Launch UPI", fontSize = 12.sp, fontWeight = FontWeight.Bold)
                                        }

                                        OutlinedButton(
                                            onClick = {
                                                val clipboard = context.getSystemService(Context.CLIPBOARD_SERVICE) as android.content.ClipboardManager
                                                val clip = android.content.ClipData.newPlainText("UPI ID", config.upiVpa)
                                                clipboard.setPrimaryClip(clip)
                                                android.widget.Toast.makeText(context, "UPI VPA Copied!", android.widget.Toast.LENGTH_SHORT).show()
                                            },
                                            shape = RoundedCornerShape(8.dp),
                                            modifier = Modifier.weight(1f)
                                        ) {
                                            Icon(Icons.Default.ContentCopy, contentDescription = null, modifier = Modifier.size(16.dp))
                                            Spacer(modifier = Modifier.width(4.dp))
                                            Text("Copy VPA", fontSize = 12.sp)
                                        }
                                    }
                                }
                            }
                        }
                    }

                    item {
                        Column {
                            Text("Transaction Ref / UTR No (12 Digits):", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                            Spacer(modifier = Modifier.height(4.dp))
                            OutlinedTextField(
                                value = transactionUtrInput,
                                onValueChange = { transactionUtrInput = it },
                                placeholder = { Text("e.g. 421890123456 or TXN_109283", fontSize = 13.sp) },
                                singleLine = true,
                                modifier = Modifier.fillMaxWidth().testTag("transaction_utr_input"),
                                colors = OutlinedTextFieldDefaults.colors(
                                    focusedBorderColor = ApplePrimary,
                                    unfocusedBorderColor = AppleBorderLight
                                )
                            )
                            Text("Required for server-side webhook & duplicate prevention check", fontSize = 10.sp, color = AppleSecondary)
                        }
                    }

                    if (checkoutErrorMessage.isNotBlank()) {
                        item {
                            Surface(color = MaterialTheme.colorScheme.errorContainer, shape = RoundedCornerShape(8.dp), modifier = Modifier.fillMaxWidth()) {
                                Text(checkoutErrorMessage, color = MaterialTheme.colorScheme.onErrorContainer, fontSize = 12.sp, modifier = Modifier.padding(8.dp))
                            }
                        }
                    }

                    if (isProcessingPayment) {
                        item {
                            LinearProgressIndicator(modifier = Modifier.fillMaxWidth(), color = ApplePrimary)
                        }
                    }
                }
            },
            confirmButton = {
                Button(
                    onClick = {
                        checkoutErrorMessage = ""
                        if (transactionUtrInput.trim().length < 6) {
                            checkoutErrorMessage = "Please enter a valid Transaction UTR / Ref (at least 6 digits)"
                            return@Button
                        }
                        isProcessingPayment = true
                        scope.launch {
                            val (success, message) = viewModel.processAndVerifyPayment(
                                planId = plan.id,
                                billingCycle = selectedBillingCycle,
                                paymentMethod = selectedPaymentMethod,
                                transactionRef = transactionUtrInput,
                                couponCode = couponInputCode
                            )
                            isProcessingPayment = false
                            if (success) {
                                PremiumFeedback.playChime(context, ChimeType.SUCCESS)
                                AppleHapticFeedback.notification(context, HapticNotification.SUCCESS)
                                android.widget.Toast.makeText(context, message, android.widget.Toast.LENGTH_LONG).show()
                                showPaymentGatewayModal = false
                                transactionUtrInput = ""
                            } else {
                                checkoutErrorMessage = message
                                PremiumFeedback.playChime(context, ChimeType.CLICK)
                            }
                        }
                    },
                    enabled = !isProcessingPayment,
                    colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                    modifier = Modifier.fillMaxWidth().testTag("confirm_payment_button")
                ) {
                    Text(if (isProcessingPayment) "Verifying Server Webhook..." else "Verify & Activate Membership", fontWeight = FontWeight.Bold)
                }
            },
            dismissButton = {
                TextButton(
                    onClick = { showPaymentGatewayModal = false },
                    enabled = !isProcessingPayment
                ) {
                    Text("Cancel", color = AppleSecondary)
                }
            },
            containerColor = AppleCardBg,
            shape = RoundedCornerShape(20.dp)
        )
    }

    // --- INVOICE DETAILS MODAL ---
    if (selectedInvoiceForDetails != null) {
        val inv = selectedInvoiceForDetails!!
        AlertDialog(
            onDismissRequest = { selectedInvoiceForDetails = null },
            title = {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                    Icon(Icons.Default.ReceiptLong, contentDescription = null, tint = ApplePrimary)
                    Text("Official Tax Invoice Receipt", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                }
            },
            text = {
                Column(modifier = Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Invoice No: ${inv.invoiceId}", fontWeight = FontWeight.Bold, fontSize = 13.sp, color = ApplePrimary)
                    Text("Date: ${SimpleDateFormat("MMM dd, yyyy - hh:mm a", Locale.getDefault()).format(Date(inv.timestamp))}", fontSize = 12.sp, color = AppleSecondary)
                    Text("Billing Address: ${inv.billingAddress}", fontSize = 12.sp, color = AppleSecondary)

                    HorizontalDivider(color = AppleBorderLight, modifier = Modifier.padding(vertical = 4.dp))

                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Plan Description:", fontSize = 12.sp, color = AppleTextPrimary)
                        Text(inv.planName, fontSize = 12.sp, fontWeight = FontWeight.SemiBold, color = AppleTextPrimary)
                    }
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Subtotal Amount:", fontSize = 12.sp, color = AppleTextPrimary)
                        Text("${inv.currency}${String.format("%.2f", inv.amount)}", fontSize = 12.sp, color = AppleTextPrimary)
                    }
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Estimated GST / Tax (18%):", fontSize = 12.sp, color = AppleTextPrimary)
                        Text("${inv.currency}${String.format("%.2f", inv.taxAmount)}", fontSize = 12.sp, color = AppleTextPrimary)
                    }
                    if (inv.discountAmount > 0) {
                        Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                            Text("Coupon Discount:", fontSize = 12.sp, color = ApplePrimary)
                            Text("-${inv.currency}${String.format("%.2f", inv.discountAmount)}", fontSize = 12.sp, color = ApplePrimary)
                        }
                    }

                    HorizontalDivider(color = AppleBorderLight, modifier = Modifier.padding(vertical = 4.dp))

                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("Total Paid (${inv.currency}):", fontWeight = FontWeight.Bold, color = ApplePrimary)
                        Text("${inv.currency}${String.format("%.2f", inv.amount + inv.taxAmount - inv.discountAmount)}", fontWeight = FontWeight.Bold, color = ApplePrimary)
                    }
                }
            },
            confirmButton = {
                Button(onClick = { selectedInvoiceForDetails = null }, colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E))) {
                    Text("Close Receipt", fontWeight = FontWeight.Bold)
                }
            },
            containerColor = AppleCardBg,
            shape = RoundedCornerShape(20.dp)
        )
    }
}

@Composable
fun PlansTab(
    plans: List<SubscriptionPlan>,
    currentSubscription: UserSubscription?,
    billingCycle: String,
    onBillingCycleChange: (String) -> Unit,
    couponCode: String,
    onCouponCodeChange: (String) -> Unit,
    couponMessage: String,
    onApplyCoupon: () -> Unit,
    onSelectPlan: (SubscriptionPlan) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        // Billing Cycle Selector Toggle
        item {
            Surface(
                color = AppleCardBg,
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(6.dp),
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    val isMonthly = billingCycle == "Monthly"
                    val isYearly = billingCycle == "Yearly"

                    Surface(
                        onClick = { onBillingCycleChange("Monthly") },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isMonthly) ApplePrimary else Color.Transparent,
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Text("Monthly Billing", fontWeight = FontWeight.Bold, color = if (isMonthly) Color(0xFF0C0C0E) else AppleSecondary, fontSize = 13.sp)
                        }
                    }

                    Surface(
                        onClick = { onBillingCycleChange("Yearly") },
                        shape = RoundedCornerShape(12.dp),
                        color = if (isYearly) ApplePrimary else Color.Transparent,
                        modifier = Modifier.weight(1f).height(42.dp)
                    ) {
                        Box(contentAlignment = Alignment.Center) {
                            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                                Text("Yearly Billing", fontWeight = FontWeight.Bold, color = if (isYearly) Color(0xFF0C0C0E) else AppleSecondary, fontSize = 13.sp)
                                Surface(color = Color(0xFF34C759), shape = RoundedCornerShape(6.dp)) {
                                    Text("SAVE 20%", color = Color.White, fontSize = 9.sp, fontWeight = FontWeight.Bold, modifier = Modifier.padding(horizontal = 4.dp, vertical = 2.dp))
                                }
                            }
                        }
                    }
                }
            }
        }

        // Coupon Section
        item {
            Surface(
                color = AppleCardBg,
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                    Text("Redeem Promotional Coupon / Offer Code", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        OutlinedTextField(
                            value = couponCode,
                            onValueChange = onCouponCodeChange,
                            placeholder = { Text("e.g. WELCOME50", color = AppleTertiary, fontSize = 13.sp) },
                            singleLine = true,
                            colors = OutlinedTextFieldDefaults.colors(
                                focusedBorderColor = ApplePrimary,
                                unfocusedBorderColor = AppleBorderLight,
                                focusedContainerColor = AppleSurface,
                                unfocusedContainerColor = AppleSurface
                            ),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.weight(1f)
                        )
                        Button(
                            onClick = onApplyCoupon,
                            colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                            shape = RoundedCornerShape(12.dp)
                        ) {
                            Text("Apply", fontWeight = FontWeight.Bold)
                        }
                    }
                    if (couponMessage.isNotEmpty()) {
                        Text(couponMessage, fontSize = 12.sp, color = ApplePrimary, fontWeight = FontWeight.Medium)
                    }
                }
            }
        }

        // Plan Cards
        items(plans) { plan ->
            val isCurrentPlan = currentSubscription?.planId == plan.id
            val price = if (billingCycle == "Yearly") plan.yearlyPrice else plan.monthlyPrice

            Surface(
                color = if (plan.isFeatured) ApplePrimary.copy(alpha = 0.08f) else AppleCardBg,
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(
                    if (plan.isFeatured) 2.dp else 1.dp,
                    if (plan.isFeatured) ApplePrimary else AppleBorderLight
                ),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text(plan.name, fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                            Text(plan.description, fontSize = 12.sp, color = AppleSecondary)
                        }
                        if (plan.badgeTag.isNotEmpty()) {
                            Surface(
                                color = if (plan.isFeatured) ApplePrimary else AppleSecondary.copy(alpha = 0.2f),
                                shape = RoundedCornerShape(8.dp)
                            ) {
                                Text(
                                    plan.badgeTag,
                                    color = if (plan.isFeatured) Color(0xFF0C0C0E) else AppleTextPrimary,
                                    fontSize = 11.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.padding(horizontal = 8.dp, vertical = 4.dp)
                                )
                            }
                        }
                    }

                    Row(verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                        Text("${plan.currency}${if (price % 1.0 == 0.0) price.toInt().toString() else String.format("%.2f", price)}", fontSize = 28.sp, fontWeight = FontWeight.ExtraBold, color = ApplePrimary)
                        Text("/ ${billingCycle.lowercase()}", fontSize = 13.sp, color = AppleSecondary)
                        if (plan.trialDays > 0) {
                            Text("• ${plan.trialDays}-day Free Trial", fontSize = 12.sp, color = Color(0xFF34C759), fontWeight = FontWeight.Bold)
                        }
                    }

                    HorizontalDivider(color = AppleBorderLight)

                    Text("Plan Includes:", fontSize = 12.sp, fontWeight = FontWeight.Bold, color = AppleSecondary)

                    val featureList = listOf(
                        "Store Storage: ${if (plan.storageMbLimit >= 1024) "${plan.storageMbLimit / 1024} GB Private Vault" else "${plan.storageMbLimit} MB"}",
                        "Single File Limit: Up to ${plan.fileUploadMbLimit} MB per file",
                        "Supported Formats: PDF, JPG, PNG, WEBP, DOC/X, PPT/X, TXT",
                        "AI Study Assistant: ${if (plan.aiChatQuota == -1) "Unlimited" else "${plan.aiChatQuota} requests"}",
                        "AI PDF Processor & OCR Scan: ${plan.aiPdfQuota} PDFs / ${plan.aiScanQuota} Scans",
                        "Flashcards & Exam Planner: ${plan.flashcardQuota} Flashcards / ${plan.examPlanQuota} Exam Plans",
                        "Multi-device Sync: Up to ${plan.deviceLimit} devices"
                    )

                    featureList.forEach { feat ->
                        Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                            Icon(Icons.Default.CheckCircle, contentDescription = null, tint = ApplePrimary, modifier = Modifier.size(16.dp))
                            Text(feat, fontSize = 13.sp, color = AppleTextPrimary)
                        }
                    }

                    Button(
                        onClick = { onSelectPlan(plan) },
                        enabled = !isCurrentPlan,
                        colors = ButtonDefaults.buttonColors(
                            containerColor = if (plan.isFeatured) ApplePrimary else AppleSurface,
                            contentColor = if (plan.isFeatured) Color(0xFF0C0C0E) else ApplePrimary
                        ),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = if (isCurrentPlan) "Current Active Plan" else "Select & Upgrade Plan",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 2,
                            softWrap = true,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}

@Composable
fun MembershipTab(
    subscription: UserSubscription?,
    plans: List<SubscriptionPlan>,
    onCancel: () -> Unit,
    onResume: () -> Unit
) {
    if (subscription == null) return

    val currentPlan = plans.find { it.id == subscription.planId }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item {
            Surface(
                color = AppleCardBg,
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.5.dp, ApplePrimary),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(horizontalArrangement = Arrangement.SpaceBetween, verticalAlignment = Alignment.CenterVertically, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text("Current Membership Status", fontSize = 12.sp, color = AppleSecondary)
                            Text(subscription.planName, fontSize = 22.sp, fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                        }
                        Surface(
                            color = if (subscription.status == "ACTIVE") Color(0xFF34C759).copy(alpha = 0.2f) else ColorError.copy(alpha = 0.2f),
                            shape = RoundedCornerShape(8.dp)
                        ) {
                            Text(
                                subscription.status,
                                color = if (subscription.status == "ACTIVE") Color(0xFF34C759) else ColorError,
                                fontWeight = FontWeight.Bold,
                                fontSize = 12.sp,
                                modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp)
                            )
                        }
                    }

                    HorizontalDivider(color = AppleBorderLight)

                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text("Billing Cycle", fontSize = 12.sp, color = AppleSecondary)
                            Text(subscription.billingCycle, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AppleTextPrimary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Renewal / Expiry Date", fontSize = 12.sp, color = AppleSecondary)
                            Text(
                                SimpleDateFormat("MMM dd, yyyy", Locale.getDefault()).format(Date(subscription.expiryDate)),
                                fontSize = 14.sp,
                                fontWeight = FontWeight.SemiBold,
                                color = ApplePrimary
                            )
                        }
                    }

                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Column {
                            Text("Auto Renewal Status", fontSize = 12.sp, color = AppleSecondary)
                            Text(if (subscription.autoRenew) "Enabled (Auto Charge)" else "Disabled", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = AppleTextPrimary)
                        }
                        Column(horizontalAlignment = Alignment.End) {
                            Text("Student Verified", fontSize = 12.sp, color = AppleSecondary)
                            Text(if (subscription.studentVerified) "Verified" else "Not Verified", fontSize = 14.sp, fontWeight = FontWeight.SemiBold, color = Color(0xFF34C759))
                        }
                    }

                    HorizontalDivider(color = AppleBorderLight)

                    if (subscription.status == "ACTIVE") {
                        OutlinedButton(
                            onClick = onCancel,
                            colors = ButtonDefaults.outlinedButtonColors(contentColor = ColorError),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Cancel Automatic Renewal", fontWeight = FontWeight.Bold)
                        }
                    } else {
                        Button(
                            onClick = onResume,
                            colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                            shape = RoundedCornerShape(12.dp),
                            modifier = Modifier.fillMaxWidth()
                        ) {
                            Text("Reactivate Membership", fontWeight = FontWeight.Bold)
                        }
                    }
                }
            }
        }
    }
}

@Composable
fun UsageTab(
    usage: SubscriptionUsage?,
    subscription: UserSubscription?,
    plans: List<SubscriptionPlan>
) {
    if (usage == null) return
    val currentPlan = plans.find { it.id == (subscription?.planId ?: "free") }
    val maxAi = currentPlan?.aiDailyLimit ?: 10
    val maxStorage = currentPlan?.storageMbLimit ?: 100

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item {
            Surface(
                color = AppleCardBg,
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Daily AI Assistant Quota", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                    val progress = if (maxAi == -1) 0.1f else (usage.aiCallsUsedToday.toFloat() / maxAi).coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { progress },
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                        color = ApplePrimary,
                        trackColor = AppleSurface
                    )
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("${usage.aiCallsUsedToday} used today", fontSize = 13.sp, color = AppleSecondary)
                        Text(if (maxAi == -1) "Unlimited AI" else "$maxAi calls daily limit", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = ApplePrimary)
                    }
                }
            }
        }

        item {
            Surface(
                color = AppleCardBg,
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Text("Cloud Storage Allowance", fontSize = 16.sp, fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                    val storageProgress = (usage.storageUsedMb / maxStorage).toFloat().coerceIn(0f, 1f)
                    LinearProgressIndicator(
                        progress = { storageProgress },
                        modifier = Modifier.fillMaxWidth().height(10.dp).clip(RoundedCornerShape(5.dp)),
                        color = AppleSecondary,
                        trackColor = AppleSurface
                    )
                    Row(horizontalArrangement = Arrangement.SpaceBetween, modifier = Modifier.fillMaxWidth()) {
                        Text("${String.format("%.1f", usage.storageUsedMb)} MB used", fontSize = 13.sp, color = AppleSecondary)
                        Text("${maxStorage} MB total capacity", fontSize = 13.sp, fontWeight = FontWeight.Bold, color = AppleSecondary)
                    }
                }
            }
        }
    }
}

@Composable
fun InvoicesTab(
    invoices: List<SubscriptionInvoice>,
    onSelectInvoice: (SubscriptionInvoice) -> Unit
) {
    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(12.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        items(invoices) { inv ->
            Surface(
                onClick = { onSelectInvoice(inv) },
                color = AppleCardBg,
                shape = RoundedCornerShape(16.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Row(
                    modifier = Modifier.padding(16.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Icon(Icons.Default.Receipt, contentDescription = null, tint = ApplePrimary)
                    Column(modifier = Modifier.weight(1f)) {
                        Text(inv.planName, fontWeight = FontWeight.Bold, fontSize = 14.sp, color = AppleTextPrimary)
                        Text("${inv.invoiceId} • ${inv.paymentMethod}", fontSize = 12.sp, color = AppleSecondary)
                    }
                    Column(horizontalAlignment = Alignment.End) {
                        Text("$${String.format("%.2f", inv.amount)}", fontWeight = FontWeight.Bold, fontSize = 15.sp, color = ApplePrimary)
                        Text(inv.status, fontSize = 11.sp, color = Color(0xFF34C759), fontWeight = FontWeight.Bold)
                    }
                }
            }
        }
    }
}

@Composable
fun StudentVerificationTab(
    studentVerification: StudentVerification?,
    onSubmitVerification: (String, String, String) -> Unit
) {
    var emailInput by remember { mutableStateOf(studentVerification?.studentEmail ?: "") }
    var collegeInput by remember { mutableStateOf(studentVerification?.collegeName ?: "") }
    var docUriInput by remember { mutableStateOf(studentVerification?.documentUri ?: "student_id_card.pdf") }

    LazyColumn(
        modifier = Modifier.fillMaxSize().padding(horizontal = 16.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
        contentPadding = PaddingValues(bottom = 32.dp)
    ) {
        item {
            Surface(
                color = AppleCardBg,
                shape = RoundedCornerShape(20.dp),
                border = androidx.compose.foundation.BorderStroke(1.dp, AppleBorderLight),
                modifier = Modifier.fillMaxWidth()
            ) {
                Column(modifier = Modifier.padding(18.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
                    Text("Student Plan Verification Portal", fontSize = 18.sp, fontWeight = FontWeight.Bold, color = AppleTextPrimary)
                    Text("Submit your official .edu university email address or student identity document to unlock 50% discount plans.", fontSize = 13.sp, color = AppleSecondary)

                    OutlinedTextField(
                        value = emailInput,
                        onValueChange = { emailInput = it },
                        label = { Text("University .edu Email") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    OutlinedTextField(
                        value = collegeInput,
                        onValueChange = { collegeInput = it },
                        label = { Text("College / University Name") },
                        singleLine = true,
                        modifier = Modifier.fillMaxWidth()
                    )

                    Button(
                        onClick = { onSubmitVerification(emailInput, collegeInput, docUriInput) },
                        colors = ButtonDefaults.buttonColors(containerColor = ApplePrimary, contentColor = Color(0xFF0C0C0E)),
                        shape = RoundedCornerShape(12.dp),
                        contentPadding = PaddingValues(horizontal = 12.dp, vertical = 8.dp),
                        modifier = Modifier
                            .fillMaxWidth()
                            .heightIn(min = 48.dp)
                    ) {
                        Text(
                            text = "Verify & Claim Student Discount",
                            fontWeight = FontWeight.Bold,
                            fontSize = 14.sp,
                            maxLines = 2,
                            softWrap = true,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
        }
    }
}
