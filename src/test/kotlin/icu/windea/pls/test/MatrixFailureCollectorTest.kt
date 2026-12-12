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
}
