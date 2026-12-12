package icu.windea.pls.lang.findUsages

import com.intellij.psi.PsiComment
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleBundle
import icu.windea.pls.config.CwtConfigTypes
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.cwt.psi.CwtOption
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.cwt.psi.CwtString
import icu.windea.pls.cwt.psi.CwtStringExpressionElement
import icu.windea.pls.lang.psi.light.CwtConfigSymbolLightElement
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtFindUsagesProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtFindUsagesProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    private val provider = CwtFindUsagesProvider()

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
        val file = myFixture.configureByText(
            "test.cwt",
            """
            # comment
            ## option = value
            prop = "str"
            """.trimIndent()
        )
        val comment = file.findElementAt(file.text.indexOf("# comment")) as PsiComment
        val option = file.findElementAt(file.text.indexOf("option"))!!.parentOfType<CwtOption>(withSelf = true)!!
        val prop = file.findElementAt(file.text.indexOf("prop"))!!.parentOfType<CwtProperty>(withSelf = true)!!
        val str = file.findElementAt(file.text.indexOf("\"str\""))!!.parentOfType<CwtString>(withSelf = true)!!
        val light = CwtConfigSymbolLightElement(str as CwtStringExpressionElement, "my_sym", CwtConfigTypes.Type, ReadWriteAccess.Write, ParadoxGameType.Core, project)

        val scriptFile = myFixture.configureByText("other.txt", "a = b")
        val scriptProp = scriptFile.findElementAt(0)!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!

        assertTrue(provider.canFindUsagesFor(option))
        assertTrue(provider.canFindUsagesFor(prop))
        assertTrue(provider.canFindUsagesFor(str))
        assertTrue(provider.canFindUsagesFor(light))
        assertFalse(provider.canFindUsagesFor(comment))
        assertFalse(provider.canFindUsagesFor(scriptProp))
    }

    @Test
    fun getWordsScannerAndHelpId() {
        val file = myFixture.configureByText("test.cwt", "prop = value")
        val prop = file.findElementAt(0)!!.parentOfType<CwtProperty>(withSelf = true)!!

        assertTrue(provider.wordsScanner is CwtWordScanner)
        assertEquals("reference.dialogs.findUsages.other", provider.getHelpId(prop))
    }

    // endregion

    // region Element Descriptions

    @Test
    fun descriptions_forPlainOptionPropertyStringAndLightSymbol() {
        val file = myFixture.configureByText(
            "test.cwt",
            """
            ## option_key = 1
            plain_prop = "hello"
            alias[trigger:my_trigger] = bool
            """.trimIndent()
        )
        val option = file.findElementAt(file.text.indexOf("option_key"))!!.parentOfType<CwtOption>(withSelf = true)!!
        val plainProp = file.findElementAt(file.text.indexOf("plain_prop"))!!.parentOfType<CwtProperty>(withSelf = true)!!
        val str = file.findElementAt(file.text.indexOf("\"hello\""))!!.parentOfType<CwtString>(withSelf = true)!!
        // 仅引用类规则（如触发器）才提供规则类型描述，`type[...]` 等声明类规则回退为普通属性
        val triggerProp = file.findElementAt(file.text.indexOf("alias[trigger:my_trigger]"))!!.parentOfType<CwtProperty>(withSelf = true)!!
        val light = CwtConfigSymbolLightElement(str as CwtStringExpressionElement, "my_sym", CwtConfigTypes.Type, ReadWriteAccess.Write, ParadoxGameType.Core, project)

        assertEquals(ChronicleBundle.message("cwt.description.type.option"), provider.getType(option))
        assertEquals("option_key", provider.getDescriptiveName(option))
        assertEquals("${ChronicleBundle.message("cwt.description.type.option")} option_key", provider.getNodeText(option, false))

        assertEquals(ChronicleBundle.message("cwt.description.type.property"), provider.getType(plainProp))
        assertEquals("plain_prop", provider.getDescriptiveName(plainProp))
        assertEquals("${ChronicleBundle.message("cwt.description.type.property")} plain_prop", provider.getNodeText(plainProp, true))

        assertEquals(ChronicleBundle.message("cwt.description.type.string"), provider.getType(str))
        assertEquals("hello", provider.getDescriptiveName(str))
        assertEquals("${ChronicleBundle.message("cwt.description.type.string")} hello", provider.getNodeText(str, false))

        assertEquals(CwtConfigTypes.Trigger.description, provider.getType(triggerProp))
        assertEquals("my_trigger", provider.getDescriptiveName(triggerProp))
        assertEquals("${CwtConfigTypes.Trigger.description} my_trigger", provider.getNodeText(triggerProp, false))

        assertEquals(CwtConfigTypes.Type.description, provider.getType(light))
        assertEquals("my_sym", provider.getDescriptiveName(light))
        assertEquals("${CwtConfigTypes.Type.description} my_sym", provider.getNodeText(light, false))

        assertEquals("", provider.getType(file))
        assertEquals("", provider.getDescriptiveName(file))
        assertEquals("", provider.getNodeText(file, false))
    }

    // endregion
}
