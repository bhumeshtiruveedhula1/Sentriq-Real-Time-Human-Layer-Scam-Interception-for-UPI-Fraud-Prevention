package com.upiscamshield.phase1

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import com.upiscamshield.phase1.domain.model.PaymentDetails
import com.upiscamshield.phase1.ui.payment.MockUpiPaymentScreen
import com.upiscamshield.phase1.ui.theme.UpiScamShieldTheme

/**
 * MainActivity — Stage 1
 *
 * The single entry point for Phase 1. Currently hosts the mock UPI
 * payment screen with hardcoded mock data.
 *
 * Stage 1 deliberately:
 *  - Uses no ViewModel yet (too early to add complexity)
 *  - Has hardcoded payment data (simulates a real scenario)
 *  - Does nothing on "Pay" (just placeholder — Stage 4 will intercept it)
 *
 * The mock payment data simulates the most dangerous scam scenario:
 *  "Rajesh from the bank is calling and asking you to send a processing
 *   fee to receive your refund."
 *
 * When Stage 4 completes, pressing Pay will:
 *  1. Evaluate current scam risk from ASR
 *  2. Block / warn if HIGH risk
 *  3. Proceed normally if LOW risk
 */
class MainActivity : ComponentActivity() {

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()

        setContent {
            UpiScamShieldTheme {
                // Mock payment scenario — the "bait" our system defends against
                val mockPayment = remember {
                    PaymentDetails(
                        recipientName = "Rajesh Kumar",
                        recipientUpiId = "rajesh.kumar@okhdfc",
                        amount = "5,000",
                        note = "Processing fee for refund"
                    )
                }

                var paymentConfirmed by remember { mutableStateOf(false) }

                if (paymentConfirmed) {
                    // Stage 1: Simple "payment done" placeholder
                    // Stage 4: This path only reached if risk is LOW
                    PaymentSuccessPlaceholder(
                        onReset = { paymentConfirmed = false }
                    )
                } else {
                    MockUpiPaymentScreen(
                        paymentDetails = mockPayment,
                        onPayPressed = {
                            // Stage 4 will intercept this with scam detection.
                            // For now: just advance to success.
                            paymentConfirmed = true
                        },
                        onBackPressed = {
                            finish()
                        }
                    )
                }
            }
        }
    }
}
