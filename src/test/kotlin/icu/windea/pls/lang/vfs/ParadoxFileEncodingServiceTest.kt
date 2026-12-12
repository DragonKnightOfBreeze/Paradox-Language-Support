package icu.windea.pls.lang.vfs

import com.intellij.testFramework.LightVirtualFile
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxFileGroup
import icu.windea.pls.model.ParadoxFileInfo
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.constraints.ParadoxGameTypeConstraint
import icu.windea.pls.model.paths.ParadoxPath
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.collectMatrixFailures
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxFileEncodingService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxFileEncodingServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        // `features/vfs` 仅用于建立虚拟根路径映射，不需要在磁盘上实际存在对应目录
        markRootDirectory("features/vfs")
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun createFileInfo(
        gameType: ParadoxGameType,
        path: String,
        group: ParadoxFileGroup,
        gameVersion: String? = null,
    ): ParadoxFileInfo {
        val rootInfo = createRootInfo(gameType, gameVersion)
        return ParadoxFileInfo.Default(ParadoxPath.resolve(path), "", group, rootInfo)
    }

    @Test
    fun useCharset_returnsUtf8() {
        assertEquals(Charsets.UTF_8, ParadoxFileEncodingService.useCharset())
    }

    @Test
    fun useBom_scriptStellaris_matrix() {
        val dummyFile = LightVirtualFile("test.txt", "")
        val cases = listOf(
            Triple("common/name_lists/humans.txt", "4.5", true),
            Triple("common/name_lists/humans.txt", "4.6", false),
            Triple("common/name_lists/humans.txt", "4.7.1", false),
            Triple("common/name_lists/humans.txt", null, false),
            Triple("common/traits/00_traits.txt", "4.5", false),
            Triple("common/traits/00_traits.txt", "4.6", false),
            Triple("common/traits/00_traits.txt", null, false),
        )

        collectMatrixFailures("ParadoxFileEncodingService.useBom (Script / Stellaris)") {
            for ((path, version, expected) in cases) {
                runCase("stellaris:$path@version=$version") {
                    val fileInfo = createFileInfo(ParadoxGameType.Stellaris, path, ParadoxFileGroup.Script, version)
                    assertEquals(expected, ParadoxFileEncodingService.useBom(dummyFile, fileInfo))
                }
            }
        }
    }

    @Test
    fun useBom_scriptJominiAndOtherGames_matrix() {
        val dummyFile = LightVirtualFile("test.txt", "")
        val jominiGames = ParadoxGameTypeConstraint.JominiBased.list()
        val otherGames = ParadoxGameType.getAllSpecific().filter { it != ParadoxGameType.Stellaris && it !in jominiGames }

        collectMatrixFailures("ParadoxFileEncodingService.useBom (Script / Jomini & Other)") {
            for (gameType in jominiGames) {
                runCase("jomini:${gameType.id}") {
                    val fileInfo = createFileInfo(gameType, "common/traits/00_traits.txt", ParadoxFileGroup.Script)
                    assertNull(ParadoxFileEncodingService.useBom(dummyFile, fileInfo))
                }
            }
            for (gameType in otherGames) {
                runCase("other:${gameType.id}") {
                    val fileInfo = createFileInfo(gameType, "common/traits/00_traits.txt", ParadoxFileGroup.Script)
                    assertNull(ParadoxFileEncodingService.useBom(dummyFile, fileInfo))
                }
            }
        }
    }

    @Test
    fun useBom_localisationCsvAndOtherGroups_matrix() {
        val dummyFile = LightVirtualFile("test", "")
        val gameTypes = ParadoxGameType.getAllSpecific()

        collectMatrixFailures("ParadoxFileEncodingService.useBom (Localisation / Csv / Other)") {
            for (gameType in gameTypes) {
                runCase("localisation:${gameType.id}") {
                    val fileInfo = createFileInfo(gameType, "localisation/test_l_english.yml", ParadoxFileGroup.Localisation)
                    assertEquals(true, ParadoxFileEncodingService.useBom(dummyFile, fileInfo))
                }
                runCase("csv:${gameType.id}") {
                    val fileInfo = createFileInfo(gameType, "common/table.csv", ParadoxFileGroup.Csv)
                    assertEquals(false, ParadoxFileEncodingService.useBom(dummyFile, fileInfo))
                }
                runCase("other:${gameType.id}") {
                    val fileInfo = createFileInfo(gameType, "gfx/test.dds", ParadoxFileGroup.Other)
                    assertNull(ParadoxFileEncodingService.useBom(dummyFile, fileInfo))
                }
            }
        }
    }
}
