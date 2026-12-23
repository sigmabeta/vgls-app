package com.vgleadsheets.jvm.di

import kotlinx.coroutines.CompletableDeferred
import kotlinx.coroutines.Deferred
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.TimeoutCancellationException
import kotlinx.coroutines.async
import kotlinx.coroutines.awaitCancellation
import kotlinx.coroutines.cancelAndJoin
import kotlinx.coroutines.runBlocking
import kotlinx.coroutines.withTimeout
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.rules.TemporaryFolder

/** What the retention rig does with the test's own coroutines when the test ends. */
class RetentionRigTest {
    @get:Rule
    val temp = TemporaryFolder()

    @Test
    fun aTimedOutTestEndsItsOwnJobsBeforeTheRigClosesTheDatabases() = runBlocking {
        lateinit var job: Deferred<Unit>
        var jobEnded = false
        val failure = runCatching {
            RetentionRig(temp.root).use { rig ->
                val started = CompletableDeferred<Unit>()
                job = async(Dispatchers.IO) {
                    try {
                        started.complete(Unit)
                        awaitCancellation()
                    } finally {
                        jobEnded = true
                    }
                }
                started.await()
                withTimeout(50) { job.join() }
            }
        }.exceptionOrNull()
        val stillActiveWhenClosed = job.isActive
        val endedWhenClosed = jobEnded
        job.cancelAndJoin()

        assertTrue("expected the test's timeout, got $failure", failure is TimeoutCancellationException)
        assertFalse("the test's job still ran while the rig closed", stillActiveWhenClosed)
        assertTrue("the test's job was not ended before the rig closed", endedWhenClosed)
    }
}
