package icu.windea.pls.lang.codeInsight.generation

import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.core.vfs.VirtualFileBomService
import icu.windea.pls.lang.codeInsight.ParadoxLocalisationCodeInsightContext
import icu.windea.pls.lang.codeInsight.ParadoxLocalisationCodeInsightInfo
import icu.windea.pls.lang.util.ParadoxLocaleManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.policies.ParadoxLocalisationGenerationStrategy
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxLocalisationGenerationService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationGenerationServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private var oldStrategy = ParadoxLocalisationGenerationStrategy.EmptyText
    private var oldStrategyText: String? = null
    private var oldStrategyLocale: String? = null
    private var oldBlankLineBetweenGroups = false

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_extra")
        markConfigDirectory("features/codeInsight_extra/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
        val generationSettings = ChronicleSettings.getInstance().state.generation
        oldStrategy = generationSettings.localisationStrategy
        oldStrategyText = generationSettings.localisationStrategyText
        oldStrategyLocale = generationSettings.localisationStrategyLocale
        oldBlankLineBetweenGroups = generationSettings.blankLineBetweenLocalisationGroups
    }

    @After
    fun doTearDown() {
        val generationSettings = ChronicleSettings.getInstance().state.generation
        generationSettings.localisationStrategy = oldStrategy
        generationSettings.localisationStrategyText = oldStrategyText
        generationSettings.localisationStrategyLocale = oldStrategyLocale
        generationSettings.blankLineBetweenLocalisationGroups = oldBlankLineBetweenGroups
        clearIntegrationTest()
    }

    private fun item(name: String, context: ParadoxLocalisationCodeInsightContext): ParadoxLocalisationGenerationElement.Item {
        val info = ParadoxLocalisationCodeInsightInfo(
            ParadoxLocalisationCodeInsightInfo.Type.Primary,
            name,
            null,
            context.locales.first(),
            check = true,
            missing = true,
            dynamic = false,
        )
        return ParadoxLocalisationGenerationElement.Item(name, info, context)
    }

    // region Context & Grouping

    @Test
    fun createContext_emptyElements_returnsEmptyChildren() {
        val locale = ParadoxLocaleManager.getPreferredLocaleConfig()
        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/00_defs.txt")
        val file = myFixture.configureByText("00_defs.txt", "")

        val context = ParadoxLocalisationGenerationService.createContext(file, locale, "tooltip", emptyList())
        assertTrue(context.children.isEmpty())
        assertEquals("generated_localisations_${locale.name}.yml", ParadoxLocalisationGenerationService.getFileName(context))
    }

    @Test
    fun createContext_deduplicatesAndMovesMatchingReferencesIntoLongerPrefixGroup() {
        val locale = ParadoxLocaleManager.getLocaleConfig("l_english")!!
        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/00_defs.txt")
        val file = myFixture.configureByText("00_defs.txt", "")

        val defShort = ParadoxLocalisationCodeInsightContext(ParadoxLocalisationCodeInsightContext.Type.Definition, "item", emptyList(), locales = listOf(locale))
        val defLong = ParadoxLocalisationCodeInsightContext(ParadoxLocalisationCodeInsightContext.Type.Definition, "item_elite", emptyList(), locales = listOf(locale))
        val modCtx = ParadoxLocalisationCodeInsightContext(ParadoxLocalisationCodeInsightContext.Type.Modifier, "mod_speed", emptyList(), locales = listOf(locale))
        val refCtx = ParadoxLocalisationCodeInsightContext(ParadoxLocalisationCodeInsightContext.Type.LocalisationReference, "refs", emptyList(), locales = listOf(locale))

        val generationSettings = ChronicleSettings.getInstance().state.generation
        val prevMove = generationSettings.moveIntoLocalisationGroups
        try {
            generationSettings.moveIntoLocalisationGroups = true
            val context = ParadoxLocalisationGenerationService.createContext(
                file,
                locale,
                "tip",
                listOf(
                    item("item", defShort),
                    item("item", defShort), // duplicate name should be deduplicated
                    item("item_elite", defLong),
                    item("mod_speed", modCtx),
                    item("item_elite_desc", refCtx), // should move into d:item_elite, not d:item
                    item("item.tooltip", refCtx), // should move into d:item
                    item("mod_speed-extra", refCtx), // should move into m:mod_speed
                    item("unrelated_key", refCtx), // stays in "__"
                ),
            )

            val groupInfos = context.children.map { it.infos.map { info -> info.name } }
            assertEquals(
                listOf(
                    listOf("item", "item.tooltip"),
                    listOf("item_elite", "item_elite_desc"),
                    listOf("mod_speed", "mod_speed-extra"),
                    listOf("unrelated_key"),
                ),
                groupInfos,
            )
        } finally {
            generationSettings.moveIntoLocalisationGroups = prevMove
        }
    }

    @Test
    fun createContext_whenMoveIntoLocalisationGroupsDisabled_keepsReferenceGroupSeparate() {
        val locale = ParadoxLocaleManager.getLocaleConfig("l_english")!!
        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/00_defs.txt")
        val file = myFixture.configureByText("00_defs.txt", "")

        val defCtx = ParadoxLocalisationCodeInsightContext(ParadoxLocalisationCodeInsightContext.Type.Definition, "item", emptyList(), locales = listOf(locale))
        val refCtx = ParadoxLocalisationCodeInsightContext(ParadoxLocalisationCodeInsightContext.Type.LocalisationReference, "refs", emptyList(), locales = listOf(locale))

        val generationSettings = ChronicleSettings.getInstance().state.generation
        val prevMove = generationSettings.moveIntoLocalisationGroups
        try {
            generationSettings.moveIntoLocalisationGroups = false
            val context = ParadoxLocalisationGenerationService.createContext(
                file,
                locale,
                null,
                listOf(item("item", defCtx), item("item_desc", refCtx)),
            )

            assertEquals(listOf(listOf("item"), listOf("item_desc")), context.children.map { it.infos.map { info -> info.name } })
        } finally {
            generationSettings.moveIntoLocalisationGroups = prevMove
        }
    }

    // endregion

    // region Text Rendering & File Generation

    private fun configureGenerationContext(): ParadoxLocalisationGenerationContext {
        val targetLocale = ParadoxLocaleManager.getLocaleConfig("l_simp_chinese")!!
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_ref_l_english.yml")
        myFixture.configureByText("00_ref_l_english.yml", "l_english:\n KEY_ONE: \"Reference Text\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(ParadoxGameType.Stellaris, "common/test_defs/00_defs.txt")
        val contextFile = myFixture.configureByText("00_defs.txt", "")

        val child1 = ParadoxLocalisationGenerationContext(project, contextFile, targetLocale, infos = listOf(ParadoxLocalisationGenerationInfo("KEY_ONE")))
        val child2 = ParadoxLocalisationGenerationContext(project, contextFile, targetLocale, infos = listOf(ParadoxLocalisationGenerationInfo("KEY_TWO"), ParadoxLocalisationGenerationInfo("KEY_EXPLICIT", "Explicit")))
        return ParadoxLocalisationGenerationContext(project, contextFile, targetLocale, "Gen Tip", children = listOf(child1, child2))
    }

    @Test
    fun getFileText_emptyTextStrategy_withBlankLineBetweenGroups() {
        val generationSettings = ChronicleSettings.getInstance().state.generation
        generationSettings.localisationStrategy = ParadoxLocalisationGenerationStrategy.EmptyText
        generationSettings.blankLineBetweenLocalisationGroups = true

        assertEquals(
            "l_simp_chinese:\n KEY_ONE: \"\"\n\n KEY_TWO: \"\"\n KEY_EXPLICIT: \"Explicit\"",
            ParadoxLocalisationGenerationService.getFileText(configureGenerationContext()),
        )
    }

    @Test
    fun getFileText_specificTextStrategy_withoutBlankLineBetweenGroups() {
        val generationSettings = ChronicleSettings.getInstance().state.generation
        generationSettings.localisationStrategy = ParadoxLocalisationGenerationStrategy.SpecificText
        generationSettings.localisationStrategyText = "TODO"
        generationSettings.blankLineBetweenLocalisationGroups = false

        assertEquals(
            "l_simp_chinese:\n KEY_ONE: \"TODO\"\n KEY_TWO: \"TODO\"\n KEY_EXPLICIT: \"Explicit\"",
            ParadoxLocalisationGenerationService.getFileText(configureGenerationContext()),
        )
    }

    @Test
    fun getFileText_fromLocaleStrategy_doesNotKeepSurroundingQuotes() {
        val generationSettings = ChronicleSettings.getInstance().state.generation
        generationSettings.localisationStrategy = ParadoxLocalisationGenerationStrategy.FromLocale
        generationSettings.localisationStrategyLocale = "l_english"
        generationSettings.blankLineBetweenLocalisationGroups = false

        assertEquals(
            "l_simp_chinese:\n KEY_ONE: \"Reference Text\"\n KEY_TWO: \"\"\n KEY_EXPLICIT: \"Explicit\"",
            ParadoxLocalisationGenerationService.getFileText(configureGenerationContext()),
        )
    }

    @Test
    fun generateFile_setsLocaleAndTooltipMetadata() {
        val targetLocale = ParadoxLocaleManager.getLocaleConfig("l_simp_chinese")!!
        val generatedFile = ParadoxLocalisationGenerationService.generateFile(configureGenerationContext())
        assertEquals("generated_localisations_l_simp_chinese.yml", generatedFile.name)
        assertTrue(VirtualFileBomService.hasBom(generatedFile, VirtualFileBomService.utf8Bom))
        assertEquals(targetLocale, generatedFile.getUserData(ParadoxLocalisationGenerationService.fileLocaleKey))
        assertEquals("Gen Tip", generatedFile.getUserData(ParadoxLocalisationGenerationService.fileTooltipKey))
    }

    // endregion
}
