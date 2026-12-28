package neyustira.housave.domain.model

data class Category(
    val id: String,
    val name: String,
    val iconName: String = DEFAULT_ICON,
    val colorHex: String = DEFAULT_COLOR_HEX,
    val isDefault: Boolean = false,
    val sortOrder: Int = 0,
    val createdAt: Long,
    val updatedAt: Long,
    val deletedAt: Long? = null
) {
    companion object {
        const val DEFAULT_ICON = "tag"
        const val DEFAULT_COLOR_HEX = "#64748B"
    }
}
