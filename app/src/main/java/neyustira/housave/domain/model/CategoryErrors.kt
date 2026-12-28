package neyustira.housave.domain.model

sealed class CategoryError(message: String) : Exception(message) {
    data object BlankName : CategoryError("Category name cannot be empty.")
    data object DuplicateName : CategoryError("A category with this name already exists.")
    data object DefaultCategoryProtected : CategoryError("Default categories cannot be deleted.")
    data object CategoryNotFound : CategoryError("This category no longer exists.")
}
