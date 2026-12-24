package com.example.data.payment

import com.example.data.model.GatewayProviderType
import com.example.data.model.PaymentGateway
import kotlin.math.roundToInt

/**
 * Pluggable Payment Gateway Strategy Pattern.
 *
 * Admins add, edit, disable, or delete gateways in Firestore (`payment_gateways`).
 * Checkout executes payments exclusively through [PaymentGatewayRegistry] and
 * [PaymentGatewayAdapter], so new gateways require zero changes to core checkout logic.
 */
data class PaymentRequest(
    val gateway: PaymentGateway,
    val subtotalInr: Double,
    val customerName: String
)

data class PaymentQuote(
    val subtotalInr: Double,
    val feeInr: Double,
    val totalInr: Double
)

data class PaymentExecutionResult(
    val paymentStatus: String,
    val referenceId: String,
    val note: String
)

interface PaymentGatewayAdapter {
    fun supports(gateway: PaymentGateway): Boolean
    fun quote(subtotalInr: Double, gateway: PaymentGateway): PaymentQuote {
        val fee = ((subtotalInr * (gateway.feePercent / 100.0)) * 100.0).roundToInt() / 100.0
        val total = ((subtotalInr + fee) * 100.0).roundToInt() / 100.0
        return PaymentQuote(subtotalInr, fee, total)
    }
    fun execute(request: PaymentRequest): PaymentExecutionResult
}

private fun makeReference(code: String): String {
    val prefix = code.uppercase().take(4).ifBlank { "PAY" }
    val stamp = (System.currentTimeMillis() % 1_000_000L).toString().padStart(6, '0')
    return "AYR-$prefix-$stamp"
}

class CodGatewayAdapter : PaymentGatewayAdapter {
    override fun supports(gateway: PaymentGateway): Boolean =
        gateway.providerType == GatewayProviderType.COD.key || gateway.code == "cod"

    override fun execute(request: PaymentRequest): PaymentExecutionResult =
        PaymentExecutionResult(
            paymentStatus = "cod_due",
            referenceId = makeReference(request.gateway.code),
            note = "Pay cash or UPI upon delivery to courier."
        )
}

class InstantOnlineAdapter(private val providerKey: String, private val defaultNote: String) :
    PaymentGatewayAdapter {
    override fun supports(gateway: PaymentGateway): Boolean =
        gateway.providerType == providerKey

    override fun execute(request: PaymentRequest): PaymentExecutionResult {
        val status = if (request.gateway.mode == "live") "authorized" else "paid"
        return PaymentExecutionResult(
            paymentStatus = status,
            referenceId = makeReference(request.gateway.code),
            note = "${request.gateway.displayName} (${request.gateway.mode}) — $defaultNote"
        )
    }
}

class GenericConfigurableAdapter : PaymentGatewayAdapter {
    override fun supports(gateway: PaymentGateway): Boolean = true

    override fun execute(request: PaymentRequest): PaymentExecutionResult =
        PaymentExecutionResult(
            paymentStatus = if (request.gateway.mode == "live") "authorized" else "paid",
            referenceId = makeReference(request.gateway.code),
            note = request.gateway.instructions.ifBlank {
                "Processed via ${request.gateway.displayName}"
            }
        )
}

class PaymentGatewayRegistry(
    private val adapters: List<PaymentGatewayAdapter> = listOf(
        CodGatewayAdapter(),
        InstantOnlineAdapter(GatewayProviderType.CARD_UPI.key, "UPI / Card verified"),
        InstantOnlineAdapter(GatewayProviderType.INTERNATIONAL.key, "International card authorized"),
        InstantOnlineAdapter(GatewayProviderType.WALLET.key, "Wallet balance debited"),
        InstantOnlineAdapter(GatewayProviderType.BANK_TRANSFER.key, "Bank transfer initiated")
    ),
    private val fallbackAdapter: PaymentGatewayAdapter = GenericConfigurableAdapter()
) {
    fun resolve(gateway: PaymentGateway): PaymentGatewayAdapter =
        adapters.firstOrNull { it.supports(gateway) } ?: fallbackAdapter

    fun calculateQuote(subtotalInr: Double, gateway: PaymentGateway): PaymentQuote =
        resolve(gateway).quote(subtotalInr, gateway)

    fun process(request: PaymentRequest): PaymentExecutionResult =
        resolve(request.gateway).execute(request)
}
