package neyustira.housave.domain.model

enum class BackupProvider {
    LOCAL_ZIP,
    GOOGLE_DRIVE
}

enum class BackupActionType {
    BACKUP,
    RESTORE
}

enum class BackupStatus {
    IN_PROGRESS,
    SUCCESS,
    FAILED
}

data class BackupLog(
    val id: String,
    val provider: BackupProvider,
    val actionType: BackupActionType,
    val status: BackupStatus,
    val fileName: String,
    val remoteFileId: String? = null,
    val sizeBytes: Long = 0,
    val itemCount: Int = 0,
    val errorMessage: String? = null,
    val createdAt: Long
)
