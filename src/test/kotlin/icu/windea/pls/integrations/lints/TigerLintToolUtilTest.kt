package icu.windea.pls.integrations.lints

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.integrations.lints.TigerLintResult.Confidence
import icu.windea.pls.integrations.lints.TigerLintResult.Severity
import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import org.junit.runners.Parameterized

/**
 * @see TigerLintToolUtil
 * @see LintHighlightSeverity
 */
@RunWith(Enclosed::class)
class TigerLintToolUtilTest {
    @RunWith(Parameterized::class)
    class DefaultSeverityMatrixTests(
        private val confidence: Confidence,
        private val severity: Severity,
        private val expected: LintHighlightSeverity,
    ) {
        @Test
        fun getDefaultHighlightSeverity_matchesExpectedMapping() {
            Assert.assertEquals(expected, TigerLintToolUtil.getDefaultHighlightSeverity(confidence, severity))
        }

        companion object {
            @JvmStatic
            @Parameterized.Parameters(name = "{0} x {1} -> {2}")
            fun data(): Collection<Array<Any>> = listOf(
                arrayOf(Confidence.WEAK, Severity.TIPS, LintHighlightSeverity.INFORMATION),
                arrayOf(Confidence.REASONABLE, Severity.TIPS, LintHighlightSeverity.INFORMATION),
                arrayOf(Confidence.STRONG, Severity.TIPS, LintHighlightSeverity.WEAK_WARNING),
                arrayOf(Confidence.WEAK, Severity.UNTIDY, LintHighlightSeverity.WEAK_WARNING),
                arrayOf(Confidence.REASONABLE, Severity.UNTIDY, LintHighlightSeverity.WEAK_WARNING),
                arrayOf(Confidence.STRONG, Severity.UNTIDY, LintHighlightSeverity.WARNING),
                arrayOf(Confidence.WEAK, Severity.WARNING, LintHighlightSeverity.WARNING),
                arrayOf(Confidence.REASONABLE, Severity.WARNING, LintHighlightSeverity.WARNING),
                arrayOf(Confidence.STRONG, Severity.WARNING, LintHighlightSeverity.WARNING),
                arrayOf(Confidence.WEAK, Severity.ERROR, LintHighlightSeverity.ERROR),
                arrayOf(Confidence.REASONABLE, Severity.ERROR, LintHighlightSeverity.ERROR),
                arrayOf(Confidence.STRONG, Severity.ERROR, LintHighlightSeverity.ERROR),
                arrayOf(Confidence.WEAK, Severity.FATAL, LintHighlightSeverity.ERROR),
                arrayOf(Confidence.REASONABLE, Severity.FATAL, LintHighlightSeverity.ERROR),
                arrayOf(Confidence.STRONG, Severity.FATAL, LintHighlightSeverity.ERROR),
            )
        }
    }

    @RunWith(JUnit4::class)
    class PlatformTests : BasePlatformTestCase() {
        private var savedTipsWeak: LintHighlightSeverity? = null

        override fun setUp() {
            super.setUp()
            savedTipsWeak = LintToolSettings.getInstance().tigerHighlight.tipsWeak
        }

        override fun tearDown() {
            try {
                savedTipsWeak?.let { LintToolSettings.getInstance().tigerHighlight.tipsWeak = it }
            } finally {
                super.tearDown()
            }
        }

        @Test
        fun lintHighlightSeverity_listsAndDisplayMetadata() {
            val all = LintHighlightSeverity.getAll()
            val specific = LintHighlightSeverity.getAllSpecific()
            Assert.assertEquals(5, all.size)
            Assert.assertEquals(4, specific.size)
            Assert.assertTrue(LintHighlightSeverity.Merged in all)
            Assert.assertFalse(LintHighlightSeverity.Merged in specific)
            all.forEach { entry ->
                Assert.assertTrue(entry.displayName.isNotBlank())
                Assert.assertNotNull(entry.icon)
            }
        }

        @Test
        fun getHighlightSeverity_readsConfiguredSetting() {
            LintToolSettings.getInstance().tigerHighlight.tipsWeak = LintHighlightSeverity.ERROR
            Assert.assertEquals(LintHighlightSeverity.ERROR, TigerLintToolUtil.getHighlightSeverity(Confidence.WEAK, Severity.TIPS))
        }

        @Test
        fun displayNames_areNotBlankForAllConfidenceAndSeverityValues() {
            for (c in Confidence.entries) {
                Assert.assertTrue(TigerLintToolUtil.getConfidenceDisplayName(c).isNotBlank())
            }
            for (s in Severity.entries) {
                Assert.assertTrue(TigerLintToolUtil.getSeverityDisplayName(s).isNotBlank())
            }
        }
    }
}
