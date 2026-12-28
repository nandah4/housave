package neyustira.housave.core.database.dao

/**
 * Escapes SQLite LIKE metacharacters (`\`, `%`, `_`) so literal characters in IDs
 * or user search text never act as wildcards when paired with `ESCAPE '\'`.
 */
object SqlLikeUtils {
    fun escapeLikeLiteral(value: String): String =
        value
            .replace("\\", "\\\\")
            .replace("%", "\\%")
            .replace("_", "\\_")

    fun childPathLikePattern(pathPrefix: String): String {
        val normalized = pathPrefix.trimEnd('/')
        return "${escapeLikeLiteral(normalized)}/%"
    }

    fun containsLikePattern(query: String): String {
        return "%${escapeLikeLiteral(query)}%"
    }
}
