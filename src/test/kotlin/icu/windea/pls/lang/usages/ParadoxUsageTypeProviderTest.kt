package icu.windea.pls.lang.usages

import com.intellij.navigation.ItemPresentation
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.psi.PsiElement
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.usages.PsiElementUsageTarget
import com.intellij.usages.UsageTarget
import icu.windea.pls.config.configExpression.CwtDataExpression
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.csv.psi.ParadoxCsvColumn
import icu.windea.pls.lang.psi.light.ParadoxComplexEnumValueLightElement
import icu.windea.pls.localisation.psi.ParadoxLocalisationColorfulText
import icu.windea.pls.localisation.psi.ParadoxLocalisationCommandText
import icu.windea.pls.localisation.psi.ParadoxLocalisationConceptName
import icu.windea.pls.localisation.psi.ParadoxLocalisationIcon
import icu.windea.pls.localisation.psi.ParadoxLocalisationParameter
import icu.windea.pls.localisation.psi.ParadoxLocalisationScriptedVariableReference
import icu.windea.pls.localisation.psi.ParadoxLocalisationTextFormat
import icu.windea.pls.localisation.psi.ParadoxLocalisationTextIcon
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptConditionalParameter
import icu.windea.pls.script.psi.ParadoxScriptInlineMathParameter
import icu.windea.pls.script.psi.ParadoxScriptInlineMathScriptedVariableReference
import icu.windea.pls.script.psi.ParadoxScriptNormalParameter
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptPropertyKey
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariableReference
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxUsageTypeProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxUsageTypeProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    private val provider = ParadoxUsageTypeProvider()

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

    private fun usageTarget(targetElement: PsiElement): PsiElementUsageTarget = object : PsiElementUsageTarget {
        override fun getElement(): PsiElement = targetElement
        override fun findUsages() {}
        override fun findUsagesInEditor(editor: FileEditor) {}
        override fun highlightUsages(file: com.intellij.psi.PsiFile, editor: Editor, clearHighlights: Boolean) {}
        override fun isValid(): Boolean = targetElement.isValid
        override fun isReadOnly(): Boolean = false
        override fun getFiles(): Array<com.intellij.openapi.vfs.VirtualFile>? = null
        override fun update() {}
        override fun getName(): String = targetElement.text
        override fun getPresentation(): ItemPresentation? = null
        override fun navigate(requestFocus: Boolean) {}
        override fun canNavigate(): Boolean = false
        override fun canNavigateToSource(): Boolean = false
    }

    // region Non-Paradox and Direct PSI Element Types

    @Test
    fun getUsageType_nonParadoxElement_returnsNull() {
        val cwtFile = myFixture.configureByText("plain.cwt", "a = b")
        assertNull(provider.getUsageType(cwtFile))
    }

    @Test
    fun getUsageType_scriptedVariableAndParameterVariants() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val scriptFile = myFixture.configureByText(
            "00_items.txt",
            """
            @sv = 1
            alpha_item = {
                hp = @sv
                math = @[ 1 + @sv + ${'$'}MATH_PARAM${'$'} ]
                p = ${'$'}NORM_PARAM${'$'}
                [[COND_PARAM] hp = 2 ]
            }
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        val locFile = myFixture.configureByText("00_test_l_english.yml", "l_english:\n k: \"${'$'}@sv${'$'}\"")

        val svRef = scriptFile.findElementAt(scriptFile.text.indexOf("@sv", 10))!!.parentOfType<ParadoxScriptScriptedVariableReference>(withSelf = true)!!
        val mathSvRef = scriptFile.findElementAt(scriptFile.text.indexOf("@sv", scriptFile.text.indexOf("math =")))!!.parentOfType<ParadoxScriptInlineMathScriptedVariableReference>(withSelf = true)!!
        val locSvRef = locFile.findElementAt(locFile.text.indexOf("@sv"))!!.parentOfType<ParadoxLocalisationScriptedVariableReference>(withSelf = true)!!

        val normParam = scriptFile.findElementAt(scriptFile.text.indexOf("NORM_PARAM"))!!.parentOfType<ParadoxScriptNormalParameter>(withSelf = true)!!
        val mathParam = scriptFile.findElementAt(scriptFile.text.indexOf("MATH_PARAM"))!!.parentOfType<ParadoxScriptInlineMathParameter>(withSelf = true)!!
        val condParam = scriptFile.findElementAt(scriptFile.text.indexOf("COND_PARAM"))!!.parentOfType<ParadoxScriptConditionalParameter>(withSelf = true)!!

        assertEquals(ParadoxUsageTypes.SCRIPTED_VARIABLE_REFERENCE, provider.getUsageType(svRef))
        assertEquals(ParadoxUsageTypes.SCRIPTED_VARIABLE_REFERENCE_1, provider.getUsageType(mathSvRef))
        assertEquals(ParadoxUsageTypes.SCRIPTED_VARIABLE_REFERENCE_2, provider.getUsageType(locSvRef))

        assertEquals(ParadoxUsageTypes.PARAMETER_REFERENCE, provider.getUsageType(normParam))
        assertEquals(ParadoxUsageTypes.PARAMETER_REFERENCE_1, provider.getUsageType(mathParam))
        assertEquals(ParadoxUsageTypes.PARAMETER_REFERENCE_2, provider.getUsageType(condParam))
    }

    @Test
    fun getUsageType_localisationElements() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_loc_l_english.yml")
        val locFile = myFixture.configureByText(
            "00_loc_l_english.yml",
            """
            l_english:
             k: "${'$'}LOC_P${'$'} §Rred§! £my_icon£ [Root.GetName] ['my_concept']"
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Vic3, "localisation/english/00_loc_jomini_l_english.yml")
        val jominiLocFile = myFixture.configureByText(
            "00_loc_jomini_l_english.yml",
            """
            l_english:
             k2: "@my_ticon! #bold txt#!"
            """.trimIndent()
        )

        val locParam = locFile.findElementAt(locFile.text.indexOf("LOC_P"))!!.parentOfType<ParadoxLocalisationParameter>(withSelf = true)!!
        val colorText = locFile.findElementAt(locFile.text.indexOf("§R"))!!.parentOfType<ParadoxLocalisationColorfulText>(withSelf = true)!!
        val icon = locFile.findElementAt(locFile.text.indexOf("my_icon"))!!.parentOfType<ParadoxLocalisationIcon>(withSelf = true)!!
        val cmdText = locFile.findElementAt(locFile.text.indexOf("GetName"))!!.parentOfType<ParadoxLocalisationCommandText>(withSelf = true)!!
        val conceptName = locFile.findElementAt(locFile.text.indexOf("my_concept"))!!.parentOfType<ParadoxLocalisationConceptName>(withSelf = true)!!
        val textIcon = jominiLocFile.findElementAt(jominiLocFile.text.indexOf("my_ticon"))!!.parentOfType<ParadoxLocalisationTextIcon>(withSelf = true)!!
        val textFormat = jominiLocFile.findElementAt(jominiLocFile.text.indexOf("#bold"))!!.parentOfType<ParadoxLocalisationTextFormat>(withSelf = true)!!

        assertEquals(ParadoxUsageTypes.LOCALISATION_PARAMETER, provider.getUsageType(locParam))
        assertEquals(ParadoxUsageTypes.LOCALISATION_COLOR, provider.getUsageType(colorText))
        assertEquals(ParadoxUsageTypes.LOCALISATION_ICON, provider.getUsageType(icon))
        assertEquals(ParadoxUsageTypes.LOCALISATION_COMMAND_TEXT, provider.getUsageType(cmdText))
        assertEquals(ParadoxUsageTypes.LOCALISATION_CONCEPT_NAME, provider.getUsageType(conceptName))
        assertEquals(ParadoxUsageTypes.LOCALISATION_TEXT_ICON, provider.getUsageType(textIcon))
        assertEquals(ParadoxUsageTypes.LOCALISATION_TEXT_FORMAT, provider.getUsageType(textFormat))
    }

    // endregion

    // region Script Expressions with Targets and Configs

    @Test
    fun getUsageType_complexEnumDeclarationEventNamespaceAndDefinitionInjection() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val itemsFile = myFixture.configureByText(
            "00_items.txt",
            """
            alpha_item = { hp = 1 }
            INJECT:alpha_item = { hp = 2 }
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "events/00_events.txt")
        val eventFile = myFixture.configureByText(
            "00_events.txt",
            """
            namespace = ns_test
            test_event = {
                id = ns_test.1
            }
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "common/test_enums/00_enums.txt")
        val enumFile = myFixture.configureByText("00_enums.txt", "root = { enum_val }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val enumStr = enumFile.findElementAt(enumFile.text.indexOf("enum_val"))!!.parentOfType<ParadoxScriptString>(withSelf = true)!!
        val enumLight = ParadoxComplexEnumValueLightElement(enumStr, "enum_val", "test_enum", ReadWriteAccess.Write, ParadoxGameType.Stellaris, project)
        assertEquals(
            ParadoxUsageTypes.COMPLEX_ENUM_VALUE_DECLARATION,
            provider.getUsageType(enumStr, arrayOf<UsageTarget>(usageTarget(enumLight)))
        )

        val nsProp = eventFile.findElementAt(eventFile.text.indexOf("namespace"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val idValueStr = eventFile.findElementAt(eventFile.text.indexOf("ns_test.1"))!!.parentOfType<ParadoxScriptString>(withSelf = true)!!
        assertEquals(
            ParadoxUsageTypes.EVENT_NAMESPACE_REFERENCE,
            provider.getUsageType(idValueStr, arrayOf<UsageTarget>(usageTarget(nsProp)))
        )

        val alphaDef = itemsFile.findElementAt(itemsFile.text.indexOf("alpha_item"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val injectKey = itemsFile.findElementAt(itemsFile.text.indexOf("INJECT:alpha_item"))!!.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        assertEquals(
            ParadoxUsageTypes.DEFINITION_INJECTION_TARGET,
            provider.getUsageType(injectKey, arrayOf<UsageTarget>(usageTarget(alphaDef)))
        )
    }

    @Test
    fun getUsageType_scriptConfigExpressionFallbackAndCsvColumns() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        val scriptFile = myFixture.configureByText(
            "00_items.txt",
            """
            alpha_item = {
                target = alpha_item
            }
            """.trimIndent()
        )
        markFileInfo(ParadoxGameType.Stellaris, "common/test_csv/00_rows.csv")
        val csvFile = myFixture.configureByText(
            "00_rows.csv",
            """
            id;hp;ref
            row_1;10;alpha_item
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val targetValStr = scriptFile.findElementAt(scriptFile.text.lastIndexOf("alpha_item"))!!.parentOfType<ParadoxScriptString>(withSelf = true)!!
        assertEquals(
            ParadoxUsageTypes.FROM_CONFIG_EXPRESSION(CwtDataExpression.resolve("<test_item>")),
            provider.getUsageType(targetValStr)
        )

        val headerCol = csvFile.findElementAt(csvFile.text.indexOf("id"))!!.parentOfType<ParadoxCsvColumn>(withSelf = true)!!
        val refCol = csvFile.findElementAt(csvFile.text.lastIndexOf("alpha_item"))!!.parentOfType<ParadoxCsvColumn>(withSelf = true)!!

        assertEquals(ParadoxUsageTypes.HEADER_COLUMN, provider.getUsageType(headerCol))
        assertEquals(
            ParadoxUsageTypes.FROM_CONFIG_EXPRESSION(CwtDataExpression.resolve("<test_item>")),
            provider.getUsageType(refCol)
        )
    }

    // endregion
}
