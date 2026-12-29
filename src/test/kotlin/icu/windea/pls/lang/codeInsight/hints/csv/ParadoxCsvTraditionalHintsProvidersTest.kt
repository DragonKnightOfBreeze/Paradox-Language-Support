package icu.windea.pls.lang.codeInsight.hints.csv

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
import icu.windea.pls.test.collectMatrixFailures
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.lang.reflect.Proxy

/**
 * @see ParadoxComplexEnumValueHintTextHintsProvider
 * @see ParadoxDefinitionReferenceHintTextHintsProvider
 * @see ParadoxDynamicValueHintTextHintsProvider
 */
@Suppress("UnstableApiUsage")
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxCsvTraditionalHintsProvidersTest : BasePlatformTestCase(), ChronicleTestScope {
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
    fun complexEnumValueHintText_resolvedAndUnresolvedColumns() {
        markFileInfo(ParadoxGameType.Stellaris, "common/hint_tags/00_tags.txt")
        myFixture.configureByText("00_tags.txt", "tag_alpha")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_tags_l_english.yml")
        myFixture.configureByText("00_tags_l_english.yml", "l_english:\n tag_alpha: \"Alpha Tag\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_csv/00_rows.csv")
        myFixture.configureByText(
            "00_rows.csv",
            "id;target_ref;enum_ref;dyn_ref\nr1;t1;tag_alpha;d1\nr2;t1;tag_missing;d1",
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val hints = collectHints(ParadoxComplexEnumValueHintTextHintsProvider())
        assertEquals(1, hints.size)
        assertTrue(hints.single().presentation.toString().contains("Alpha Tag"))
    }

    // endregion

    // region DefinitionReferenceHintText

    @Test
    fun definitionReferenceHintText_resolvedAndUnresolvedColumns() {
        markFileInfo(ParadoxGameType.Stellaris, "common/hint_targets/00_targets.txt")
        myFixture.configureByText("00_targets.txt", "target_one = { is_s1 = yes }")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_targets_l_english.yml")
        myFixture.configureByText("00_targets_l_english.yml", "l_english:\n target_one: \"Target One Label\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_csv/00_rows.csv")
        myFixture.configureByText(
            "00_rows.csv",
            "id;target_ref;enum_ref;dyn_ref\nr1;target_one;e1;d1\nr2;target_missing;e1;d1",
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val hints = collectHints(ParadoxDefinitionReferenceHintTextHintsProvider())
        assertEquals(1, hints.size)
        assertTrue(hints.single().presentation.toString().contains("Target One Label"))
    }

    // endregion

    // region DynamicValueHintText

    @Test
    fun dynamicValueHintText_resolvedAndUnresolvedColumns() {
        markFileInfo(ParadoxGameType.Stellaris, "common/hint_items/00_items.txt")
        myFixture.configureByText("00_items.txt", "item_a = { dyn_set = dyn_alpha }")
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_dyn_l_english.yml")
        myFixture.configureByText("00_dyn_l_english.yml", "l_english:\n dyn_alpha: \"Dynamic Alpha\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/hint_csv/00_rows.csv")
        myFixture.configureByText(
            "00_rows.csv",
            "id;target_ref;enum_ref;dyn_ref\nr1;t1;e1;dyn_alpha\nr2;t1;e1;dyn_missing",
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val hints = collectHints(ParadoxDynamicValueHintTextHintsProvider())
        assertEquals(1, hints.size)
        assertTrue(hints.single().presentation.toString().contains("Dynamic Alpha"))
    }

    @Test
    fun csvHintTextProviders_multiGameTypesSupported() = collectMatrixFailures {
        for (gameType in listOf(ParadoxGameType.Stellaris, ParadoxGameType.Vic3, ParadoxGameType.Ck3)) {
            runCase(gameType.id) {
                initInjectedConfigGroups(project, gameType)
                markFileInfo(gameType, "common/hint_tags/00_tags.txt")
                myFixture.configureByText("00_tags.txt", "tag_alpha")
                markFileInfo(gameType, "common/hint_targets/00_targets.txt")
                myFixture.configureByText("00_targets.txt", "target_one = { is_s1 = yes }")
                markFileInfo(gameType, "common/hint_items/00_items.txt")
                myFixture.configureByText("00_items.txt", "item_a = { dyn_set = dyn_alpha }")
                markFileInfo(gameType, "localisation/english/00_matrix_l_english.yml")
                myFixture.configureByText(
                    "00_matrix_l_english.yml",
                    "l_english:\n tag_alpha: \"Alpha Tag\"\n target_one: \"Target One\"\n dyn_alpha: \"Dynamic Alpha\"",
                )
                IndexingTestUtil.waitUntilIndexesAreReady(project)

                markFileInfo(gameType, "common/hint_csv/00_rows.csv")
                myFixture.configureByText("00_rows.csv", "id;target_ref;enum_ref;dyn_ref\nr1;target_one;tag_alpha;dyn_alpha")
                IndexingTestUtil.waitUntilIndexesAreReady(project)

                assertEquals(1, collectHints(ParadoxDefinitionReferenceHintTextHintsProvider()).size)
                assertEquals(1, collectHints(ParadoxComplexEnumValueHintTextHintsProvider()).size)
                assertEquals(1, collectHints(ParadoxDynamicValueHintTextHintsProvider()).size)
            }
        }
    }

    // endregion
}
