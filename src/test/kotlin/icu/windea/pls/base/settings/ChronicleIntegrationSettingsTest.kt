package icu.windea.pls.base.settings

import icu.windea.pls.integrations.lints.LintHighlightSeverity
import icu.windea.pls.integrations.lints.TigerLintResult.Confidence
import icu.windea.pls.integrations.lints.TigerLintResult.Severity
import icu.windea.pls.integrations.lints.TigerLintToolUtil
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ChronicleIntegrationSettings
 * @see ChronicleIntegrationSettings.TigerHighlightState
 */
@RunWith(JUnit4::class)
class ChronicleIntegrationSettingsTest {
    @Test
    fun tigerHighlightState_defaultsMatchUtilityMappingMatrix() {
        val state = ChronicleIntegrationSettings.TigerHighlightState()
        val matrix = listOf(
            Triple(Confidence.WEAK, Severity.TIPS, state.tipsWeak),
            Triple(Confidence.REASONABLE, Severity.TIPS, state.tipsReasonable),
            Triple(Confidence.STRONG, Severity.TIPS, state.tipsStrong),
            Triple(Confidence.WEAK, Severity.UNTIDY, state.untidyWeak),
            Triple(Confidence.REASONABLE, Severity.UNTIDY, state.untidyReasonable),
            Triple(Confidence.STRONG, Severity.UNTIDY, state.untidyStrong),
            Triple(Confidence.WEAK, Severity.WARNING, state.warningWeak),
            Triple(Confidence.REASONABLE, Severity.WARNING, state.warningReasonable),
            Triple(Confidence.STRONG, Severity.WARNING, state.warningStrong),
            Triple(Confidence.WEAK, Severity.ERROR, state.errorWeak),
            Triple(Confidence.REASONABLE, Severity.ERROR, state.errorReasonable),
            Triple(Confidence.STRONG, Severity.ERROR, state.errorStrong),
            Triple(Confidence.WEAK, Severity.FATAL, state.fatalWeak),
            Triple(Confidence.REASONABLE, Severity.FATAL, state.fatalReasonable),
            Triple(Confidence.STRONG, Severity.FATAL, state.fatalStrong),
        )

        for ((confidence, severity, actual) in matrix) {
            Assert.assertEquals(
                "Mismatch for ($confidence, $severity)",
                TigerLintToolUtil.getDefaultHighlightSeverity(confidence, severity),
                actual,
            )
        }
        Assert.assertEquals(LintHighlightSeverity.INFORMATION, state.tipsWeak)
        Assert.assertEquals(LintHighlightSeverity.WEAK_WARNING, state.tipsStrong)
        Assert.assertEquals(LintHighlightSeverity.WEAK_WARNING, state.untidyReasonable)
        Assert.assertEquals(LintHighlightSeverity.WARNING, state.untidyStrong)
    }
}
