package icu.windea.pls.core

import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.util.Ref
import com.intellij.openapi.util.TextRange
import icu.windea.pls.core.util.Tuple2
import icu.windea.pls.core.util.tupleOf
import icu.windea.pls.test.collectMatrixFailures
import org.junit.Assert
import org.junit.Test

class PlatformExtensionsTest {
    @Test
    fun findKeywordsWithTextRanges_test() {
        data class Case(
            val name: String,
            val input: String,
            val keywords: List<String>,
            val expected: List<Tuple2<String, TextRange>>,
        )

        val cases = listOf(
            Case("single keyword", "foo.bar.suffix", listOf("foo"), listOf(tupleOf("foo", TextRange.create(0, 3)))),
            Case(
                "multiple non-overlapping",
                "foo.bar.suffix",
                listOf("foo", "bar"),
                listOf(tupleOf("foo", TextRange.create(0, 3)), tupleOf("bar", TextRange.create(4, 7))),
            ),
            Case(
                "prefers longer overlapping keyword",
                "foo.bar.barbar",
                listOf("foo", "barbar", "bar"),
                listOf(
                    tupleOf("foo", TextRange.create(0, 3)),
                    tupleOf("bar", TextRange.create(4, 7)),
                    tupleOf("barbar", TextRange.create(8, 14)),
                ),
            ),
            Case(
                "repeated greedy non-overlapping",
                "foofoo",
                listOf("foo"),
                listOf(tupleOf("foo", TextRange.create(0, 3)), tupleOf("foo", TextRange.create(3, 6))),
            ),
            Case(
                "overlapping repeated prefers longer",
                "aaaa",
                listOf("a", "aa"),
                listOf(tupleOf("aa", TextRange.create(0, 2)), tupleOf("aa", TextRange.create(2, 4))),
            ),
            Case("empty keywords returns empty", "sample", emptyList(), emptyList()),
        )

        collectMatrixFailures("findKeywordsWithTextRanges matrix") {
            for (case in cases) {
                runCase(case.name) {
                    Assert.assertEquals(case.name, case.expected, case.input.findKeywordsWithTextRanges(case.keywords))
                }
            }
        }
    }

    @Test
    fun mergeTextRanges_test() {
        val cases = listOf(
            Triple("empty input", emptyList<TextRange>(), emptyList<TextRange>()),
            Triple("single range", listOf(TextRange.create(1, 2)), listOf(TextRange.create(1, 2))),
            Triple("overlapping", listOf(TextRange.create(0, 3), TextRange.create(2, 5)), listOf(TextRange.create(0, 5))),
            Triple("adjacent", listOf(TextRange.create(0, 3), TextRange.create(3, 5)), listOf(TextRange.create(0, 5))),
            Triple("nested", listOf(TextRange.create(0, 10), TextRange.create(2, 5)), listOf(TextRange.create(0, 10))),
            Triple(
                "disjoint",
                listOf(TextRange.create(0, 3), TextRange.create(5, 7)),
                listOf(TextRange.create(0, 3), TextRange.create(5, 7)),
            ),
            Triple(
                "unsorted merged into one",
                listOf(TextRange.create(5, 7), TextRange.create(1, 3), TextRange.create(2, 6)),
                listOf(TextRange.create(1, 7)),
            ),
            Triple("duplicate", listOf(TextRange.create(1, 3), TextRange.create(1, 3)), listOf(TextRange.create(1, 3))),
            Triple("zero-length adjacent", listOf(TextRange.create(3, 3), TextRange.create(3, 5)), listOf(TextRange.create(3, 5))),
            Triple(
                "chained adjacent",
                listOf(TextRange.create(0, 1), TextRange.create(1, 2), TextRange.create(2, 3)),
                listOf(TextRange.create(0, 3)),
            ),
        )

        collectMatrixFailures("mergeTextRanges matrix") {
            for ((name, input, expected) in cases) {
                runCase(name) {
                    Assert.assertEquals(name, expected, input.mergeTextRanges())
                }
            }
        }
    }

    @Test
    fun mergeValue_test() {
        val ref = Ref.create<String?>(null)
        Assert.assertTrue(ref.mergeValue(null) { a, b -> a + b })
        Assert.assertNull(ref.get())
        Assert.assertTrue(ref.mergeValue("a") { a, b -> a + b })
        Assert.assertEquals("a", ref.get())
        Assert.assertTrue(ref.mergeValue("b") { a, b -> a + b })
        Assert.assertEquals("ab", ref.get())
        Assert.assertFalse(ref.mergeValue("c") { _, _ -> null })
        Assert.assertNull(ref.get())
    }

    @Test
    fun cancellable_returnsValueAndRethrowsRuntimeAndPce() {
        Assert.assertEquals(1, cancellable { 1 })
        Assert.assertThrows(RuntimeException::class.java) { cancellable<Int> { throw RuntimeException("boom") } }
        Assert.assertThrows(ProcessCanceledException::class.java) { cancellable<Int> { throw ProcessCanceledException() } }
        Assert.assertThrows(ProcessCanceledException::class.java) {
            cancellable<Int> { throw RuntimeException(ProcessCanceledException()) }
        }
    }

    @Test
    fun runCatchingCancellable_catchesRuntimeAndRethrowsPce() {
        Assert.assertEquals("ok", runCatchingCancellable { "ok" }.getOrThrow())
        Assert.assertTrue(runCatchingCancellable<String> { throw RuntimeException("boom") }.isFailure)
        Assert.assertThrows(ProcessCanceledException::class.java) {
            runCatchingCancellable<String> { throw ProcessCanceledException() }
        }
    }

    @Test
    fun segmentContains_test() {
        val range = TextRange.create(0, 5)
        Assert.assertTrue(range.contains(TextRange.create(1, 3)))
        Assert.assertTrue(range.contains(TextRange.create(0, 5)))
        Assert.assertFalse(range.contains(TextRange.create(0, 6)))
        Assert.assertFalse(range.contains(TextRange.create(3, 6)))
    }
}
