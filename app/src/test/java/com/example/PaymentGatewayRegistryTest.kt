package com.example

import com.example.data.model.GatewayProviderType
import com.example.data.model.PaymentGateway
import com.example.data.payment.CodGatewayAdapter
import com.example.data.payment.GenericConfigurableAdapter
import com.example.data.payment.InstantOnlineAdapter
import com.example.data.payment.PaymentGatewayRegistry
import com.example.data.payment.PaymentRequest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class PaymentGatewayRegistryTest {

    private val registry = PaymentGatewayRegistry()

    @Test
    fun `calculates fee and total rounded to paise`() {
        val gw = PaymentGateway(
            code = "razorpay",
            displayName = "Razorpay",
            providerType = GatewayProviderType.CARD_UPI.key,
            feePercent = 1.5
        )
        val quote = registry.calculateQuote(500.0, gw)
        assertEquals(500.0, quote.subtotalInr, 0.001)
        assertEquals(7.5, quote.feeInr, 0.001)
        assertEquals(507.5, quote.totalInr, 0.001)
    }

    @Test
    fun `resolves cod card_upi and unknown fallback adapters cleanly`() {
        val cod = PaymentGateway(code = "cod", displayName = "Cash on Delivery", providerType = GatewayProviderType.COD.key)
        assertTrue(registry.resolve(cod) is CodGatewayAdapter)
        assertEquals("cod_due", registry.process(PaymentRequest(cod, 250.0, "Aarav")).paymentStatus)

        val upi = PaymentGateway(code = "upi", displayName = "UPI", providerType = GatewayProviderType.CARD_UPI.key, mode = "sandbox")
        assertTrue(registry.resolve(upi) is InstantOnlineAdapter)
        assertEquals("paid", registry.process(PaymentRequest(upi, 250.0, "Aarav")).paymentStatus)

        val liveCard = upi.copy(mode = "live")
        assertEquals("authorized", registry.process(PaymentRequest(liveCard, 250.0, "Aarav")).paymentStatus)

        val future = PaymentGateway(code = "future_pay", displayName = "FuturePay", providerType = "custom_future", mode = "sandbox")
        assertTrue(registry.resolve(future) is GenericConfigurableAdapter)
    }
}
