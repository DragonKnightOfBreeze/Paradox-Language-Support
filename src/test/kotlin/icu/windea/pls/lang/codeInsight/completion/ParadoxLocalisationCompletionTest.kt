package icu.windea.pls.lang.codeInsight.completion

import com.intellij.codeInsight.completion.CompletionType
import com.intellij.codeInsight.lookup.LookupElementPresentation
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.ui.JBColor
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.lang.codeInsight.completion.localisation.ParadoxLocalisationColorCompletionProvider
import icu.windea.pls.lang.codeInsight.completion.localisation.ParadoxLocalisationCompletionContributor
import icu.windea.pls.lang.codeInsight.completion.localisation.ParadoxLocalisationConceptCompletionProvider
import icu.windea.pls.lang.codeInsight.completion.localisation.ParadoxLocalisationExpressionCompletionProvider
import icu.windea.pls.lang.codeInsight.completion.localisation.ParadoxLocalisationIconCompletionProvider
import icu.windea.pls.lang.codeInsight.completion.localisation.ParadoxLocalisationLocaleCompletionProvider
import icu.windea.pls.lang.codeInsight.completion.localisation.ParadoxLocalisationNameCompletionProvider
import icu.windea.pls.lang.codeInsight.completion.localisation.ParadoxLocalisationParameterCompletionProvider
import icu.windea.pls.lang.codeInsight.completion.localisation.ParadoxLocalisationScriptedVariableReferenceCompletionProvider
import icu.windea.pls.lang.codeInsight.completion.localisation.ParadoxLocalisationTextFormatCompletionProvider
import icu.windea.pls.lang.codeInsight.completion.localisation.ParadoxLocalisationTextIconCompletionProvider
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 本地化语言代码补全测试。
 *
 * @see ParadoxLocalisationCompletionContributor
 * @see ParadoxLocalisationLocaleCompletionProvider
 * @see ParadoxLocalisationNameCompletionProvider
 * @see ParadoxLocalisationColorCompletionProvider
 * @see ParadoxLocalisationParameterCompletionProvider
 * @see ParadoxLocalisationScriptedVariableReferenceCompletionProvider
 * @see ParadoxLocalisationIconCompletionProvider
 * @see ParadoxLocalisationConceptCompletionProvider
 * @see ParadoxLocalisationTextIconCompletionProvider
 * @see ParadoxLocalisationTextFormatCompletionProvider
 * @see ParadoxLocalisationExpressionCompletionProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationCompletionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/completion")
        markConfigDirectory("features/completion/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris, ParadoxGameType.Vic3)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Locale & Localisation Name

    @Test
    fun localeProvider_prioritizesFilenameLocaleAndHandlesColonAndIndentOnInsert() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_test_l_english.yml")
        myFixture.configureByText("00_test_l_english.yml", "l_<caret>")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val elements = myFixture.lookupElements.orEmpty()
        val strings = elements.map { it.lookupString }
        assertContainsElements(strings, "l_english", "l_simp_chinese", "l_default")

        // Mismatched locale is grayed out
        val zhItem = elements.first { it.lookupString == "l_simp_chinese" }
        val zhPresentation = LookupElementPresentation()
        zhItem.renderElement(zhPresentation)
        assertEquals(JBColor.GRAY, zhPresentation.itemTextForeground)

        // Matching locale inserts colon + newline + indent when at EOF
        val enItem = elements.first { it.lookupString == "l_english" }
        myFixture.lookup.currentItem = enItem
        myFixture.finishLookup('\n')
        myFixture.checkResult("l_english:\n <caret>")
    }

    @Test
    fun localeProvider_whenColonAlreadyExists_movesCaretPastColon() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/01_test_l_english.yml")
        myFixture.configureByText("01_test_l_english.yml", "l_<caret>:\n KEY:0 \"hi\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val enItemExistingColon = myFixture.lookupElements!!.first { it.lookupString == "l_english" }
        myFixture.lookup.currentItem = enItemExistingColon
        myFixture.finishLookup('\n')
        myFixture.checkResult("l_english:<caret>\n KEY:0 \"hi\"")
    }

    @Test
    fun localisationNameProvider_completesIndexedKeysAndRespectsSetting() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_defs_l_english.yml")
        myFixture.configureByText(
            "00_defs_l_english.yml",
            """
            l_english:
             ALPHA_ONE:0 "Alpha One"
             ALPHA_TWO:0 "Alpha Two"
            """.trimIndent(),
        )

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/01_edit_l_english.yml")
        myFixture.configureByText(
            "01_edit_l_english.yml",
            """
            l_english:
             ALPHA_<caret>:0 "Test"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val strings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(strings, "ALPHA_ONE", "ALPHA_TWO")

        // Disabled when completeLocalisationNames = false
        val state = ChronicleSettings.getInstance().state.completion
        val oldVal = state.completeLocalisationNames
        try {
            state.completeLocalisationNames = false
            myFixture.configureByText(
                "02_edit_l_english.yml",
                """
                l_english:
                 ALPHA_<caret>:0 "Test"
                """.trimIndent(),
            )
            IndexingTestUtil.waitUntilIndexesAreReady(project)
            val disabledStrings = myFixture.complete(CompletionType.BASIC)?.map { it.lookupString }.orEmpty()
            assertFalse("ALPHA_ONE should not appear when completeLocalisationNames=false", "ALPHA_ONE" in disabledStrings)
        } finally {
            state.completeLocalisationNames = oldVal
        }
    }

    // endregion

    // region Color, Parameter & Scripted Variable Reference

    @Test
    fun colorProvider_completesTextColorsAndReplacesExistingColorIdOnEnter() {
        markFileInfo(ParadoxGameType.Stellaris, "interface/00_colors.gfx")
        myFixture.configureByText(
            "00_colors.gfx",
            """
            textcolors = {
                R = { 255 0 0 }
                G = { 0 255 0 }
            }
            """.trimIndent(),
        )

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_colors_l_english.yml")
        myFixture.configureByText(
            "00_colors_l_english.yml",
            """
            l_english:
             COLORED_TEXT:0 "§<caret>Rhello§!"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val strings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(strings, "R", "G")

        // Pressing Enter deletes original colorId `R` after inserting `G`
        val greenItem = myFixture.lookupElements!!.first { it.lookupString == "G" }
        myFixture.lookup.currentItem = greenItem
        myFixture.finishLookup('\n')
        myFixture.checkResult(
            """
            l_english:
             COLORED_TEXT:0 "§G<caret>hello§!"
            """.trimIndent(),
        )
    }

    @Test
    fun parameterProvider_completesLocalisationParametersAndOtherLocalisations() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_loc_param.txt")
        myFixture.configureByText(
            "00_loc_param.txt",
            """
            param_host = {
                loc_ref = PARAM_TARGET_LOC
                loc_param_block = {
                    CUSTOM_PARAM = "val"
                }
            }
            """.trimIndent(),
        )

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_params_l_english.yml")
        myFixture.configureByText(
            "00_params_l_english.yml",
            """
            l_english:
             REF_LOC:0 "Ref"
             PARAM_TARGET_LOC:0 "${'$'}<caret>${'$'}"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val strings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(strings, "CUSTOM_PARAM", "REF_LOC")
    }

    @Test
    fun scriptedVariableReferenceProvider_completesGlobalVariablesInLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_loc_vars.txt")
        myFixture.configureByText("00_loc_vars.txt", "@loc_global_var = 99")

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_sv_l_english.yml")
        myFixture.configureByText(
            "00_sv_l_english.yml",
            """
            l_english:
             SV_LOC:0 "${'$'}@loc_<caret>${'$'}"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val strings = myFixture.lookupElementStrings.orEmpty()
        assertTrue("Expected loc_global_var in $strings", "loc_global_var" in strings)
    }

    // endregion

    // region Icon, Concept, TextIcon, TextFormat & Expression

    @Test
    fun iconProvider_completesIconsFromSpriteDefinitions() {
        markFileInfo(ParadoxGameType.Stellaris, "interface/00_icons.gfx")
        myFixture.configureByText(
            "00_icons.gfx",
            """
            spriteTypes = {
                spriteType = {
                    name = "GFX_alpha_icon"
                    textureFile = "gfx/icons/alpha.dds"
                }
                spriteType = {
                    name = "GFX_text_beta_icon"
                    textureFile = "gfx/icons/beta.dds"
                }
            }
            """.trimIndent(),
        )

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_icons_l_english.yml")
        myFixture.configureByText(
            "00_icons_l_english.yml",
            """
            l_english:
             ICON_LOC:0 "£<caret>£"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val strings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(strings, "alpha_icon", "beta_icon")
    }

    @Test
    fun conceptProvider_completesGameConceptsAndAliasesInStellaris() {
        markFileInfo(ParadoxGameType.Stellaris, "common/game_concepts/00_concepts.txt")
        myFixture.configureByText(
            "00_concepts.txt",
            """
            concept_alpha = {
                alias = { concept_alpha_alias }
            }
            concept_beta = {}
            """.trimIndent(),
        )

        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_concept_l_english.yml")
        myFixture.configureByText(
            "00_concept_l_english.yml",
            """
            l_english:
             CONCEPT_LOC:0 "['concept_<caret>']"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val strings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(strings, "concept_alpha", "concept_alpha_alias", "concept_beta")
    }

    @Test
    fun textIconAndTextFormatProviders_completeInVic3Localisation() {
        markFileInfo(ParadoxGameType.Vic3, "gui/00_formats.gui")
        myFixture.configureByText(
            "00_formats.gui",
            """
            texticon = {
                icon = custom_icon_a
            }
            texticon = {
                icon = custom_icon_b
            }
            textformatting = {
                format = {
                    name = custom_bold_fmt
                }
                format = {
                    name = custom_italic_fmt
                }
            }
            """.trimIndent(),
        )

        // Text icon completion (`@<caret>!`)
        markFileInfo(ParadoxGameType.Vic3, "localisation/english/00_jomini_l_english.yml")
        myFixture.configureByText(
            "00_jomini_l_english.yml",
            """
            l_english:
             TEXT_ICON_LOC:0 "@custom_<caret>!"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        assertContainsElements(myFixture.lookupElementStrings.orEmpty(), "custom_icon_a", "custom_icon_b")

        // Text format completion (`#<caret> text#!`)
        myFixture.configureByText(
            "01_jomini_l_english.yml",
            """
            l_english:
             TEXT_FMT_LOC:0 "#custom_<caret> styled#!"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        assertContainsElements(myFixture.lookupElementStrings.orEmpty(), "custom_bold_fmt", "custom_italic_fmt")
    }

    @Test
    fun expressionProvider_completesCommandsAndDatabaseObjectsInLocalisation() {
        markFileInfo(ParadoxGameType.Stellaris, "common/civics/00_civics.txt")
        myFixture.configureByText("00_civics.txt", "civic_one = {}\ncivic_two = {}")

        // Command expression completion inside `[...]`
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_expr_l_english.yml")
        myFixture.configureByText(
            "00_expr_l_english.yml",
            """
            l_english:
             CMD_LOC:0 "[This.<caret>]"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        assertTrue("GetName" in myFixture.lookupElementStrings.orEmpty())

        // Database object expression completion inside `['civic:<caret>']`
        myFixture.configureByText(
            "01_expr_l_english.yml",
            """
            l_english:
             DB_LOC:0 "['civic:<caret>']"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val dbStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(dbStrings, "civic_one", "civic_two")
    }

    // endregion
}
