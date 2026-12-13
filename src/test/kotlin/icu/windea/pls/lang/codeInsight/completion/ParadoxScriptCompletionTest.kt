package icu.windea.pls.lang.codeInsight.completion

import com.intellij.codeInsight.completion.CompletionType
import com.intellij.codeInsight.lookup.LookupElementPresentation
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.ui.JBColor
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.lang.codeInsight.completion.script.ParadoxScriptCompletionContributor
import icu.windea.pls.lang.codeInsight.completion.script.ParadoxScriptExpressionCompletionProvider
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 脚本语言代码补全与核心补全管理器的测试。
 *
 * @see ParadoxScriptCompletionContributor
 * @see ParadoxCompletionManager
 * @see ParadoxExpressionCompletionManager
 * @see ParadoxExtendedCompletionManager
 * @see ParadoxClauseTemplateCompletionManager
 * @see ParadoxScriptExpressionCompletionProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptCompletionTest : BasePlatformTestCase(), ChronicleTestScope {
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

    private inline fun runWithSettings(
        configure: (ChronicleSettings.CompletionState) -> Unit,
        action: () -> Unit,
    ) {
        val state = ChronicleSettings.getInstance().state.completion
        val oldScriptedVar = state.completeScriptedVariableNames
        val oldDefNames = state.completeDefinitionNames
        val oldDefineNames = state.completeDefineNames
        val oldVarNames = state.completeVariableNames
        val oldInlineScript = state.completeInlineScriptUsages
        val oldDefInjection = state.completeDefinitionInjectionExpressions
        val oldWithValue = state.completeWithValue
        val oldClauseTemplate = state.completeWithClauseTemplate
        val oldScopeMatched = state.completeOnlyScopeIsMatched
        val oldExtended = state.completeByExtendedConfigs
        try {
            configure(state)
            action()
        } finally {
            state.completeScriptedVariableNames = oldScriptedVar
            state.completeDefinitionNames = oldDefNames
            state.completeDefineNames = oldDefineNames
            state.completeVariableNames = oldVarNames
            state.completeInlineScriptUsages = oldInlineScript
            state.completeDefinitionInjectionExpressions = oldDefInjection
            state.completeWithValue = oldWithValue
            state.completeWithClauseTemplate = oldClauseTemplate
            state.completeOnlyScopeIsMatched = oldScopeMatched
            state.completeByExtendedConfigs = oldExtended
        }
    }

    // region Root & Type Keys

    @Test
    fun rootKey_skipRootKey_completesTypeKeyInsideContainer() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_filtered/00_filtered.txt")
        myFixture.configureByText(
            "00_filtered.txt",
            """
            test_container = {
                <caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val strings = myFixture.lookupElementStrings.orEmpty()
        assertTrue("Expected test_entry in $strings", "test_entry" in strings)
    }

    @Test
    fun rootKey_typeKeyPrefix_completesPrefixAndAfterPrefixCompletesTypeKey() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_prefixed/00_prefixed.txt")
        myFixture.configureByText("00_prefixed.txt", "<caret>")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val topStrings = myFixture.lookupElementStrings.orEmpty()
        assertTrue("Expected prefixed_tag in $topStrings", "prefixed_tag" in topStrings)
        assertFalse("test_prefixed_entry should not appear before prefix", "test_prefixed_entry" in topStrings)

        myFixture.configureByText("01_prefixed.txt", "prefixed_tag <caret>")
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.complete(CompletionType.BASIC)
        val afterPrefixStrings = myFixture.lookupElementStrings.orEmpty()
        assertTrue("Expected test_prefixed_entry in $afterPrefixStrings", "test_prefixed_entry" in afterPrefixStrings)
        assertFalse("prefixed_tag should not repeat after prefix", "prefixed_tag" in afterPrefixStrings)
    }

    // endregion

    // region Keys, Values & Cardinality

    @Test
    fun keys_cardinality_respectsMaxOccurrenceCounts() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        myFixture.configureByText(
            "00_items.txt",
            """
            my_item = {
                single_opt = yes
                const_once = yes
                multi_opt = alpha
                <caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val firstStrings = myFixture.lookupElementStrings.orEmpty()
        assertFalse("single_opt (0..1) should be excluded once present", "single_opt" in firstStrings)
        assertFalse("const_once (constant default 0..1) should be excluded once present", "const_once" in firstStrings)
        assertTrue("multi_opt (0..2) should still be suggested when count is 1", "multi_opt" in firstStrings)
        assertTrue("const_opt should be suggested", "const_opt" in firstStrings)

        myFixture.configureByText(
            "01_items.txt",
            """
            my_item_two = {
                multi_opt = alpha
                multi_opt = beta
                <caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val secondStrings = myFixture.lookupElementStrings.orEmpty()
        assertFalse("multi_opt (0..2) should be excluded once count reaches 2", "multi_opt" in secondStrings)
    }

    @Test
    fun propertyValue_and_directValue_completeConfiguredCandidates() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_enums/00_enums.txt")
        myFixture.configureByText("00_enums.txt", "ce_alpha\nce_beta")

        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_items.txt")
        myFixture.configureByText(
            "00_items.txt",
            """
            ref_target = {
                dyn_set = runtime_flag
            }
            sample_item = {
                ce_ref = <caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val ceStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(ceStrings, "ce_alpha", "ce_beta")

        myFixture.configureByText(
            "01_items.txt",
            """
            ref_target = {
                dyn_set = runtime_flag
            }
            sample_item = {
                dyn_get = <caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val dynStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(dynStrings, "predefined_flag", "runtime_flag")
    }

    // endregion

    // region Overridden Configs & Scope Filtering

    @Test
    fun overriddenConfigs_switchAndComplexTriggerModifier_completeOverriddenTargets() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_scope_items/00_overridden.txt")
        myFixture.configureByText(
            "00_overridden.txt",
            """
            test_switch_item = {
                switch = {
                    trigger = is_test_flag
                    <caret>
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val switchCaseStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(switchCaseStrings, "yes", "no")

        myFixture.configureByText(
            "01_overridden.txt",
            """
            test_ctm_item = {
                complex_trigger_modifier = {
                    trigger = block_trigger
                    parameters = {
                        <caret>
                    }
                    mode = add
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val paramStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(paramStrings, "target_flag", "target_num")
    }

    @Test
    fun scopeFiltering_filtersMismatchedScopesAndTracksChainSwitch() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_scope_items/00_scopes.txt")
        myFixture.configureByText(
            "00_scopes.txt",
            """
            test_country_scope_item = {
                <caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val countryStrings = myFixture.lookupElementStrings.orEmpty()
        assertTrue("country_only_prop should be suggested in country scope", "country_only_prop" in countryStrings)
        assertTrue("country_effect should be suggested in country scope", "country_effect" in countryStrings)
        assertFalse("fleet_only_prop should be filtered out in country scope", "fleet_only_prop" in countryStrings)
        assertFalse("fleet_effect should be filtered out in country scope", "fleet_effect" in countryStrings)

        // Switching scope to fleet via fleet_link
        myFixture.configureByText(
            "01_scopes.txt",
            """
            test_fleet_scope_item = {
                fleet_link = {
                    <caret>
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val fleetStrings = myFixture.lookupElementStrings.orEmpty()
        assertTrue("fleet_effect should be suggested inside fleet_link", "fleet_effect" in fleetStrings)
        assertFalse("country_effect should be filtered out inside fleet_link", "country_effect" in fleetStrings)

        // With completeOnlyScopeIsMatched = false, mismatched items appear gray with lower priority
        runWithSettings({ it.completeOnlyScopeIsMatched = false }) {
            myFixture.configureByText(
                "02_scopes.txt",
                """
                test_country_scope_item = {
                    <caret>
                }
                """.trimIndent(),
            )
            IndexingTestUtil.waitUntilIndexesAreReady(project)
            val elements = myFixture.complete(CompletionType.BASIC).orEmpty()
            val fleetElem = elements.firstOrNull { it.lookupString == "fleet_only_prop" }
            assertNotNull("fleet_only_prop should appear when completeOnlyScopeIsMatched=false", fleetElem)
            assertFalse(fleetElem!!.scopeMatched)
            val presentation = LookupElementPresentation()
            fleetElem.renderElement(presentation)
            assertEquals(JBColor.GRAY, presentation.itemTextForeground)
        }
    }

    // endregion

    // region Script Providers

    @Test
    fun keywordProvider_completesInPlainFile_andSkipsQuotedOrDefines() {
        // Plain unmatched script file -> yes / no / {...}
        markFileInfo(ParadoxGameType.Stellaris, "common/unmatched_plain/00_plain.txt")
        myFixture.configureByText("00_plain.txt", "root_key = { <caret> }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val plainStrings = myFixture.lookupElementStrings.orEmpty()
        assertTrue("Expected yes in $plainStrings", "yes" in plainStrings)
        assertTrue("Expected no in $plainStrings", "no" in plainStrings)
        val elements = myFixture.lookupElements.orEmpty()
        assertTrue("Expected block folder {...} in lookup elements", elements.any { it.lookupString == "" })

        // Quoted position should not suggest keywords
        myFixture.configureByText("01_plain.txt", "root_key = { \"<caret>\" }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        val quotedElements = myFixture.complete(CompletionType.BASIC).orEmpty()
        assertFalse("yes should not be suggested inside quotes", quotedElements.any { it.lookupString == "yes" })

        // Defines file should not suggest keywords
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_defines.txt")
        myFixture.configureByText("00_defines.txt", "NTestGroup = { <caret> }")
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.complete(CompletionType.BASIC)
        val definesStrings = myFixture.lookupElementStrings.orEmpty()
        assertFalse("yes should not be suggested in defines file", "yes" in definesStrings)
    }

    @Test
    fun scriptedVariableProviders_completeNameAndReference() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_variables/00_vars.txt")
        myFixture.configureByText("00_vars.txt", "@global_var_alpha = 10\n@global_var_beta = 20")

        // Scripted variable name completion on declaration
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_var_name.txt")
        myFixture.configureByText("00_var_name.txt", "@local_only = 1\n@global_var_<caret> = 2")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val nameStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(nameStrings, "global_var_alpha", "global_var_beta")

        // Scripted variable reference completion (local + global)
        myFixture.configureByText(
            "01_var_ref.txt",
            """
            @local_var_one = 5
            item_a = {
                const_once = @<caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val refStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(refStrings, "local_var_one", "global_var_alpha", "global_var_beta")
    }

    @Test
    fun definitionNameProvider_completesTopLevelAndNameFieldDefinitions() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_defs.txt")
        myFixture.configureByText("00_defs.txt", "existing_item_a = {}\nexisting_item_b = {}")

        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/01_defs.txt")
        myFixture.configureByText("01_defs.txt", "existing_item_<caret>")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val topKeyDefStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(topKeyDefStrings, "existing_item_a", "existing_item_b")

        // Name-field based definition name completion
        markFileInfo(ParadoxGameType.Stellaris, "common/test_named_items/00_named.txt")
        myFixture.configureByText(
            "00_named.txt",
            """
            named_entry = { id = named_alpha value = 1 }
            named_entry = { id = named_beta value = 2 }
            named_entry = { id = named_<caret> }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val nameFieldStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(nameFieldStrings, "named_alpha", "named_beta")
    }

    @Test
    fun defineNameProvider_completesNamespacesAndVariablesInDefinesFiles() {
        markFileInfo(ParadoxGameType.Stellaris, "common/defines/00_defines.txt")
        myFixture.configureByText(
            "00_defines.txt",
            """
            NCustomAlpha = {
                CUSTOM_VAL_A = 1
                CUSTOM_VAL_B = 2
            }
            NCustomBeta = {
                CUSTOM_VAL_C = 3
            }
            """.trimIndent(),
        )

        markFileInfo(ParadoxGameType.Stellaris, "common/defines/01_defines.txt")
        myFixture.configureByText("01_defines.txt", "NCustom<caret>")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val nsStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(nsStrings, "NCustomAlpha", "NCustomBeta")

        myFixture.configureByText(
            "02_defines.txt",
            """
            NCustomAlpha = {
                CUSTOM_<caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val varStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(varStrings, "CUSTOM_VAL_A", "CUSTOM_VAL_B")
    }

    @Test
    fun variableNameProvider_completesIndexedVariablesInsideEffectBlock() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_scope_items/00_vars_effect.txt")
        myFixture.configureByText(
            "00_vars_effect.txt",
            """
            def_one = {
                set_variable = { which = my_dyn_var value = 1 }
                set_variable = { which = other_dyn_var value = 2 }
            }
            def_two = {
                <caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val strings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(strings, "predef_var", "my_dyn_var", "other_dyn_var")
    }

    @Test
    fun eventNamespaceProvider_completesBoundNamespaceAndSkipsWhenDotPresent() {
        // Jomini-based games (e.g., Vic3) collect all namespace declarations in file
        markFileInfo(ParadoxGameType.Vic3, "events/00_test_events.txt")
        myFixture.configureByText(
            "00_test_events.txt",
            """
            namespace = test_ev_ns_a
            namespace = test_ev_ns_b
            event = {
                id = <caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val strings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(strings, "test_ev_ns_a", "test_ev_ns_b")

        // After dot, namespace completion is skipped
        markFileInfo(ParadoxGameType.Vic3, "events/01_test_events.txt")
        myFixture.configureByText(
            "01_test_events.txt",
            """
            namespace = test_ev_ns_a
            event = {
                id = test_ev_ns_a.<caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val dotStrings = myFixture.complete(CompletionType.BASIC)?.map { it.lookupString }.orEmpty()
        assertFalse("Should not suggest event namespace after dot", "test_ev_ns_a" in dotStrings)
    }

    @Test
    fun parameterProvider_completesParametersAndScriptedEffectArguments() {
        markFileInfo(ParadoxGameType.Stellaris, "common/scripted_effects/00_eff.txt")
        myFixture.configureByText(
            "00_eff.txt",
            """
            my_effect = {
                set_test_flag = ${'$'}PARAM_ONE${'$'}
                [[COND_PARAM]
                    country_effect = yes
                ]
                set_test_flag = "${'$'}<caret>${'$'}"
            }
            """.trimIndent(),
        )
        markFileInfo(ParadoxGameType.Stellaris, "common/test_scope_items/00_call_eff.txt")
        myFixture.configureByText(
            "00_call_eff.txt",
            """
            caller_item = {
                my_effect = {
                    PASSED_ARG = yes
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        // Open 00_eff.txt in editor for completion
        myFixture.openFileInEditor(myFixture.findFileInTempDir("00_eff.txt"))
        myFixture.complete(CompletionType.BASIC)
        val paramStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(paramStrings, "PARAM_ONE", "COND_PARAM")

        // Argument completion when calling my_effect
        markFileInfo(ParadoxGameType.Stellaris, "common/test_scope_items/01_call_eff.txt")
        myFixture.configureByText(
            "01_call_eff.txt",
            """
            caller_two = {
                my_effect = {
                    <caret>
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.complete(CompletionType.BASIC)
        val argStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(argStrings, "PARAM_ONE", "COND_PARAM")
    }

    @Test
    fun inlineScriptUsageProvider_completesMacroAndScriptPaths() {
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/helper_a.txt")
        myFixture.configureByText("helper_a.txt", "country_effect = yes")
        markFileInfo(ParadoxGameType.Stellaris, "common/inline_scripts/sub/helper_b.txt")
        myFixture.configureByText("helper_b.txt", "country_effect = yes")

        markFileInfo(ParadoxGameType.Stellaris, "common/test_scope_items/00_inline_use.txt")
        myFixture.configureByText(
            "00_inline_use.txt",
            """
            scope_with_inline = {
                <caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val macroStrings = myFixture.lookupElementStrings.orEmpty()
        assertTrue("Expected inline_script macro in $macroStrings", "inline_script" in macroStrings)

        // Inside inline_script = { script = <caret> }
        myFixture.configureByText(
            "01_inline_use.txt",
            """
            scope_with_inline = {
                inline_script = {
                    script = <caret>
                }
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val pathStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(pathStrings, "helper_a", "sub/helper_b")
    }

    @Test
    fun definitionInjectionProvider_completesModesAndInsertsColonAtEof() {
        markFileInfo(ParadoxGameType.Vic3, "common/test_items/01_inject.txt")
        myFixture.configureByText("01_inject.txt", "INJ<caret>")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val modeStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(modeStrings, "INJECT", "TRY_INJECT")
        val injectItem = myFixture.lookupElements!!.first { it.lookupString == "INJECT" }
        myFixture.lookup.currentItem = injectItem
        myFixture.finishLookup('\n')
        myFixture.checkResult("INJECT:<caret>")
    }

    @Test
    fun definitionInjectionProvider_afterColon_completesTargetDefinitions() {
        markFileInfo(ParadoxGameType.Vic3, "common/test_items/00_base_items.txt")
        myFixture.configureByText("00_base_items.txt", "base_alpha = {}\nbase_beta = {}")

        markFileInfo(ParadoxGameType.Vic3, "common/test_items/02_inject.txt")
        myFixture.configureByText("02_inject.txt", "INJECT:base_<caret> = {}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.complete(CompletionType.BASIC)
        val targetStrings = myFixture.lookupElementStrings.orEmpty()
        assertContainsElements(targetStrings, "base_alpha", "base_beta")
    }

    // endregion

    // region Extended Configs, Clause Templates & Insert Handlers

    @Test
    fun extendedCompletion_whenEnabled_completesExtendedDefinitionsAndDynamicValues() {
        runWithSettings({ it.completeByExtendedConfigs = true }) {
            markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_ext.txt")
            myFixture.configureByText(
                "00_ext.txt",
                """
                ext_host = {
                    item_ref = ext_<caret>
                }
                """.trimIndent(),
            )
            IndexingTestUtil.waitUntilIndexesAreReady(project)
            myFixture.complete(CompletionType.BASIC)
            assertTrue("ext_test_item" in myFixture.lookupElementStrings.orEmpty())

            markFileInfo(ParadoxGameType.Stellaris, "common/test_items/03_ext.txt")
            myFixture.configureByText("03_ext.txt", "ext_host = { dyn_get = ext_<caret> }")
            IndexingTestUtil.waitUntilIndexesAreReady(project)
            myFixture.complete(CompletionType.BASIC)
            myFixture.checkResult("ext_host = { dyn_get = ext_dyn_val<caret> }")
        }
    }

    @Test
    fun extendedCompletion_whenEnabled_completesExtendedScriptedVarsComplexEnumsAndInlineScripts() {
        runWithSettings({ it.completeByExtendedConfigs = true }) {
            markFileInfo(ParadoxGameType.Stellaris, "common/test_items/01_ext.txt")
            myFixture.configureByText("01_ext.txt", "@ext_local_var = 1\next_host = { const_once = @ext_<caret> }")
            IndexingTestUtil.waitUntilIndexesAreReady(project)
            myFixture.complete(CompletionType.BASIC)
            assertContainsElements(myFixture.lookupElementStrings.orEmpty(), "ext_scripted_var", "ext_local_var")

            myFixture.configureByText("02_ext.txt", "ext_host = { ce_ref = ext_<caret> }")
            IndexingTestUtil.waitUntilIndexesAreReady(project)
            myFixture.complete(CompletionType.BASIC)
            myFixture.checkResult("ext_host = { ce_ref = ext_ce_val<caret> }")
        }
    }

    @Test
    fun extendedCompletion_whenEnabled_completesExtendedInlineScriptPath() {
        runWithSettings({ it.completeByExtendedConfigs = true }) {
            markFileInfo(ParadoxGameType.Stellaris, "common/test_items/04_ext.txt")
            myFixture.configureByText("04_ext.txt", "ext_host = { inline_script = ext/<caret> }")
            IndexingTestUtil.waitUntilIndexesAreReady(project)
            myFixture.complete(CompletionType.BASIC)
            myFixture.checkResult("ext_host = { inline_script = ext/inline_helper<caret> }")
        }
    }

    @Test
    fun clauseTemplateCompletion_buildsLookupElementsOnlyWhenEnabledAndClauseHasConstants() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_clause.txt")
        myFixture.configureByText(
            "00_clause.txt",
            """
            clause_host = {
                clause_<caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val enabledElements = myFixture.lookupElements.orEmpty()
        assertTrue(
            "Expected clause template lookup element when completeWithClauseTemplate=true",
            enabledElements.any { it.completionId == "clause_opt = {\$...\$}" },
        )

        // Direct block position also builds template block item
        myFixture.configureByText(
            "01_clause.txt",
            """
            clause_host = {
                clause_opt = <caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.complete(CompletionType.BASIC)
        val blockElements = myFixture.lookupElements.orEmpty()
        assertTrue(
            "Expected block template lookup element inside block value",
            blockElements.any { it.completionId == "{\$...\$}" },
        )

        // Disabled via settings
        runWithSettings({ it.completeWithClauseTemplate = false }) {
            myFixture.configureByText(
                "02_clause.txt",
                """
                clause_host = {
                    clause_<caret>
                }
                """.trimIndent(),
            )
            IndexingTestUtil.waitUntilIndexesAreReady(project)
            myFixture.complete(CompletionType.BASIC)
            val disabledElements = myFixture.lookupElements.orEmpty()
            assertFalse(
                "Clause template element must not appear when disabled",
                disabledElements.any { it.completionId == "clause_opt = {\$...\$}" },
            )
        }
    }

    @Test
    fun insertHandler_keyWithConstant_insertsSeparatorAndPositionsCaret() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_insert.txt")
        myFixture.configureByText(
            "00_insert.txt",
            """
            insert_host = {
                const_on<caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        myFixture.checkResult(
            """
            insert_host = {
                const_once = <caret>
            }
            """.trimIndent(),
        )
    }

    @Test
    fun insertHandler_keyWithBlock_insertsBracesAndPositionsCaretInside() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/01_insert.txt")
        myFixture.configureByText(
            "01_insert.txt",
            """
            insert_host = {
                clause_o<caret>
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        myFixture.complete(CompletionType.BASIC)
        val blockItem = myFixture.lookupElements!!.first { element ->
            val presentation = LookupElementPresentation()
            element.renderElement(presentation)
            element.lookupString == "clause_opt" && presentation.tailText?.startsWith(" = {...}") == true
        }
        myFixture.lookup.currentItem = blockItem
        myFixture.finishLookup('\n')
        myFixture.checkResult(
            """
            insert_host = {
                clause_opt = { <caret> }
            }
            """.trimIndent(),
        )
    }

    @Test
    fun insertHandler_leftQuotedAtEof_closesRightQuoteWithoutIndexError() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_quote_targets.txt")
        myFixture.configureByText("00_quote_targets.txt", "\"spaced alpha\" = {}\n\"spaced beta\" = {}")

        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/01_quote_insert.txt")
        myFixture.configureByText("01_quote_insert.txt", "quote_host = { item_ref = \"spaced <caret>")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val alphaItem = myFixture.lookupElements!!.first { it.lookupString == "spaced alpha" }
        myFixture.lookup.currentItem = alphaItem
        myFixture.finishLookup('\n')
        myFixture.checkResult("quote_host = { item_ref = \"spaced alpha\"<caret>")
    }

    @Test
    fun insertHandler_bothQuotesPresent_movesCaretPastClosingQuote() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/00_quote_targets.txt")
        myFixture.configureByText("00_quote_targets.txt", "\"spaced alpha\" = {}\n\"spaced beta\" = {}")

        markFileInfo(ParadoxGameType.Stellaris, "common/test_items/02_quote_insert.txt")
        myFixture.configureByText(
            "02_quote_insert.txt",
            """
            quote_host = {
                item_ref = "spaced <caret>"
            }
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        myFixture.complete(CompletionType.BASIC)
        val betaItem = myFixture.lookupElements!!.first { it.lookupString == "spaced beta" }
        myFixture.lookup.currentItem = betaItem
        myFixture.finishLookup('\n')
        myFixture.checkResult(
            """
            quote_host = {
                item_ref = "spaced beta"<caret>
            }
            """.trimIndent(),
        )
    }

    // endregion
}
