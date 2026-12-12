package icu.windea.pls.ai.matrix

import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ai.context.AiContextManager
import icu.windea.pls.ai.localisation.LocalisationAiManager
import icu.windea.pls.ai.localisation.context.LocalisationAiContextContributorRegistry
import icu.windea.pls.ai.localisation.context.LocalisationAiContextOptions
import icu.windea.pls.ai.localisation.context.LocalisationAiContextRequest
import icu.windea.pls.ai.localisation.context.LocalisationAiContextSections
import icu.windea.pls.ai.localisation.context.LocalisationAiMemoryAnchor
import icu.windea.pls.ai.localisation.model.LocalisationAiOptions
import icu.windea.pls.core.runSmartReadAction
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.lang.search.ParadoxDefinitionSearch
import icu.windea.pls.lang.search.util.withSearchScope
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxRootInfo
import icu.windea.pls.test.ChronicleTestScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 多文件本地化测试数据集（`ai/stellaris_localisation/`、`ai/hoi4_localisation/`、`ai/vic3_localisation/`）上下文提取与规则联动集成测试。
 *
 * @see AiTestDatasets.STELLARIS_LOCALISATION
 * @see AiTestDatasets.HOI4_LOCALISATION
 * @see AiTestDatasets.VIC3_LOCALISATION
 * @see AiContextManager
 * @see LocalisationAiManager
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class LocalisationAiDatasetContextTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @After
    fun doTearDown() {
        clearIntegrationTest()
    }

    @Test
    fun stellarisDataset_extractsModMetadataDefinitionsCrossLocaleAndAllRichTextSyntax() {
        val loaded = AiTestMatrixSupport.loadDataset(myFixture, this, AiTestDatasets.STELLARIS_LOCALISATION)

        // 1. 验证 Injected 根信息与 .config/stellaris/ai_test_types.cwt 已生效
        Assert.assertTrue(loaded.rootInfo is ParadoxRootInfo.Injected)
        Assert.assertEquals(ParadoxGameType.Stellaris, loaded.rootInfo.gameType)

        runSmartReadAction {
            val selector = ParadoxDefinitionSearch.selector(project, loaded.targetFile)
                .withSearchScope(GlobalSearchScope.projectScope(project))
            val traitDef = ParadoxDefinitionSearch.searchElement("trait_psionic_echo", "trait", selector).find()
            Assert.assertNotNull("Expected custom CWT trait definition to resolve", traitDef)
            Assert.assertEquals("trait", traitDef?.definitionInfo?.type)

            val edictDef = ParadoxDefinitionSearch.searchElement("neural_archive", "edict", selector).find()
            Assert.assertNotNull("Expected custom CWT edict definition to resolve", edictDef)
            Assert.assertEquals("edict", edictDef?.definitionInfo?.type)

            val conceptDef = ParadoxDefinitionSearch.searchElement("concept_neural_archive", "game_concept", selector).find()
            Assert.assertNotNull("Expected custom CWT game_concept definition to resolve", conceptDef)

            val buildingDef = ParadoxDefinitionSearch.searchElement("building_shroud_conduit", "building", selector).find()
            Assert.assertNotNull("Expected custom CWT building definition to resolve", buildingDef)

            val jobDef = ParadoxDefinitionSearch.searchElement("chronicle_archivist", "job", selector).find()
            Assert.assertNotNull("Expected custom CWT job definition to resolve", jobDef)

            val perkDef = ParadoxDefinitionSearch.searchElement("ap_psionic_echoes", "ascension_perk", selector).find()
            Assert.assertNotNull("Expected custom CWT ascension_perk definition to resolve", perkDef)

            val eventDef = ParadoxDefinitionSearch.searchElement("ai_chronicle.1", "event", selector).find()
            Assert.assertNotNull("Expected custom CWT event definition to resolve", eventDef)
        }

        // 2. 验证中间批（排除首尾邻近条目）完整提取元信息、命名空间、邻近条目、跨语言参考、参数/概念解析与富文本语法提示
        val processable = loaded.allProcessableContexts()
        Assert.assertEquals(9, processable.size)
        val middleBatch = processable.subList(1, processable.size - 1) // trait_psionic_echo .. ai_chronicle.1.desc

        val contextResult = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = loaded.targetFile,
                    allContexts = processable,
                    batchContexts = middleBatch,
                    targetLocale = loaded.dataset.resolveTargetLocale(),
                    memoryAnchors = listOf(LocalisationAiMemoryAnchor("ai_fixture_intro", "编年史星区简报", "Chronicle Sector Bulletin")),
                    options = LocalisationAiContextOptions(
                        neighborWindowSize = 1,
                        maxReferenceEntries = 5,
                        maxMemoryAnchors = 3,
                        maxContextChars = 12_000,
                        maxEstimatedTokens = 3_600,
                    ),
                ),
                contributors = LocalisationAiContextContributorRegistry.entries,
            )
        }

        val contextText = contextResult.formatSections(
            LocalisationAiContextSections.METADATA,
            LocalisationAiContextSections.CONTEXT,
            LocalisationAiContextSections.MEMORY,
        )
        Assert.assertTrue(contextText.contains("Stellaris (stellaris)"))
        Assert.assertFalse(contextText.contains("- Mod:"))
        Assert.assertTrue(contextText.contains("localisation/simp_chinese/ai_fixture_l_simp_chinese.yml"))
        Assert.assertTrue(contextText.contains("trait_*"))
        Assert.assertTrue(contextText.contains("edict_*"))
        Assert.assertTrue(contextText.contains("`_desc`"))
        Assert.assertTrue(contextText.contains("`_tt`"))
        Assert.assertTrue(contextText.contains("[before] ai_fixture_intro:"))
        Assert.assertTrue(contextText.contains("[after] ai_fixture_outro:"))
        Assert.assertFalse(
            "Target locale [l_english] must not leak into other-locale references:\n$contextText",
            contextText.contains("Reference texts in other locales:"),
        )
        Assert.assertFalse(
            "Target locale entry [l_english] trait_psionic_echo must not leak:\n$contextText",
            contextText.contains("[l_english] trait_psionic_echo:"),
        )
        Assert.assertTrue(contextText.contains("ai_fixture_intro: \"编年史星区简报\" -> \"Chronicle Sector Bulletin\""))
        Assert.assertTrue("Missing resolved cascade parameter:\n$contextText", contextText.contains("ai_param_hop1:"))
        Assert.assertTrue("Missing resolved scripted variable:\n$contextText", contextText.contains("@ai_archive_cap = 250"))
        Assert.assertTrue("Missing resolved alias concept:\n$contextText", contextText.contains("concept_psionic_echo:"))
        Assert.assertTrue("Missing resolved concept override:\n$contextText", contextText.contains("ai_concept_archive_override_tt:"))

        val syntaxIds = contextResult.itemsFor(LocalisationAiContextSections.SYNTAX_NOTES).map { it.id }.toSet()
        val expectedSyntaxIds = loaded.dataset.expectedRichTextFeatures.map { "localisation.syntax.${it.id}" }.toSet()
        Assert.assertEquals(expectedSyntaxIds, syntaxIds)

        // 3. 验证超长单条（edict_neural_archive_desc）会在小阈值分块策略下独立成块
        val chunks = LocalisationAiManager.chunkContexts(
            processable,
            LocalisationAiOptions(
                chunkMaxEntries = 4,
                chunkMaxChars = 220,
                chunkMaxEstimatedTokens = 100,
            ),
        )
        Assert.assertTrue("Expected multi-chunk split, got ${chunks.size}", chunks.size >= 3)
        val oversizedChunk = chunks.firstOrNull { chunk -> chunk.any { it.key == "edict_neural_archive_desc" } }
        Assert.assertNotNull(oversizedChunk)
        Assert.assertEquals(listOf("edict_neural_archive_desc"), oversizedChunk!!.map { it.key })
    }

    @Test
    fun hoi4Dataset_extractsFocusEventDefinitionsParametersAndRichText() {
        val loaded = AiTestMatrixSupport.loadDataset(myFixture, this, AiTestDatasets.HOI4_LOCALISATION)

        Assert.assertTrue(loaded.rootInfo is ParadoxRootInfo.Injected)
        Assert.assertEquals(ParadoxGameType.Hoi4, loaded.rootInfo.gameType)

        runSmartReadAction {
            val selector = ParadoxDefinitionSearch.selector(project, loaded.targetFile)
                .withSearchScope(GlobalSearchScope.projectScope(project))
            val focusDef = ParadoxDefinitionSearch.searchElement("emp_reikland_muster", "focus", selector).find()
            Assert.assertNotNull("Expected HOI4 focus definition to resolve", focusDef)

            val eventDef = ParadoxDefinitionSearch.searchElement("old_world.1", "event", selector).find()
            Assert.assertNotNull("Expected HOI4 country_event definition to resolve", eventDef)

            val newsDef = ParadoxDefinitionSearch.searchElement("old_world.2", "event", selector).find()
            Assert.assertNotNull("Expected HOI4 news_event definition to resolve", newsDef)
        }

        val processable = loaded.allProcessableContexts()
        Assert.assertEquals(11, processable.size)
        val batch = processable.filter { it.key == "emp_reikland_muster_desc" || it.key == "old_world.1.d" }

        val contextResult = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = loaded.targetFile,
                    allContexts = processable,
                    batchContexts = batch,
                    targetLocale = loaded.dataset.resolveTargetLocale(),
                    options = LocalisationAiContextOptions(
                        maxContextChars = 8_000,
                        maxEstimatedTokens = 2_400,
                    ),
                ),
                contributors = LocalisationAiContextContributorRegistry.entries,
            )
        }

        val contextText = contextResult.formatSections(LocalisationAiContextSections.METADATA, LocalisationAiContextSections.CONTEXT)
        Assert.assertTrue(contextText.contains("Hearts of Iron IV (hoi4)"))
        Assert.assertFalse(contextText.contains("- Mod:"))
        Assert.assertTrue("Missing resolved HOI4 parameter:\n$contextText", contextText.contains("emp_imperial_decree_term: \"Reikland Martial Writ\""))
        Assert.assertFalse(
            "Target locale [l_english] must not leak into other-locale references:\n$contextText",
            contextText.contains("Reference texts in other locales:"),
        )
        Assert.assertFalse(
            "Target locale [l_english] emp_reikland_muster_desc must not leak:\n$contextText",
            contextText.contains("[l_english] emp_reikland_muster_desc:"),
        )

        val syntaxIds = contextResult.itemsFor(LocalisationAiContextSections.SYNTAX_NOTES).map { it.id }.toSet()
        Assert.assertTrue("localisation.syntax.parameter" in syntaxIds)
        Assert.assertTrue("localisation.syntax.command" in syntaxIds)
    }

    @Test
    fun vic3Dataset_extractsMetadataConceptsTextFormatsAndParameters() {
        val loaded = AiTestMatrixSupport.loadDataset(myFixture, this, AiTestDatasets.VIC3_LOCALISATION)

        Assert.assertTrue(loaded.rootInfo is ParadoxRootInfo.Injected)
        Assert.assertEquals(ParadoxGameType.Vic3, loaded.rootInfo.gameType)

        runSmartReadAction {
            val selector = ParadoxDefinitionSearch.selector(project, loaded.targetFile)
                .withSearchScope(GlobalSearchScope.projectScope(project))
            val charter = ParadoxDefinitionSearch.searchElement("concept_stormwind_charter", "game_concept", selector).find()
            Assert.assertNotNull("Expected Vic3 game_concept definition to resolve", charter)
        }

        val processable = loaded.allProcessableContexts()
        Assert.assertEquals(8, processable.size)
        val batch = processable.filter { it.key.startsWith("azeroth_") && it.key != "azeroth_sunwell_edict" }

        val contextResult = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = loaded.targetFile,
                    allContexts = processable,
                    batchContexts = batch,
                    targetLocale = loaded.dataset.resolveTargetLocale(),
                    options = LocalisationAiContextOptions(
                        maxContextChars = 8_000,
                        maxEstimatedTokens = 2_400,
                    ),
                ),
                contributors = LocalisationAiContextContributorRegistry.entries,
            )
        }

        val contextText = contextResult.formatSections(LocalisationAiContextSections.METADATA, LocalisationAiContextSections.CONTEXT)
        Assert.assertTrue(contextText.contains("Victoria 3 (vic3)"))
        Assert.assertFalse(contextText.contains("- Mod:"))
        Assert.assertTrue(contextText.contains("localization/simp_chinese/azeroth_l_simp_chinese.yml"))
        Assert.assertTrue("Missing resolved Vic3 parameter:\n$contextText", contextText.contains("azeroth_sunwell_edict: \"Silvermoon Transit Accord\""))
        Assert.assertTrue("Missing resolved Vic3 concept:\n$contextText", contextText.contains("concept_stormwind_charter: \"Stormwind Royal Charter\""))
        Assert.assertTrue("Missing [concept_sunwell_tribute] resolution:\n$contextText", contextText.contains("concept_sunwell_tribute: \"Sunwell Arcane Tribute\""))
        Assert.assertFalse(
            "Target locale [l_english] must not leak into other-locale references:\n$contextText",
            contextText.contains("Reference texts in other locales:"),
        )
        Assert.assertFalse(
            "Target locale [l_english] azeroth_silvermoon_dispatch must not leak:\n$contextText",
            contextText.contains("[l_english] azeroth_silvermoon_dispatch:"),
        )

        val syntaxIds = contextResult.itemsFor(LocalisationAiContextSections.SYNTAX_NOTES).map { it.id }.toSet()
        val expectedSyntaxIds = loaded.dataset.expectedRichTextFeatures.map { "localisation.syntax.${it.id}" }.toSet()
        Assert.assertEquals(expectedSyntaxIds, syntaxIds)
        Assert.assertTrue("localisation.parameter_resolutions" in contextResult.activeContributorIds)
        Assert.assertTrue("localisation.concept_resolutions" in contextResult.activeContributorIds)
    }
}
