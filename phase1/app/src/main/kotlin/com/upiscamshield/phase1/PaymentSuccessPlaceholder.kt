package com.upiscamshield.phase1

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.CheckCircle
import androidx.compose.material3.*
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp

/**
 * PaymentSuccessPlaceholder
 *
 * Simple placeholder screen shown after "Pay" is tapped in Stage 1.
 * In Stage 4, this screen will only be reached if the risk engine
 * determines the payment is safe to proceed.
 */
@Composable
fun PaymentSuccessPlaceholder(onReset: () -> Unit) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(32.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Icon(
            imageVector = Icons.Default.CheckCircle,
            contentDescription = null,
            tint = Color(0xFF4CAF50),
            modifier = Modifier.size(80.dp)
        )
        Spacer(modifier = Modifier.height(24.dp))
        Text(
            text = "Payment Sent",
            fontSize = 28.sp,
            fontWeight = FontWeight.Bold,
            color = Color(0xFF1A1A2E)
        )
        Spacer(modifier = Modifier.height(8.dp))
        Text(
            text = "₹5,000 to Rajesh Kumar",
            fontSize = 16.sp,
            color = Color(0xFF555555)
        )
        Spacer(modifier = Modifier.height(40.dp))
        OutlinedButton(
            onClick = onReset,
            shape = RoundedCornerShape(12.dp)
        ) {
            Text("Make Another Payment")
        }
    }
}
