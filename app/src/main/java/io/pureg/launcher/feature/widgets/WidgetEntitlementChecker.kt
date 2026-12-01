package io.pureg.launcher.feature.widgets

/**
 * Gancho modular para validação futura de widgets pagos via Google Play Billing.
 */
enum class WidgetEntitlementStatus {
    GRANTED,
    REQUIRES_PURCHASE,
    BILLING_NOT_CONNECTED,
}

interface WidgetEntitlementChecker {
    suspend fun checkEntitlement(widgetId: String, billingSku: String?): WidgetEntitlementStatus
}

class PlayBillingHookEntitlementChecker : WidgetEntitlementChecker {
    override suspend fun checkEntitlement(
        widgetId: String,
        billingSku: String?,
    ): WidgetEntitlementStatus {
        if (billingSku.isNullOrBlank()) {
            return WidgetEntitlementStatus.GRANTED
        }
        // Quando a integração Google Play Billing for ligada ao repositório privado,
        // consultar as compras ativas do SKU antes de desbloquear o cartão.
        return WidgetEntitlementStatus.BILLING_NOT_CONNECTED
    }
}
