package icu.windea.pls.test

import org.junit.Assert
import org.junit.Assume
import org.junit.AssumptionViolatedException
import org.junit.Test
import kotlin.coroutines.cancellation.CancellationException

/**
 * @see MatrixFailureCollector
 */
class MatrixFailureCollectorTest {
    @Test
    fun verify_passesWhenAllCasesSucceed() {
        val executed = mutableListOf<String>()
        collectMatrixFailures("All green") {
            runCase("a") { executed += "a" }
            runCase("b") { executed += "b" }
        }
        Assert.assertEquals(listOf("a", "b"), executed)
    }

    @Test
    fun verify_collectsAllFailuresWithoutShortCircuiting() {
        val executed = mutableListOf<String>()
        val error = Assert.assertThrows(AssertionError::class.java) {
            collectMatrixFailures("Sample matrix") {
                runCase("cell_1") {
                    executed += "cell_1"
                    Assert.fail("first mismatch")
                }
                runCase("cell_2") {
                    executed += "cell_2"
                }
                runCase("cell_3") {
                    executed += "cell_3"
                    error("boom")
                }
            }
        }

        Assert.assertEquals(listOf("cell_1", "cell_2", "cell_3"), executed)
        val message = error.message.orEmpty()
        Assert.assertTrue(message.contains("Sample matrix (2 case(s) failed)"))
        Assert.assertTrue(message.contains("[cell_1]"))
        Assert.assertTrue(message.contains("[cell_3]"))
        Assert.assertEquals(2, error.suppressed.size)
    }

    @Test
    fun runCase_rethrowsAssumptionAndCancellation() {
        Assert.assertThrows(AssumptionViolatedException::class.java) {
            collectMatrixFailures {
                runCase("skip") { Assume.assumeTrue("skip", false) }
            }
        }
        Assert.assertThrows(CancellationException::class.java) {
            collectMatrixFailures {
                runCase("cancel") { throw CancellationException("cancelled") }
            }
        }
    }

    @Test
    fun collectMatrixFailures_rethrowsEscapingThrowableWhenNoFailuresRecorded() {
        val error = Assert.assertThrows(IllegalStateException::class.java) {
            collectMatrixFailures {
                throw IllegalStateException("escaped-outside-runCase")
            }
        }
        Assert.assertEquals("escaped-outside-runCase", error.message)
    }

    @Test
    fun collectMatrixFailures_stillVerifiesAndSuppressesEscapingThrowable() {
        val error = Assert.assertThrows(AssertionError::class.java) {
            collectMatrixFailures("Mixed matrix") {
                runCase("cell_recorded") { Assert.fail("recorded-failure") }
                throw IllegalStateException("escaped-outside-runCase")
            }
        }
        val message = error.message.orEmpty()
        Assert.assertTrue(message.contains("Mixed matrix (1 case(s) failed)"))
        Assert.assertTrue(message.contains("[cell_recorded]"))
        Assert.assertEquals(2, error.suppressed.size)
        Assert.assertTrue(error.suppressed.any { it.message == "escaped-outside-runCase" })
    }
}
