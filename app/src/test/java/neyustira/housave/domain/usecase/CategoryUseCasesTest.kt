package neyustira.housave.domain.usecase

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import io.mockk.slot
import kotlinx.coroutines.test.runTest
import neyustira.housave.core.common.AppResult
import neyustira.housave.core.logging.AppLogger
import neyustira.housave.domain.model.Category
import neyustira.housave.domain.model.CategoryError
import neyustira.housave.domain.repository.CategoryRepository
import neyustira.housave.domain.repository.TransactionRunner
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CategoryUseCasesTest {

    private val categoryRepository: CategoryRepository = mockk(relaxed = true)
    private val logger: AppLogger = mockk(relaxed = true)
    private val transactionRunner = object : TransactionRunner {
        override suspend fun <R> runInTransaction(block: suspend () -> R): R = block()
    }

    private val fixedNow = 1_750_000_000_000L

    private val saveUseCase = SaveCategoryUseCase(
        categoryRepository = categoryRepository,
        logger = logger,
        idGenerator = { "cat-new-id" },
        clock = { fixedNow }
    )

    private val deleteUseCase = DeleteCategoryUseCase(
        categoryRepository = categoryRepository,
        transactionRunner = transactionRunner,
        logger = logger,
        clock = { fixedNow }
    )

    @Test
    fun saveCategory_createsTrimmedCustomCategory() = runTest {
        coEvery { categoryRepository.getCategoryByNameIncludingDeleted("Hobby") } returns null
        val savedSlot = slot<Category>()
        coEvery { categoryRepository.upsertCategory(capture(savedSlot)) } returns Unit

        val result = saveUseCase(
            SaveCategoryRequest(
                name = "  Hobby  ",
                iconName = "tool",
                colorHex = "#0F766E"
            )
        )

        assertTrue(result is AppResult.Success)
        assertEquals("cat-new-id", savedSlot.captured.id)
        assertEquals("Hobby", savedSlot.captured.name)
        assertEquals(false, savedSlot.captured.isDefault)
        assertEquals(fixedNow, savedSlot.captured.createdAt)
        assertNull(savedSlot.captured.deletedAt)
    }

    @Test
    fun saveCategory_rejectsBlankName() = runTest {
        val result = saveUseCase(
            SaveCategoryRequest(
                name = "   ",
                iconName = "tag",
                colorHex = "#4E342E"
            )
        )

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is CategoryError.BlankName)
        coVerify(exactly = 0) { categoryRepository.upsertCategory(any()) }
    }

    @Test
    fun saveCategory_renamesExistingCategory() = runTest {
        val existing = Category(
            id = "cat-1",
            name = "Tools",
            iconName = "tool",
            colorHex = "#4E342E",
            isDefault = true,
            createdAt = 100L,
            updatedAt = 100L
        )
        coEvery { categoryRepository.getCategoryById("cat-1") } returns existing
        coEvery { categoryRepository.getCategoryByNameIncludingDeleted("Hardware") } returns null

        val result = saveUseCase(
            SaveCategoryRequest(
                editingCategoryId = "cat-1",
                name = "Hardware",
                iconName = "build",
                colorHex = "#334155"
            )
        )

        assertTrue(result is AppResult.Success)
        val updated = (result as AppResult.Success).data
        assertEquals("cat-1", updated.id)
        assertEquals("Hardware", updated.name)
        assertEquals(true, updated.isDefault)
        assertEquals(fixedNow, updated.updatedAt)
    }

    @Test
    fun saveCategory_rejectsCaseInsensitiveDuplicateActiveName() = runTest {
        val activeMatch = Category(
            id = "cat-existing",
            name = "Documents",
            createdAt = 100L,
            updatedAt = 100L,
            deletedAt = null
        )
        coEvery { categoryRepository.getCategoryByNameIncludingDeleted("documents") } returns activeMatch

        val result = saveUseCase(
            SaveCategoryRequest(
                name = "documents",
                iconName = "document",
                colorHex = "#4E342E"
            )
        )

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is CategoryError.DuplicateName)
        coVerify(exactly = 0) { categoryRepository.upsertCategory(any()) }
    }

    @Test
    fun saveCategory_restoresSoftDeletedCategoryMatchingName() = runTest {
        val deletedMatch = Category(
            id = "cat-deleted",
            name = "Travel",
            iconName = "tag",
            colorHex = "#64748B",
            isDefault = false,
            createdAt = 100L,
            updatedAt = 200L,
            deletedAt = 300L
        )
        coEvery { categoryRepository.getCategoryByNameIncludingDeleted("travel") } returns deletedMatch
        val savedSlot = slot<Category>()
        coEvery { categoryRepository.upsertCategory(capture(savedSlot)) } returns Unit

        val result = saveUseCase(
            SaveCategoryRequest(
                name = "travel",
                iconName = "bag",
                colorHex = "#1E40AF"
            )
        )

        assertTrue(result is AppResult.Success)
        assertEquals("cat-deleted", savedSlot.captured.id)
        assertEquals("bag", savedSlot.captured.iconName)
        assertEquals("#1E40AF", savedSlot.captured.colorHex)
        assertNull(savedSlot.captured.deletedAt)
        assertEquals(fixedNow, savedSlot.captured.updatedAt)
    }

    @Test
    fun deleteCategory_protectsDefaultCategory() = runTest {
        val defaultCat = Category(
            id = "cat-default",
            name = "Documents",
            isDefault = true,
            createdAt = 100L,
            updatedAt = 100L
        )
        coEvery { categoryRepository.getCategoryById("cat-default") } returns defaultCat

        val result = deleteUseCase("cat-default")

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is CategoryError.DefaultCategoryProtected)
        coVerify(exactly = 0) { categoryRepository.softDeleteCategory(any(), any()) }
        coVerify(exactly = 0) { categoryRepository.clearCategoryFromItems(any(), any()) }
    }

    @Test
    fun deleteCategory_clearsItemsAndSoftDeletesCustomCategory() = runTest {
        val customCat = Category(
            id = "cat-custom",
            name = "Hobby",
            isDefault = false,
            createdAt = 100L,
            updatedAt = 100L
        )
        coEvery { categoryRepository.getCategoryById("cat-custom") } returns customCat
        coEvery { categoryRepository.clearCategoryFromItems("cat-custom", fixedNow) } returns 3

        val result = deleteUseCase("cat-custom")

        assertTrue(result is AppResult.Success)
        assertEquals(3, (result as AppResult.Success).data)
        coVerify(exactly = 1) { categoryRepository.clearCategoryFromItems("cat-custom", fixedNow) }
        coVerify(exactly = 1) { categoryRepository.softDeleteCategory("cat-custom", fixedNow) }
    }

    @Test
    fun deleteCategory_returnsNotFoundWhenMissing() = runTest {
        coEvery { categoryRepository.getCategoryById("missing") } returns null

        val result = deleteUseCase("missing")

        assertTrue(result is AppResult.Error)
        assertTrue((result as AppResult.Error).throwable is CategoryError.CategoryNotFound)
    }
}
