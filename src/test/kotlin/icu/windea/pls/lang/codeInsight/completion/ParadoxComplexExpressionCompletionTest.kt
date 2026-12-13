package icu.windea.pls.lang.codeInsight.completion

import com.intellij.codeInsight.completion.CompletionType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 复杂表达式不完整模式解析与链式/分段补全测试。
 *
 * @see ParadoxComplexExpressionCompletionManager
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxComplexExpressionCompletionTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/completion")
        markConfigDirectory("features/completion/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region ScopeField, ValueField & VariableField

    @Test
    fun scopeField_chainAndScopeFiltering_completesNextValidScopesAndPrefixes() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        myFixture.configureByText("00_items.txt", "item_one = {}\nitem_two = {}")

        // test_scope_item pushes `country` scope: `fleet_link` and `dyn_scope:` are valid, `owner` (fleet/planet -> country) is filtered out
        markFileInfo(ParadoxGameType.Stellaris, "common/test_scope_items/00_scope_chain.txt")
        myFixture.configureByText(
            "00_scope_chain.txt",
            """
            host_country = {
                <caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val initialStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(initialStrings, "This", "Root", "fleet_link", "dyn_scope:", "arg_scope")
        assertFalse("owner should be filtered out in country scope", "owner" in initialStrings)

        // After `fleet_link.`, scope switches to `fleet`: `owner` becomes valid, `fleet_link` (country -> fleet) is filtered out
        myFixture.configureByText(
            "01_scope_chain.txt",
            """
            host_country = {
                fleet_link.<caret> = {
                    fleet_effect = yes
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val afterFleetStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(afterFleetStrings, "This", "owner", "arg_scope")
        assertFalse("fleet_link should be filtered out inside fleet scope", "fleet_link" in afterFleetStrings)

        // Dynamic scope data completion after `dyn_scope:`
        myFixture.configureByText(
            "02_scope_chain.txt",
            """
            host_country = {
                dyn_scope:<caret> = {
                    set_test_flag = f1
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val dynScopeStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(dynScopeStrings, "item_one", "item_two")
    }

    @Test
    fun scopeField_fromArgumentPrefix_insertsParentheses() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_scope_items/00_arg_scope.txt")
        myFixture.configureByText(
            "00_arg_scope.txt",
            """
            host_country = {
                arg_sc<caret> = {
                    fleet_effect = yes
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        myFixture.checkResult(
            """
            host_country = {
                arg_scope(<caret>) = {
                    fleet_effect = yes
                }
            }
            """.trimIndent(),
        )
    }

    @Test
    fun scopeField_insideArgumentPrefix_completesArguments() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        myFixture.configureByText("00_items.txt", "arg_item_a = {}\narg_item_b = {}")

        markFileInfo(ParadoxGameType.Stellaris, "common/test_scope_items/01_arg_scope.txt")
        myFixture.configureByText(
            "01_arg_scope.txt",
            """
            host_country = {
                "arg_scope(country, arg_item_<caret>)" = {
                    fleet_effect = yes
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val argStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(argStrings, "arg_item_a", "arg_item_b")
    }

    @Test
    fun valueField_chainScopeSwitchAndDynamicValueField_completesValidFields() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_scope_items/00_vf.txt")
        myFixture.configureByText(
            "00_vf.txt",
            """
            host_country = {
                min_count_vf = fleet_link.<caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val afterFleetStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(afterFleetStrings, "owner", "fleet_val", "dyn_val:", "value:")
        assertFalse("country_val should be filtered out in fleet scope", "country_val" in afterFleetStrings)

        // Dynamic value field prefix data completion (`dyn_val:`)
        myFixture.configureByText(
            "01_vf.txt",
            """
            host_country = {
                min_count_vf = dyn_val:<caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val dynValStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(dynValStrings, "alpha", "beta")
    }

    @Test
    fun variableField_chainAndVariableOnlyCompletion_completesVariables() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_scope_items/00_var_field.txt")
        myFixture.configureByText(
            "00_var_field.txt",
            """
            var_def = {
                set_variable = { which = fleet_var_one value = 1 }
            }
            """.trimIndent(),
        )

        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/00_var_field_use.txt")
        myFixture.configureByText(
            "00_var_field_use.txt",
            """
            complex_entry = {
                var_prop = fleet_link.<caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val strings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(strings, "This", "owner", "predef_var", "fleet_var_one")
        assertFalse("Static value fields must not appear in variable_field", "fleet_val" in strings)
    }

    // endregion

    // region Command Expression (Localisation)

    @Test
    fun commandExpression_chainAndDynamicArguments_completesByScope() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        myFixture.configureByText("00_items.txt", "cmd_item_a = {}\ncmd_item_b = {}")

        markFileInfo(ParadoxGameType.Stellaris, "localisation/test_cmd_l_english.yml")
        myFixture.configureByText(
            "test_cmd_l_english.yml",
            """
            l_english:
             TEST_CMD_1:0 "[GetCountry.<caret>]"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val countryCmdStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(countryCmdStrings, "GetName", "GetCountryCap", "GetFleet")
        assertFalse("GetFleetSpeed should be filtered out in country command scope", "GetFleetSpeed" in countryCmdStrings)

        // Dynamic command scope argument completion
        myFixture.configureByText(
            "test_cmd_2_l_english.yml",
            """
            l_english:
             TEST_CMD_2:0 "[GetDynItem(<caret>)]"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.complete(CompletionType.BASIC)
        val dynItemStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(dynItemStrings, "cmd_item_a", "cmd_item_b")

        // Dynamic command field argument completion
        myFixture.configureByText(
            "test_cmd_3_l_english.yml",
            """
            l_english:
             TEST_CMD_3:0 "[GetDynLabel(<caret>)]"
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.complete(CompletionType.BASIC)
        val dynLabelStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(dynLabelStrings, "alpha", "beta")
    }

    // endregion

    // region DatabaseObject, DefineReference & ArrayDefineReference

    @Test
    fun databaseObject_completesTypeBaseAndSwappedSegments() {
        markFileInfo(ParadoxGameType.Stellaris, "common/civics/00_civics.txt")
        myFixture.configureByText("00_civics.txt", "civic_alpha = {}\ncivic_beta = {}")

        // Type node completion
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/00_db.txt")
        myFixture.configureByText(
            "00_db.txt",
            """
            db_host = {
                db_prop = "<caret>"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val typeStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(typeStrings, "civic", "item_loc")

        // Base object completion after `civic:`
        myFixture.configureByText(
            "01_db.txt",
            """
            db_host = {
                db_prop = "civic:<caret>"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val baseStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(baseStrings, "civic_alpha", "civic_beta")

        // Swapped object completion after `civic:civic_alpha:`
        myFixture.configureByText(
            "02_db.txt",
            """
            db_host = {
                db_prop = "civic:civic_alpha:<caret>"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val swappedStrings = myFixture.lookupElementStrings.orEmpty()
        assertTrue("Expected forced base civic_alpha in $swappedStrings", "civic_alpha" in swappedStrings)

        // Localisation-backed database object (`item_loc:`)
        markFileInfo(ParadoxGameType.Stellaris, "localisation/english/00_db_loc_l_english.yml")
        myFixture.configureByText(
            "00_db_loc_l_english.yml",
            """
            l_english:
             item_loc_one:0 "Item One"
             item_loc_two:0 "Item Two"
            """.trimIndent(),
        )
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/03_db.txt")
        myFixture.configureByText(
            "03_db.txt",
            """
            db_host = {
                db_prop = "item_loc:<caret>"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.complete(CompletionType.BASIC)
        assertContainsElements(myFixture.lookupElementStrings.orEmpty(), "item_loc_one", "item_loc_two")
    }

    @Test
    fun defineReference_and_arrayDefineReference_completeNamespaceAndVariables() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_defines.txt")
        myFixture.configureByText(
            "00_defines.txt",
            """
            NCustomAlpha = {
                CUSTOM_SCALAR = 5
                CUSTOM_ARRAY = 6
            }
            NCustomBeta = {
                CUSTOM_OTHER = 7
            }
            """.trimIndent(),
        )

        // Namespace segment
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/00_def_ref.txt")
        myFixture.configureByText(
            "00_def_ref.txt",
            """
            def_ref_host = {
                def_prop = "NCustom<caret>"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val nsStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(nsStrings, "NCustomAlpha", "NCustomBeta")

        // Variable segment after `NCustomAlpha|`
        myFixture.configureByText(
            "01_def_ref.txt",
            """
            def_ref_host = {
                def_prop = "NCustomAlpha|<caret>"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val varStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(varStrings, "CUSTOM_SCALAR", "CUSTOM_ARRAY")

        // ArrayDefineReference variable segment
        myFixture.configureByText(
            "02_def_ref.txt",
            """
            def_ref_host = {
                arr_def_prop = "NCustomAlpha|<caret>"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val arrVarStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(arrVarStrings, "CUSTOM_SCALAR", "CUSTOM_ARRAY")
    }

    // endregion

    // region Tags, NameFormat, ScriptValueReference & Template

    @Test
    fun tags_completesValues() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/00_tags.txt")
        myFixture.configureByText(
            "00_tags.txt",
            """
            tags_seed = {
                tags_prop = "tag_alpha,tag_beta"
            }
            tags_host = {
                tags_prop = "tag_alpha,<caret>"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val tagStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(tagStrings, "tag_alpha", "tag_beta")
    }

    @Test
    fun tags_conditionVariant_insertsNotParenthesesAndCompletesInsideAtEof() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/01_tags.txt")
        myFixture.configureByText(
            "01_tags.txt",
            """
            tags_host = {
                tags_cond_prop = "tag_alpha,<caret>"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val condStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(condStrings, "not", "tag_alpha", "tag_beta")
        val notItem = myFixture.lookupElements!!.first { it.lookupString == "not" }
        myFixture.lookup.currentItem = notItem
        myFixture.finishLookup('\n')
        myFixture.checkResult(
            """
            tags_host = {
                tags_cond_prop = "tag_alpha,not(<caret>)"
            }
            """.trimIndent(),
        )

        // Inside `not(<caret>)` completes tags
        myFixture.complete(CompletionType.BASIC)
        val insideNotStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(insideNotStrings, "tag_alpha", "tag_beta")
    }

    @Test
    fun tags_conditionVariant_notAtEof_insertsParenthesesWithoutBoundsError() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/02_tags_eof.txt")
        myFixture.configureByText("02_tags_eof.txt", "tags_host = { tags_cond_prop = no<caret>")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        myFixture.checkResult("tags_host = { tags_cond_prop = not(<caret>)")
    }

    @Test
    fun nameFormat_completesDefinitionLocalisationAndCommandNodes() {
        markFileInfo(ParadoxGameType.Stellaris, "common/name_parts/00_parts.txt")
        myFixture.configureByText("00_parts.txt", "part_adj = {}\npart_noun = {}")

        markFileInfo(ParadoxGameType.Stellaris, "localisation/00_nf_l_english.yml")
        myFixture.configureByText(
            "00_nf_l_english.yml",
            """
            l_english:
             NF_PREFIX_ONE:0 "Prefix One"
             NF_PREFIX_TWO:0 "Prefix Two"
            """.trimIndent(),
        )

        // Definition node inside `<...>`
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/00_nf.txt")
        myFixture.configureByText(
            "00_nf.txt",
            """
            nf_host = {
                nf_prop = "{<part_<caret>>}"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val partStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(partStrings, "part_adj", "part_noun")

        // Localisation node inside `{...}`
        myFixture.configureByText(
            "01_nf.txt",
            """
            nf_host = {
                nf_prop = "{NF_<caret>}"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val locStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(locStrings, "NF_PREFIX_ONE", "NF_PREFIX_TWO")

        // Command node inside `[...]`
        myFixture.configureByText(
            "02_nf.txt",
            """
            nf_host = {
                nf_prop = "{[This.<caret>]}"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val cmdStrings = myFixture.lookupElementStrings.orEmpty()
        assertTrue("Expected GetName in $cmdStrings", "GetName" in cmdStrings)
    }

    @Test
    fun scriptValueReference_completesScriptValueNameArgumentNameAndInferredValue() {
        markFileInfo(ParadoxGameType.Stellaris, "common/script_values/00_sv.txt")
        myFixture.configureByText(
            "00_sv.txt",
            """
            calc_score = {
                base = ${'$'}BASE_ARG${'$'}
                kind = ${'$'}KIND_ARG${'$'}
            }
            calc_bonus = {
                base = 5
            }
            """.trimIndent(),
        )

        // Script value name completion inside `value:`
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/00_sv_ref.txt")
        myFixture.configureByText(
            "00_sv_ref.txt",
            """
            sv_host = {
                value_prop = "value:calc_<caret>"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        assertContainsElements(myFixture.lookupElementStrings.orEmpty(), "calc_score", "calc_bonus")

        // Argument name completion after `|`
        myFixture.configureByText(
            "01_sv_ref.txt",
            """
            sv_host = {
                value_prop = value:calc_score|<caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        assertContainsElements(myFixture.lookupElementStrings.orEmpty(), "BASE_ARG", "KIND_ARG")

        // Inferred argument value completion after `value:calc_score|KIND_ARG|<caret>`
        myFixture.configureByText(
            "02_sv_ref.txt",
            """
            sv_host = {
                value_prop = value:calc_score|KIND_ARG|<caret>|
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val inferredStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(inferredStrings, "alpha", "beta")
    }

    @Test
    fun templateExpression_completesConstantPrefix() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/00_tpl.txt")
        myFixture.configureByText(
            "00_tpl.txt",
            """
            tpl_host = {
                tpl_prop = "pre<caret>"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        myFixture.checkResult(
            """
            tpl_host = {
                tpl_prop = "prefix_<caret>"
            }
            """.trimIndent(),
        )
    }

    @Test
    fun templateExpression_completesDefinitionSnippet() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_tpl_items.txt")
        myFixture.configureByText("00_tpl_items.txt", "tpl_one = {}\ntpl_two = {}")

        markFileInfo(ParadoxGameType.Stellaris, "common/test_complex/01_tpl.txt")
        myFixture.configureByText(
            "01_tpl.txt",
            """
            tpl_host = {
                tpl_prop = "prefix_tpl_<caret>"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val defStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(defStrings, "tpl_one", "tpl_two")
    }

    // endregion
}
