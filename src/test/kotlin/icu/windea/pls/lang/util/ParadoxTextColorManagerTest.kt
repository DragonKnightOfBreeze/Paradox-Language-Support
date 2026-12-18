package icu.windea.pls.lang.util

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.localisation.psi.ParadoxLocalisationColorfulText
import icu.windea.pls.localisation.psi.ParadoxLocalisationCommand
import icu.windea.pls.localisation.psi.ParadoxLocalisationParameter
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxTextColorManager
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxTextColorManagerTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/renderers")
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun colorIdAndCharPredicates_workAsExpected() {
        assertTrue(ParadoxTextColorManager.isColorId('R'))
        assertTrue(ParadoxTextColorManager.isColorId('1'))
        assertFalse(ParadoxTextColorManager.isColorId('-'))

        assertTrue(ParadoxTextColorManager.isColorIdInArgument('G'))
        assertFalse(ParadoxTextColorManager.isColorIdInArgument('1'))
    }

    @Test
    fun getInfoAndColorId_resolvesTextColorsFromDefinitionAndLocalisationElements() {
        markFileInfo(ParadoxGameType.Stellaris, "interface/fonts.gfx")
        val fontsFile = myFixture.configureByText(
            "fonts.gfx",
            """
            bitmapfonts = {
                textcolors = {
                    R = { 252 86 70 }
                    B = { 51 167 255 }
                }
            }
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_colors_l_english.yml")
        val locFile = myFixture.configureByText(
            "00_colors_l_english.yml",
            $$"""
            l_english:
             color_key: "§Rred§! $PARAM|+B$ [Root.GetName|R]"
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val rDef = fontsFile.findElementAt(fontsFile.text.indexOf("R ="))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val infoFromDef = ParadoxTextColorManager.getInfo(rDef)
        assertNotNull(infoFromDef)
        assertEquals("R", infoFromDef!!.name)
        assertEquals(252, infoFromDef.r)
        assertEquals(86, infoFromDef.g)
        assertEquals(70, infoFromDef.b)

        val colorful = locFile.findElementAt(locFile.text.indexOf("§R"))!!.parentOfType<ParadoxLocalisationColorfulText>(withSelf = true)!!
        val param = locFile.findElementAt(locFile.text.indexOf("PARAM"))!!.parentOfType<ParadoxLocalisationParameter>(withSelf = true)!!
        val command = locFile.findElementAt(locFile.text.indexOf("GetName"))!!.parentOfType<ParadoxLocalisationCommand>(withSelf = true)!!

        assertEquals("R", ParadoxTextColorManager.getColorId(colorful))
        assertEquals("B", ParadoxTextColorManager.getColorId(param))
        assertEquals("R", ParadoxTextColorManager.getColorId(command))

        val idAndOffset = ParadoxTextColorManager.getIdElementAndOffset(param)
        assertNotNull(idAndOffset)
        assertTrue(idAndOffset!!.second >= 0)

        assertEquals("R", ParadoxTextColorManager.getInfo(colorful)?.name)
        assertEquals("B", ParadoxTextColorManager.getInfo(param)?.name)
        assertEquals("B", ParadoxTextColorManager.getInfo("B", project, locFile)?.name)

        val allInfos = ParadoxTextColorManager.getInfos(project, locFile)
        assertEquals(setOf("R", "B"), allInfos.map { it.name }.toSet())
    }
}
