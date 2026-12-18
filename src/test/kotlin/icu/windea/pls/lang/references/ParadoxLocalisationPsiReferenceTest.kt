package icu.windea.pls.lang.references

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.openapi.util.TextRange
import com.intellij.psi.util.PsiTreeUtil
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.IncorrectOperationException
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.core.util.ReadWriteAccess
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.lang.psi.ParadoxScriptedVariableReference
import icu.windea.pls.lang.psi.light.ParadoxLocalisationParameterLightElement
import icu.windea.pls.lang.references.localisation.ParadoxLocalisationConceptPsiReference
import icu.windea.pls.lang.references.localisation.ParadoxLocalisationExpressionPsiReference
import icu.windea.pls.lang.references.localisation.ParadoxLocalisationIconPsiReference
import icu.windea.pls.lang.references.localisation.ParadoxLocalisationLocalePsiReference
import icu.windea.pls.lang.references.localisation.ParadoxLocalisationParameterPsiReference
import icu.windea.pls.lang.references.localisation.ParadoxLocalisationTextColorPsiReference
import icu.windea.pls.lang.references.localisation.ParadoxLocalisationTextFormatPsiReference
import icu.windea.pls.lang.references.localisation.ParadoxLocalisationTextIconPsiReference
import icu.windea.pls.localisation.psi.ParadoxLocalisationColorfulText
import icu.windea.pls.localisation.psi.ParadoxLocalisationCommandText
import icu.windea.pls.localisation.psi.ParadoxLocalisationConceptCommand
import icu.windea.pls.localisation.psi.ParadoxLocalisationIcon
import icu.windea.pls.localisation.psi.ParadoxLocalisationLocale
import icu.windea.pls.localisation.psi.ParadoxLocalisationParameter
import icu.windea.pls.localisation.psi.ParadoxLocalisationParameterArgument
import icu.windea.pls.localisation.psi.ParadoxLocalisationProperty
import icu.windea.pls.localisation.psi.ParadoxLocalisationTextFormat
import icu.windea.pls.localisation.psi.ParadoxLocalisationTextIcon
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 本地化语言 PSI 引用解析、多目标查找与重命名测试。
 *
 * @see ParadoxLocalisationExpressionPsiReference
 * @see ParadoxLocalisationConceptPsiReference
 * @see ParadoxLocalisationIconPsiReference
 * @see ParadoxLocalisationLocalePsiReference
 * @see ParadoxLocalisationParameterPsiReference
 * @see ParadoxLocalisationTextColorPsiReference
 * @see ParadoxLocalisationTextFormatPsiReference
 * @see ParadoxLocalisationTextIconPsiReference
 * @see ParadoxScriptedVariablePsiReference
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxLocalisationPsiReferenceTest : BasePlatformTestCase(), ChronicleTestScope {
    private var oldPreferredLocale: String? = null

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        oldPreferredLocale = ChronicleSettings.getInstance().state.preferredLocale
        markIntegrationTest()
        markRootDirectory("features/references")
        markConfigDirectory("features/references/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris, ParadoxGameType.Vic3)
    }

    @After
    fun doTearDown() {
        ChronicleSettings.getInstance().state.preferredLocale = oldPreferredLocale
        clearIntegrationTest()
    }

    // region Expression & Command

    @Test
    fun localisationExpression_commandAndCompositeReferences_resolveMultiResolveAndRename() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_loc/00_loc_sloc.txt")
        val slocFile = myFixture.configureByText(
            "00_loc_sloc.txt",
            """
            defined_text = {
                name = GetExprTarget
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val slocDef = slocFile.block!!.propertyList.single()

        markFileInfo(ParadoxGameType.Stellaris, "localisation/00_expr_l_english.yml")
        myFixture.configureByText(
            "00_expr_l_english.yml",
            """
            l_english:
             expr_key:0 "[GetExprTarget]"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val cmdText = PsiTreeUtil.findChildOfType(myFixture.file, ParadoxLocalisationCommandText::class.java)!!
        val exprRef = ParadoxLocalisationExpressionPsiReference(cmdText, TextRange.create(0, cmdText.textLength))
        // composite reference exposes child node references via getReferences()
        val nodeRefs = exprRef.getReferences()
        assertEquals(1, nodeRefs.size)
        assertSame(slocDef, nodeRefs.single().resolve())
        assertNull(exprRef.resolve())

        WriteCommandAction.runWriteCommandAction(project) {
            exprRef.handleElementRename("GetExprRenamed")
        }
        assertTrue(myFixture.file.text.contains("[GetExprRenamed]"))
    }

    // endregion

    // region Concept

    @Test
    fun concept_byNameAndAlias_resolveRangeAndRename() {
        markFileInfo(ParadoxGameType.Stellaris, "common/game_concepts/00_concepts.txt")
        val conceptFile = myFixture.configureByText(
            "00_concepts.txt",
            """
            concept_alpha = {
                alias = { concept_alias }
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val conceptDef = conceptFile.block!!.propertyList.single()

        markFileInfo(ParadoxGameType.Stellaris, "localisation/00_concept_l_english.yml")
        myFixture.configureByText(
            "00_concept_l_english.yml",
            """
            l_english:
             loc_by_name:0 "['concept_alpha', 'Alpha']"
             loc_by_alias:0 "['concept_alias']"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val concepts = PsiTreeUtil.findChildrenOfType(myFixture.file, ParadoxLocalisationConceptCommand::class.java).toList()
        val byNameRef = concepts[0].references.filterIsInstance<ParadoxLocalisationConceptPsiReference>().single()
        val byAliasRef = concepts[1].references.filterIsInstance<ParadoxLocalisationConceptPsiReference>().single()

        assertEquals(TextRange.create(2, 2 + "concept_alpha".length), byNameRef.rangeInElement)
        assertSame(conceptDef, byNameRef.resolve())
        assertSame(conceptDef, byAliasRef.resolve())

        // Cannot rename when resolved via alias
        assertThrows(IncorrectOperationException::class.java) {
            WriteCommandAction.runWriteCommandAction(project) {
                byAliasRef.handleElementRename("concept_beta")
            }
        }

        WriteCommandAction.runWriteCommandAction(project) {
            byNameRef.handleElementRename("concept_beta")
        }
        assertTrue(myFixture.file.text.contains("['concept_beta', 'Alpha']"))
    }

    // endregion

    // region Icon, Locale, Parameter & ScriptedVariable

    @Test
    fun icon_spriteAndJob_resolveMultiResolveRangeAndRename() {
        markFileInfo(ParadoxGameType.Stellaris, "interface/00_sprites.gfx")
        val spriteFile = myFixture.configureByText(
            "00_sprites.gfx",
            """
            spriteTypes = {
                spriteType = {
                    name = "GFX_test_badge"
                }
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val spriteDef = PsiTreeUtil.findChildrenOfType(spriteFile, ParadoxScriptProperty::class.java)
            .first { it.name == "spriteType" }

        markFileInfo(ParadoxGameType.Stellaris, "common/jobs/00_jobs.txt")
        val jobFile = myFixture.configureByText("00_jobs.txt", "researcher = {}") as ParadoxScriptFile
        val jobDef = jobFile.block!!.propertyList.single()

        markFileInfo(ParadoxGameType.Stellaris, "localisation/00_icons_l_english.yml")
        myFixture.configureByText(
            "00_icons_l_english.yml",
            """
            l_english:
             icon_line:0 "£test_badge£ £job_researcher£"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val icons = PsiTreeUtil.findChildrenOfType(myFixture.file, ParadoxLocalisationIcon::class.java).toList()
        val spriteIconRef = icons[0].references.filterIsInstance<ParadoxLocalisationIconPsiReference>().single()
        val jobIconRef = icons[1].references.filterIsInstance<ParadoxLocalisationIconPsiReference>().single()

        assertEquals(TextRange.create(1, 1 + "test_badge".length), spriteIconRef.rangeInElement)
        assertSame(spriteDef, spriteIconRef.resolve())
        assertEquals(listOf(spriteDef), spriteIconRef.multiResolve(false).mapNotNull { it.element })
        assertSame(jobDef, jobIconRef.resolve())

        WriteCommandAction.runWriteCommandAction(project) {
            spriteIconRef.handleElementRename("renamed_badge")
        }
        assertTrue(myFixture.file.text.contains("£renamed_badge£"))
    }

    @Test
    fun locale_resolveRangeAndRenameRejection() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/00_locale_l_english.yml")
        myFixture.configureByText(
            "00_locale_l_english.yml",
            """
            <caret>l_english:
             k:0 "Hello"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val locale = myFixture.findElementAtCaret()?.parentOfType<ParadoxLocalisationLocale>(withSelf = true)!!
        val ref = locale.references.filterIsInstance<ParadoxLocalisationLocalePsiReference>().single()
        assertEquals(TextRange.create(0, "l_english".length), ref.rangeInElement)

        val resolved = ref.resolve() as? CwtProperty
        assertNotNull(resolved)
        assertEquals("l_english", resolved!!.name)

        assertThrows(IncorrectOperationException::class.java) {
            WriteCommandAction.runWriteCommandAction(project) {
                ref.handleElementRename("l_simp_chinese")
            }
        }
    }

    @Test
    fun parameter_localisationAndParameterFallback_resolveMultiResolveAndRename() {
        ChronicleSettings.getInstance().state.preferredLocale = "l_simp_chinese"

        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_loc_param.txt")
        myFixture.configureByText(
            "00_loc_param.txt",
            """
            param_owner = {
                loc_param_block = {
                    DYNAMIC_ARG = "value"
                }
            }
            """.trimIndent(),
        )

        markFileInfo(ParadoxGameType.Stellaris, "localisation/00_target_l_english.yml")
        val enFile = myFixture.configureByText(
            "00_target_l_english.yml",
            """
            l_english:
             shared_key:0 "English"
            """.trimIndent(),
        )
        markFileInfo(ParadoxGameType.Stellaris, "localisation/00_target_l_simp_chinese.yml")
        val zhFile = myFixture.configureByText(
            "00_target_l_simp_chinese.yml",
            """
            l_simp_chinese:
             shared_key:0 "Chinese"
            """.trimIndent(),
        )

        markFileInfo(ParadoxGameType.Stellaris, "localisation/01_usage_l_english.yml")
        myFixture.configureByText(
            "01_usage_l_english.yml",
            $$"""
            l_english:
             param_owner:0 "Key: $shared_key$ Arg: $DYNAMIC_ARG$"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val params = PsiTreeUtil.findChildrenOfType(myFixture.file, ParadoxLocalisationParameter::class.java).toList()
        val locParamRef = params[0].references.filterIsInstance<ParadoxLocalisationParameterPsiReference>().single()
        val argParamRef = params[1].references.filterIsInstance<ParadoxLocalisationParameterPsiReference>().single()

        assertEquals(TextRange.create(1, 1 + "shared_key".length), locParamRef.rangeInElement)
        val zhProp = PsiTreeUtil.findChildOfType(zhFile, ParadoxLocalisationProperty::class.java)!!
        val enProp = PsiTreeUtil.findChildOfType(enFile, ParadoxLocalisationProperty::class.java)!!

        // File locale (`l_english`) is preferred when resolving from an `l_english` file
        assertSame(enProp, locParamRef.resolveLocalisation())
        val multi = locParamRef.multiResolve(false).mapNotNull { it.element }
        assertTrue(enProp in multi)
        assertTrue(zhProp in multi)

        // Fallback to localisation parameter light element when no matching localisation property exists
        val lightParam = argParamRef.resolve() as? ParadoxLocalisationParameterLightElement
        assertNotNull(lightParam)
        assertEquals("DYNAMIC_ARG", lightParam!!.name)
        assertEquals(ReadWriteAccess.Read, lightParam.readWriteAccess)

        WriteCommandAction.runWriteCommandAction(project) {
            locParamRef.handleElementRename("renamed_key")
        }
        assertTrue(myFixture.file.text.contains($$"$renamed_key$"))
    }

    @Test
    fun scriptedVariable_embeddedInLocalisation_resolveMultiResolveRangeAndRename() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_loc_sv.txt")
        val svFile = myFixture.configureByText("00_loc_sv.txt", "@loc_sv = 99") as ParadoxScriptFile
        val svDecl = PsiTreeUtil.findChildOfType(svFile, ParadoxScriptScriptedVariable::class.java)!!

        markFileInfo(ParadoxGameType.Stellaris, "localisation/00_sv_l_english.yml")
        myFixture.configureByText(
            "00_sv_l_english.yml",
            $$"""
            l_english:
             sv_usage:0 "Value: $@<caret>loc_sv$"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val svRefElement = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptedVariableReference>(withSelf = true)!!
        val ref = svRefElement.references.filterIsInstance<ParadoxScriptedVariablePsiReference>().single()
        assertEquals(TextRange.create(1, 1 + "loc_sv".length), ref.rangeInElement)
        assertSame(svDecl, ref.resolve())
        assertEquals(listOf(svDecl), ref.multiResolve(false).mapNotNull { it.element })

        WriteCommandAction.runWriteCommandAction(project) {
            ref.handleElementRename("loc_sv_new")
        }
        assertTrue(myFixture.file.text.contains($$"$@loc_sv_new$"))
    }

    // endregion

    // region TextColor, TextFormat & TextIcon

    @Test
    fun textColor_colorfulTextAndParameterArgument_resolveAndRenameContract() {
        markFileInfo(ParadoxGameType.Stellaris, "interface/00_colors.gfx")
        val colorFile = myFixture.configureByText(
            "00_colors.gfx",
            """
            textcolors = {
                R = { 255 0 0 }
                G = { 0 255 0 }
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val redProp = PsiTreeUtil.findChildrenOfType(colorFile, ParadoxScriptProperty::class.java)
            .first { it.name == "R" }

        markFileInfo(ParadoxGameType.Stellaris, "localisation/00_colors_l_english.yml")
        myFixture.configureByText(
            "00_colors_l_english.yml",
            $$"""
            l_english:
             color_key:0 "§Rred text§! and $other_key|R$"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val colorful = PsiTreeUtil.findChildOfType(myFixture.file, ParadoxLocalisationColorfulText::class.java)!!
        val colorfulRef = colorful.references.filterIsInstance<ParadoxLocalisationTextColorPsiReference>().single()
        assertEquals(TextRange.create(1, 2), colorfulRef.rangeInElement)
        assertSame(redProp, colorfulRef.resolve())

        val paramArg = PsiTreeUtil.findChildOfType(myFixture.file, ParadoxLocalisationParameterArgument::class.java)!!
        val argRef = paramArg.references.filterIsInstance<ParadoxLocalisationTextColorPsiReference>().single()
        assertEquals(TextRange.create(0, 1), argRef.rangeInElement)
        assertSame(redProp, argRef.resolve())

        // Argument color reference does not support rename; ColorfulText reference does
        assertThrows(IncorrectOperationException::class.java) {
            WriteCommandAction.runWriteCommandAction(project) {
                argRef.handleElementRename("G")
            }
        }
        WriteCommandAction.runWriteCommandAction(project) {
            colorfulRef.handleElementRename("G")
        }
        assertTrue(myFixture.file.text.contains("§Gred text§!"))
    }

    @Test
    fun textFormat_andTextIcon_vic3_resolveMultiResolveRangeAndRename() {
        markFileInfo(ParadoxGameType.Vic3, "gui/00_formatting.gui")
        val guiFile = myFixture.configureByText(
            "00_formatting.gui",
            """
            textformatting = {
                format = {
                    name = bold_style
                }
            }
            texticon = {
                icon = gold_icon
            }
            """.trimIndent(),
        ) as ParadoxScriptFile
        val formatDef = PsiTreeUtil.findChildrenOfType(guiFile, ParadoxScriptProperty::class.java)
            .first { it.name == "format" }
        val textIconDef = PsiTreeUtil.findChildrenOfType(guiFile, ParadoxScriptProperty::class.java)
            .first { it.name == "texticon" }

        markFileInfo(ParadoxGameType.Vic3, "localisation/00_jomini_l_english.yml")
        myFixture.configureByText(
            "00_jomini_l_english.yml",
            """
            l_english:
             fmt_key:0 "#bold_style Styled#! @gold_icon!"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val fmt = PsiTreeUtil.findChildOfType(myFixture.file, ParadoxLocalisationTextFormat::class.java)!!
        val fmtRef = fmt.references.filterIsInstance<ParadoxLocalisationTextFormatPsiReference>().single()
        assertEquals(TextRange.create(1, 1 + "bold_style".length), fmtRef.rangeInElement)
        assertSame(formatDef, fmtRef.resolve())
        assertEquals(listOf(formatDef), fmtRef.multiResolve(false).mapNotNull { it.element })

        val textIcon = PsiTreeUtil.findChildOfType(myFixture.file, ParadoxLocalisationTextIcon::class.java)!!
        val textIconRef = textIcon.references.filterIsInstance<ParadoxLocalisationTextIconPsiReference>().single()
        assertEquals(TextRange.create(1, 1 + "gold_icon".length), textIconRef.rangeInElement)
        assertSame(textIconDef, textIconRef.resolve())
        assertEquals(listOf(textIconDef), textIconRef.multiResolve(false).mapNotNull { it.element })

        WriteCommandAction.runWriteCommandAction(project) {
            fmtRef.handleElementRename("italic_style")
            textIconRef.handleElementRename("silver_icon")
        }
        assertTrue(myFixture.file.text.contains("#italic_style Styled#! @silver_icon!"))
    }

    // endregion
}
