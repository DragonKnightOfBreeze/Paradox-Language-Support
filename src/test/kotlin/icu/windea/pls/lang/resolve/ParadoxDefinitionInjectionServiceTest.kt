package icu.windea.pls.lang.resolve

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.definitionInjectionInfo
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxDefinitionInjectionService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefinitionInjectionServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Vic3

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/resolve_service")
        markConfigDirectory("features/resolve_service/.config")
        initInjectedConfigGroups(project, gameType, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Resolve Info & Game Type Isolation

    @Test
    fun resolveInfo_handlesValidEmptyTargetUnsupportedGameTypeAndParameterized() {
        markFileInfo(gameType, "common/test_items/00_inj.txt")
        val vic3File = myFixture.configureByText(
            "00_inj.txt",
            """
            INJECT:alpha_item = {}
            INJECT: = {}
            UNKNOWN_MODE:alpha_item = {}
            INJECT:${'$'}P${'$'} = {}
            """.trimIndent(),
        ) as ParadoxScriptFile
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/01_stellaris_inj.txt")
        val stellarisFile = myFixture.configureByText("01_stellaris_inj.txt", "INJECT:alpha_item = {}") as ParadoxScriptFile

        val props = vic3File.block!!.propertyList
        val valid = ParadoxDefinitionInjectionService.resolveInfo(props[0], vic3File)!!
        assertEquals("INJECT", valid.mode)
        assertEquals("alpha_item", valid.target)
        assertEquals("test_item", valid.type)

        val emptyTarget = ParadoxDefinitionInjectionService.resolveInfo(props[1], vic3File)!!
        assertEquals("INJECT", emptyTarget.mode)
        assertNull(emptyTarget.type)

        assertNull(ParadoxDefinitionInjectionService.resolveInfo(props[2], vic3File))
        assertNull(ParadoxDefinitionInjectionService.resolveInfo(props[3], vic3File))
        assertNull(ParadoxDefinitionInjectionService.resolveInfo(stellarisFile.block!!.propertyList[0], stellarisFile))
    }

    // endregion

    // region Subtypes & Declaration

    @Test
    fun resolveSubtypeConfigs_and_resolveDeclaration_distinguishReplaceSelfVsInjectTarget() {
        markFileInfo(gameType, "common/test_items/00_base.txt")
        myFixture.configureByText("00_base.txt", "target_item = { is_special = yes }")
        markFileInfo(gameType, "common/test_items/01_modes.txt")
        val modesFile = myFixture.configureByText(
            "01_modes.txt",
            """
            INJECT:target_item = {}
            REPLACE:target_item = { is_special = no }
            REPLACE:other_item = { is_special = yes }
            """.trimIndent(),
        ) as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val props = modesFile.block!!.propertyList
        val injectInfo = props[0].definitionInjectionInfo!!
        val replacePlainInfo = props[1].definitionInjectionInfo!!
        val replaceSpecialInfo = props[2].definitionInjectionInfo!!

        assertEquals(listOf("special"), ParadoxDefinitionInjectionService.resolveSubtypeConfigs(injectInfo).map { it.name })
        assertEquals(emptyList<String>(), ParadoxDefinitionInjectionService.resolveSubtypeConfigs(replacePlainInfo).map { it.name })
        assertEquals(listOf("special"), ParadoxDefinitionInjectionService.resolveSubtypeConfigs(replaceSpecialInfo).map { it.name })

        assertNotNull(ParadoxDefinitionInjectionService.resolveDeclaration(injectInfo))
        assertNotNull(ParadoxDefinitionInjectionService.resolveDeclaration(replaceSpecialInfo))
    }

    // endregion
}
