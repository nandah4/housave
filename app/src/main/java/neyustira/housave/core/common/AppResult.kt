package neyustira.housave.core.common

import kotlinx.coroutines.CancellationException

/**
 * Represents the outcome of an operation that can fail (database transactions,
 * file compression, backup archives, or camera/QR parsing).
 */
sealed interface AppResult<out T> {
    data class Success<out T>(val data: T) : AppResult<T>
    data class Error(
        val throwable: Throwable,
        val message: String? = throwable.message
    ) : AppResult<Nothing>
}

inline fun <T, R> AppResult<T>.map(transform: (T) -> R): AppResult<R> = when (this) {
    is AppResult.Success -> AppResult.Success(transform(data))
    is AppResult.Error -> this
}

fun <T> AppResult<T>.getOrNull(): T? = when (this) {
    is AppResult.Success -> data
    is AppResult.Error -> null
}

/**
 * Executes [block] and wraps non-cancellation failures into [AppResult.Error].
 * [CancellationException] is always rethrown so coroutine structured concurrency
 * is never silently swallowed.
 */
inline fun <T> runCatchingCancellable(block: () -> T): AppResult<T> {
    return try {
        AppResult.Success(block())
    } catch (cancellation: CancellationException) {
        throw cancellation
    } catch (throwable: Throwable) {
        AppResult.Error(throwable)
    }
}
