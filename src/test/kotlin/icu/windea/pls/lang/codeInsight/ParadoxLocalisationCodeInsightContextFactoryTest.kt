package icu.windea.pls.lang.codeInsight

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.inspections.script.common.MissingLocalisationInspection
import icu.windea.pls.lang.util.ParadoxConfigManager
import icu.windea.pls.lang.util.ParadoxLocaleManager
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
 * @see ParadoxLocalisationCodeInsightContextFactory
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationCodeInsightContextFactoryTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight")
        markConfigDirectory("features/codeInsight/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun englishLocale() = listOf(ParadoxLocaleManager.getLocaleConfig("l_english")!!)

    // region Context Factory Resolution

    @Test
    fun fromModifier_modifierConfig_buildsModifierContext() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_loc_items/test.txt")
        myFixture.configureByText("test.txt", "item_a = {\n    mod_ref = <caret>pop_happiness\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val element = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptStringExpressionElement>()!!
        val config = ParadoxConfigManager.getConfigs(element).first()
        val context = ParadoxLocalisationCodeInsightContextFactory.fromModifier(element, config, locales = englishLocale())

        assertNotNull(context)
        context!!
        assertEquals(ParadoxLocalisationCodeInsightContext.Type.Modifier, context.type)
        assertEquals("pop_happiness", context.name)
        assertEquals(
            listOf(
                ParadoxLocalisationCodeInsightInfo.Type.ModifierName to "mod_pop_happiness",
                ParadoxLocalisationCodeInsightInfo.Type.ModifierDesc to "mod_pop_happiness_desc",
            ),
            context.infos.map { it.type to it.name },
        )
    }

    @Test
    fun fromModifier_nonModifierConfig_returnsNull() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_loc_items/test.txt")
        myFixture.configureByText("test.txt", "item_a = {\n    title = <caret>MY_TITLE\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val element = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptStringExpressionElement>()!!
        val config = ParadoxConfigManager.getConfigs(element).first()
        val context = ParadoxLocalisationCodeInsightContextFactory.fromModifier(element, config, locales = englishLocale())

        assertNull(context)
    }

    @Test
    fun fromExpression_localisationReference_fallsThroughFromModifierToFromReference() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_loc_items/test.txt")
        myFixture.configureByText("test.txt", "item_a = {\n    title = <caret>MY_TITLE\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val element = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptStringExpressionElement>()!!
        val context = ParadoxLocalisationCodeInsightContextFactory.fromExpression(element, locales = englishLocale(), forReference = true)

        assertNotNull(context)
        context!!
        assertEquals(ParadoxLocalisationCodeInsightContext.Type.LocalisationReference, context.type)
        assertEquals("MY_TITLE", context.name)
        assertEquals(1, context.infos.size)
        assertTrue(context.infos.single().missing)
    }

    @Test
    fun fromReference_syncedLocalisation_marksExistingAsNotMissing() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation_synced/test_synced.yml")
        myFixture.configureByText("test_synced.yml", "l_english:\n SYNCED_KEY:0 \"Synced\"")

        markFileInfo(ParadoxGameType.Stellaris, "common/test_loc_items/test.txt")
        myFixture.configureByText("test.txt", "item_a = {\n    synced_title = <caret>SYNCED_KEY\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val element = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptStringExpressionElement>()!!
        val config = ParadoxConfigManager.getConfigs(element).first()
        val context = ParadoxLocalisationCodeInsightContextFactory.fromReference(element, config, locales = englishLocale())

        assertNotNull(context)
        context!!
        assertEquals(ParadoxLocalisationCodeInsightContext.Type.SyncedLocalisationReference, context.type)
        assertFalse(context.infos.single().missing)
    }

    @Test
    fun fromDefinition_primaryDisabled_doesNotCheckPrimary() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_loc_items/test.txt")
        myFixture.configureByText("test.txt", "<caret>item_a = {}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val definition = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>()!!
        myFixture.enableInspections(MissingLocalisationInspection().apply {
            checkForDefinitions = true
            checkPrimaryForDefinitions = false
            checkOptionalForDefinitions = false
        })
        val context = ParadoxLocalisationCodeInsightContextFactory.fromDefinition(definition, locales = englishLocale(), fromInspection = true)!!
        val primaryInfo = context.infos.first { it.type == ParadoxLocalisationCodeInsightInfo.Type.Primary }
        assertFalse(primaryInfo.check)
    }

    @Test
    fun fromDefinition_primaryEnabled_checksPrimary() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_loc_items/test.txt")
        myFixture.configureByText("test.txt", "<caret>item_a = {}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val definition = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>()!!
        myFixture.enableInspections(MissingLocalisationInspection().apply {
            checkForDefinitions = true
            checkPrimaryForDefinitions = true
            checkOptionalForDefinitions = false
        })
        val context = ParadoxLocalisationCodeInsightContextFactory.fromDefinition(definition, locales = englishLocale(), fromInspection = true)!!
        val primaryInfo = context.infos.first { it.type == ParadoxLocalisationCodeInsightInfo.Type.Primary }
        assertTrue(primaryInfo.check)
    }

    // endregion
}
