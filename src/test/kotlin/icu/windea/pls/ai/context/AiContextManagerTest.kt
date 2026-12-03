package icu.windea.pls.ai.context

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.runSmartReadAction
import icu.windea.pls.lang.manipulation.ParadoxLocalisationFileManipulationService
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * [AiContextManager] 及首批 [AiContextContributor] 平台集成测试。
 *
 * @see AiContextManager
 * @see AiContextContributor
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class AiContextManagerTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
    }

    @After
    fun doTearDown() {
        clearIntegrationTest()
    }

    @Test
    fun collect_metadataNamespacesNeighborsAndMemory() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/simp_chinese/wilderness_l_simp_chinese.yml")
        val psiFile = myFixture.configureByText(
            "wilderness_l_simp_chinese.yml",
            """
            l_simp_chinese:
             intro_header: "Intro"
             origin_wilderness: "生体荒野"
             origin_wilderness_desc: "荒野描述"
             origin_wilderness_tt: "提示信息"
             outro_footer: "Outro"
            """.trimIndent(),
        ) as ParadoxLocalisationFile

        val allContexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(psiFile)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }
        val batchContexts = allContexts.subList(1, 4) // origin_wilderness*
        val anchors = listOf(
            AiContextMemoryAnchor("k_old_1", "Old 1", "旧 1"),
            AiContextMemoryAnchor("k_old_2", "Old 2", "旧 2"),
            AiContextMemoryAnchor("k_old_3", "Old 3", "旧 3"),
        )
        val options = AiContextOptions(
            neighborWindowSize = 1,
            maxMemoryAnchors = 2,
            includeOtherLocaleReferences = false,
        )

        val result = runBlocking {
            AiContextManager.collect(
                AiContextRequest(
                    project = project,
                    file = psiFile,
                    allContexts = allContexts,
                    batchContexts = batchContexts,
                    targetLocale = CwtLocaleConfig.resolveFallback(),
                    memoryAnchors = anchors,
                    options = options,
                ),
            )
        }

        val contextText = result.contextText
        Assert.assertTrue(contextText.contains("Stellaris (stellaris)"))
        Assert.assertTrue(contextText.contains("localisation/simp_chinese/wilderness_l_simp_chinese.yml"))
        Assert.assertTrue(contextText.contains("origin_* (3)"))
        Assert.assertTrue(contextText.contains("`_desc`"))
        Assert.assertTrue(contextText.contains("`_tt`"))
        Assert.assertTrue(contextText.contains("[before] intro_header: \"Intro\""))
        Assert.assertTrue(contextText.contains("[after] outro_footer: \"Outro\""))
        Assert.assertFalse(contextText.contains("[before] origin_wilderness"))
        // 仅保留末尾 maxMemoryAnchors = 2 条锚点
        Assert.assertFalse(contextText.contains("k_old_1"))
        Assert.assertTrue(contextText.contains("k_old_2: \"Old 2\" -> \"旧 2\""))
        Assert.assertTrue(contextText.contains("k_old_3: \"Old 3\" -> \"旧 3\""))
        // 纯文本批次不应注入任何富文本语法提示
        Assert.assertEquals("", result.syntaxNotesText)
    }

    @Test
    fun collect_otherLocaleReferencesFromSearch() {
        initConfigGroups(project, ParadoxGameType.Stellaris)
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/ref_l_english.yml")
        myFixture.configureByText(
            "ref_l_english.yml",
            """
            l_english:
             origin_wilderness: "Wilderness"
             origin_wilderness_desc: "A living biosphere."
            """.trimIndent(),
        )

        markFileInfo(ParadoxGameType.Stellaris, "localisation/simp_chinese/ref_l_simp_chinese.yml")
        val targetFile = myFixture.configureByText(
            "ref_l_simp_chinese.yml",
            """
            l_simp_chinese:
             origin_wilderness: "生体荒野"
             origin_wilderness_desc: "活体生态圈。"
            """.trimIndent(),
        ) as ParadoxLocalisationFile

        val contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(targetFile)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }

        val result = runBlocking {
            AiContextManager.collect(
                AiContextRequest(
                    project = project,
                    file = targetFile,
                    allContexts = contexts,
                    batchContexts = contexts,
                    options = AiContextOptions(
                        includeMetadata = false,
                        includeKeyNamespaceHints = false,
                        includeNeighborEntries = false,
                        includeRichTextSyntaxNotes = false,
                        includeSyntheticMemory = false,
                        includeOtherLocaleReferences = true,
                        referenceLocales = listOf("l_english"),
                        maxReferenceEntries = 1,
                    ),
                ),
            )
        }

        Assert.assertTrue(result.contextText.contains("[l_english] origin_wilderness: \"Wilderness\""))
        Assert.assertFalse(result.contextText.contains("origin_wilderness_desc"))
    }

    @Test
    fun collect_richTextSyntaxNotesOnDemand_stellarisAndJomini() {
        // 1. Stellaris：仅包含 colorful text、parameter、concept command 时，不注入 command/icon/text_format/text_icon
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/rich_stellaris_l_english.yml")
        val stellarisFile = myFixture.configureByText(
            "rich_stellaris_l_english.yml",
            """
            l_english:
             plain_only: "Plain text"
             rich_mix: "§RWarning: ${'$'}PARAM|R${'$'} ['concept_id', replacement]§!"
            """.trimIndent(),
        ) as ParadoxLocalisationFile

        val stellarisContexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(stellarisFile)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }

        val plainResult = runBlocking {
            AiContextManager.collect(
                AiContextRequest(
                    project = project,
                    file = stellarisFile,
                    allContexts = stellarisContexts,
                    batchContexts = listOf(stellarisContexts[0]),
                    options = AiContextOptions(
                        includeMetadata = false,
                        includeKeyNamespaceHints = false,
                        includeNeighborEntries = false,
                        includeOtherLocaleReferences = false,
                        includeSyntheticMemory = false,
                        includeRichTextSyntaxNotes = true,
                    ),
                ),
            )
        }
        Assert.assertEquals("", plainResult.syntaxNotesText)

        val richResult = runBlocking {
            AiContextManager.collect(
                AiContextRequest(
                    project = project,
                    file = stellarisFile,
                    allContexts = stellarisContexts,
                    batchContexts = listOf(stellarisContexts[1]),
                    options = AiContextOptions(
                        includeMetadata = false,
                        includeKeyNamespaceHints = false,
                        includeNeighborEntries = false,
                        includeOtherLocaleReferences = false,
                        includeSyntheticMemory = false,
                        includeRichTextSyntaxNotes = true,
                    ),
                ),
            )
        }
        val syntaxIds = richResult.itemsFor(AiContextSection.SYNTAX_NOTES).map { it.id }
        Assert.assertEquals(
            listOf(
                "localisation.syntax.colorful_text",
                "localisation.syntax.parameter",
                "localisation.syntax.concept_command",
            ),
            syntaxIds,
        )
        Assert.assertTrue(richResult.syntaxNotesText.contains("\$key|R\$"))
        Assert.assertFalse(richResult.syntaxNotesText.contains("£{id}£"))
        Assert.assertFalse(richResult.syntaxNotesText.contains("@{id}!"))

        // 2. Vic3（Jomini）：扫描 text_format 与 text_icon
        markFileInfo(ParadoxGameType.Vic3, "localization/english/rich_vic3_l_english.yml")
        val vic3File = myFixture.configureByText(
            "rich_vic3_l_english.yml",
            """
            l_english:
             vic3_rich: "#v Highlighted#! @gold! [GetPlayer.GetName] £pop£"
            """.trimIndent(),
        ) as ParadoxLocalisationFile

        val vic3Contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(vic3File)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }
        val vic3Result = runBlocking {
            AiContextManager.collect(
                AiContextRequest(
                    project = project,
                    file = vic3File,
                    allContexts = vic3Contexts,
                    batchContexts = vic3Contexts,
                    options = AiContextOptions(
                        includeMetadata = false,
                        includeKeyNamespaceHints = false,
                        includeNeighborEntries = false,
                        includeOtherLocaleReferences = false,
                        includeSyntheticMemory = false,
                        includeRichTextSyntaxNotes = true,
                    ),
                ),
            )
        }
        val vic3SyntaxIds = vic3Result.itemsFor(AiContextSection.SYNTAX_NOTES).map { it.id }
        Assert.assertEquals(
            listOf(
                "localisation.syntax.command",
                "localisation.syntax.icon",
                "localisation.syntax.text_format",
                "localisation.syntax.text_icon",
            ),
            vic3SyntaxIds,
        )
        Assert.assertTrue(vic3Result.syntaxNotesText.contains("#{expression} {richText}#!"))
        Assert.assertTrue(vic3Result.syntaxNotesText.contains("@{id}!"))
    }

    @Test
    fun collect_dedupPrioritySortingBudgetAndDisabledToggle() {
        val file = myFixture.configureByText("dummy_l_english.yml", "l_english:\n k1: \"v1\"")
        val request = AiContextRequest(
            project = project,
            file = file,
            allContexts = emptyList(),
            batchContexts = emptyList(),
            options = AiContextOptions(
                maxContextChars = 45,
                maxEstimatedTokens = 30,
            ),
        )

        val contributors = listOf(
            object : AiContextContributor {
                override val id = "low-priority-dup"
                override fun isEnabled(options: AiContextOptions) = true
                override fun contribute(request: AiContextRequest) = listOf(
                    AiContextItem("a1", AiContextSection.CONTEXT, "LOW_DUP_CONTENT", priority = 50, dedupKey = "shared"),
                    AiContextItem("b", AiContextSection.CONTEXT, "SECOND_ITEM_TOO_LONG_TO_FIT_BUDGET_LIMIT", priority = 20),
                )
            },
            object : AiContextContributor {
                override val id = "high-priority-dup"
                override fun isEnabled(options: AiContextOptions) = true
                override fun contribute(request: AiContextRequest) = listOf(
                    AiContextItem("a2", AiContextSection.METADATA, "HIGH_PRIORITY_KEEP", priority = 5, dedupKey = "shared"),
                )
            },
        )

        val result = runBlocking { AiContextManager.collect(request, contributors) }
        Assert.assertTrue(result.truncated)
        Assert.assertEquals(1, result.items.size)
        Assert.assertEquals("HIGH_PRIORITY_KEEP", result.items.single().content)
        Assert.assertTrue(result.totalChars <= 45)
        Assert.assertTrue(result.estimatedTokens <= 30)

        val disabled = runBlocking {
            AiContextManager.collect(request.copy(options = AiContextOptions.DISABLED), contributors)
        }
        Assert.assertEquals(AiContextCollectionResult.EMPTY, disabled)
    }
}
