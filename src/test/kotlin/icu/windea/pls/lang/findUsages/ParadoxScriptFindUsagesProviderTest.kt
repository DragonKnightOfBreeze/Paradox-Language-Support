package icu.windea.pls.lang.findUsages

import com.intellij.psi.PsiComment
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.lang.psi.light.ParadoxParameterLightElement
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScriptFindUsagesProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptFindUsagesProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    private val provider = ParadoxScriptFindUsagesProvider()

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Eligibility and Scanner

    @Test
    fun canFindUsagesFor_supportedAndUnsupportedElements() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val file = myFixture.configureByText(
            "00_items.txt",
            """
            # comment
            @sv = 1
            alpha = { hp = "10" }
            """.trimIndent()
        )
        val comment = file.findElementAt(file.text.indexOf("# comment")) as PsiComment
        val sv = file.findElementAt(file.text.indexOf("@sv"))!!.parentOfType<ParadoxScriptScriptedVariable>(withSelf = true)!!
        val prop = file.findElementAt(file.text.indexOf("alpha"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val str = file.findElementAt(file.text.indexOf("\"10\""))!!.parentOfType<ParadoxScriptString>(withSelf = true)!!
        val light = ParadoxParameterLightElement(prop, "PARAM", "alpha", null, "definition:alpha", ReadWriteAccess.Read, ParadoxGameType.Stellaris, project)

        val cwtFile = myFixture.configureByText("other.cwt", "a = b")
        val cwtProp = cwtFile.findElementAt(0)!!.parentOfType<CwtProperty>(withSelf = true)!!

        assertTrue(provider.canFindUsagesFor(sv))
        assertTrue(provider.canFindUsagesFor(prop))
        assertTrue(provider.canFindUsagesFor(light))
        assertFalse(provider.canFindUsagesFor(str))
        assertFalse(provider.canFindUsagesFor(comment))
        assertFalse(provider.canFindUsagesFor(cwtProp))
    }

    @Test
    fun getWordsScannerAndHelpId() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val file = myFixture.configureByText("00_items.txt", "alpha = { hp = 1 }")
        val prop = file.findElementAt(0)!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!

        assertEquals(ParadoxScriptWordScanner::class.java, provider.wordsScanner::class.java)
        assertEquals("reference.dialogs.findUsages.other", provider.getHelpId(prop))
    }

    // endregion

    // region Element Descriptions

    @Test
    fun descriptions_forScriptedVariablePropertyDefinitionAndLightElement() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val file = myFixture.configureByText(
            "00_items.txt",
            """
            @sv = 1
            alpha_item = {
                hp = 10
            }
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val sv = file.findElementAt(file.text.indexOf("@sv"))!!.parentOfType<ParadoxScriptScriptedVariable>(withSelf = true)!!
        val defProp = file.findElementAt(file.text.indexOf("alpha_item"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val plainProp = file.findElementAt(file.text.indexOf("hp"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val light = ParadoxParameterLightElement(defProp, "PARAM", "alpha_item", null, "definition:alpha_item", ReadWriteAccess.Read, ParadoxGameType.Stellaris, project)

        assertEquals(ChronicleBundle.message("script.description.type.scriptedVariable"), provider.getType(sv))
        assertEquals("sv", provider.getDescriptiveName(sv))
        assertEquals("${ChronicleBundle.message("script.description.type.scriptedVariable")} sv", provider.getNodeText(sv, false))

        assertEquals(ChronicleBundle.message("description.type.definition"), provider.getType(defProp))
        assertEquals("alpha_item", provider.getDescriptiveName(defProp))
        assertEquals("${ChronicleBundle.message("description.type.definition")} alpha_item", provider.getNodeText(defProp, true))

        assertEquals(ChronicleBundle.message("script.description.type.property"), provider.getType(plainProp))
        assertEquals("hp", provider.getDescriptiveName(plainProp))
        assertEquals("${ChronicleBundle.message("script.description.type.property")} hp", provider.getNodeText(plainProp, false))

        assertEquals(ChronicleBundle.message("description.type.parameter"), provider.getType(light))
        assertEquals("PARAM", provider.getDescriptiveName(light))
        assertEquals("${ChronicleBundle.message("description.type.parameter")} PARAM", provider.getNodeText(light, false))

        assertEquals("", provider.getType(file))
        assertEquals("", provider.getDescriptiveName(file))
        assertEquals("", provider.getNodeText(file, false))
    }

    // endregion
}
