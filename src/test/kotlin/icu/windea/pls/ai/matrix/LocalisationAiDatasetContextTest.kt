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
import icu.windea.pls.ai.localisation.context.contributors.LocalisationKeyNamespaceContextContributor
import icu.windea.pls.ai.localisation.context.contributors.LocalisationRichTextSyntaxContextContributor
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

    // region Stellaris Dataset

    @Test
    fun stellarisDataset_resolvesDefinitionsAndValidatesFixtureIntegrity() {
        val loaded = AiTestMatrixSupport.loadDataset(myFixture, this, AiTestDatasets.STELLARIS_LOCALISATION)

        Assert.assertTrue(loaded.rootInfo is ParadoxRootInfo.Injected)
        Assert.assertEquals(ParadoxGameType.Stellaris, loaded.rootInfo.gameType)

        runSmartReadAction {
            val selector = ParadoxDefinitionSearch.selector(project, loaded.targetFile)
                .withSearchScope(GlobalSearchScope.projectScope(project))
            val traitDef = ParadoxDefinitionSearch.searchElement("trait_force_sensitive", "trait", selector).find()
            Assert.assertNotNull("Expected custom CWT trait definition to resolve", traitDef)
            Assert.assertEquals("trait", traitDef?.definitionInfo?.type)

            val edictDef = ParadoxDefinitionSearch.searchElement("hyperspace_patrol", "edict", selector).find()
            Assert.assertNotNull("Expected custom CWT edict definition to resolve", edictDef)
            Assert.assertEquals("edict", edictDef?.definitionInfo?.type)

            val senateConceptDef = ParadoxDefinitionSearch.searchElement("concept_galactic_senate", "game_concept", selector).find()
            Assert.assertNotNull("Expected custom CWT game_concept definition to resolve", senateConceptDef)

            val attunementConceptDef = ParadoxDefinitionSearch.searchElement("concept_kyber_attunement", "game_concept", selector).find()
            Assert.assertNotNull("Expected custom CWT game_concept alias definition to resolve", attunementConceptDef)

            val archiveConceptDef = ParadoxDefinitionSearch.searchElement("concept_jedi_archive", "game_concept", selector).find()
            Assert.assertNotNull("Expected custom CWT game_concept override definition to resolve", archiveConceptDef)

            val buildingDef = ParadoxDefinitionSearch.searchElement("building_jedi_temple", "building", selector).find()
            Assert.assertNotNull("Expected custom CWT building definition to resolve", buildingDef)

            val jobDef = ParadoxDefinitionSearch.searchElement("padawan_scholar", "job", selector).find()
            Assert.assertNotNull("Expected custom CWT job definition to resolve", jobDef)

            val perkDef = ParadoxDefinitionSearch.searchElement("ap_guardians_of_peace", "ascension_perk", selector).find()
            Assert.assertNotNull("Expected custom CWT ascension_perk definition to resolve", perkDef)

            val event1Def = ParadoxDefinitionSearch.searchElement("outer_rim.1", "event", selector).find()
            Assert.assertNotNull("Expected custom CWT event 1 definition to resolve", event1Def)

            val event2Def = ParadoxDefinitionSearch.searchElement("outer_rim.2", "event", selector).find()
            Assert.assertNotNull("Expected custom CWT event 2 definition to resolve", event2Def)
        }

        // 验证非可处理纯占位符/纯图标条目（beskar_icon_only_marker）会被过滤
        Assert.assertEquals(28, loaded.allContexts.size)
        val processable = loaded.allProcessableContexts()
        Assert.assertEquals(27, processable.size)
        Assert.assertFalse(processable.any { it.key == "beskar_icon_only_marker" })
    }

    @Test
    fun stellarisDataset_collectsMultiGroupContextAndThirdLocaleReferences() {
        val loaded = AiTestMatrixSupport.loadDataset(myFixture, this, AiTestDatasets.STELLARIS_LOCALISATION)
        val processable = loaded.allProcessableContexts()

        // 选取 Group 1 核心后缀变体与 Group 2 点分命名空间条目（保留首锚点 coruscant_intro 与尾锚点 coruscant_senate_warning 之外的窗口）
        val multiGroupBatch = processable.filter { ctx ->
            ctx.key in setOf(
                "coruscant_senate_name",
                "coruscant_senate_plural",
                "coruscant_senate_desc",
                "coruscant_senate_tt",
                "coruscant_senate_effects",
                "outer_rim.1.title",
                "outer_rim.1.desc",
                "outer_rim.2.desc",
            )
        }

        val contextResult = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = loaded.targetFile,
                    allContexts = processable,
                    batchContexts = multiGroupBatch,
                    targetLocale = loaded.dataset.resolveTargetLocale(),
                    memoryAnchors = listOf(
                        LocalisationAiMemoryAnchor("coruscant_intro", "银河共和国星区简报", "Galactic Republic Sector Bulletin"),
                    ),
                    options = LocalisationAiContextOptions(
                        neighborWindowSize = 1,
                        referenceLocales = listOf("l_english", "l_japanese"),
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
        Assert.assertTrue(contextText.contains("localisation/simp_chinese/outer_rim_l_simp_chinese.yml"))
        Assert.assertTrue(contextText.contains("coruscant_* (5)"))
        Assert.assertTrue(contextText.contains("outer_rim.* (3)"))
        Assert.assertTrue(contextText.contains("`_name`"))
        Assert.assertTrue(contextText.contains("`_plural`"))
        Assert.assertTrue(contextText.contains("`_desc`"))
        Assert.assertTrue(contextText.contains("`_tt`"))
        Assert.assertTrue(contextText.contains("`_effects`"))
        Assert.assertTrue(contextText.contains("[before] coruscant_intro:"))
        Assert.assertTrue(contextText.contains("[after] outer_rim.2.a:"))
        // 严格排除目标语言 l_english，并命中第三语言 l_japanese 的部分核心键参考
        Assert.assertTrue("Expected third-locale Japanese reference:\n$contextText", contextText.contains("[l_japanese] coruscant_senate_name:"))
        Assert.assertTrue("Expected third-locale Japanese reference:\n$contextText", contextText.contains("[l_japanese] outer_rim.1.title:"))
        Assert.assertFalse(
            "Target locale entry [l_english] must not leak:\n$contextText",
            contextText.contains("[l_english] coruscant_senate_name:"),
        )
        Assert.assertFalse(
            "Keys absent from Japanese reference file must not be fabricated:\n$contextText",
            contextText.contains("[l_japanese] coruscant_senate_tt:"),
        )
        Assert.assertTrue(contextText.contains("coruscant_intro: \"银河共和国星区简报\" -> \"Galactic Republic Sector Bulletin\""))
        Assert.assertTrue("Missing resolved cascade parameter:\n$contextText", contextText.contains("outer_rim_relay_hop1:"))
        Assert.assertTrue("Missing resolved scripted variable:\n$contextText", contextText.contains("@kyber_quota = 250"))
        Assert.assertTrue("Missing resolved alias concept:\n$contextText", contextText.contains("concept_kyber_attunement:"))
        Assert.assertTrue("Missing resolved concept override:\n$contextText", contextText.contains("jedi_archive_override_tt:"))
    }

    @Test
    fun stellarisDataset_filtersSingleOccurrencePrefixesAndAppliesMaxPrefixHints() {
        val loaded = AiTestMatrixSupport.loadDataset(myFixture, this, AiTestDatasets.STELLARIS_LOCALISATION)
        val processable = loaded.allProcessableContexts()

        // Group 3 多类型混排与异构前缀组：唯一前缀超过 3 个时过滤单次前缀
        val group3Batch = processable.filter { ctx ->
            ctx.key in setOf(
                "trait_force_sensitive",
                "edict_hyperspace_patrol",
                "building_jedi_temple",
                "job_padawan_scholar",
                "ap_guardians_of_peace",
                "kamino_cloning_alert",
                "trait_force_sensitive_desc",
                "building_jedi_temple_desc",
            )
        }
        val group3NsResult = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = loaded.targetFile,
                    allContexts = processable,
                    batchContexts = group3Batch,
                    options = LocalisationAiContextOptions(
                        includeMetadata = false,
                        includeNeighborEntries = false,
                        includeOtherLocaleReferences = false,
                        includeRichTextSyntaxNotes = false,
                        includeSyntheticMemory = false,
                        includeParameterResolutions = false,
                        includeConceptResolutions = false,
                    ),
                ),
                contributors = listOf(LocalisationKeyNamespaceContextContributor.DEFAULT),
            )
        }
        val group3NsText = group3NsResult.formatSections(LocalisationAiContextSections.CONTEXT)
        Assert.assertTrue(group3NsText.contains("trait_* (2)"))
        Assert.assertTrue(group3NsText.contains("building_* (2)"))
        Assert.assertFalse("Single-occurrence prefix must be filtered out:\n$group3NsText", group3NsText.contains("edict_*"))
        Assert.assertFalse("Single-occurrence prefix must be filtered out:\n$group3NsText", group3NsText.contains("ap_*"))
        Assert.assertFalse("Single-occurrence prefix must be filtered out:\n$group3NsText", group3NsText.contains("kamino_*"))

        // 全文件批次：触发 MAX_PREFIX_HINTS = 5 截断
        val fullNsResult = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = loaded.targetFile,
                    allContexts = processable,
                    batchContexts = processable,
                    options = LocalisationAiContextOptions(
                        includeMetadata = false,
                        includeNeighborEntries = false,
                        includeOtherLocaleReferences = false,
                        includeRichTextSyntaxNotes = false,
                        includeSyntheticMemory = false,
                        includeParameterResolutions = false,
                        includeConceptResolutions = false,
                    ),
                ),
                contributors = listOf(LocalisationKeyNamespaceContextContributor.DEFAULT),
            )
        }
        val fullNsText = fullNsResult.formatSections(LocalisationAiContextSections.CONTEXT)
        Assert.assertTrue(fullNsText.contains("coruscant_* (8)"))
        Assert.assertTrue(fullNsText.contains("outer_rim.* (7)"))
        Assert.assertTrue(fullNsText.contains("trait_* (2)"))
        Assert.assertTrue(fullNsText.contains("edict_* (2)"))
        Assert.assertTrue(fullNsText.contains("building_* (2)"))
        Assert.assertFalse("6th prefix job_* should be truncated by MAX_PREFIX_HINTS=5:\n$fullNsText", fullNsText.contains("job_*"))
    }

    @Test
    fun stellarisDataset_detectsAllExpectedRichTextFeatures() {
        val loaded = AiTestMatrixSupport.loadDataset(myFixture, this, AiTestDatasets.STELLARIS_LOCALISATION)
        val processable = loaded.allProcessableContexts()

        val fullSyntaxResult = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = loaded.targetFile,
                    allContexts = processable,
                    batchContexts = processable,
                    options = LocalisationAiContextOptions(
                        includeMetadata = false,
                        includeKeyNamespaceHints = false,
                        includeNeighborEntries = false,
                        includeOtherLocaleReferences = false,
                        includeSyntheticMemory = false,
                        includeParameterResolutions = false,
                        includeConceptResolutions = false,
                    ),
                ),
                contributors = listOf(LocalisationRichTextSyntaxContextContributor.DEFAULT),
            )
        }

        val syntaxIds = fullSyntaxResult.itemsFor(LocalisationAiContextSections.SYNTAX_NOTES).map { it.id }.toSet()
        val expectedSyntaxIds = loaded.dataset.expectedRichTextFeatures.map { "localisation.syntax.${it.id}" }.toSet()
        Assert.assertEquals(expectedSyntaxIds, syntaxIds)
    }

    @Test
    fun stellarisDataset_chunksOversizedEntrySeparately() {
        val loaded = AiTestMatrixSupport.loadDataset(myFixture, this, AiTestDatasets.STELLARIS_LOCALISATION)
        val processable = loaded.allProcessableContexts()

        val chunks = LocalisationAiManager.chunkContexts(
            processable,
            LocalisationAiOptions(
                chunkMaxEntries = 4,
                chunkMaxChars = 220,
                chunkMaxEstimatedTokens = 100,
            ),
        )
        Assert.assertTrue("Expected multi-chunk split, got ${chunks.size}", chunks.size >= 7)
        val oversizedChunk = chunks.firstOrNull { chunk -> chunk.any { it.key == "edict_hyperspace_patrol_desc" } }
        Assert.assertNotNull(oversizedChunk)
        Assert.assertEquals(listOf("edict_hyperspace_patrol_desc"), oversizedChunk!!.map { it.key })
    }

    // endregion

    // region HOI4 Dataset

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
        val expectedSyntaxIds = loaded.dataset.expectedRichTextFeatures.map { "localisation.syntax.${it.id}" }.toSet()
        Assert.assertEquals(expectedSyntaxIds, syntaxIds)
    }

    // endregion

    // region Vic3 Dataset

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

    // endregion
}
