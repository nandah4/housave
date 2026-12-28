package neyustira.housave.core.database.dao

import org.junit.Assert.assertEquals
import org.junit.Test

class SqlLikeUtilsTest {

    @Test
    fun `escapeLikeLiteral escapes backslash, percent, and underscore`() {
        assertEquals("loc\\_1\\%\\\\x", SqlLikeUtils.escapeLikeLiteral("loc_1%\\x"))
    }

    @Test
    fun `childPathLikePattern escapes path prefix and appends trailing slash wildcard`() {
        assertEquals("/loc\\_1/%", SqlLikeUtils.childPathLikePattern("/loc_1"))
        assertEquals("/loc\\_1/100\\%/%", SqlLikeUtils.childPathLikePattern("/loc_1/100%/"))
    }

    @Test
    fun `containsLikePattern wraps escaped query with wildcards`() {
        assertEquals("%50\\%\\_box%", SqlLikeUtils.containsLikePattern("50%_box"))
    }
}
