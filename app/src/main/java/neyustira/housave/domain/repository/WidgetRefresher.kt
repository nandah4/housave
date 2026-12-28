package neyustira.housave.domain.repository

/**
 * Pure-Kotlin hook notified after mutations that affect Home Screen Widget content
 * (pinned essentials, item names, or location breadcrumbs).
 */
interface WidgetRefresher {
    suspend fun refreshAll()
}
