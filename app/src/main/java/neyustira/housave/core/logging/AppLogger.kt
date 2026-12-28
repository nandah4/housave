package neyustira.housave.core.logging

/**
 * Logging contract used across layers so logging stays testable and free of
 * direct Android Log or Timber dependencies inside business logic.
 * Never log private user notes or sensitive item text; prefer UUIDs and metadata.
 */
interface AppLogger {
    fun d(tag: String, message: String)
    fun i(tag: String, message: String)
    fun w(tag: String, message: String, throwable: Throwable? = null)
    fun e(tag: String, message: String, throwable: Throwable? = null)
}
