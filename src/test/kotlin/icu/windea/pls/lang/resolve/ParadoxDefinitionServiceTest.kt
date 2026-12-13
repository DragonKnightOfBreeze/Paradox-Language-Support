package icu.windea.pls.lang.resolve

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.lang.match.ParadoxMatchOptions
import icu.windea.pls.model.ParadoxDefinitionSource
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxDefinitionService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDefinitionServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/resolve_service")
        markConfigDirectory("features/resolve_service/.config")
        initInjectedConfigGroups(project, gameType, ParadoxGameType.Vic3)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Resolve Source, Name & Subtypes

    @Test
    fun resolveInfo_and_resolveName_coverPrefixNameFieldDirectAnonymousAndFileDefinitions() {
        markFileInfo(gameType, "common/prefixed_items/00_pre.txt")
        val preFile = myFixture.configureByText("00_pre.txt", "\"pre_\" item_alpha = {}") as ParadoxScriptFile
        markFileInfo(gameType, "common/named_items/00_named.txt")
        val namedFile = myFixture.configureByText("00_named.txt", "key_ignored = { title = \"Custom Title\" }") as ParadoxScriptFile
        markFileInfo(gameType, "common/direct_named_items/00_direct.txt")
        val directFile = myFixture.configureByText("00_direct.txt", "key_ignored = \"Direct Name\"") as ParadoxScriptFile
        markFileInfo(gameType, "common/anonymous_items/00_anon.txt")
        val anonFile = myFixture.configureByText("00_anon.txt", "key_ignored = { a = 1 }") as ParadoxScriptFile
        markFileInfo(gameType, "common/file_items/file_beta.txt")
        val fileDef = myFixture.configureByText("file_beta.txt", "a = 1") as ParadoxScriptFile

        val preInfo = ParadoxDefinitionService.resolveInfo(preFile.block!!.propertyList[0], preFile)!!
        assertEquals(ParadoxDefinitionSource.Property, preInfo.source)
        assertEquals("item_alpha", preInfo.typeKey)
        assertEquals("alpha", preInfo.name)

        val namedInfo = ParadoxDefinitionService.resolveInfo(namedFile.block!!.propertyList[0], namedFile)!!
        assertEquals("Custom Title", namedInfo.name)

        val directInfo = ParadoxDefinitionService.resolveInfo(directFile.block!!.propertyList[0], directFile)!!
        assertEquals("Direct Name", directInfo.name)

        val anonInfo = ParadoxDefinitionService.resolveInfo(anonFile.block!!.propertyList[0], anonFile)!!
        assertEquals("", anonInfo.name)

        val fileInfo = ParadoxDefinitionService.resolveInfo(fileDef, fileDef)!!
        assertEquals(ParadoxDefinitionSource.File, fileInfo.source)
        assertEquals("beta", fileInfo.name)
    }

    @Test
    fun resolveInfo_supportsInjectionCreateModeInVic3Only() {
        markFileInfo(ParadoxGameType.Vic3, "common/test_items/00_inj.txt")
        val vic3File = myFixture.configureByText("00_inj.txt", "REPLACE_OR_CREATE:created_item = {}") as ParadoxScriptFile
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/01_inj.txt")
        val stellarisFile = myFixture.configureByText("01_inj.txt", "REPLACE_OR_CREATE:created_item = {}") as ParadoxScriptFile

        val vic3Info = ParadoxDefinitionService.resolveInfo(vic3File.block!!.propertyList[0], vic3File)!!
        assertEquals(ParadoxDefinitionSource.Injection, vic3Info.source)
        assertEquals("created_item", vic3Info.name)
        assertEquals("test_item", vic3Info.type)

        val stellarisInfo = ParadoxDefinitionService.resolveInfo(stellarisFile.block!!.propertyList[0], stellarisFile)!!
        assertEquals(ParadoxDefinitionSource.Property, stellarisInfo.source)
        assertEquals("REPLACE_OR_CREATE:created_item", stellarisInfo.name)
    }

    @Test
    fun resolveSubtypeConfigs_and_resolveDeclaration_workWithDumbOptionAndWithoutDefinitionInfo() {
        markFileInfo(gameType, "common/test_items/00_sub.txt")
        val file = myFixture.configureByText("00_sub.txt", "alpha_item = { is_special = yes }") as ParadoxScriptFile
        val def = file.block!!.propertyList[0]
        val info = def.definitionInfo!!

        val dumbOpts = ParadoxMatchOptions.DUMB
        assertEquals(listOf("special"), ParadoxDefinitionService.resolveSubtypeConfigs(info, dumbOpts).map { it.name })
        assertNotNull(ParadoxDefinitionService.resolveDeclaration(info))

        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        assertNotNull(ParadoxDefinitionService.resolveDeclaration(def, "test_item", listOf("special"), configGroup))
    }

    // endregion

    // region Modifiers, Localisations & Images

    @Test
    fun resolveModifierInfos_relatedLocalisations_and_images_resolveTypeAndSubtypeEntries() {
        markFileInfo(gameType, "common/test_items/00_rel.txt")
        val defFile = myFixture.configureByText(
            "00_rel.txt",
            """
            alpha_item = {
                is_special = yes
                icon = "alpha_icon"
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        markFileInfo(gameType, "localisation/00_l_english.yml")
        myFixture.configureByText(
            "00_l_english.yml",
            """
            l_english:
             alpha_item: "Alpha Item"
             alpha_item_desc: "Alpha Desc"
            """.trimIndent(),
        )
        myFixture.createFile("alpha_icon.dds", "").injectFileInfo(gameType, "gfx/icons/alpha_icon.dds")
        myFixture.createFile("alpha_item.dds", "").injectFileInfo(gameType, "gfx/test/alpha_item.dds")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val info = defFile.block!!.propertyList[0].definitionInfo!!

        val modifiers = ParadoxDefinitionService.resolveModifierInfos(info)
        assertEquals(setOf("mod_def_alpha_item", "alpha_item_speed_mult", "alpha_item_special_bonus"), modifiers.map { it.name }.toSet())

        assertEquals("alpha_item", ParadoxDefinitionService.resolvePrimaryLocalisationKey(info))
        assertEquals(2, ParadoxDefinitionService.resolveRelatedLocalisations(info, onlyPrimary = false).size)
        assertEquals(1, ParadoxDefinitionService.resolveRelatedLocalisations(info, onlyPrimary = true).size)

        assertEquals(2, ParadoxDefinitionService.resolveRelatedImages(info, onlyPrimary = false).size)
        assertEquals(1, ParadoxDefinitionService.resolveRelatedImages(info, onlyPrimary = true).size)
    }

    // endregion
}
