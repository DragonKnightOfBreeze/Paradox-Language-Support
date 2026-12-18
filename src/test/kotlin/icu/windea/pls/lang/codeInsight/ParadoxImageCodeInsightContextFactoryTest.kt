package icu.windea.pls.lang.codeInsight

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.script.common.MissingImageInspection
import icu.windea.pls.lang.util.ParadoxConfigManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptStringExpressionElement
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxImageCodeInsightContextFactory
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxImageCodeInsightContextFactoryTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_extra")
        markConfigDirectory("features/codeInsight_extra/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Definition Context

    @Test
    fun fromDefinition_buildsImageAndGeneratedModifierIconInfos() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_img_items/item.txt")
        myFixture.configureByText("item.txt", "<caret>item_a = {}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val definition = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>()!!
        val context = ParadoxImageCodeInsightContextFactory.fromDefinition(definition)

        assertNotNull(context)
        context!!
        assertEquals(ParadoxImageCodeInsightContext.Type.Definition, context.type)
        assertEquals("item_a", context.name)
        assertEquals(
            listOf(
                ParadoxImageCodeInsightInfo.Type.Required to "gfx/req/item_a.dds",
                ParadoxImageCodeInsightInfo.Type.Primary to "gfx/pri/item_a.dds",
                ParadoxImageCodeInsightInfo.Type.Optional to "gfx/opt/item_a.dds",
                ParadoxImageCodeInsightInfo.Type.GeneratedModifierIcon to "gfx/interface/icons/modifiers/mod_test_img_item_a_bonus",
            ),
            context.infos.map { it.type to it.filePath },
        )
        assertTrue(context.infos.all { it.check && it.missing })
    }

    @Test
    fun fromDefinition_respectsMissingImageInspectionOptions() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_img_items/item.txt")
        myFixture.configureByText("item.txt", "<caret>item_a = {}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val definition = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>()!!

        myFixture.enableInspections(MissingImageInspection().apply {
            checkForDefinitions = true
            checkPrimaryForDefinitions = false
            checkOptionalForDefinitions = false
            checkGeneratedModifierIconsForDefinitions = false
        })
        val disabled = ParadoxImageCodeInsightContextFactory.fromDefinition(definition, fromInspection = true)!!
        assertEquals(true, disabled.infos.first { it.type == ParadoxImageCodeInsightInfo.Type.Required }.check)
        assertEquals(false, disabled.infos.first { it.type == ParadoxImageCodeInsightInfo.Type.Primary }.check)
        assertEquals(false, disabled.infos.first { it.type == ParadoxImageCodeInsightInfo.Type.Optional }.check)
        assertEquals(false, disabled.infos.first { it.type == ParadoxImageCodeInsightInfo.Type.GeneratedModifierIcon }.check)

        myFixture.enableInspections(MissingImageInspection().apply {
            checkForDefinitions = false
        })
        assertNull(ParadoxImageCodeInsightContextFactory.fromDefinition(definition, fromInspection = true))
    }

    // endregion

    // region Modifier, Expression & File Context

    @Test
    fun fromModifier_modifierConfig_buildsModifierContext_andNonModifierReturnsNull() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_img_items/item.txt")
        myFixture.configureByText("item.txt", "item_a = {\n    mod_ref = <caret>pop_happiness\n    plain_ref = foo\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val modElement = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptStringExpressionElement>()!!
        val modConfig = ParadoxConfigManager.getConfigs(modElement).first()
        val modContext = ParadoxImageCodeInsightContextFactory.fromModifier(modElement, modConfig)

        assertNotNull(modContext)
        modContext!!
        assertEquals(ParadoxImageCodeInsightContext.Type.Modifier, modContext.type)
        assertEquals("pop_happiness", modContext.name)
        assertEquals(ParadoxImageCodeInsightInfo.Type.ModifierIcon, modContext.infos.single().type)
        assertEquals("gfx/interface/icons/modifiers/mod_pop_happiness", modContext.infos.single().filePath)

        val plainOffset = myFixture.file.text.indexOf("foo")
        val plainElement = myFixture.file.findElementAt(plainOffset)?.parentOfType<ParadoxScriptStringExpressionElement>()!!
        val plainConfig = ParadoxConfigManager.getConfigs(plainElement).first()
        assertNull(ParadoxImageCodeInsightContextFactory.fromModifier(plainElement, plainConfig))
    }

    @Test
    fun fromExpression_and_fromFile_handleParameterizedAndSorting() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_img_items/item.txt")
        myFixture.configureByText(
            "item.txt",
            """
            item_a = {
                mod_ref = pop_happiness
                mod_ref = ${"$"}PARAM$
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val fileContext = ParadoxImageCodeInsightContextFactory.fromFile(myFixture.file)
        assertNotNull(fileContext)
        fileContext!!
        assertEquals(ParadoxImageCodeInsightContext.Type.File, fileContext.type)
        assertEquals(
            listOf(ParadoxImageCodeInsightContext.Type.Definition, ParadoxImageCodeInsightContext.Type.Modifier),
            fileContext.children.map { it.type },
        )

        val paramOffset = myFixture.file.text.indexOf("\$PARAM$")
        val paramElement = myFixture.file.findElementAt(paramOffset)?.parentOfType<ParadoxScriptStringExpressionElement>()!!
        assertNull(ParadoxImageCodeInsightContextFactory.fromExpression(paramElement))

        markFileInfo(ParadoxGameType.Stellaris, "localisation/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml", "l_english:\n KEY:0 \"val\"")
        assertNull(ParadoxImageCodeInsightContextFactory.fromFile(myFixture.file))
    }

    // endregion
}
