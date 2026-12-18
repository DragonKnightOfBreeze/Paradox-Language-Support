package icu.windea.pls.base.analysis

import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ChronicleAnalysisManager
 */
@RunWith(JUnit4::class)
class ChronicleAnalysisManagerTest {
    @Test
    fun isExcludedRootFilePath_handlesEmptyRootAndValidPaths() {
        Assert.assertTrue(ChronicleAnalysisManager.isExcludedRootFilePath(""))
        Assert.assertTrue(ChronicleAnalysisManager.isExcludedRootFilePath("/"))
        Assert.assertFalse(ChronicleAnalysisManager.isExcludedRootFilePath("/mods/test"))
        Assert.assertFalse(ChronicleAnalysisManager.isExcludedRootFilePath("C:/games/stellaris"))
        Assert.assertFalse(ChronicleAnalysisManager.isExcludedRootFilePath("common"))
    }
}
