package icu.windea.pls.lang.analysis

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ep.analysis.ParadoxForcedIgnoredFileProvider
import icu.windea.pls.ep.analysis.ParadoxTopLevelIgnoredFileProvider
import icu.windea.pls.lang.tools.SpecialPathService
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.paths.ParadoxPath
import icu.windea.pls.test.ChronicleAssume
import icu.windea.pls.test.collectMatrixFailures
import org.junit.Assert
import org.junit.Assume
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import kotlin.io.path.isDirectory

/**
 * @see ParadoxAnalysisService
 */
@RunWith(Enclosed::class)
class ParadoxAnalysisServiceTest {
    // region UnitTests

    @RunWith(JUnit4::class)
    class UnitTests {
        private val topLevelProvider = ParadoxTopLevelIgnoredFileProvider()
        private val forcedProvider = ParadoxForcedIgnoredFileProvider()

        private fun isIgnoredByPureProviders(path: String, entry: String = ""): Boolean {
            val paradoxPath = ParadoxPath.resolve(path)
            return topLevelProvider.isIgnoredFile(paradoxPath, entry) || forcedProvider.isIgnoredFile(paradoxPath, entry)
        }

        @Test
        fun isIgnoredFile_topLevel_pureProviders() {
            Assert.assertTrue(isIgnoredByPureProviders("readme.txt"))
            Assert.assertTrue(isIgnoredByPureProviders("changelog.txt"))
            Assert.assertTrue(isIgnoredByPureProviders("license.txt"))
            Assert.assertTrue(isIgnoredByPureProviders("credits.txt"))
            Assert.assertTrue(isIgnoredByPureProviders("test.txt"))
            Assert.assertFalse(isIgnoredByPureProviders("common/test.txt"))
            Assert.assertFalse(isIgnoredByPureProviders("test.yml"))
            Assert.assertFalse(isIgnoredByPureProviders("common/test.yml"))
            Assert.assertFalse(isIgnoredByPureProviders("localisation/test.yml"))
            Assert.assertFalse(isIgnoredByPureProviders("descriptor.mod"))
            Assert.assertFalse(isIgnoredByPureProviders("common/descriptor.mod"))
        }

        @Test
        fun isIgnoredFile_forced_pureProviders() {
            Assert.assertTrue(isIgnoredByPureProviders("common/readme.txt"))
            Assert.assertTrue(isIgnoredByPureProviders("common/changelog.txt"))
            Assert.assertTrue(isIgnoredByPureProviders("common/license.txt"))
            Assert.assertTrue(isIgnoredByPureProviders("common/credits.txt"))
            Assert.assertTrue(isIgnoredByPureProviders("common/99_README_CONCEPTS.txt"))
            Assert.assertTrue(isIgnoredByPureProviders("common/99_README_GRAMMAR.txt"))
            Assert.assertTrue(isIgnoredByPureProviders("common/99_README_SAVED_LEADERS.txt"))
            Assert.assertTrue(isIgnoredByPureProviders("common/readme_1.txt"))
            Assert.assertTrue(isIgnoredByPureProviders("common/README_2.txt"))
            Assert.assertFalse(isIgnoredByPureProviders("common/HI_README.txt"))
            Assert.assertFalse(isIgnoredByPureProviders("common/99_advanced_documentation.txt"))
        }
    }

    // endregion

    // region PlatformTests

    @RunWith(JUnit4::class)
    class PlatformTests : BasePlatformTestCase() {
        @Test
        fun isIgnoredFile_topLevel() {
            Assert.assertTrue(checkIgnoredFile("readme.txt"))
            Assert.assertTrue(checkIgnoredFile("changelog.txt"))
            Assert.assertTrue(checkIgnoredFile("license.txt"))
            Assert.assertTrue(checkIgnoredFile("credits.txt"))
            Assert.assertTrue(checkIgnoredFile("test.txt"))
            Assert.assertFalse(checkIgnoredFile("common/test.txt"))
            Assert.assertFalse(checkIgnoredFile("test.yml"))
            Assert.assertFalse(checkIgnoredFile("common/test.yml"))
            Assert.assertFalse(checkIgnoredFile("localisation/test.yml"))
            Assert.assertFalse(checkIgnoredFile("descriptor.mod"))
            Assert.assertFalse(checkIgnoredFile("common/descriptor.mod"))
        }

        @Test
        fun isIgnoredFile_forced() {
            Assert.assertTrue(checkIgnoredFile("common/readme.txt"))
            Assert.assertTrue(checkIgnoredFile("common/changelog.txt"))
            Assert.assertTrue(checkIgnoredFile("common/license.txt"))
            Assert.assertTrue(checkIgnoredFile("common/credits.txt"))
            Assert.assertTrue(checkIgnoredFile("common/99_README_CONCEPTS.txt"))
            Assert.assertTrue(checkIgnoredFile("common/99_README_GRAMMAR.txt"))
            Assert.assertTrue(checkIgnoredFile("common/99_README_SAVED_LEADERS.txt"))
            Assert.assertTrue(checkIgnoredFile("common/readme_1.txt"))
            Assert.assertTrue(checkIgnoredFile("common/README_2.txt"))
            Assert.assertFalse(checkIgnoredFile("common/HI_README.txt"))
            Assert.assertFalse(checkIgnoredFile("common/99_advanced_documentation.txt"))
        }

        @Test
        fun getRootMetadata_localEnv() {
            ChronicleAssume.includeLocalEnv()
            val service = SpecialPathService.getInstance()
            var checked = 0

            collectMatrixFailures("getRootMetadata localEnv matrix") {
                for (gameType in ParadoxGameType.getAllSpecific()) {
                    val rootPath = service.getSteamGamePath(gameType.steamId, gameType.title)?.takeIf { it.isDirectory() } ?: continue
                    checked++
                    runCase(gameType.id) {
                        val rootMetadata = ParadoxAnalysisService.getRootMetadata(rootPath)
                        Assert.assertNotNull("Root metadata for ${gameType.title} [${gameType.id}] at $rootPath: (unknown)", rootMetadata)
                        Assert.assertEquals(gameType.title, rootMetadata!!.name)
                        Assert.assertEquals(rootPath, rootMetadata.rootPath)
                    }
                }
            }
            Assume.assumeTrue("No installed Paradox game found in local environment", checked > 0)
        }

        private fun checkIgnoredFile(path: String, entry: String = ""): Boolean {
            return ParadoxAnalysisService.isIgnoredFile(ParadoxPath.resolve(path), entry)
        }
    }

    // endregion
}
