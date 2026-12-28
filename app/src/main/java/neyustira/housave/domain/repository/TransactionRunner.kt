package neyustira.housave.domain.repository

/**
 * Abstraction for atomic multi-table database writes so pure-Kotlin use cases
 * can stay decoupled from Room.
 */
interface TransactionRunner {
    suspend fun <T> runInTransaction(block: suspend () -> T): T
}
