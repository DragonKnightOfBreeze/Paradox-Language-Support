package icu.windea.pls.lang.analysis

import icu.windea.pls.lang.tools.SpecialPathServiceImpl
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleAssume
import org.junit.Assert
import org.junit.Assume
import org.junit.Test
import org.junit.experimental.runners.Enclosed
import org.junit.runner.RunWith
import org.junit.runners.Parameterized
import kotlin.io.path.isDirectory
import kotlin.io.path.isRegularFile

/**
 * @see ParadoxGameManager
 */
@RunWith(Enclosed::class)
class ParadoxGameManagerTest {
    // region CompareGameVersionTests

    @RunWith(Parameterized::class)
    class CompareGameVersionTests(
        private val version1: String,
        private val version2: String,
        private val expectedSign: Int,
    ) {
        companion object {
            @JvmStatic
            @Parameterized.Parameters(name = "{0} vs {1} -> {2}")
            fun data(): Collection<Array<Any>> = listOf(
                arrayOf("3.3", "3.3", 0),
                arrayOf("3.3", "3.4", -1),
                arrayOf("3.3", "3.2", 1),
                arrayOf("3.3", "3.3.", 0),
                arrayOf("3.3", "3.3.0", -1),
                arrayOf("3.3", "3.3.1", -1),
                arrayOf("3.3.0", "3.3.1", -1),
                arrayOf("3.3.0", "3.3.*", 0),
                arrayOf("3.3", "3.3.*", 0),
                arrayOf("3.3", "3.4.*", -1),
                arrayOf("3.3", "3.2.*", 1),
                arrayOf("3.14", "3.6", 1),
                arrayOf("3.14", "3.6.1", 1),
                arrayOf("3.99.1 beta", "3.99.1 beta", 0),
                arrayOf("3.99.1 beta", "3.99.1  beta", 0),
                arrayOf("3.99.1", "3.99.1 beta", 1),
                arrayOf("3.99.8 beta", "3.99.1 beta", 1),
            )
        }

        @Test
        fun compareGameVersion() {
            val actual = ParadoxGameManager.compareGameVersion(version1, version2)
            when {
                expectedSign == 0 -> Assert.assertEquals(0, actual)
                expectedSign < 0 -> Assert.assertTrue("Expected $version1 < $version2, but was $actual", actual < 0)
                else -> Assert.assertTrue("Expected $version1 > $version2, but was $actual", actual > 0)
            }
        }
    }

    // endregion

    // region PerGameType

    @RunWith(Parameterized::class)
    class PerGameType(private val gameType: ParadoxGameType) {
        companion object {
            @JvmStatic
            @Parameterized.Parameters(name = "{0}")
            fun data() = ParadoxGameType.getAllSpecific()
        }

        @Test
        fun getExecutablePath() {
            ChronicleAssume.includeLocalEnv()
            val service = SpecialPathServiceImpl()

            val rootPath = service.getSteamGamePath(gameType.steamId, gameType.title)
            Assume.assumeTrue("Root path for ${gameType.title}: (not found)", rootPath != null && rootPath.isDirectory())
            rootPath!!

            val executablePath = ParadoxGameManager.getExecutablePath(gameType, rootPath)
            Assert.assertNotNull("Executable path for ${gameType.title}: (unknown)", executablePath)
            Assert.assertTrue(executablePath!!.isRegularFile())
        }

        @Test
        fun getBranchPath() {
            ChronicleAssume.includeLocalEnv()
            val service = SpecialPathServiceImpl()

            val rootPath = service.getSteamGamePath(gameType.steamId, gameType.title)
            Assume.assumeTrue("Root path for ${gameType.title}: (not found)", rootPath != null && rootPath.isDirectory())
            rootPath!!

            val branchPath = ParadoxGameManager.getBranchPath(gameType, rootPath)
            Assume.assumeTrue("Branch path for ${gameType.title}: (not found)", branchPath != null && branchPath.isRegularFile())
            Assert.assertTrue(branchPath!!.isRegularFile())
        }
    }

    // endregion
}
