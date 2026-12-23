package com.vgleadsheets.repository

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.CoroutineDispatcher
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.async
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import java.io.IOException
import java.util.Collections
import java.util.concurrent.atomic.AtomicInteger
import kotlin.coroutines.CoroutineContext
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFailsWith
import kotlin.test.assertNull
import kotlin.test.assertSame

/** One key's work at a time, in order, with nothing kept for keys nobody is working on. */
class TurnsTest {
    private val turns = Turns<String>()

    @Test
    fun workForOneKeyRunsOneAtATimeInTheOrderItAsked() = runBlocking {
        val order = Collections.synchronizedList(mutableListOf<String>())
        val gate = CompletableDeferred<Unit>()
        val first = launch(Dispatchers.Default) {
            turns.take(KEY) {
                order += "first in"
                gate.await()
                order += "first out"
            }
        }
        awaitBusy(1)
        val second = launch(Dispatchers.Default) { turns.take(KEY) { order += "second" } }
        awaitWaiting(1)
        val third = launch(Dispatchers.Default) { turns.take(KEY) { order += "third" } }
        awaitWaiting(2)
        assertEquals(listOf("first in"), order.toList())

        gate.complete(Unit)
        withTimeout(AWAIT_MS) { listOf(first, second, third).forEach { it.join() } }

        assertEquals(listOf("first in", "first out", "second", "third"), order.toList())
    }

    @Test
    fun workForOtherKeysDoesNotWait() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val holder = launch(Dispatchers.Default) { turns.take(KEY) { gate.await() } }
        awaitBusy(1)

        assertEquals("other", withTimeout(AWAIT_MS) { turns.take(OTHER) { "other" } })

        gate.complete(Unit)
        holder.join()
    }

    @Test
    fun takingIfFreeSkipsABusyKeyAtOnce() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val holder = launch(Dispatchers.Default) { turns.take(KEY) { gate.await() } }
        awaitBusy(1)

        assertNull(withTimeout(AWAIT_MS) { turns.takeIfFree(KEY) { "ran" } })

        gate.complete(Unit)
        holder.join()
        assertEquals("ran", turns.takeIfFree(KEY) { "ran" })
    }

    @Test
    fun aCancelledWaiterLetsTheNextOneIn() = runBlocking {
        val gate = CompletableDeferred<Unit>()
        val holder = launch(Dispatchers.Default) { turns.take(KEY) { gate.await() } }
        awaitBusy(1)
        val cancelled = launch(Dispatchers.Default) { turns.take(KEY) { error("cancelled before its turn") } }
        awaitWaiting(1)
        val next = async(Dispatchers.Default) { turns.take(KEY) { "next" } }
        awaitWaiting(2)

        cancelled.cancelAndJoin()
        assertEquals(1, turns.waitingFor(KEY), "the cancelled waiter left the queue")
        gate.complete(Unit)

        assertEquals("next", withTimeout(AWAIT_MS) { next.await() })
        holder.join()
        assertEquals(0, turns.busyKeys())
    }

    @Test
    fun cancellingTheHolderHandsTheKeyOn() = runBlocking {
        val holder = launch(Dispatchers.Default) { turns.take(KEY) { CompletableDeferred<Unit>().await() } }
        awaitBusy(1)
        val next = async(Dispatchers.Default) { turns.take(KEY) { "next" } }
        awaitWaiting(1)

        holder.cancelAndJoin()

        assertEquals("next", withTimeout(AWAIT_MS) { next.await() })
    }

    @Test
    fun aHandoverFailureIsAttachedToTheWorksFailure() = runBlocking {
        val workFailure = IOException("The work failed.")
        val handoverFailure = IllegalStateException("The handover failed.")
        val inner = Dispatchers.Default.limitedParallelism(1)
        val dispatches = AtomicInteger()
        val confined = object : CoroutineDispatcher() {
            override fun dispatch(context: CoroutineContext, block: Runnable) {
                if (dispatches.incrementAndGet() == 2) throw handoverFailure
                inner.dispatch(context, block)
            }
        }
        val failing = Turns<String>(confined)

        val thrown = assertFailsWith<IOException> { failing.take(KEY) { throw workFailure } }

        assertSame(workFailure, thrown)
        assertEquals(listOf(handoverFailure), thrown.suppressed.toList())
    }

    @Test
    fun keysAreForgottenOnceNobodyWorksOnThem() = runBlocking {
        repeat(MANY) { index ->
            turns.take("sheet $index") { }
            turns.takeIfFree("other $index") { }
        }
        assertFailsWith<IllegalStateException> { turns.take(KEY) { error("failed work") } }

        assertEquals(0, turns.busyKeys())
    }

    private suspend fun awaitWaiting(count: Int) = withTimeout(AWAIT_MS) {
        while (turns.waitingFor(KEY) < count) delay(POLL_MS)
    }

    private suspend fun awaitBusy(count: Int) = withTimeout(AWAIT_MS) {
        while (turns.busyKeys() < count) delay(POLL_MS)
    }

    private companion object {
        const val KEY = "Game - Tune/C"
        const val OTHER = "Game - Other/C"
        const val MANY = 500
        const val AWAIT_MS = 5_000L
        const val POLL_MS = 5L
    }
}
