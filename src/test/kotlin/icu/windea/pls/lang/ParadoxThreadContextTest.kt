package icu.windea.pls.lang

import icu.windea.pls.lang.resolve.CwtConfigContext
import org.junit.After
import org.junit.Assert
import org.junit.Test
import java.lang.reflect.Proxy
import java.util.*
import java.util.concurrent.CountDownLatch
import java.util.concurrent.TimeUnit
import java.util.concurrent.atomic.AtomicReference

/**
 * @see ParadoxThreadContext
 */
class ParadoxThreadContextTest {
    @After
    fun tearDown() {
        ParadoxThreadContext.resolvingConfigContextStack.remove()
        ParadoxThreadContext.incompleteComplexExpression.remove()
    }

    private fun stubConfigContext(label: String): CwtConfigContext {
        return Proxy.newProxyInstance(
            CwtConfigContext::class.java.classLoader,
            arrayOf(CwtConfigContext::class.java),
        ) { _, method, _ ->
            when (method.name) {
                "toString" -> label
                "hashCode" -> System.identityHashCode(label)
                "equals" -> false
                else -> null
            }
        } as CwtConfigContext
    }

    // region Context Stack & Flags

    @Test
    fun resolvingConfigContextStack_pushAndPop_followsLifoViaPeekLast() {
        Assert.assertNull(ParadoxThreadContext.resolvingConfigContext)

        val stack = ArrayDeque<CwtConfigContext>()
        ParadoxThreadContext.resolvingConfigContextStack.set(stack)
        Assert.assertNull(ParadoxThreadContext.resolvingConfigContext)

        val first = stubConfigContext("first")
        val second = stubConfigContext("second")
        stack.addLast(first)
        Assert.assertSame(first, ParadoxThreadContext.resolvingConfigContext)

        stack.addLast(second)
        Assert.assertSame(second, ParadoxThreadContext.resolvingConfigContext)

        Assert.assertSame(second, stack.removeLast())
        Assert.assertSame(first, ParadoxThreadContext.resolvingConfigContext)

        Assert.assertSame(first, stack.removeLast())
        Assert.assertNull(ParadoxThreadContext.resolvingConfigContext)
    }

    @Test
    fun resolvingConfigContextStack_remove_clearsThreadLocal() {
        val stack = ArrayDeque<CwtConfigContext>()
        stack.addLast(stubConfigContext("ctx"))
        ParadoxThreadContext.resolvingConfigContextStack.set(stack)
        Assert.assertNotNull(ParadoxThreadContext.resolvingConfigContext)

        ParadoxThreadContext.resolvingConfigContextStack.remove()
        Assert.assertNull(ParadoxThreadContext.resolvingConfigContextStack.get())
        Assert.assertNull(ParadoxThreadContext.resolvingConfigContext)
    }

    @Test
    fun incompleteComplexExpression_setAndRemove() {
        Assert.assertNull(ParadoxThreadContext.incompleteComplexExpression.get())

        ParadoxThreadContext.incompleteComplexExpression.set(true)
        Assert.assertEquals(true, ParadoxThreadContext.incompleteComplexExpression.get())

        ParadoxThreadContext.incompleteComplexExpression.set(false)
        Assert.assertEquals(false, ParadoxThreadContext.incompleteComplexExpression.get())

        ParadoxThreadContext.incompleteComplexExpression.remove()
        Assert.assertNull(ParadoxThreadContext.incompleteComplexExpression.get())
    }

    // endregion

    // region Thread Isolation

    @Test
    fun threadLocals_areIsolatedAcrossThreads() {
        val mainCtx = stubConfigContext("main")
        val stack = ArrayDeque<CwtConfigContext>()
        stack.addLast(mainCtx)
        ParadoxThreadContext.resolvingConfigContextStack.set(stack)
        ParadoxThreadContext.incompleteComplexExpression.set(true)

        val workerCtxBefore = AtomicReference<CwtConfigContext?>()
        val workerCtxDuring = AtomicReference<CwtConfigContext?>()
        val workerFlagBefore = AtomicReference<Boolean?>()
        val latch = CountDownLatch(1)

        val worker = Thread {
            try {
                workerCtxBefore.set(ParadoxThreadContext.resolvingConfigContext)
                workerFlagBefore.set(ParadoxThreadContext.incompleteComplexExpression.get())

                val workerStack = ArrayDeque<CwtConfigContext>()
                val workerCtx = stubConfigContext("worker")
                workerStack.addLast(workerCtx)
                ParadoxThreadContext.resolvingConfigContextStack.set(workerStack)
                ParadoxThreadContext.incompleteComplexExpression.set(false)
                workerCtxDuring.set(ParadoxThreadContext.resolvingConfigContext)
            } finally {
                ParadoxThreadContext.resolvingConfigContextStack.remove()
                ParadoxThreadContext.incompleteComplexExpression.remove()
                latch.countDown()
            }
        }
        worker.start()
        Assert.assertTrue(latch.await(5, TimeUnit.SECONDS))

        Assert.assertNull(workerCtxBefore.get())
        Assert.assertNull(workerFlagBefore.get())
        Assert.assertEquals("worker", workerCtxDuring.get()?.toString())
        Assert.assertSame(mainCtx, ParadoxThreadContext.resolvingConfigContext)
        Assert.assertEquals(true, ParadoxThreadContext.incompleteComplexExpression.get())
    }

    // endregion
}
