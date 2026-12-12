package icu.windea.pls.lang.vfs

import com.intellij.testFramework.LightVirtualFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.ThreeState
import icu.windea.pls.model.ParadoxFileGroup
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.constraints.ParadoxGameTypeConstraint
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.collectMatrixFailures
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxUtf8BomOptionProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxUtf8BomOptionProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val provider = ParadoxUtf8BomOptionProvider()

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/vfs")
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun getBOMDecisionForNewUtf8File_withoutFileInfo_returnsUnsure() {
        val file = LightVirtualFile("plain.txt", "")
        assertEquals(ThreeState.UNSURE, provider.getBOMDecisionForNewUtf8File(file))
    }

    @Test
    fun getBOMDecisionForNewUtf8File_threeStateMapping_matrix() {
        val jominiGames = ParadoxGameTypeConstraint.JominiBased.list()
        val otherGames = ParadoxGameType.getAllSpecific().filter { it != ParadoxGameType.Stellaris && it !in jominiGames }

        collectMatrixFailures("ParadoxUtf8BomOptionProvider.getBOMDecisionForNewUtf8File matrix") {
            // Script - Stellaris
            val stellarisCases = listOf(
                Triple("common/name_lists/humans.txt", "4.5", ThreeState.YES),
                Triple("common/name_lists/humans.txt", "4.6", ThreeState.NO),
                Triple("common/name_lists/humans.txt", null, ThreeState.NO),
                Triple("common/traits/00_traits.txt", "4.5", ThreeState.NO),
                Triple("common/traits/00_traits.txt", "4.6", ThreeState.NO),
            )
            for ((path, version, expected) in stellarisCases) {
                runCase("script:stellaris:$path@version=$version") {
                    val file = LightVirtualFile("test.txt", "")
                    file.injectFileInfo(createRootInfo(ParadoxGameType.Stellaris, version), path, group = ParadoxFileGroup.Script)
                    assertEquals(expected, provider.getBOMDecisionForNewUtf8File(file))
                }
            }

            // Script - Jomini & Other
            for (gameType in jominiGames + otherGames) {
                runCase("script:${gameType.id}") {
                    val file = LightVirtualFile("test.txt", "")
                    file.injectFileInfo(gameType, "common/traits/00_traits.txt", group = ParadoxFileGroup.Script)
                    assertEquals(ThreeState.UNSURE, provider.getBOMDecisionForNewUtf8File(file))
                }
            }

            // Localisation, Csv, Other across all specific game types
            for (gameType in ParadoxGameType.getAllSpecific()) {
                runCase("localisation:${gameType.id}") {
                    val file = LightVirtualFile("test_l_english.yml", "")
                    file.injectFileInfo(gameType, "localisation/test_l_english.yml", group = ParadoxFileGroup.Localisation)
                    assertEquals(ThreeState.YES, provider.getBOMDecisionForNewUtf8File(file))
                }
                runCase("csv:${gameType.id}") {
                    val file = LightVirtualFile("test.csv", "")
                    file.injectFileInfo(gameType, "common/table.csv", group = ParadoxFileGroup.Csv)
                    assertEquals(ThreeState.NO, provider.getBOMDecisionForNewUtf8File(file))
                }
                runCase("other:${gameType.id}") {
                    val file = LightVirtualFile("test.png", "")
                    file.injectFileInfo(gameType, "gfx/test.png", group = ParadoxFileGroup.Other)
                    assertEquals(ThreeState.UNSURE, provider.getBOMDecisionForNewUtf8File(file))
                }
            }
        }
    }
}
