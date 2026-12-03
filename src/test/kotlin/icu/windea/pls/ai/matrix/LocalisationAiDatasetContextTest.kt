package icu.windea.pls.ai.matrix

import com.intellij.psi.search.GlobalSearchScope
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ai.context.AiContextManager
import icu.windea.pls.ai.localisation.LocalisationAiManager
import icu.windea.pls.ai.localisation.context.LocalisationAiContextContributors
import icu.windea.pls.ai.localisation.context.LocalisationAiContextOptions
import icu.windea.pls.ai.localisation.context.LocalisationAiContextRequest
import icu.windea.pls.ai.localisation.context.LocalisationAiContextSections
import icu.windea.pls.ai.localisation.context.LocalisationAiMemoryAnchor
import icu.windea.pls.ai.localisation.model.LocalisationAiOptions
import icu.windea.pls.core.runSmartReadAction
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.lang.search.ParadoxDefinitionSearch
import icu.windea.pls.lang.search.util.withSearchScope
import icu.windea.pls.model.ParadoxRootInfo
import icu.windea.pls.test.ChronicleTestScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 群星多文件测试数据集（`ai/stellaris_localisation/`）上下文提取与规则联动集成测试。
 *
 * @see AiTestDatasets.STELLARIS_LOCALISATION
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

        // 1. 验证 descriptor.mod 与 .config/stellaris/ai_test_types.cwt 已生效
        Assert.assertTrue(loaded.rootInfo is ParadoxRootInfo.Mod)
        Assert.assertEquals("Chronicle AI Stellaris Fixture", (loaded.rootInfo as ParadoxRootInfo.Mod).name)

        runSmartReadAction {
            val selector = ParadoxDefinitionSearch.selector(project, loaded.targetFile)
                .withSearchScope(GlobalSearchScope.projectScope(project))
            val traitDef = ParadoxDefinitionSearch.searchElement("trait_psionic_echo", "trait", selector).find()
            Assert.assertNotNull("Expected custom CWT trait definition to resolve", traitDef)
            Assert.assertEquals("trait", traitDef?.definitionInfo?.type)

            val edictDef = ParadoxDefinitionSearch.searchElement("neural_archive", "edict", selector).find()
            Assert.assertNotNull("Expected custom CWT edict definition to resolve", edictDef)
            Assert.assertEquals("edict", edictDef?.definitionInfo?.type)
        }

        // 2. 验证中间批（排除首尾邻近条目）完整提取元信息、命名空间、邻近条目、跨语言参考与全部 7 类富文本语法提示
        val processable = loaded.allProcessableContexts()
        Assert.assertEquals(7, processable.size)
        val middleBatch = processable.subList(1, processable.size - 1) // trait_psionic_echo .. edict_neural_archive_desc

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
                        maxContextChars = 8_000,
                        maxEstimatedTokens = 2_400,
                    ),
                ),
                contributors = LocalisationAiContextContributors.DEFAULT,
            )
        }

        val contextText = contextResult.formatSections(
            LocalisationAiContextSections.METADATA,
            LocalisationAiContextSections.CONTEXT,
            LocalisationAiContextSections.MEMORY,
        )
        Assert.assertTrue(contextText.contains("Stellaris (stellaris)"))
        Assert.assertTrue(contextText.contains("- Mod: Chronicle AI Stellaris Fixture"))
        Assert.assertTrue(contextText.contains("localisation/simp_chinese/ai_fixture_l_simp_chinese.yml"))
        Assert.assertTrue(contextText.contains("trait_*"))
        Assert.assertTrue(contextText.contains("edict_*"))
        Assert.assertTrue(contextText.contains("`_desc`"))
        Assert.assertTrue(contextText.contains("`_tt`"))
        Assert.assertTrue(contextText.contains("[before] ai_fixture_intro:"))
        Assert.assertTrue(contextText.contains("[after] ai_fixture_outro:"))
        Assert.assertTrue("Missing [l_english] reference in contextText:\n$contextText", contextText.contains("[l_english] trait_psionic_echo: \"Psionic Echo\""))
        Assert.assertTrue(contextText.contains("ai_fixture_intro: \"编年史星区简报\" -> \"Chronicle Sector Bulletin\""))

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
}
