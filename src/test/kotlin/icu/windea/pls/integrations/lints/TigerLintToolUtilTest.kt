package icu.windea.pls.integrations.lints

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.integrations.lints.TigerLintResult.Confidence
import icu.windea.pls.integrations.lints.TigerLintResult.Severity
import icu.windea.pls.test.collectMatrixFailures
import org.junit.Assert
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see TigerLintToolUtil
 * @see LintHighlightSeverity
 */
@RunWith(Enclosed::class)
class TigerLintToolUtilTest {
    @RunWith(JUnit4::class)
    class UnitTests {
        @Test
        fun getDefaultHighlightSeverity_matchesExpectedMapping() {
            val cases = listOf(
                Triple(Confidence.WEAK, Severity.TIPS, LintHighlightSeverity.INFORMATION),
                Triple(Confidence.REASONABLE, Severity.TIPS, LintHighlightSeverity.INFORMATION),
                Triple(Confidence.STRONG, Severity.TIPS, LintHighlightSeverity.WEAK_WARNING),
                Triple(Confidence.WEAK, Severity.UNTIDY, LintHighlightSeverity.WEAK_WARNING),
                Triple(Confidence.REASONABLE, Severity.UNTIDY, LintHighlightSeverity.WEAK_WARNING),
                Triple(Confidence.STRONG, Severity.UNTIDY, LintHighlightSeverity.WARNING),
                Triple(Confidence.WEAK, Severity.WARNING, LintHighlightSeverity.WARNING),
                Triple(Confidence.REASONABLE, Severity.WARNING, LintHighlightSeverity.WARNING),
                Triple(Confidence.STRONG, Severity.WARNING, LintHighlightSeverity.WARNING),
                Triple(Confidence.WEAK, Severity.ERROR, LintHighlightSeverity.ERROR),
                Triple(Confidence.REASONABLE, Severity.ERROR, LintHighlightSeverity.ERROR),
                Triple(Confidence.STRONG, Severity.ERROR, LintHighlightSeverity.ERROR),
                Triple(Confidence.WEAK, Severity.FATAL, LintHighlightSeverity.ERROR),
                Triple(Confidence.REASONABLE, Severity.FATAL, LintHighlightSeverity.ERROR),
                Triple(Confidence.STRONG, Severity.FATAL, LintHighlightSeverity.ERROR),
            )
            collectMatrixFailures("Default highlight severity matrix") {
                for ((confidence, severity, expected) in cases) {
                    runCase("$confidence x $severity -> $expected") {
                        Assert.assertEquals(expected, TigerLintToolUtil.getDefaultHighlightSeverity(confidence, severity))
                    }
                }
            }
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
