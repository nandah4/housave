package neyustira.housave.core.common

/**
 * Shared intent extra keys and deep link actions used by the Glance widget,
 * expiry reminder notifications, and [neyustira.housave.MainActivity].
 */
object DeepLinkConstants {
    const val EXTRA_WIDGET_ACTION = "neyustira.housave.extra.WIDGET_ACTION"
    const val WIDGET_ACTION_SEARCH = "SEARCH"
    const val WIDGET_ACTION_ADD_ITEM = "ADD_ITEM"
    const val WIDGET_ACTION_SCAN_QR = "SCAN_QR"
    const val EXTRA_OPEN_ITEM_ID = "neyustira.housave.extra.OPEN_ITEM_ID"
}

sealed interface AppDeepLink {
    data object Search : AppDeepLink
    data object AddItem : AppDeepLink
    data object ScanQr : AppDeepLink
    data class OpenItem(val itemId: String) : AppDeepLink
}
