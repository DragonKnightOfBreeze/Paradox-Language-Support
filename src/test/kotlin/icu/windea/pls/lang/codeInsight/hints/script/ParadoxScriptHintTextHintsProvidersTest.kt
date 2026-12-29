package icu.windea.pls.lang.codeInsight.hints.script

import com.intellij.codeInsight.hints.InlayHintsSink
import com.intellij.codeInsight.hints.presentation.InlayPresentation
import com.intellij.psi.SyntaxTraverser
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.codeInsight.hints.ParadoxHintsProvider
import icu.windea.pls.lang.codeInsight.hints.ParadoxHintsSettings
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.lang.reflect.Proxy

/**
 * @see ParadoxComplexEnumValueHintTextHintsProvider
 * @see ParadoxDefinitionHintTextHintsProvider
 * @see ParadoxDefinitionReferenceHintTextHintsProvider
 * @see ParadoxDynamicValueHintTextHintsProvider
 * @see ParadoxScriptedVariableHintTextHintsProvider
 */
@Suppress("UnstableApiUsage")
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptHintTextHintsProvidersTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private data class CollectedHint(val offset: Int, val presentation: InlayPresentation)

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_hints")
        markConfigDirectory("features/codeInsight_hints/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun collectHints(provider: ParadoxHintsProvider, settings: ParadoxHintsSettings = provider.createSettings()): List<CollectedHint> {
        val result = mutableListOf<CollectedHint>()
        val sink = Proxy.newProxyInstance(
            InlayHintsSink::class.java.classLoader,
            arrayOf(InlayHintsSink::class.java),
        ) { _, method, args ->
            if (method.name == "addInlineElement" && args != null) {
                val offset = args[0] as Int
                val presentation = args.filterIsInstance<InlayPresentation>().firstOrNull()
                if (presentation != null) result += CollectedHint(offset, presentation)
            }
            Unit
        } as InlayHintsSink
        val collector = provider.getCollectorFor(myFixture.file, myFixture.editor, settings, sink) ?: return emptyList()
        SyntaxTraverser.psiTraverser(myFixture.file).forEach { element ->
            collector.collect(element, myFixture.editor, sink)
        }
        return result
    }

    // region ComplexEnumValueHintText

    @Test
    fun complexEnumValueHintText_collectsPresentableLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "common/hint_tags/00_tags.txt")
        myFixture.configureByText("00_tags.txt", "tag_alpha")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_tags_l_english.yml")
        myFixture.configureByText("00_tags_l_english.yml", "l_english:\n tag_alpha: \"Alpha Tag\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_items/00_items.txt")
        myFixture.configureByText("00_items.txt", "item_a = {\n enum_ref = tag_alpha\n enum_ref = tag_missing\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val hints = collectHints(ParadoxComplexEnumValueHintTextHintsProvider())
        assertEquals(1, hints.size)
        assertTrue(hints.single().presentation.toString().contains("Alpha Tag"))
    }

    // endregion

    // region DefinitionHintText & DefinitionReferenceHintText

    @Test
    fun definitionHintText_collectsPrimaryLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_items_l_english.yml")
        myFixture.configureByText("00_items_l_english.yml", "l_english:\n item_a: \"Item Alpha Label\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_items/00_items.txt")
        myFixture.configureByText("00_items.txt", "item_a = {}\nitem_no_loc = {}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val hints = collectHints(ParadoxDefinitionHintTextHintsProvider())
        assertEquals(1, hints.size)
        assertTrue(hints.single().presentation.toString().contains("Item Alpha Label"))
    }

    @Test
    fun definitionHintText_prefersExtendedHintOverPrimaryLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_items_l_english.yml")
        myFixture.configureByText("00_items_l_english.yml", "l_english:\n item_ext: \"Item Extended Primary\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_items/00_items.txt")
        myFixture.configureByText("00_items.txt", "item_ext = {}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val hints = collectHints(ParadoxDefinitionHintTextHintsProvider())
        assertEquals(1, hints.size)
        assertTrue(hints.single().presentation.toString().contains("Extended Hint Label"))
    }

    @Test
    fun definitionReferenceHintText_collectsTargetLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "common/hint_targets/00_targets.txt")
        myFixture.configureByText("00_targets.txt", "target_one = { is_s1 = yes }")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_targets_l_english.yml")
        myFixture.configureByText("00_targets_l_english.yml", "l_english:\n target_one: \"Target One Text\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_items/00_items.txt")
        myFixture.configureByText("00_items.txt", "item_a = {\n target_ref = target_one\n target_ref = missing_target\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val hints = collectHints(ParadoxDefinitionReferenceHintTextHintsProvider())
        assertEquals(1, hints.size)
        assertTrue(hints.single().presentation.toString().contains("Target One Text"))
    }

    // endregion

    // region DynamicValueHintText & ScriptedVariableHintText

    @Test
    fun dynamicValueHintText_collectsDynamicValueLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_dyn_l_english.yml")
        myFixture.configureByText("00_dyn_l_english.yml", "l_english:\n dyn_alpha: \"Dynamic Alpha\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_items/00_items.txt")
        myFixture.configureByText("00_items.txt", "item_a = {\n dyn_set = dyn_alpha\n dyn_ref = dyn_alpha\n dyn_ref = dyn_missing\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val hints = collectHints(ParadoxDynamicValueHintTextHintsProvider())
        assertTrue(hints.isNotEmpty())
        assertTrue(hints.all { it.presentation.toString().contains("Dynamic Alpha") })
    }

    @Test
    fun scriptedVariableHintText_collectsSameNameLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_sv_l_english.yml")
        myFixture.configureByText("00_sv_l_english.yml", "l_english:\n my_sv: \"My Scripted Var\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        myFixture.configureByText("00_vars.txt", "@my_sv = 1\n@other_sv = 2")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val hints = collectHints(ParadoxScriptedVariableHintTextHintsProvider())
        assertEquals(1, hints.size)
        assertTrue(hints.single().presentation.toString().contains("My Scripted Var"))
    }

    @Test
    fun extendedHintText_prefersExtendedConfigsAcrossTargetTypes() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_ext_vars.txt")
        myFixture.configureByText("00_ext_vars.txt", "@sv_ext = 1")
        assertEquals(1, collectHints(ParadoxScriptedVariableHintTextHintsProvider()).size)
        assertTrue(collectHints(ParadoxScriptedVariableHintTextHintsProvider()).single().presentation.toString().contains("Extended Scripted Var Hint"))

        markFileInfo(ParadoxGameType.Stellaris, "common/game_rules/00_rules.txt")
        myFixture.configureByText("00_rules.txt", "rule_ext = {}")
        val ruleHints = collectHints(ParadoxDefinitionHintTextHintsProvider())
        assertEquals(1, ruleHints.size)
        assertTrue(ruleHints.single().presentation.toString().contains("Extended Game Rule Hint"))

        markFileInfo(ParadoxGameType.Stellaris, "common/on_actions/00_actions.txt")
        myFixture.configureByText("00_actions.txt", "on_action_ext = {}")
        val actionHints = collectHints(ParadoxDefinitionHintTextHintsProvider())
        assertEquals(1, actionHints.size)
        assertTrue(actionHints.single().presentation.toString().contains("Extended On Action Hint"))

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_tags/00_ext_tags.txt")
        myFixture.configureByText("00_ext_tags.txt", "tag_ext")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_items/00_ext_items.txt")
        myFixture.configureByText("00_ext_items.txt", "item_a = {\n enum_ref = tag_ext\n dyn_set = dyn_ext\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val enumHints = collectHints(ParadoxComplexEnumValueHintTextHintsProvider())
        assertEquals(1, enumHints.size)
        assertTrue(enumHints.single().presentation.toString().contains("Extended Enum Tag Hint"))

        val dynHints = collectHints(ParadoxDynamicValueHintTextHintsProvider())
        assertEquals(1, dynHints.size)
        assertTrue(dynHints.single().presentation.toString().contains("Extended Dynamic Value Hint"))
    }

    @Test
    fun hintText_skipsParameterizedNames() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_param_vars.txt")
        myFixture.configureByText("00_param_vars.txt", "@\$PARAM\$ = 1")
        assertTrue(collectHints(ParadoxScriptedVariableHintTextHintsProvider()).isEmpty())

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_items/00_param_items.txt")
        myFixture.configureByText("00_param_items.txt", "item_a = {\n enum_ref = tag_\$PARAM\$\n dyn_set = dyn_\$PARAM\$\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        assertTrue(collectHints(ParadoxComplexEnumValueHintTextHintsProvider()).isEmpty())
        assertTrue(collectHints(ParadoxDynamicValueHintTextHintsProvider()).isEmpty())
    }

    // endregion
}
