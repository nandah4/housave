package neyustira.housave.domain.model

data class BackupResult(
    val fileName: String,
    val sizeBytes: Long,
    val itemCount: Int,
    val createdAt: Long
)

data class RestoreResult(
    val fileName: String,
    val sizeBytes: Long,
    val itemCount: Int
)

/**
 * Metadata persisted before restarting the app after a ZIP restore so
 * post-restore housekeeping runs cleanly against a fresh Room instance.
 */
data class PendingRestoreHousekeeping(
    val fileName: String,
    val sizeBytes: Long,
    val itemCount: Int,
    val restoredAt: Long
)

sealed class BackupError(
    message: String,
    cause: Throwable? = null
) : Exception(message, cause) {

    class InvalidArchive(
        message: String = "The selected file is not a valid Housave ZIP archive.",
        cause: Throwable? = null
    ) : BackupError(message, cause)

    class MissingDatabase(
        message: String = "The backup archive does not contain a Housave database file."
    ) : BackupError(message)

    class CorruptedDatabase(
        message: String = "The database inside the backup archive is corrupted."
    ) : BackupError(message)

    class ChecksumMismatch(
        message: String = "The backup database failed integrity verification."
    ) : BackupError(message)

    class PathTraversalDetected(
        val entryName: String
    ) : BackupError("The backup archive contains an unsafe file path.")

    class IoFailure(
        message: String = "Could not read or write the backup archive.",
        cause: Throwable? = null
    ) : BackupError(message, cause)
}
