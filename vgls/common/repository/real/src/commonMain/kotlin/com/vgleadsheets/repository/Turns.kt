package com.vgleadsheets.repository

import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.withContext

/**
 * Runs the work for one key at a time, in the order it asks, without a lock: which keys are busy,
 * and who waits for each, is state that only [confined] touches, and [confined] runs one coroutine
 * at a time. The work runs in the caller's own coroutine, so cancelling the caller stops it and lets
 * the next caller in. A key is forgotten once nobody holds or waits for it, so the state is only as
 * big as the work under way.
 */
class Turns<K : Any>(
    private val confined: CoroutineDispatcher = Dispatchers.Default.limitedParallelism(1),
) {
    /** Each busy key, with the turns waiting for it in order. */
    private val queues = HashMap<K, ArrayDeque<CompletableDeferred<Unit>>>()

    /** Runs [block] once no other work holds [key], after the work that asked before it. */
    suspend fun <T> take(key: K, block: suspend () -> T): T {
        val turn = CompletableDeferred<Unit>()
        try {
            onConfined { join(key, turn, wait = true) }
            turn.await()
        } catch (e: CancellationException) {
            onConfined { leave(key, turn) }
            throw e
        }
        return holding(key, block)
    }

    /**
     * Runs [block] only if no work holds or waits for [key]; otherwise returns null at once, without
     * running it.
     */
    suspend fun <T : Any> takeIfFree(key: K, block: suspend () -> T): T? {
        val turn = CompletableDeferred<Unit>()
        try {
            onConfined { join(key, turn, wait = false) }
        } catch (e: CancellationException) {
            onConfined { leave(key, turn) }
            throw e
        }
        if (!turn.isCompleted) return null
        return holding(key, block)
    }

    /** How many keys work holds or waits for now. */
    suspend fun busyKeys(): Int = withContext(confined) { queues.size }

    /** How much work waits for [key] now, besides the work that holds it. */
    suspend fun waitingFor(key: K): Int = withContext(confined) { queues[key]?.size ?: 0 }

    @Suppress("TooGenericExceptionCaught") // a failure of the work must survive cancellation of the handover
    private suspend fun <T> holding(key: K, block: suspend () -> T): T {
        val outcome = try {
            Result.success(block())
        } catch (e: Throwable) {
            Result.failure(e)
        }
        try {
            onConfined { handOn(key) }
        } catch (e: Throwable) {
            val failure = outcome.exceptionOrNull()
            val thrown = when {
                failure == null -> e
                e is CancellationException && failure is CancellationException -> e
                e is CancellationException -> failure
                else -> failure.also { it.addSuppressed(e) }
            }
            throw thrown
        }
        return outcome.getOrThrow()
    }

    /**
     * Runs [action] on [confined] to the end even when the caller is cancelled, so a turn is never
     * half taken or half handed on. The caller may still see a [CancellationException] afterwards.
     */
    private suspend fun onConfined(action: () -> Unit) = withContext(NonCancellable + confined) { action() }

    /** Gives [turn] the key if it is free; else queues it when [wait] says so. */
    private fun join(key: K, turn: CompletableDeferred<Unit>, wait: Boolean) {
        val queue = queues[key]
        when {
            queue == null -> {
                queues[key] = ArrayDeque()
                turn.complete(Unit)
            }

            wait -> queue.addLast(turn)
        }
    }

    /** A cancelled caller's [turn] goes: handed on if it had the key, else out of the queue. */
    private fun leave(key: K, turn: CompletableDeferred<Unit>) {
        if (turn.isCompleted) handOn(key) else queues[key]?.remove(turn)
    }

    private fun handOn(key: K) {
        val queue = queues[key] ?: return
        val next = queue.removeFirstOrNull()
        if (next == null) queues.remove(key) else next.complete(Unit)
    }
}
