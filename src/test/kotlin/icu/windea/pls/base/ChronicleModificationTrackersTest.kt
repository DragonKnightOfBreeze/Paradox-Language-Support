package icu.windea.pls.base

import icu.windea.pls.core.util.PatternsBasedModificationTracker
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ChronicleModificationTrackers
 */
@RunWith(JUnit4::class)
class ChronicleModificationTrackersTest {
    @Test
    fun scriptFileFromFilePathPatterns_emptyReturnsNeverChanged() {
        val tracker = ChronicleModificationTrackers.scriptFileFromFilePathPatterns(emptyList())
        Assert.assertSame(PatternsBasedModificationTracker.NEVER_CHANGED, tracker)
    }

    @Test
    fun scriptFileFromFilePathPatterns_cachesAndNormalizesPatternOrder() {
        val tracker1 = ChronicleModificationTrackers.scriptFileFromFilePathPatterns(listOf("b/*.txt", "a/*.txt"))
        val tracker2 = ChronicleModificationTrackers.scriptFileFromFilePathPatterns("a/*.txt", "b/*.txt")
        Assert.assertSame(tracker1, tracker2)
        Assert.assertNotSame(PatternsBasedModificationTracker.NEVER_CHANGED, tracker1)
        Assert.assertEquals(setOf("a/*.txt", "b/*.txt"), tracker1.patterns)
    }

    @Test
    fun scriptFileFromConfigs_emptyReturnsNeverChanged() {
        val tracker = ChronicleModificationTrackers.scriptFileFromConfigs(emptyList())
        Assert.assertSame(PatternsBasedModificationTracker.NEVER_CHANGED, tracker)
    }

    @Test
    fun builtInTrackers_haveExpectedPatterns() {
        Assert.assertEquals(
            setOf("common/scripted_variables/**/*.txt"),
            ChronicleModificationTrackers.ScriptedVariables.patterns
        )
        Assert.assertEquals(
            setOf("common/inline_scripts/**/*.txt"),
            ChronicleModificationTrackers.InlineScripts.patterns
        )
    }
}
