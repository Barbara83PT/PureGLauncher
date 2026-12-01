package io.pureg.launcher.feature.widgets

/**
 * Contrato oficial entre a PureG Launcher e extensões no repositório privado `PureGLauncherWidget`.
 */
object WidgetPluginContract {
    const val ACTION_WIDGET_PLUGIN = "io.pureg.launcher.action.WIDGET_PLUGIN"
    const val PERMISSION_BIND_WIDGET_PLUGIN = "io.pureg.launcher.permission.BIND_WIDGET_PLUGIN"

    const val META_WIDGET_ID = "io.pureg.widget.id"
    const val META_WIDGET_TITLE = "io.pureg.widget.title"
    const val META_WIDGET_SKU = "io.pureg.widget.sku"
    const val META_WIDGET_PROVIDER_AUTHORITY = "io.pureg.widget.provider_authority"
    const val META_WIDGET_MIN_HOST_VERSION = "io.pureg.widget.min_host_version"

    const val COLUMN_TITLE = "title"
    const val COLUMN_SUBTITLE = "subtitle"
    const val COLUMN_PRIMARY_VALUE = "primary_value"
    const val COLUMN_CLICK_INTENT_URI = "click_intent_uri"
}
