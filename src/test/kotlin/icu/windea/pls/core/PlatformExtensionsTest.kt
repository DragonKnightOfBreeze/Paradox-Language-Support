package icu.windea.pls.core

import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.util.Ref
import com.intellij.openapi.util.TextRange
import icu.windea.pls.core.util.Tuple2
import icu.windea.pls.core.util.tupleOf
import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.junit.runners.Parameterized

@RunWith(Enclosed::class)
class PlatformExtensionsTest {
    @RunWith(Parameterized::class)
    class FindKeywordsWithTextRangesTests(
        private val name: String,
        private val input: String,
        private val keywords: List<String>,
        private val expected: List<Tuple2<String, TextRange>>,
    ) {
        @Test
        fun test() {
            Assert.assertEquals(name, expected, input.findKeywordsWithTextRanges(keywords))
        }

        companion object {
            @JvmStatic
            @Parameterized.Parameters(name = "{0}")
            fun data(): Collection<Array<Any>> = listOf(
                arrayOf("single keyword", "foo.bar.suffix", listOf("foo"), listOf(tupleOf("foo", TextRange.create(0, 3)))),
                arrayOf(
                    "multiple non-overlapping",
                    "foo.bar.suffix",
                    listOf("foo", "bar"),
                    listOf(tupleOf("foo", TextRange.create(0, 3)), tupleOf("bar", TextRange.create(4, 7))),
                ),
                arrayOf(
                    "prefers longer overlapping keyword",
                    "foo.bar.barbar",
                    listOf("foo", "barbar", "bar"),
                    listOf(
                        tupleOf("foo", TextRange.create(0, 3)),
                        tupleOf("bar", TextRange.create(4, 7)),
                        tupleOf("barbar", TextRange.create(8, 14)),
                    ),
                ),
                arrayOf(
                    "repeated greedy non-overlapping",
                    "foofoo",
                    listOf("foo"),
                    listOf(tupleOf("foo", TextRange.create(0, 3)), tupleOf("foo", TextRange.create(3, 6))),
                ),
                arrayOf(
                    "overlapping repeated prefers longer",
                    "aaaa",
                    listOf("a", "aa"),
                    listOf(tupleOf("aa", TextRange.create(0, 2)), tupleOf("aa", TextRange.create(2, 4))),
                ),
                arrayOf("empty keywords returns empty", "sample", emptyList<String>(), emptyList<Tuple2<String, TextRange>>()),
            )
        }
    }

    @RunWith(Parameterized::class)
    class MergeTextRangesTests(
        private val name: String,
        private val input: List<TextRange>,
        private val expected: List<TextRange>,
    ) {
        @Test
        fun test() {
            Assert.assertEquals(name, expected, input.mergeTextRanges())
        }

        companion object {
            @JvmStatic
            @Parameterized.Parameters(name = "{0}")
            fun data(): Collection<Array<Any>> = listOf(
                arrayOf("empty input", emptyList<TextRange>(), emptyList<TextRange>()),
                arrayOf("single range", listOf(TextRange.create(1, 2)), listOf(TextRange.create(1, 2))),
                arrayOf("overlapping", listOf(TextRange.create(0, 3), TextRange.create(2, 5)), listOf(TextRange.create(0, 5))),
                arrayOf("adjacent", listOf(TextRange.create(0, 3), TextRange.create(3, 5)), listOf(TextRange.create(0, 5))),
                arrayOf("nested", listOf(TextRange.create(0, 10), TextRange.create(2, 5)), listOf(TextRange.create(0, 10))),
                arrayOf(
                    "disjoint",
                    listOf(TextRange.create(0, 3), TextRange.create(5, 7)),
                    listOf(TextRange.create(0, 3), TextRange.create(5, 7)),
                ),
                arrayOf(
                    "unsorted merged into one",
                    listOf(TextRange.create(5, 7), TextRange.create(1, 3), TextRange.create(2, 6)),
                    listOf(TextRange.create(1, 7)),
                ),
                arrayOf("duplicate", listOf(TextRange.create(1, 3), TextRange.create(1, 3)), listOf(TextRange.create(1, 3))),
                arrayOf("zero-length adjacent", listOf(TextRange.create(3, 3), TextRange.create(3, 5)), listOf(TextRange.create(3, 5))),
                arrayOf(
                    "chained adjacent",
                    listOf(TextRange.create(0, 1), TextRange.create(1, 2), TextRange.create(2, 3)),
                    listOf(TextRange.create(0, 3)),
                ),
            )
        }
    }

    @RunWith(JUnit4::class)
    class UnitTests {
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
}
