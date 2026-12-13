package icu.windea.pls.lang.resolve

import com.intellij.psi.PsiFile
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.localisation.psi.ParadoxLocalisationIcon
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationIconService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationIconServiceTest : BasePlatformTestCase(), ChronicleTestScope {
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

    // region Definition Types & Name Getters

    @Test
    fun getDefinitionTypes_and_getNameGetters_respectGameTypeAndCompositeSupports() {
        val stellarisTypes = ParadoxLocalisationIconService.getDefinitionTypes(ParadoxGameType.Stellaris)
        val vic3Types = ParadoxLocalisationIconService.getDefinitionTypes(ParadoxGameType.Vic3)

        assertTrue("sprite" in stellarisTypes)
        assertTrue("job" in stellarisTypes)
        assertTrue("resource" in stellarisTypes)

        assertTrue("sprite" in vic3Types)
        assertFalse("job" in vic3Types)

        markFileInfo(gameType, "interface/00_sprites.txt")
        val spriteFile = myFixture.configureByText(
            "00_sprites.txt",
            "spriteTypes = { spriteType = { name = \"GFX_test_badge\" textureFile = \"a.dds\" } }",
        ) as ParadoxScriptFile
        val spriteInfo = spriteFile.block!!.propertyList[0].block!!.propertyList[0].definitionInfo!!
        val getters = ParadoxLocalisationIconService.getNameGetters(gameType, spriteInfo)
        assertEquals(setOf("test_badge"), getters.mapNotNull { it("GFX_test_badge") }.toSet())
    }

    // endregion

    // region Resolve & ResolveAll

    @Test
    fun resolve_and_resolveAll_handleSpriteJobAndIconFiles() {
        markFileInfo(gameType, "interface/00_sprites.txt")
        val spriteFile = myFixture.configureByText(
            "00_sprites.txt",
            "spriteTypes = { spriteType = { name = \"GFX_star\" textureFile = \"gfx/star.dds\" } }",
        ) as ParadoxScriptFile
        myFixture.createFile("raw_icon.dds", "").injectFileInfo(gameType, "gfx/interface/icons/raw_icon.dds")
        myFixture.createFile("mod_speed.dds", "").injectFileInfo(gameType, "gfx/interface/icons/modifiers/mod_speed.dds")
        markFileInfo(gameType, "common/pop_jobs/00_jobs.txt")
        val jobFile = myFixture.configureByText("00_jobs.txt", "miner = {}") as ParadoxScriptFile
        markFileInfo(gameType, "localisation/00_l_english.yml")
        val locFile = myFixture.configureByText(
            "00_l_english.yml",
            "l_english:\n t: \"£star£ £raw_icon£ £mod_speed£ £job_miner£ £missing_icon£\"\n",
        ) as ParadoxLocalisationFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val icons = PsiTreeUtil.collectElementsOfType(locFile, ParadoxLocalisationIcon::class.java).toList()
        val spriteDef = spriteFile.block!!.propertyList[0].block!!.propertyList[0]
        val jobDef = jobFile.block!!.propertyList[0]

        assertSame(spriteDef, ParadoxLocalisationIconService.resolve("star", icons[0], project))
        assertEquals(1, ParadoxLocalisationIconService.resolveAll("star", icons[0], project).size)

        val rawResolved = ParadoxLocalisationIconService.resolve("raw_icon", icons[1], project)
        assertTrue(rawResolved is PsiFile)
        assertEquals("raw_icon.dds", (rawResolved as PsiFile).name)

        val modResolved = ParadoxLocalisationIconService.resolve("mod_speed", icons[2], project)
        assertTrue(modResolved is PsiFile)

        assertSame(jobDef, ParadoxLocalisationIconService.resolve("job_miner", icons[3], project))

        assertNull(ParadoxLocalisationIconService.resolve("missing_icon", icons[4], project))
        assertEquals(emptyList<Any>(), ParadoxLocalisationIconService.resolveAll("missing_icon", icons[4], project))
    }

    // endregion
}
