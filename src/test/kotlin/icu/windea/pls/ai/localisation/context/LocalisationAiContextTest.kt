package icu.windea.pls.ai.localisation.context

import com.intellij.psi.PsiManager
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ai.context.AiContextManager
import icu.windea.pls.ai.localisation.context.contributors.LocalisationConceptResolutionContextContributor
import icu.windea.pls.ai.localisation.context.contributors.LocalisationKeyNamespaceContextContributor
import icu.windea.pls.ai.localisation.context.contributors.LocalisationMemoryContextContributor
import icu.windea.pls.ai.localisation.context.contributors.LocalisationMetadataContextContributor
import icu.windea.pls.ai.localisation.context.contributors.LocalisationNeighborContextContributor
import icu.windea.pls.ai.localisation.context.contributors.LocalisationOtherLocaleContextContributor
import icu.windea.pls.ai.localisation.context.contributors.LocalisationParameterResolutionContextContributor
import icu.windea.pls.ai.localisation.context.contributors.LocalisationRichTextSyntaxContextContributor
import icu.windea.pls.ai.matrix.AiTestDatasets
import icu.windea.pls.ai.matrix.AiTestMatrixSupport
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.config.config.delegated.CwtLocaleConfig
import icu.windea.pls.core.runSmartReadAction
import icu.windea.pls.lang.analysis.ParadoxAnalysisInjectionManager
import icu.windea.pls.lang.manipulation.ParadoxLocalisationFileManipulationService
import icu.windea.pls.lang.manipulation.ParadoxLocalisationManipulationContext
import icu.windea.pls.lang.util.ParadoxLocaleManager
import icu.windea.pls.localisation.psi.ParadoxLocalisationFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxGameTypeInfo
import icu.windea.pls.model.ParadoxModSource
import icu.windea.pls.model.ParadoxRootInfo
import icu.windea.pls.model.analysis.ParadoxRootMetadata
import icu.windea.pls.model.analysis.ParadoxRootMetadataInfo
import icu.windea.pls.test.ChronicleTestScope
import kotlinx.coroutines.runBlocking
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Path

/**
 * 本地化领域 [LocalisationAiContextContributorRegistry] 与 [AiContextManager] 协作集成测试。
 *
 * @see LocalisationAiContextContributorRegistry
 * @see AiContextManager
 * @see LocalisationMetadataContextContributor
 * @see LocalisationKeyNamespaceContextContributor
 * @see LocalisationNeighborContextContributor
 * @see LocalisationMemoryContextContributor
 * @see LocalisationOtherLocaleContextContributor
 * @see LocalisationParameterResolutionContextContributor
 * @see LocalisationConceptResolutionContextContributor
 * @see LocalisationRichTextSyntaxContextContributor
 */
@RunWith(JUnit4::class)
@TestDataPath($$"$CONTENT_ROOT/testData")
class LocalisationAiContextTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
    }

    @After
    fun doTearDown() {
        clearIntegrationTest()
    }

    // region Metadata, Namespace, Neighbor & Memory Contributors

    @Test
    fun collect_metadataIncludesFilePathAndLocalesWhenInjected() {
        initConfigGroups(project, ParadoxGameType.Stellaris)
        markFileInfo(ParadoxGameType.Stellaris, "localisation/simp_chinese/sector_brief_l_simp_chinese.yml")
        val psiFile = myFixture.configureByText(
            "sector_brief_l_simp_chinese.yml",
            """
            l_simp_chinese:
             sector_survey: "星区勘测"
            """.trimIndent(),
        ) as ParadoxLocalisationFile

        val contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(psiFile)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }
        val result = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = psiFile,
                    allContexts = contexts,
                    batchContexts = contexts,
                    targetLocale = CwtLocaleConfig.resolveFallback(),
                    options = LocalisationAiContextOptions(
                        includeKeyNamespaceHints = false,
                        includeNeighborEntries = false,
                        includeOtherLocaleReferences = false,
                        includeRichTextSyntaxNotes = false,
                        includeSyntheticMemory = false,
                        includeParameterResolutions = false,
                        includeConceptResolutions = false,
                    ),
                ),
                contributors = listOf(LocalisationMetadataContextContributor.DEFAULT),
            )
        }

        val metadataText = result.formatSections(LocalisationAiContextSections.METADATA)
        Assert.assertTrue(metadataText.contains("Stellaris (stellaris)"))
        Assert.assertFalse(metadataText.contains("- Mod:"))
        Assert.assertTrue(metadataText.contains("localisation/simp_chinese/sector_brief_l_simp_chinese.yml"))
        Assert.assertTrue(metadataText.contains("- Source locale:"))
        Assert.assertTrue(metadataText.contains("- Target locale:"))
    }

    @Test
    fun collect_keyNamespaceHintsAggregatesPrefixAndSuffixRoles() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/simp_chinese/sector_brief_l_simp_chinese.yml")
        val psiFile = myFixture.configureByText(
            "sector_brief_l_simp_chinese.yml",
            """
            l_simp_chinese:
             intro_header: "Intro"
             sector_survey: "星区勘测"
             sector_survey_desc: "勘测描述"
             sector_survey_tt: "提示信息"
             outro_footer: "Outro"
            """.trimIndent(),
        ) as ParadoxLocalisationFile

        val allContexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(psiFile)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }
        val batchContexts = allContexts.subList(1, 4) // sector_survey*
        val result = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = psiFile,
                    allContexts = allContexts,
                    batchContexts = batchContexts,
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

        val contextText = result.formatSections(LocalisationAiContextSections.CONTEXT)
        Assert.assertTrue(contextText.contains("sector_* (3)"))
        Assert.assertTrue(contextText.contains("`_desc`"))
        Assert.assertTrue(contextText.contains("`_tt`"))
    }

    @Test
    fun collect_neighborEntriesIncludesWindowAndExcludesBatchKeys() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/simp_chinese/sector_brief_l_simp_chinese.yml")
        val psiFile = myFixture.configureByText(
            "sector_brief_l_simp_chinese.yml",
            """
            l_simp_chinese:
             intro_header: "Intro"
             sector_survey: "星区勘测"
             sector_survey_desc: "勘测描述"
             sector_survey_tt: "提示信息"
             outro_footer: "Outro"
            """.trimIndent(),
        ) as ParadoxLocalisationFile

        val allContexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(psiFile)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }
        val batchContexts = allContexts.subList(1, 4) // sector_survey*
        val result = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = psiFile,
                    allContexts = allContexts,
                    batchContexts = batchContexts,
                    options = LocalisationAiContextOptions(
                        includeMetadata = false,
                        includeKeyNamespaceHints = false,
                        neighborWindowSize = 1,
                        includeOtherLocaleReferences = false,
                        includeRichTextSyntaxNotes = false,
                        includeSyntheticMemory = false,
                        includeParameterResolutions = false,
                        includeConceptResolutions = false,
                    ),
                ),
                contributors = listOf(LocalisationNeighborContextContributor.DEFAULT),
            )
        }

        val contextText = result.formatSections(LocalisationAiContextSections.CONTEXT)
        Assert.assertTrue(contextText.contains("[before] intro_header: \"Intro\""))
        Assert.assertTrue(contextText.contains("[after] outro_footer: \"Outro\""))
        Assert.assertFalse(contextText.contains("[before] sector_survey"))
    }

    @Test
    fun collect_memoryAnchorsRetainsTailWithinLimit() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/simp_chinese/sector_brief_l_simp_chinese.yml")
        val psiFile = myFixture.configureByText(
            "sector_brief_l_simp_chinese.yml",
            """
            l_simp_chinese:
             sector_survey: "星区勘测"
            """.trimIndent(),
        ) as ParadoxLocalisationFile

        val contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(psiFile)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }
        val anchors = listOf(
            LocalisationAiMemoryAnchor("k_old_1", "Old 1", "旧 1"),
            LocalisationAiMemoryAnchor("k_old_2", "Old 2", "旧 2"),
            LocalisationAiMemoryAnchor("k_old_3", "Old 3", "旧 3"),
        )
        val result = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = psiFile,
                    allContexts = contexts,
                    batchContexts = contexts,
                    memoryAnchors = anchors,
                    options = LocalisationAiContextOptions(
                        includeMetadata = false,
                        includeKeyNamespaceHints = false,
                        includeNeighborEntries = false,
                        includeOtherLocaleReferences = false,
                        includeRichTextSyntaxNotes = false,
                        maxMemoryAnchors = 2,
                        includeParameterResolutions = false,
                        includeConceptResolutions = false,
                    ),
                ),
                contributors = listOf(LocalisationMemoryContextContributor.DEFAULT),
            )
        }

        val memoryText = result.formatSections(LocalisationAiContextSections.MEMORY)
        // 仅保留末尾 maxMemoryAnchors = 2 条锚点
        Assert.assertFalse(memoryText.contains("k_old_1"))
        Assert.assertTrue(memoryText.contains("k_old_2: \"Old 2\" -> \"旧 2\""))
        Assert.assertTrue(memoryText.contains("k_old_3: \"Old 3\" -> \"旧 3\""))
    }

    // endregion

    // region Other Locale References

    @Test
    fun collect_otherLocaleReferencesFromSearch() {
        initConfigGroups(project, ParadoxGameType.Stellaris)
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/ref_l_english.yml")
        myFixture.configureByText(
            "ref_l_english.yml",
            """
            l_english:
             survey_directive: "Survey Directive"
             survey_directive_desc: "A planetary survey directive."
            """.trimIndent(),
        )

        markFileInfo(ParadoxGameType.Stellaris, "localisation/simp_chinese/ref_l_simp_chinese.yml")
        val targetFile = myFixture.configureByText(
            "ref_l_simp_chinese.yml",
            """
            l_simp_chinese:
             survey_directive: "星区勘测指令"
             survey_directive_desc: "行星勘测指令说明。"
            """.trimIndent(),
        ) as ParadoxLocalisationFile

        val contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(targetFile)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }

        val result = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = targetFile,
                    allContexts = contexts,
                    batchContexts = contexts,
                    options = LocalisationAiContextOptions(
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
                contributors = listOf(LocalisationOtherLocaleContextContributor()),
            )
        }

        val contextText = result.formatSections(LocalisationAiContextSections.CONTEXT)
        Assert.assertTrue(contextText.contains("[l_english] survey_directive: \"Survey Directive\""))
        Assert.assertFalse(contextText.contains("survey_directive_desc"))
    }

    @Test
    fun collect_otherLocaleReferences_excludesTargetLocaleAndPrefersThirdLocale() {
        initConfigGroups(project, ParadoxGameType.Stellaris)
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/multi_ref_l_english.yml")
        myFixture.configureByText(
            "multi_ref_l_english.yml",
            """
            l_english:
             shared_entry:0 "Target English Answer"
            """.trimIndent(),
        )
        ParadoxAnalysisInjectionManager.clearMarkedFileInfo()

        markFileInfo(ParadoxGameType.Stellaris, "localisation/french/multi_ref_l_french.yml")
        myFixture.configureByText(
            "multi_ref_l_french.yml",
            """
            l_french:
             shared_entry:0 "Réponse française"
            """.trimIndent(),
        )
        ParadoxAnalysisInjectionManager.clearMarkedFileInfo()

        markFileInfo(ParadoxGameType.Stellaris, "localisation/german/multi_ref_l_german.yml")
        myFixture.configureByText(
            "multi_ref_l_german.yml",
            """
            l_german:
             shared_entry:0 "Deutsche Referenz"
            """.trimIndent(),
        )
        ParadoxAnalysisInjectionManager.clearMarkedFileInfo()

        markFileInfo(ParadoxGameType.Stellaris, "localisation/simp_chinese/multi_ref_l_simp_chinese.yml")
        val targetFile = myFixture.configureByText(
            "multi_ref_l_simp_chinese.yml",
            """
            l_simp_chinese:
             shared_entry:0 "待翻译中文条目"
            """.trimIndent(),
        ) as ParadoxLocalisationFile
        ParadoxAnalysisInjectionManager.clearMarkedFileInfo()
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(targetFile)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }
        val enLocale = CwtLocaleConfig.resolveFallback()
        val settingsState = ChronicleSettings.getInstance().state
        val oldPreferred = settingsState.preferredLocale
        settingsState.preferredLocale = "l_german"
        try {
            // 1. targetLocale = l_english 时，严格排除 l_english 与 l_simp_chinese，命中第三语言参考（并按 preferPreferredLocale 优先 l_german）
            val preferThird = runBlocking {
                AiContextManager.collect(
                    LocalisationAiContextRequest(
                        project = project,
                        file = targetFile,
                        allContexts = contexts,
                        batchContexts = contexts,
                        targetLocale = enLocale,
                        options = LocalisationAiContextOptions(
                            includeMetadata = false,
                            includeKeyNamespaceHints = false,
                            includeNeighborEntries = false,
                            includeRichTextSyntaxNotes = false,
                            includeSyntheticMemory = false,
                            includeParameterResolutions = false,
                            includeConceptResolutions = false,
                            includeOtherLocaleReferences = true,
                            referenceLocales = listOf("l_english", "l_french", "l_german"),
                            maxReferenceEntries = 5,
                            preferPreferredLocaleForReferences = true,
                        ),
                    ),
                    contributors = listOf(LocalisationOtherLocaleContextContributor()),
                )
            }
            val preferThirdText = preferThird.formatSections(LocalisationAiContextSections.CONTEXT)
            Assert.assertFalse("Target locale must be excluded:\n$preferThirdText", preferThirdText.contains("[l_english]"))
            Assert.assertFalse("Target answer text must not leak:\n$preferThirdText", preferThirdText.contains("Target English Answer"))
            Assert.assertTrue("Expected third-locale German reference:\n$preferThirdText", preferThirdText.contains("[l_german] shared_entry: \"Deutsche Referenz\""))

            // 2. 关闭 preferPreferredLocaleForReferences 时按配置顺序命中第一门第三语言（l_french），同样绝不泄露 l_english
            val configOrderThird = runBlocking {
                AiContextManager.collect(
                    LocalisationAiContextRequest(
                        project = project,
                        file = targetFile,
                        allContexts = contexts,
                        batchContexts = contexts,
                        targetLocale = enLocale,
                        options = LocalisationAiContextOptions(
                            includeMetadata = false,
                            includeKeyNamespaceHints = false,
                            includeNeighborEntries = false,
                            includeRichTextSyntaxNotes = false,
                            includeSyntheticMemory = false,
                            includeParameterResolutions = false,
                            includeConceptResolutions = false,
                            includeOtherLocaleReferences = true,
                            referenceLocales = listOf("l_english", "l_french", "l_german"),
                            maxReferenceEntries = 5,
                            preferPreferredLocaleForReferences = false,
                        ),
                    ),
                    contributors = listOf(LocalisationOtherLocaleContextContributor()),
                )
            }
            val configOrderText = configOrderThird.formatSections(LocalisationAiContextSections.CONTEXT)
            Assert.assertFalse(configOrderText.contains("[l_english]"))
            Assert.assertTrue(configOrderText.contains("[l_french] shared_entry: \"Réponse française\""))
        } finally {
            settingsState.preferredLocale = oldPreferred
        }
    }

    // endregion

    // region Parameter & Rich Text Syntax Contributors

    @Test
    fun collect_parameterResolution_selfReferenceDoesNotLeakTargetLocaleText() {
        initConfigGroups(project, ParadoxGameType.Stellaris)
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/self_leak_l_english.yml")
        myFixture.configureByText(
            "self_leak_l_english.yml",
            $$"""
            l_english:
             self_loop_entry:0 "Existing Target Self Answer ($self_loop_entry$)"
             helper_term_entry:0 "Canonical Helper"
            """.trimIndent(),
        )
        ParadoxAnalysisInjectionManager.clearMarkedFileInfo()

        markFileInfo(ParadoxGameType.Stellaris, "localisation/simp_chinese/self_leak_l_simp_chinese.yml")
        val targetFile = myFixture.configureByText(
            "self_leak_l_simp_chinese.yml",
            $$"""
            l_simp_chinese:
             self_loop_entry:0 "待翻译条目 $self_loop_entry$ 与 $helper_term_entry$"
            """.trimIndent(),
        ) as ParadoxLocalisationFile
        ParadoxAnalysisInjectionManager.clearMarkedFileInfo()
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(targetFile)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }
        val result = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = targetFile,
                    allContexts = contexts,
                    batchContexts = contexts,
                    targetLocale = CwtLocaleConfig.resolveFallback(),
                    options = LocalisationAiContextOptions(
                        includeMetadata = false,
                        includeKeyNamespaceHints = false,
                        includeNeighborEntries = false,
                        includeOtherLocaleReferences = false,
                        includeRichTextSyntaxNotes = false,
                        includeSyntheticMemory = false,
                        includeConceptResolutions = false,
                        includeParameterResolutions = true,
                    ),
                ),
                contributors = listOf(LocalisationParameterResolutionContextContributor()),
            )
        }
        val contextText = result.formatSections(LocalisationAiContextSections.CONTEXT)
        Assert.assertFalse("Self-referencing entry must not leak target locale text:\n$contextText", contextText.contains("self_loop_entry"))
        Assert.assertFalse("Target self answer must not appear:\n$contextText", contextText.contains("Existing Target Self Answer"))
        Assert.assertTrue("Non-self helper parameter should still resolve:\n$contextText", contextText.contains("helper_term_entry: \"Canonical Helper\""))
    }

    @Test
    fun collect_richTextSyntaxNotesOnDemand_stellarisAndJomini() {
        val syntaxContributor = LocalisationRichTextSyntaxContextContributor()
        // 1. Stellaris：仅包含 colorful text、parameter、concept command 时，不注入 command/icon/text_format/text_icon
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/rich_stellaris_l_english.yml")
        val stellarisFile = myFixture.configureByText(
            "rich_stellaris_l_english.yml",
            $$"""
            l_english:
             plain_only: "Plain text"
             rich_mix: "§RWarning: $PARAM|R$ ['concept_id', replacement]§!"
            """.trimIndent(),
        ) as ParadoxLocalisationFile

        val stellarisContexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(stellarisFile)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }

        val plainResult = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = stellarisFile,
                    allContexts = stellarisContexts,
                    batchContexts = listOf(stellarisContexts[0]),
                    options = LocalisationAiContextOptions(
                        includeMetadata = false,
                        includeKeyNamespaceHints = false,
                        includeNeighborEntries = false,
                        includeOtherLocaleReferences = false,
                        includeSyntheticMemory = false,
                        includeRichTextSyntaxNotes = true,
                    ),
                ),
                contributors = listOf(syntaxContributor),
            )
        }
        Assert.assertEquals("", plainResult.formatSections(LocalisationAiContextSections.SYNTAX_NOTES))

        val richResult = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = stellarisFile,
                    allContexts = stellarisContexts,
                    batchContexts = listOf(stellarisContexts[1]),
                    options = LocalisationAiContextOptions(
                        includeMetadata = false,
                        includeKeyNamespaceHints = false,
                        includeNeighborEntries = false,
                        includeOtherLocaleReferences = false,
                        includeSyntheticMemory = false,
                        includeRichTextSyntaxNotes = true,
                    ),
                ),
                contributors = listOf(syntaxContributor),
            )
        }
        val syntaxIds = richResult.itemsFor(LocalisationAiContextSections.SYNTAX_NOTES).map { it.id }
        Assert.assertEquals(
            listOf(
                "localisation.syntax.colorful_text",
                "localisation.syntax.parameter",
                "localisation.syntax.concept_command",
            ),
            syntaxIds,
        )
        val stellarisSyntaxText = richResult.formatSections(LocalisationAiContextSections.SYNTAX_NOTES)
        Assert.assertTrue(stellarisSyntaxText.contains($$"$key|R$"))
        Assert.assertFalse(stellarisSyntaxText.contains("£{id}£"))
        Assert.assertFalse(stellarisSyntaxText.contains("@{id}!"))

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
                LocalisationAiContextRequest(
                    project = project,
                    file = vic3File,
                    allContexts = vic3Contexts,
                    batchContexts = vic3Contexts,
                    options = LocalisationAiContextOptions(
                        includeMetadata = false,
                        includeKeyNamespaceHints = false,
                        includeNeighborEntries = false,
                        includeOtherLocaleReferences = false,
                        includeSyntheticMemory = false,
                        includeRichTextSyntaxNotes = true,
                    ),
                ),
                contributors = listOf(syntaxContributor),
            )
        }
        val vic3SyntaxIds = vic3Result.itemsFor(LocalisationAiContextSections.SYNTAX_NOTES).map { it.id }
        Assert.assertEquals(
            listOf(
                "localisation.syntax.command",
                "localisation.syntax.icon",
                "localisation.syntax.text_format",
                "localisation.syntax.text_icon",
            ),
            vic3SyntaxIds,
        )
        val vic3SyntaxText = vic3Result.formatSections(LocalisationAiContextSections.SYNTAX_NOTES)
        Assert.assertTrue(vic3SyntaxText.contains("#{expression} {richText}#!"))
        Assert.assertTrue(vic3SyntaxText.contains("@{id}!"))
    }

    @Test
    fun collect_parameterAndScriptedVariableResolutions_cascadeDepthCycleAndFormatModifiers() {
        initConfigGroups(project, ParadoxGameType.Stellaris)

        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/coruscant_variables.txt")
        myFixture.configureByText(
            "coruscant_variables.txt",
            """
            @ai_archive_cap = 250
            """.trimIndent(),
        )
        ParadoxAnalysisInjectionManager.clearMarkedFileInfo()

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/param_test_l_english.yml")
        val targetFile = myFixture.configureByText(
            "param_test_l_english.yml",
            $$"""
            l_english:
             entry_root:0 "Main $ai_param_target|G$ with $ai_param_hop1$ and $@ai_archive_cap$ and $ai_cycle_a$ and $ai_self_loop$ plus $MISSING_RUNTIME$ $@missing_var$"
             ai_param_target:0 "Magistrate"
             ai_param_hop1:0 "Relay ($ai_param_hop2$)"
             ai_param_hop2:0 "Array ($ai_param_hop3$)"
             ai_param_hop3:0 "Third-Hop Beacon"
             ai_cycle_a:0 "Alpha ($ai_cycle_b$)"
             ai_cycle_b:0 "Beta ($ai_cycle_a$)"
             ai_self_loop:0 "Self ($ai_self_loop$)"
            """.trimIndent(),
        ) as ParadoxLocalisationFile
        ParadoxAnalysisInjectionManager.clearMarkedFileInfo()
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(targetFile)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }
        val rootOnly = listOf(contexts.first())
        val contributor = LocalisationParameterResolutionContextContributor()

        // 1. maxResolutionDepth = 2：展开至 hop1 -> hop2，并在 hop3 截断；cycles/self-loop/missing 安全收敛
        val depth2Result = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = targetFile,
                    allContexts = contexts,
                    batchContexts = rootOnly,
                    targetLocale = CwtLocaleConfig.resolveFallback(),
                    options = LocalisationAiContextOptions(
                        includeMetadata = false,
                        includeKeyNamespaceHints = false,
                        includeNeighborEntries = false,
                        includeOtherLocaleReferences = false,
                        includeRichTextSyntaxNotes = false,
                        includeSyntheticMemory = false,
                        includeConceptResolutions = false,
                        includeParameterResolutions = true,
                        maxResolutionDepth = 2,
                        maxResolvedReferences = 10,
                    ),
                ),
                contributors = listOf(contributor),
            )
        }

        val depth2Text = depth2Result.formatSections(LocalisationAiContextSections.CONTEXT)
        Assert.assertTrue(depth2Text.contains("ai_param_target: \"Magistrate\""))
        Assert.assertTrue(depth2Text.contains($$"ai_param_hop1: \"Relay ($ai_param_hop2$)\""))
        Assert.assertTrue(depth2Text.contains($$"ai_param_hop2: \"Array ($ai_param_hop3$)\""))
        Assert.assertFalse("Depth 3 should not expand when maxResolutionDepth=2:\n$depth2Text", depth2Text.contains("Third-Hop Beacon"))
        Assert.assertTrue(depth2Text.contains("@ai_archive_cap = 250"))
        Assert.assertTrue(depth2Text.contains("ai_cycle_a:"))
        Assert.assertTrue(depth2Text.contains("ai_cycle_b:"))
        Assert.assertTrue(depth2Text.contains("ai_self_loop:"))
        Assert.assertFalse(depth2Text.contains("MISSING_RUNTIME"))
        Assert.assertFalse(depth2Text.contains("missing_var"))

        // 2. maxResolutionDepth = 3：继续展开至第 3 跳 hop3
        val depth3Result = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = targetFile,
                    allContexts = contexts,
                    batchContexts = rootOnly,
                    targetLocale = CwtLocaleConfig.resolveFallback(),
                    options = LocalisationAiContextOptions(
                        includeMetadata = false,
                        includeKeyNamespaceHints = false,
                        includeNeighborEntries = false,
                        includeOtherLocaleReferences = false,
                        includeRichTextSyntaxNotes = false,
                        includeSyntheticMemory = false,
                        includeConceptResolutions = false,
                        includeParameterResolutions = true,
                        maxResolutionDepth = 3,
                        maxResolvedReferences = 10,
                    ),
                ),
                contributors = listOf(contributor),
            )
        }
        val depth3Text = depth3Result.formatSections(LocalisationAiContextSections.CONTEXT)
        Assert.assertTrue(depth3Text.contains("Third-Hop Beacon"))
    }

    @Test
    fun collect_parameterResolution_localePreferencePolicy() {
        initConfigGroups(project, ParadoxGameType.Stellaris)
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/pref_l_english.yml")
        myFixture.configureByText(
            "pref_l_english.yml",
            """
            l_english:
             shared_term:0 "English Term"
            """.trimIndent(),
        )
        markFileInfo(ParadoxGameType.Stellaris, "localisation/simp_chinese/pref_l_simp_chinese.yml")
        val cnFile = myFixture.configureByText(
            "pref_l_simp_chinese.yml",
            $$"""
            l_simp_chinese:
             shared_term:0 "中文术语"
             use_term:0 "Use $shared_term$"
            """.trimIndent(),
        ) as ParadoxLocalisationFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(cnFile)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }
        val contributor = LocalisationParameterResolutionContextContributor()
        val settingsState = ChronicleSettings.getInstance().state
        val oldPreferred = settingsState.preferredLocale
        settingsState.preferredLocale = ParadoxLocaleManager.ID_FALLBACK
        try {
            val usePreferred = runBlocking {
                AiContextManager.collect(
                    LocalisationAiContextRequest(
                        project = project,
                        file = cnFile,
                        allContexts = contexts,
                        batchContexts = listOf(contexts[1]),
                        targetLocale = CwtLocaleConfig.resolveFallback(),
                        options = LocalisationAiContextOptions(
                            includeMetadata = false,
                            includeKeyNamespaceHints = false,
                            includeNeighborEntries = false,
                            includeOtherLocaleReferences = false,
                            includeRichTextSyntaxNotes = false,
                            includeSyntheticMemory = false,
                            includeConceptResolutions = false,
                            preferPreferredLocaleForReferences = true,
                        ),
                    ),
                    contributors = listOf(contributor),
                )
            }
            Assert.assertTrue(usePreferred.formatSections(LocalisationAiContextSections.CONTEXT).contains("[l_english] shared_term: \"English Term\""))

            // preferredLocale 为 l_english，但当前上下文为 l_simp_chinese 且关闭 preferPreferredLocaleForReferences 时，优先命中 l_simp_chinese
            val cnLocale = ParadoxLocaleManager.getLocaleConfig("l_simp_chinese")
            val useContextFirst = runBlocking {
                AiContextManager.collect(
                    LocalisationAiContextRequest(
                        project = project,
                        file = cnFile,
                        allContexts = contexts,
                        batchContexts = listOf(contexts[1]),
                        targetLocale = cnLocale,
                        options = LocalisationAiContextOptions(
                            includeMetadata = false,
                            includeKeyNamespaceHints = false,
                            includeNeighborEntries = false,
                            includeOtherLocaleReferences = false,
                            includeRichTextSyntaxNotes = false,
                            includeSyntheticMemory = false,
                            includeConceptResolutions = false,
                            preferPreferredLocaleForReferences = false,
                        ),
                    ),
                    contributors = listOf(contributor),
                )
            }
            Assert.assertTrue(useContextFirst.formatSections(LocalisationAiContextSections.CONTEXT).contains("[l_simp_chinese] shared_term: \"中文术语\""))
        } finally {
            settingsState.preferredLocale = oldPreferred
        }
    }

    // endregion

    // region Concept Resolution & Mod Metadata

    @Test
    fun collect_stellarisConceptResolution_aliasAndTooltipOverride() {
        val loaded = AiTestMatrixSupport.loadDataset(myFixture, this, AiTestDatasets.STELLARIS_LOCALISATION)

        markFileInfo(loaded.rootInfo, "localisation/english/concept_usage_l_english.yml")
        val targetFile = myFixture.configureByText(
            "concept_usage_l_english.yml",
            """
            l_english:
             concept_usage_entry:0 "Via alias ['alias_kyber_resonance', Resonance] and override ['concept_jedi_archive']."
            """.trimIndent(),
        ) as ParadoxLocalisationFile
        targetFile.virtualFile.injectFileInfo(loaded.rootInfo, "localisation/english/concept_usage_l_english.yml")
        ParadoxAnalysisInjectionManager.clearMarkedFileInfo()
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(targetFile)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }
        val result = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = targetFile,
                    allContexts = contexts,
                    batchContexts = contexts,
                    targetLocale = CwtLocaleConfig.resolveFallback(),
                    options = LocalisationAiContextOptions(
                        includeMetadata = false,
                        includeKeyNamespaceHints = false,
                        includeNeighborEntries = false,
                        includeOtherLocaleReferences = false,
                        includeRichTextSyntaxNotes = false,
                        includeSyntheticMemory = false,
                        includeParameterResolutions = false,
                        includeConceptResolutions = true,
                    ),
                ),
                contributors = listOf(LocalisationConceptResolutionContextContributor()),
            )
        }

        val contextText = result.formatSections(LocalisationAiContextSections.CONTEXT)
        Assert.assertTrue("Missing alias-resolved concept:\n$contextText", contextText.contains("concept_kyber_attunement: \"Kyber Attunement\""))
        Assert.assertTrue("Missing concept_desc:\n$contextText", contextText.contains("concept_kyber_attunement_desc:"))
        Assert.assertTrue("Missing tooltip_override:\n$contextText", contextText.contains("jedi_archive_override_tt:"))
    }

    @Test
    fun collect_vic3CommandConceptResolution_extractsConceptAndNestedParameter() {
        val loaded = AiTestMatrixSupport.loadDataset(myFixture, this, AiTestDatasets.VIC3_LOCALISATION)
        val vic3Vf = loaded.targetFile.virtualFile.fileSystem
            .findFileByPath("${loaded.rootInfo.rootFile?.path}/localization/english/azeroth_l_english.yml")
            ?: myFixture.findFileInTempDir("localization/english/azeroth_l_english.yml")
        val psiFile = runSmartReadAction {
            PsiManager.getInstance(project).findFile(vic3Vf) as ParadoxLocalisationFile
        }
        val contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(psiFile)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }
        val dispatchBatch = contexts.filter { it.key == "azeroth_silvermoon_dispatch" }

        val result = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = psiFile,
                    allContexts = contexts,
                    batchContexts = dispatchBatch,
                    targetLocale = CwtLocaleConfig.resolveFallback(),
                    options = LocalisationAiContextOptions(
                        includeMetadata = false,
                        includeKeyNamespaceHints = false,
                        includeNeighborEntries = false,
                        includeOtherLocaleReferences = false,
                        includeRichTextSyntaxNotes = false,
                        includeSyntheticMemory = false,
                        includeParameterResolutions = true,
                        includeConceptResolutions = true,
                    ),
                ),
                contributors = LocalisationAiContextContributorRegistry.entries,
            )
        }

        val contextText = result.formatSections(LocalisationAiContextSections.CONTEXT)
        Assert.assertTrue("Missing Concept('...') definition:\n$contextText", contextText.contains("concept_stormwind_charter: \"Stormwind Royal Charter\""))
        Assert.assertTrue("Missing nested |q parameter:\n$contextText", contextText.contains("azeroth_sunwell_edict: \"Silvermoon Transit Accord\""))
    }

    @Test
    fun collect_metadataIncludesModNameWhenRootInfoIsMod() {
        initConfigGroups(project, ParadoxGameType.Stellaris)
        val targetFile = myFixture.configureByText(
            "mod_meta_l_simp_chinese.yml",
            """
            l_simp_chinese:
             mod_meta_entry:0 "模组元数据测试。"
            """.trimIndent(),
        ) as ParadoxLocalisationFile
        val rootVf = targetFile.virtualFile.parent
        val modMetadata = object : ParadoxRootMetadata.Mod {
            override val name: String = "Chronicle In-Memory Mod"
            override val version: String = "1.0"
            override val rootPath: Path = Path.of("in-memory-mod")
            override val infoPath: Path? = null
            override val info: ParadoxRootMetadataInfo? = null
            override val infoPresentablePath: String? = null
            override val gameTypeInfo: ParadoxGameTypeInfo = ParadoxGameTypeInfo(ParadoxGameType.Stellaris) { ParadoxGameType.Stellaris.title }
            override val supportedVersion: String? = null
            override val picture: String? = null
            override val tags: Set<String> = emptySet()
            override val remoteId: String? = null
            override val source: ParadoxModSource = ParadoxModSource.Local
        }
        val modRootInfo = ParadoxRootInfo.Mod(rootVf, modMetadata)
        targetFile.virtualFile.injectFileInfo(modRootInfo, "localisation/simp_chinese/mod_meta_l_simp_chinese.yml")

        val contexts = runSmartReadAction {
            ParadoxLocalisationFileManipulationService.localisations(targetFile)
                .map { ParadoxLocalisationManipulationContext.create(it) }
                .toList()
        }

        val result = runBlocking {
            AiContextManager.collect(
                LocalisationAiContextRequest(
                    project = project,
                    file = targetFile,
                    allContexts = contexts,
                    batchContexts = contexts,
                    targetLocale = CwtLocaleConfig.resolveFallback(),
                    options = LocalisationAiContextOptions(
                        includeKeyNamespaceHints = false,
                        includeNeighborEntries = false,
                        includeOtherLocaleReferences = false,
                        includeRichTextSyntaxNotes = false,
                        includeSyntheticMemory = false,
                        includeParameterResolutions = false,
                        includeConceptResolutions = false,
                    ),
                ),
                contributors = listOf(LocalisationMetadataContextContributor.DEFAULT),
            )
        }

        val metadataText = result.formatSections(LocalisationAiContextSections.METADATA)
        Assert.assertTrue("Missing Mod metadata:\n$metadataText", metadataText.contains("- Mod: Chronicle In-Memory Mod"))
        Assert.assertTrue("Missing Game metadata:\n$metadataText", metadataText.contains("- Game: Stellaris (stellaris)"))
    }

    // endregion
}
