package com.upiscamshield.phase1.ui.payment

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.AccountCircle
import androidx.compose.material.icons.filled.ArrowBack
import androidx.compose.material.icons.filled.Lock
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.upiscamshield.phase1.domain.model.PaymentDetails
import com.upiscamshield.phase1.ui.theme.UpiScamShieldTheme

/**
 * MockUpiPaymentScreen
 *
 * Realistic mock of a UPI payment confirmation screen.
 * Modeled after GPay/PhonePe's payment confirmation UI pattern.
 *
 * Stage 1 purpose:
 *  - Gives us a visual target that feels real to the user
 *  - Establishes the "pre-payment moment" we will intercept in Stage 4
 *
 * The [onPayPressed] callback will be intercepted by the scam detection
 * pipeline in Stage 4 before the payment can proceed.
 *
 * @param paymentDetails  The mock payment being confirmed
 * @param onPayPressed    Called when user taps "Pay Now" — gated in Stage 4
 * @param onBackPressed   Navigation back
 */
@Composable
fun MockUpiPaymentScreen(
    paymentDetails: PaymentDetails,
    onPayPressed: () -> Unit,
    onBackPressed: () -> Unit
) {
    Scaffold(
        topBar = {
            PaymentTopBar(onBackPressed = onBackPressed)
        },
        containerColor = Color(0xFFF5F5F5)
    ) { paddingValues ->
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(paddingValues)
                .padding(horizontal = 16.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {

            Spacer(modifier = Modifier.height(24.dp))

            // ── Recipient Card ──────────────────────────────────────────────
            RecipientCard(paymentDetails = paymentDetails)

            Spacer(modifier = Modifier.height(20.dp))

            // ── Amount Display ──────────────────────────────────────────────
            AmountDisplay(amount = paymentDetails.amount)

            Spacer(modifier = Modifier.height(16.dp))

            // ── Payment Note ────────────────────────────────────────────────
            if (paymentDetails.note.isNotBlank()) {
                NoteCard(note = paymentDetails.note)
                Spacer(modifier = Modifier.height(16.dp))
            }

            // ── Security Indicator ──────────────────────────────────────────
            SecurityBadge()

            Spacer(modifier = Modifier.weight(1f))

            // ── Pay Button ──────────────────────────────────────────────────
            PayButton(
                amount = paymentDetails.amount,
                onPayPressed = onPayPressed
            )

            Spacer(modifier = Modifier.height(32.dp))
        }
    }
}

@OptIn(ExperimentalMaterial3Api::class)
@Composable
private fun PaymentTopBar(onBackPressed: () -> Unit) {
    TopAppBar(
        title = {
            Text(
                text = "Confirm Payment",
                fontWeight = FontWeight.SemiBold,
                fontSize = 18.sp
            )
        },
        navigationIcon = {
            IconButton(onClick = onBackPressed) {
                Icon(
                    imageVector = Icons.Default.ArrowBack,
                    contentDescription = "Back"
                )
            }
        },
        colors = TopAppBarDefaults.topAppBarColors(
            containerColor = Color.White,
            titleContentColor = Color(0xFF1A1A2E)
        )
    )
}

@Composable
private fun RecipientCard(paymentDetails: PaymentDetails) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Row(
            modifier = Modifier
                .fillMaxWidth()
                .padding(20.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            // Avatar
            Box(
                modifier = Modifier
                    .size(56.dp)
                    .clip(CircleShape)
                    .background(
                        Brush.linearGradient(
                            colors = listOf(Color(0xFF6C63FF), Color(0xFF4FACFE))
                        )
                    ),
                contentAlignment = Alignment.Center
            ) {
                Text(
                    text = paymentDetails.recipientName.firstOrNull()?.uppercase() ?: "?",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
            }

            Spacer(modifier = Modifier.width(16.dp))

            Column {
                Text(
                    text = "Paying to",
                    fontSize = 12.sp,
                    color = Color(0xFF888888)
                )
                Text(
                    text = paymentDetails.recipientName,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.Bold,
                    color = Color(0xFF1A1A2E)
                )
                Spacer(modifier = Modifier.height(2.dp))
                Text(
                    text = paymentDetails.recipientUpiId,
                    fontSize = 13.sp,
                    color = Color(0xFF555555)
                )
            }
        }
    }
}

@Composable
private fun AmountDisplay(amount: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(16.dp),
        colors = CardDefaults.cardColors(containerColor = Color.White),
        elevation = CardDefaults.cardElevation(defaultElevation = 2.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Amount",
                fontSize = 13.sp,
                color = Color(0xFF888888)
            )
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "₹$amount",
                fontSize = 40.sp,
                fontWeight = FontWeight.ExtraBold,
                color = Color(0xFF1A1A2E)
            )
        }
    }
}

@Composable
private fun NoteCard(note: String) {
    Card(
        modifier = Modifier.fillMaxWidth(),
        shape = RoundedCornerShape(12.dp),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFF0EFFF)),
        elevation = CardDefaults.cardElevation(defaultElevation = 0.dp)
    ) {
        Row(
            modifier = Modifier.padding(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Note:",
                fontSize = 13.sp,
                color = Color(0xFF6C63FF),
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.width(8.dp))
            Text(
                text = note,
                fontSize = 13.sp,
                color = Color(0xFF444444)
            )
        }
    }
}

@Composable
private fun SecurityBadge() {
    Row(
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.Lock,
            contentDescription = null,
            tint = Color(0xFF4CAF50),
            modifier = Modifier.size(14.dp)
        )
        Spacer(modifier = Modifier.width(4.dp))
        Text(
            text = "Secured by UPI",
            fontSize = 12.sp,
            color = Color(0xFF4CAF50)
        )
    }
}

@Composable
private fun PayButton(amount: String, onPayPressed: () -> Unit) {
    Button(
        onClick = onPayPressed,
        modifier = Modifier
            .fillMaxWidth()
            .height(56.dp),
        shape = RoundedCornerShape(16.dp),
        colors = ButtonDefaults.buttonColors(
            containerColor = Color(0xFF6C63FF)
        )
    ) {
        Text(
            text = "Pay ₹$amount",
            fontSize = 18.sp,
            fontWeight = FontWeight.Bold,
            color = Color.White
        )
    }
}

// ─── Preview ─────────────────────────────────────────────────────────────────

@Preview(showBackground = true, backgroundColor = 0xFFF5F5F5)
@Composable
private fun MockUpiPaymentScreenPreview() {
    UpiScamShieldTheme {
        MockUpiPaymentScreen(
            paymentDetails = PaymentDetails(
                recipientName = "Rajesh Kumar",
                recipientUpiId = "rajesh.kumar@okhdfc",
                amount = "5,000",
                note = "Processing fee for refund"
            ),
            onPayPressed = {},
            onBackPressed = {}
        )
    }
}
