package neyustira.housave.core.common

import kotlinx.coroutines.CoroutineDispatcher

/**
 * Abstraction over coroutine dispatchers so repositories and use cases remain
 * deterministic and easy to swap with test dispatchers in unit tests.
 */
interface DispatcherProvider {
    val io: CoroutineDispatcher
    val default: CoroutineDispatcher
    val main: CoroutineDispatcher
    val mainImmediate: CoroutineDispatcher
}
