@file:Suppress("UnstableApiUsage", "OverrideOnly")

package icu.windea.pls.lang.codeInsight.documentation

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.lang.psi.ParadoxPsiFileService
import icu.windea.pls.lang.psi.light.ParadoxComplexEnumValueLightElement
import icu.windea.pls.lang.psi.light.ParadoxDynamicValueLightElement
import icu.windea.pls.lang.psi.light.ParadoxModifierLightElement
import icu.windea.pls.lang.resolve.ParadoxParameterService
import icu.windea.pls.lang.util.ParadoxModifierManager
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptParameter
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.script.psi.ParadoxScriptStringExpressionElement
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxDocumentationManager
 * @see ParadoxDocumentationService
 * @see ParadoxDocumentationTarget
 * @see ParadoxPsiDocumentationTargetProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxDocumentationTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_extra")
        markConfigDirectory("features/codeInsight_extra/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Target Provider & Target Lifecycle

    @Test
    fun psiDocumentationTargetProvider_acceptsParadoxAndRejectsCwt() {
        val provider = ParadoxPsiDocumentationTargetProvider()

        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/00_defs.txt")
        val scriptFile = myFixture.configureByText("00_defs.txt", "my_def = { is_special = yes }")
        val prop = scriptFile.findElementAt(0)!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val target = provider.documentationTarget(prop, prop)
        assertTrue(target is ParadoxDocumentationTarget)
        assertNotNull(target!!.computePresentation().presentableText)
        assertNotNull(target.navigatable)
        assertNotNull(target.computeDocumentation())
        assertSame(prop, (target.createPointer().dereference() as ParadoxDocumentationTarget).element)

        val cwtFile = myFixture.configureByText("sample.cwt", "types = {}")
        val cwtProp = cwtFile.findElementAt(0)!!.parentOfType<CwtProperty>(withSelf = true)!!
        assertNull(provider.documentationTarget(cwtProp, cwtProp))
    }

    // endregion

    // region Script & Definition Documentation

    @Test
    fun compute_definitionWithCommentAndLocalisation_rendersHintAndFullHtml() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_defs_l_english.yml")
        myFixture.configureByText("00_defs_l_english.yml", "l_english:\n my_def: \"My Definition\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/00_defs.txt")
        val file = myFixture.configureByText(
            "00_defs.txt",
            """
            # Definition comment line
            my_def = {
                is_special = yes
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        val defProp = file.findElementAt(file.text.indexOf("my_def"))!!.parentOfType<ParadoxScriptProperty>(withSelf = true)!!

        val hintHtml = ParadoxDocumentationTarget(defProp, defProp).computeDocumentationHint()
        assertNotNull(hintHtml)
        assertTrue(hintHtml!!.contains("my_def"))
        assertTrue(hintHtml.contains("test_def_block"))

        val docSettings = ChronicleSettings.getInstance().state.documentation
        val prevLineComment = docSettings.renderLineComment
        try {
            docSettings.renderLineComment = true
            val fullHtml = ParadoxDocumentationManager.compute(defProp, defProp, hint = false)!!.toString()
            assertTrue(fullHtml.contains("my_def"))
            assertTrue(fullHtml.contains("Definition comment line"))
            assertTrue(fullHtml.contains("My Definition"))
        } finally {
            docSettings.renderLineComment = prevLineComment
        }
    }

    @Test
    fun compute_scriptedVariable_rendersDefinitionAndComment() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        val file = myFixture.configureByText(
            "00_vars.txt",
            """
            # Var comment
            @test_var = 42
            """.trimIndent(),
        )
        val sv = file.findElementAt(file.text.indexOf("test_var"))!!.parentOfType<ParadoxScriptScriptedVariable>(withSelf = true)!!

        val hintHtml = ParadoxDocumentationManager.compute(sv, sv, hint = true)!!.toString()
        assertTrue(hintHtml.contains("@test_var"))
        assertTrue(hintHtml.contains("= 42"))

        val docSettings = ChronicleSettings.getInstance().state.documentation
        val prevLineComment = docSettings.renderLineComment
        try {
            docSettings.renderLineComment = true
            val fullHtml = ParadoxDocumentationManager.compute(sv, sv, hint = false)!!.toString()
            assertTrue(fullHtml.contains("@test_var"))
            assertTrue(fullHtml.contains("= 42"))
            assertTrue(fullHtml.contains("Var comment"))
        } finally {
            docSettings.renderLineComment = prevLineComment
        }
    }

    // endregion

    // region Localisation & Light Elements Documentation

    @Test
    fun compute_localisationProperty_rendersRichTextAndComment() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        val file = myFixture.configureByText(
            "00_test_l_english.yml",
            """
            l_english:
             # Loc comment
             MY_KEY:0 "Hello World"
            """.trimIndent(),
        )
        val prop = file.findElementAt(file.text.indexOf("MY_KEY"))!!.parentOfType<ParadoxLocalisationProperty>(withSelf = true)!!

        val hintHtml = ParadoxDocumentationManager.compute(prop, prop, hint = true)!!.toString()
        assertTrue(hintHtml.contains("MY_KEY"))

        val docSettings = ChronicleSettings.getInstance().state.documentation
        val prevLineComment = docSettings.renderLineComment
        val prevRenderLoc = docSettings.renderLocalisationForLocalisations
        try {
            docSettings.renderLineComment = true
            docSettings.renderLocalisationForLocalisations = true
            val fullHtml = ParadoxDocumentationManager.compute(prop, prop, hint = false)!!.toString()
            assertTrue(fullHtml.contains("MY_KEY"))
            assertTrue(fullHtml.contains("Hello World"))
            assertTrue(fullHtml.contains("Loc comment"))
        } finally {
            docSettings.renderLineComment = prevLineComment
            docSettings.renderLocalisationForLocalisations = prevRenderLoc
        }
    }

    @Test
    fun compute_modifierAndLightElements_rendersDocumentation() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_mods_l_english.yml")
        myFixture.configureByText("00_mods_l_english.yml", "l_english:\n mod_pop_happiness: \"Pop Happiness\"")
        markFileInfo(ParadoxGameType.Stellaris, "common/test_enums/00_enums.txt")
        myFixture.configureByText("00_enums.txt", "alpha_enum")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/test_img_items/00_items.txt")
        val file = myFixture.configureByText("00_items.txt", "item_a = {\n mod_ref = <caret>pop_happiness\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        val expr = ParadoxPsiFileService.findScriptExpression(file, myFixture.caretOffset) as ParadoxScriptStringExpressionElement
        val modifierElement = ParadoxModifierManager.resolveModifier(expr) as ParadoxModifierLightElement
        val modHtml = ParadoxDocumentationManager.compute(modifierElement, expr, hint = false)!!.toString()
        assertTrue(modHtml.contains("pop_happiness"))
        assertTrue(modHtml.contains("Pop Happiness"))

        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/00_defs.txt")
        val defFile = myFixture.configureByText(
            "00_defs.txt",
            "my_def = {\n set_flag = my_flag\n complex_ref = alpha_enum\n}",
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        val dynExpr = defFile.findElementAt(defFile.text.indexOf("my_flag"))!!.parentOfType<ParadoxScriptStringExpressionElement>(withSelf = true)!!
        val dynResolved = dynExpr.reference!!.resolve() as ParadoxDynamicValueLightElement
        val dynHtml = ParadoxDocumentationManager.compute(dynResolved, dynExpr, hint = false)!!.toString()
        assertTrue(dynHtml.contains("my_flag"))
        assertTrue(dynHtml.contains("test_flag"))
        assertEquals("my_flag", dynResolved.name)

        val enumExpr = defFile.findElementAt(defFile.text.indexOf("alpha_enum"))!!.parentOfType<ParadoxScriptStringExpressionElement>(withSelf = true)!!
        val enumResolved = enumExpr.reference!!.resolve() as ParadoxComplexEnumValueLightElement
        val enumHtml = ParadoxDocumentationManager.compute(enumResolved, enumExpr, hint = false)!!.toString()
        assertTrue(enumHtml.contains("alpha_enum"))
        assertTrue(enumHtml.contains("test_complex_enum"))
        assertEquals("alpha_enum", enumResolved.name)
    }

    @Test
    fun compute_parameterAndQuickDocService_rendersParameterInfo() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/00_effects.txt")
        val effFile = myFixture.configureByText(
            "00_effects.txt",
            $$"""
            my_effect = {
                $PARAM$ = yes
            }
            """.trimIndent(),
        )
        val paramOffset = effFile.text.indexOf("PARAM")
        val paramPsi = effFile.findElementAt(paramOffset)!!.parentOfType<ParadoxScriptParameter>(withSelf = true)!!
        val paramLight = ParadoxParameterService.resolveParameter(paramPsi)
        assertNotNull("Expected a resolved parameter light element", paramLight)
        val html = ParadoxDocumentationManager.compute(paramLight!!, effFile, hint = false)!!.toString()
        assertTrue(html.contains("PARAM"))

        // QuickDocTextService returns empty list cleanly for unannotated element
        assertTrue(ParadoxDocumentationService.listQuickDocText(effFile).isEmpty())
        assertNull(ParadoxDocumentationService.getQuickDocText(effFile))
    }

    // endregion
}
