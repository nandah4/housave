package neyustira.housave.domain.usecase

import neyustira.housave.domain.model.Location
import neyustira.housave.domain.model.LocationType
import java.util.Locale

/**
 * Pure-Kotlin helpers for maintaining materialized paths (`path_ids`, `full_path_name`),
 * hierarchy depths, QR codes, and anti-circular move invariants across N-level locations.
 */
object LocationTreeHelper {

    const val ROOT_PREFIX = "/"
    const val PATH_SEPARATOR = " > "
    const val QR_PREFIX = "HS-LOC-"

    fun buildPathIds(parent: Location?, id: String): String {
        val cleanId = id.trim().trim('/')
        return if (parent == null) {
            "$ROOT_PREFIX$cleanId"
        } else {
            "${parent.pathIds.trimEnd('/')}/$cleanId"
        }
    }

    fun buildFullPathName(parent: Location?, name: String): String {
        val cleanName = name.trim()
        return if (parent == null) {
            cleanName
        } else {
            "${parent.fullPathName}$PATH_SEPARATOR$cleanName"
        }
    }

    fun computeDepth(parent: Location?): Int {
        return if (parent == null) 0 else parent.depth + 1
    }

    /**
     * Prevents circular hierarchies (for example moving "Bedroom" into its own "Desk Drawer").
     * Appending a trailing slash before checking prefix stops "/loc_1" from falsely matching
     * a sibling "/loc_10".
     */
    fun isCircularMove(source: Location, targetParent: Location?): Boolean {
        if (targetParent == null) return false
        return targetParent.id == source.id || isStrictlyInsideSubtree(targetParent.pathIds, source.pathIds)
    }

    fun isInsideSubtree(candidatePathIds: String, subtreeRootPathIds: String): Boolean {
        val normalizedRoot = subtreeRootPathIds.trimEnd('/')
        return candidatePathIds == normalizedRoot || candidatePathIds.startsWith("$normalizedRoot/")
    }

    fun isStrictlyInsideSubtree(candidatePathIds: String, subtreeRootPathIds: String): Boolean {
        val normalizedRoot = subtreeRootPathIds.trimEnd('/')
        return candidatePathIds.startsWith("$normalizedRoot/")
    }

    fun generateQrCode(id: String): String {
        val compact = id.replace("-", "").take(8).uppercase(Locale.ROOT)
        return "$QR_PREFIX$compact"
    }

    /**
     * Parses a location's materialized path into clickable `(locationId, locationName)` pairs
     * for breadcrumbs. Falls back to the single current location if legacy or imported data
     * has mismatched segment counts.
     */
    fun parseBreadcrumbSegments(location: Location): List<Pair<String, String>> {
        val ids = location.pathIds
            .split('/')
            .map { it.trim() }
            .filter { it.isNotEmpty() }
        val names = location.fullPathName
            .split(PATH_SEPARATOR)
            .map { it.trim() }
            .filter { it.isNotEmpty() }

        if (ids.isEmpty() || ids.size != names.size) {
            return listOf(location.id to location.name)
        }
        return ids.zip(names)
    }

    /**
     * Recomputes `parentId`, `depth`, `pathIds`, `fullPathName`, and `updatedAt` for a source
     * location and every descendant in one pass so batch DB writes keep FTS and breadcrumbs aligned.
     */
    fun computeSubtreeUpdates(
        source: Location,
        updatedName: String,
        newParent: Location?,
        descendants: List<Location>,
        nowEpochMs: Long,
        updatedType: LocationType = source.locationType,
        updatedIconName: String? = source.iconName,
        updatedColorHex: String? = source.colorHex,
        updatedPhotoPath: String? = source.photoPath,
        updatedNotes: String? = source.notes
    ): List<Location> {
        val cleanName = updatedName.trim()
        val updatedSource = source.copy(
            parentId = newParent?.id,
            name = cleanName,
            locationType = updatedType,
            depth = computeDepth(newParent),
            pathIds = buildPathIds(newParent, source.id),
            fullPathName = buildFullPathName(newParent, cleanName),
            iconName = updatedIconName,
            colorHex = updatedColorHex,
            photoPath = updatedPhotoPath,
            notes = updatedNotes?.trim()?.takeIf { it.isNotEmpty() },
            updatedAt = nowEpochMs
        )

        val resolvedById = mutableMapOf(updatedSource.id to updatedSource)
        val result = mutableListOf(updatedSource)

        // Sort by original depth so every descendant's parent is already resolved before it.
        // Fall back to direct path substitution if an orphaned node has an unknown parentId.
        val sortedDescendants = descendants
            .filter { it.id != source.id }
            .sortedWith(compareBy<Location> { it.depth }.thenBy { it.pathIds.length })

        val oldPrefix = "${source.pathIds.trimEnd('/')}/"
        val newPrefix = "${updatedSource.pathIds.trimEnd('/')}/"
        val depthDelta = updatedSource.depth - source.depth

        sortedDescendants.forEach { descendant ->
            val resolvedParent = descendant.parentId?.let { resolvedById[it] }
            val updatedDescendant = if (resolvedParent != null) {
                descendant.copy(
                    depth = computeDepth(resolvedParent),
                    pathIds = buildPathIds(resolvedParent, descendant.id),
                    fullPathName = buildFullPathName(resolvedParent, descendant.name),
                    updatedAt = nowEpochMs
                )
            } else {
                val replacedPathIds = if (descendant.pathIds.startsWith(oldPrefix)) {
                    newPrefix + descendant.pathIds.removePrefix(oldPrefix)
                } else {
                    descendant.pathIds
                }
                val oldFullPrefix = "${source.fullPathName}$PATH_SEPARATOR"
                val replacedFullName = if (descendant.fullPathName.startsWith(oldFullPrefix)) {
                    "${updatedSource.fullPathName}$PATH_SEPARATOR" +
                        descendant.fullPathName.removePrefix(oldFullPrefix)
                } else {
                    descendant.fullPathName
                }
                descendant.copy(
                    depth = (descendant.depth + depthDelta).coerceAtLeast(0),
                    pathIds = replacedPathIds,
                    fullPathName = replacedFullName,
                    updatedAt = nowEpochMs
                )
            }
            resolvedById[updatedDescendant.id] = updatedDescendant
            result.add(updatedDescendant)
        }

        return result
    }
}
