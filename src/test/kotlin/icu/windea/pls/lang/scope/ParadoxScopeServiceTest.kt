package icu.windea.pls.lang.scope

import com.intellij.openapi.application.runWriteAction
import com.intellij.openapi.util.TextRange
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.indexing.FileBasedIndex
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.config.config.CwtPropertyConfig
import icu.windea.pls.config.config.aliasConfig
import icu.windea.pls.config.configExpression.CwtDataExpression
import icu.windea.pls.config.configExpression.CwtDataExpressionRole
import icu.windea.pls.lang.analysis.ParadoxAnalysisInjectionManager
import icu.windea.pls.lang.definitionInfo
import icu.windea.pls.lang.resolve.complexExpression.ParadoxCommandExpression
import icu.windea.pls.lang.resolve.complexExpression.ParadoxScopeFieldExpression
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxDynamicCommandScopeNode
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxDynamicScopeNode
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxErrorCommandFieldNode
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxErrorCommandScopeNode
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxErrorScopeNode
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxParameterizedCommandFieldNode
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxParameterizedCommandScopeNode
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxParameterizedScopeNode
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxStaticCommandFieldNode
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxStaticCommandScopeNode
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxStaticScopeNode
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxSystemCommandScopeNode
import icu.windea.pls.lang.resolve.complexExpression.nodes.ParadoxSystemScopeAwareLinkNode
import icu.windea.pls.lang.util.ParadoxConfigManager
import icu.windea.pls.lang.util.ParadoxDynamicValueManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.ParadoxGameTypeInfo
import icu.windea.pls.model.ParadoxModSource
import icu.windea.pls.model.ParadoxRootInfo
import icu.windea.pls.model.analysis.ParadoxRootMetadata
import icu.windea.pls.model.scope.ParadoxScopeConstants
import icu.windea.pls.model.scope.ParadoxScopeContext
import icu.windea.pls.model.scope.isExact
import icu.windea.pls.model.scope.overriddenProvider
import icu.windea.pls.model.scope.promotions
import icu.windea.pls.script.psi.ParadoxScriptBlock
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptPropertyKey
import icu.windea.pls.script.psi.ParadoxScriptValue
import icu.windea.pls.test.ChronicleTestScope
import icu.windea.pls.test.collectMatrixFailures
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.nio.file.Path

/**
 * @see ParadoxScopeService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScopeServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/scope_service")
        markConfigDirectory("features/scope_service/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris, ParadoxGameType.Vic3)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun createModRootInfo(gameType: ParadoxGameType = ParadoxGameType.Stellaris): ParadoxRootInfo.Mod {
        val modDir = runWriteAction { myFixture.tempDirFixture.findOrCreateDir("mod") }
        val metadata = object : ParadoxRootMetadata.Mod {
            override val name = "ScopeTestMod"
            override val version = "1.0"
            override val rootPath = Path.of("mod")
            override val infoPath: Path? = null
            override val info = null
            override val infoPresentablePath: String? = null
            override val gameTypeInfo = ParadoxGameTypeInfo(gameType) { gameType.title }
            override val supportedVersion = "*"
            override val picture: String? = null
            override val tags = emptySet<String>()
            override val remoteId: String? = null
            override val source = ParadoxModSource.Local
        }
        val rootInfo = ParadoxRootInfo.Mod(modDir, metadata)
        ParadoxAnalysisInjectionManager.injectRootInfo(modDir, rootInfo)
        ParadoxAnalysisInjectionManager.injectFileInfo(modDir, rootInfo, "")
        return rootInfo
    }

    private fun addIndexedModFile(modRootInfo: ParadoxRootInfo.Mod, relPath: String, text: String) {
        markFileInfo(modRootInfo, relPath)
        val file = myFixture.addFileToProject("mod/$relPath", text)
        ParadoxAnalysisInjectionManager.injectFileInfo(file.virtualFile, modRootInfo, relPath)
        FileBasedIndex.getInstance().requestReindex(file.virtualFile)
        IndexingTestUtil.waitUntilIndexesAreReady(project)
    }

    private fun configureScript(relPath: String, text: String, gameType: ParadoxGameType = ParadoxGameType.Stellaris) {
        markFileInfo(gameType, relPath)
        myFixture.configureByText(relPath.substringAfterLast('/'), text)
    }

    private fun configureSampleKeyElement(): ParadoxScriptPropertyKey {
        configureScript(
            "common/scoped_defs/00_sample.txt",
            """
            sample_def = {
                <caret>to_fleet = {
                    country_effect = yes
                }
            }
            """.trimIndent(),
        )
        return myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
    }

    // region getSupportedScopes & getScopeContext (Definition)

    @Test
    fun getSupportedScopes_scriptedModifierInStellaris_returnsCategoryScopes() {
        configureScript(
            "common/scripted_modifiers/00_mods.txt",
            """
            <caret>test_planet_mod = {
                category = planet
            }
            """.trimIndent(),
        )
        val def = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val defInfo = def.definitionInfo!!
        assertEquals(setOf("planet"), ParadoxScopeService.getSupportedScopes(def, defInfo))
    }

    @Test
    fun getSupportedScopes_unsupportedGame_returnsNull() {
        configureScript(
            "common/scripted_modifiers/00_mods.vic3.txt",
            """
            <caret>test_planet_mod = {
                category = planet
            }
            """.trimIndent(),
            gameType = ParadoxGameType.Vic3,
        )
        val def = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val defInfo = def.definitionInfo!!
        assertNull(ParadoxScopeService.getSupportedScopes(def, defInfo))
    }

    @Test
    fun getScopeContext_definition_fromDeclaration() {
        configureScript(
            "common/scoped_defs/00_base_defs.txt",
            """
            <caret>my_plain_def = {
                is_fleet = no
            }
            """.trimIndent(),
        )
        val def = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val defInfo = def.definitionInfo!!
        val scopeContext = ParadoxScopeService.getScopeContext(def, defInfo)!!
        assertEquals("planet", scopeContext.scope.id)
        assertEquals("country", scopeContext.rootScope?.id)
    }

    @Test
    fun getScopeContext_definition_fromTypeSubtypeAndDeclaration() {
        configureScript(
            "common/scoped_defs/00_defs.txt",
            """
            <caret>my_fleet_def = {
                is_fleet = yes
            }
            """.trimIndent(),
        )
        val def = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val defInfo = def.definitionInfo!!
        val scopeContext = ParadoxScopeService.getScopeContext(def, defInfo)!!
        // Subtype `sub_fleet` provides root = fleet; declaration provides this = planet.
        assertEquals("planet", scopeContext.scope.id)
        assertEquals("fleet", scopeContext.rootScope?.id)
        assertFalse(scopeContext.isExact)
    }

    @Test
    fun getScopeContext_definition_fromExtendedDefinitions() {
        configureScript(
            "common/scoped_defs/00_ext_defs.txt",
            """
            <caret>ext_scoped_item = {
                flag = yes
            }
            """.trimIndent(),
        )
        val def = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val defInfo = def.definitionInfo!!
        val extScope = ParadoxScopeService.getScopeContext(def, defInfo)!!
        assertEquals("fleet", extScope.scope.id)
        assertEquals("country", extScope.rootScope?.id)
    }

    @Test
    fun getScopeContext_definition_fromOnActions() {
        configureScript(
            "common/on_actions/00_actions.txt",
            """
            <caret>on_test_country_action = {
                events = { }
            }
            """.trimIndent(),
        )
        val onAction = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val onActionInfo = onAction.definitionInfo!!
        val onActionScope = ParadoxScopeService.getScopeContext(onAction, onActionInfo)!!
        assertEquals("country", onActionScope.scope.id)
        assertEquals("ship", onActionScope.fromScope?.id)
    }

    // endregion

    // region getInferredScopeContext & Inference Messages

    @Test
    fun getInferredScopeContext_mergesMultipleProviders() {
        val inference = ChronicleSettings.getInstance().state.inference
        val oldEvents = inference.scopeContextForEvents
        inference.scopeContextForEvents = true
        try {
            val modRootInfo = createModRootInfo()
            addIndexedModFile(
                modRootInfo,
                "common/on_actions/00_actions.txt",
                """
                on_test_country_action = {
                    events = {
                        test.2
                    }
                }
                """.trimIndent(),
            )
            addIndexedModFile(
                modRootInfo,
                "events/test_events.txt",
                """
                namespace = test
                country_event = {
                    id = test.1
                    immediate = {
                        country_event = {
                            id = test.2
                            scopes = { from = to_planet }
                        }
                    }
                }
                country_event = {
                    id = test.2
                }
                """.trimIndent(),
            )
            val file = myFixture.configureFromTempProjectFile("mod/events/test_events.txt") as ParadoxScriptFile
            val targetEvent = file.block!!.propertyList.last()
            val defInfo = targetEvent.definitionInfo!!

            // on_action provides `from = ship`; caller event provides `from = to_planet` (planet).
            // Merging `ship` and `planet` across both EPs promotes `from` to common parent `carrier`.
            val inferred = ParadoxScopeService.getInferredScopeContext(targetEvent, defInfo)!!
            assertEquals("country", inferred.scope.id)
            assertEquals("country", inferred.rootScope?.id)
            assertEquals("carrier", inferred.fromScope?.id)
        } finally {
            inference.scopeContextForEvents = oldEvents
        }
    }

    @Test
    fun getInferredScopeContext_conflictAbortsAndReturnsNull() {
        val inference = ChronicleSettings.getInstance().state.inference
        val oldEvents = inference.scopeContextForEvents
        inference.scopeContextForEvents = true
        try {
            val modRootInfo = createModRootInfo()
            addIndexedModFile(
                modRootInfo,
                "events/test_events.txt",
                """
                namespace = test
                country_event = {
                    id = test.1
                    immediate = {
                        country_event = { id = test.3 }
                    }
                }
                planet_event = {
                    id = test.2
                    immediate = {
                        country_event = { id = test.3 }
                    }
                }
                country_event = {
                    id = test.3
                }
                """.trimIndent(),
            )
            val file = myFixture.configureFromTempProjectFile("mod/events/test_events.txt") as ParadoxScriptFile
            val targetEvent = file.block!!.propertyList.last()
            val defInfo = targetEvent.definitionInfo!!

            assertNull(ParadoxScopeService.getInferredScopeContext(targetEvent, defInfo))
            assertNotNull(ParadoxScopeService.getInferenceErrorMessage(targetEvent, defInfo))
        } finally {
            inference.scopeContextForEvents = oldEvents
        }
    }

    @Test
    fun getInferredScopeContext_consistentScriptedTrigger_returnsInferenceAndMessage() {
        val inference = ChronicleSettings.getInstance().state.inference
        val oldScopeContext = inference.scopeContext
        inference.scopeContext = true
        try {
            val modRootInfo = createModRootInfo()
            addIndexedModFile(
                modRootInfo,
                "common/scripted_triggers/00_triggers.txt",
                """
                my_consistent_trigger = {
                    any_trigger = yes
                }
                """.trimIndent(),
            )
            addIndexedModFile(
                modRootInfo,
                "common/scoped_defs/00_callers.txt",
                """
                caller_def = {
                    is_fleet = no
                    my_consistent_trigger = yes
                }
                """.trimIndent(),
            )
            val file = myFixture.configureFromTempProjectFile("mod/common/scripted_triggers/00_triggers.txt") as ParadoxScriptFile
            val triggerDef = file.block!!.propertyList.single()
            val defInfo = triggerDef.definitionInfo!!

            val inferred = ParadoxScopeService.getInferredScopeContext(triggerDef, defInfo)!!
            assertEquals("planet", inferred.scope.id)
            assertEquals("country", inferred.rootScope?.id)
            assertNotNull(ParadoxScopeService.getInferenceMessage(triggerDef, defInfo))
            assertNull(ParadoxScopeService.getInferenceErrorMessage(triggerDef, defInfo))
        } finally {
            inference.scopeContext = oldScopeContext
        }
    }

    // endregion

    // region isScopeContextSupportedForMember

    @Test
    fun isScopeContextSupportedForMember_definitionSupportScope() {
        configureScript(
            "common/scripted_triggers/00_triggers.txt",
            """
            <caret>check_trigger = {
                any_trigger = yes
            }
            """.trimIndent(),
        )
        val triggerDef = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        assertTrue(ParadoxScopeService.isScopeContextSupportedForMember(triggerDef, indirect = false))
        assertTrue(ParadoxScopeService.isScopeContextSupportedForMember(triggerDef, indirect = true))
    }

    @Test
    fun isScopeContextSupportedForMember_definitionSupportIndirectScope() {
        configureScript(
            "events/00_events.txt",
            """
            namespace = test
            <caret>country_event = {
                id = test.1
            }
            """.trimIndent(),
        )
        val eventDef = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        assertFalse(ParadoxScopeService.isScopeContextSupportedForMember(eventDef, indirect = false))
        assertTrue(ParadoxScopeService.isScopeContextSupportedForMember(eventDef, indirect = true))
    }

    @Test
    fun isScopeContextSupportedForMember_aliasKeysField() {
        configureScript(
            "common/alias_keys_defs/00_ak.txt",
            """
            ak_def = {
                keys = <caret>country_effect
            }
            """.trimIndent(),
        )
        val aliasKeysValue = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptValue>(withSelf = true)!!
        assertTrue(ParadoxScopeService.isScopeContextSupportedForMember(aliasKeysValue))
    }

    @Test
    fun isScopeContextSupportedForMember_rootAliasDefinition() {
        configureScript(
            "common/root_alias_defs/00_ra.txt",
            """
            <caret>ra_def = {
                nested_effect_block = {
                    inner = {
                        country_effect = yes
                    }
                }
            }
            """.trimIndent(),
        )
        val rootAliasDef = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        assertTrue(ParadoxScopeService.isScopeContextSupportedForMember(rootAliasDef))
    }

    @Test
    fun isScopeContextSupportedForMember_rootAliasChildChain() {
        configureScript(
            "common/root_alias_defs/00_ra.txt",
            """
            <caret>ra_def = {
                nested_effect_block = {
                    inner = {
                        country_effect = yes
                    }
                }
            }
            """.trimIndent(),
        )
        val rootAliasDef = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val nestedBlock = rootAliasDef.block!!.findProperty("nested_effect_block")!!
        val innerBlock = nestedBlock.block!!.findProperty("inner")!!
        assertTrue(ParadoxScopeService.isScopeContextSupportedForMember(innerBlock))
    }

    @Test
    fun isScopeContextSupportedForMember_unscopedNestedMember_returnsFalse() {
        configureScript(
            "common/unscoped_defs/00_unscoped.txt",
            """
            unscoped_item = {
                <caret>nested = {
                    flag = yes
                }
            }
            """.trimIndent(),
        )
        val unscopedNested = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        assertFalse(ParadoxScopeService.isScopeContextSupportedForMember(unscopedNested))
    }

    @Test
    fun isScopeContextSupportedForMember_overriddenProvider_returnsTrue() {
        configureScript(
            "common/scoped_defs/00_switch.txt",
            """
            switch_def = {
                switch = {
                    trigger = fleet_trigger
                    <caret>case_one = {
                        country_effect = yes
                    }
                }
            }
            """.trimIndent(),
        )
        val caseMember = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        assertTrue(ParadoxScopeService.isScopeContextSupportedForMember(caseMember))
    }

    // endregion

    // region evaluateScopeContextForMember

    @Test
    fun evaluateScopeContextForMember_scopeFieldKey() {
        configureScript(
            "common/scoped_defs/00_scope_field_key.txt",
            """
            sf_def = {
                <caret>to_fleet = {
                    country_effect = yes
                }
            }
            """.trimIndent(),
        )
        val toFleetProp = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val evaluated = ParadoxScopeService.evaluateScopeContextForMember(toFleetProp)!!
        assertEquals("fleet", evaluated.scope.id)
        assertEquals("country", evaluated.rootScope?.id)
        assertEquals("planet", evaluated.prevScope?.id)
    }

    @Test
    fun evaluateScopeContextForMember_withoutMatchedConfig_returnsNull() {
        configureScript(
            "common/unknown_dir/00_no_config.txt",
            """
            unknown_item = {
                <caret>nested = {
                    flag = yes
                }
            }
            """.trimIndent(),
        )
        val nestedProp = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        assertNull(ParadoxScopeService.evaluateScopeContextForMember(nestedProp))
    }

    @Test
    fun evaluateScopeContextForMember_replaceScopesOverridesParentAndChainsPushScope() {
        configureScript(
            "common/scoped_defs/00_replace_push.txt",
            """
            rp_def = {
                <caret>replaced_and_pushed = {
                    country_effect = yes
                }
            }
            """.trimIndent(),
        )
        val prop = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val evaluated = ParadoxScopeService.evaluateScopeContextForMember(prop)!!
        // Parent is { this = planet, root = country }; replace_scopes sets { this = ship, root = planet };
        // then push_scope = fleet pushes fleet on top so prev = ship.
        assertEquals("fleet", evaluated.scope.id)
        assertEquals("planet", evaluated.rootScope?.id)
        assertEquals("ship", evaluated.prevScope?.id)
    }

    @Test
    fun evaluateScopeContextForMember_preInlinePushScopeTakesPrecedenceOverPostInline() {
        configureScript(
            "common/scoped_defs/00_inline_push.txt",
            """
            ip_def = {
                <caret>pushed_effect = {
                    country_effect = yes
                }
            }
            """.trimIndent(),
        )
        val prop = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val config = ParadoxConfigManager.getConfigs(prop).first() as CwtPropertyConfig
        assertEquals("fleet", config.optionMetadata.pushScope)
        assertEquals("planet", config.aliasConfig?.config?.optionMetadata?.pushScope)

        val evaluated = ParadoxScopeService.evaluateScopeContextForMember(prop)!!
        assertEquals("fleet", evaluated.scope.id)
    }

    @Test
    fun evaluateScopeContextForMember_parameterizedKeySkipped() {
        configureScript(
            "common/scripted_triggers/00_param.txt",
            """
            param_trigger = {
                ${'$'}SCOPE_PARAM${'$'}<caret> = {
                    any_trigger = yes
                }
            }
            """.trimIndent(),
        )
        val paramProp = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        assertNull(ParadoxScopeService.evaluateScopeContextForMember(paramProp))
    }

    @Test
    fun evaluateScopeContextForMember_overriddenScopeContextFromSwitch() {
        configureScript(
            "common/scoped_defs/00_switch_eval.txt",
            """
            switch_eval_def = {
                switch = {
                    trigger = fleet_trigger
                    <caret>default = {
                        country_effect = yes
                    }
                }
            }
            """.trimIndent(),
        )
        val defaultProp = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val evaluated = ParadoxScopeService.evaluateScopeContextForMember(defaultProp)!!
        assertEquals("fleet", evaluated.scope.id)
        assertNotNull(evaluated.overriddenProvider)
    }

    @Test
    fun evaluateScopeContextForMember_dynamicScopeKey_eventTarget() {
        configureScript(
            "common/scoped_defs/00_event_target_member.txt",
            """
            dyn_member_def = {
                <caret>event_target:planet_target = {
                    country_effect = yes
                }
            }
            """.trimIndent(),
        )
        val eventTargetProp = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
        val evaluated = ParadoxScopeService.evaluateScopeContextForMember(eventTargetProp)!!
        assertEquals("planet", evaluated.scope.id)
    }

    // endregion

    // region evaluateScopeContextForDynamicValue

    @Test
    fun evaluateScopeContextForDynamicValue_definedInExtendedConfigs() {
        configureScript(
            "common/scoped_defs/00_dyn.txt",
            """
            dyn_def = {
                <caret>event_target:planet_target = {
                    country_effect = yes
                }
            }
            """.trimIndent(),
        )
        val keyElement = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val expr = CwtDataExpression.resolve("value[event_target]", CwtDataExpressionRole.Value)

        val definedDyn = ParadoxDynamicValueManager.resolveDynamicValue(keyElement, "planet_target", expr, configGroup)!!
        val definedContext = ParadoxScopeService.evaluateScopeContextForDynamicValue(definedDyn)
        assertEquals("planet", definedContext.scope.id)
        assertEquals("planet", definedContext.rootScope?.id)
    }

    @Test
    fun evaluateScopeContextForDynamicValue_unknown_fallsBackToAny() {
        configureScript(
            "common/scoped_defs/00_dyn_unknown.txt",
            """
            dyn_def = {
                <caret>event_target:unknown_target = {
                    country_effect = yes
                }
            }
            """.trimIndent(),
        )
        val keyElement = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val expr = CwtDataExpression.resolve("value[event_target]", CwtDataExpressionRole.Value)

        val unknownDyn = ParadoxDynamicValueManager.resolveDynamicValue(keyElement, "unknown_target", expr, configGroup)!!
        val unknownContext = ParadoxScopeService.evaluateScopeContextForDynamicValue(unknownDyn)
        assertEquals(ParadoxScopeConstants.anyScope, unknownContext.scope.id)
    }

    // endregion

    // region evaluateScopeContextForExpression & evaluateScopeContextForNode

    @Test
    fun evaluateScopeContextForNode_systemScopeLinks() {
        val keyElement = configureSampleKeyElement()
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)

        val rootCtx = ParadoxScopeContext.resolve("country", "country")
        val from4 = ParadoxScopeContext.resolve("leader")
        val from3 = ParadoxScopeContext.Complex(
            scope = ParadoxScopeContext.resolve("ship").scope,
            root = rootCtx,
            from = from4,
        )
        val from2 = ParadoxScopeContext.Complex(
            scope = ParadoxScopeContext.resolve("planet").scope,
            root = rootCtx,
            from = from3,
            from2 = from4,
        )
        val from1 = ParadoxScopeContext.Complex(
            scope = ParadoxScopeContext.resolve("fleet").scope,
            root = rootCtx,
            from = from2,
            from2 = from3,
            from3 = from4,
        )
        val input = ParadoxScopeContext.Complex(
            scope = ParadoxScopeContext.resolve("carrier").scope,
            root = rootCtx,
            from = from1,
            from2 = from2,
            from3 = from3,
            from4 = from4,
            prevStack = listOf(
                ParadoxScopeContext.resolve("planet"),
                ParadoxScopeContext.resolve("ship"),
                ParadoxScopeContext.resolve("fleet"),
                ParadoxScopeContext.resolve("leader"),
            ),
        )

        val cases = listOf(
            "this" to "carrier",
            "root" to "country",
            "prev" to "planet",
            "prevprev" to "ship",
            "prevprevprev" to "fleet",
            "prevprevprevprev" to "leader",
            "from" to "fleet",
            "fromfrom" to "planet",
            "fromfromfrom" to "ship",
            "fromfromfromfrom" to "leader",
        )
        collectMatrixFailures {
            for ((link, expected) in cases) {
                runCase("link=$link") {
                    val exp = ParadoxScopeFieldExpression.resolve(link, null, configGroup)!!
                    val node = exp.scopeNodes.single() as ParadoxSystemScopeAwareLinkNode
                    assertEquals(expected, ParadoxScopeService.evaluateScopeContextForNode(keyElement, node, input).scope.id)
                }
            }
        }
    }

    @Test
    fun evaluateScopeContextForNode_systemScopeLinks_missingLinkReturnsUnknown() {
        val keyElement = configureSampleKeyElement()
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val emptyInput = ParadoxScopeContext.resolve("country", "country")
        val emptyPrevNode = ParadoxScopeFieldExpression.resolve("prev", null, configGroup)!!.scopeNodes.single()
        assertEquals(
            ParadoxScopeConstants.unknownScope,
            ParadoxScopeService.evaluateScopeContextForNode(keyElement, emptyPrevNode, emptyInput).scope.id,
        )
    }

    @Test
    fun evaluateScopeContextForNode_parameterizedScopeNode_inferredScope() {
        configureScript(
            "common/scripted_triggers/00_param_inferred.txt",
            """
            param_trigger = {
                <caret>${'$'}SCOPE_PARAM${'$'} = {
                    any_trigger = yes
                }
            }
            """.trimIndent(),
        )
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val input = ParadoxScopeContext.resolve("country", "country")
        val scopeParamKey = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        val scopeParamNode = ParadoxScopeFieldExpression.resolve("${'$'}SCOPE_PARAM${'$'}", null, configGroup)!!
            .scopeNodes.single() as ParadoxParameterizedScopeNode
        val scopeParamCtx = ParadoxScopeService.evaluateScopeContextForNode(scopeParamKey, scopeParamNode, input)
        assertEquals("fleet", scopeParamCtx.scope.id)
    }

    @Test
    fun evaluateScopeContextForNode_parameterizedScopeNode_pushScope() {
        configureScript(
            "common/scripted_triggers/00_param_push.txt",
            """
            param_trigger = {
                <caret>${'$'}PUSH_PARAM${'$'} = {
                    any_trigger = yes
                }
            }
            """.trimIndent(),
        )
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val input = ParadoxScopeContext.resolve("country", "country")
        val pushParamKey = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        val pushParamNode = ParadoxScopeFieldExpression.resolve("${'$'}PUSH_PARAM${'$'}", null, configGroup)!!
            .scopeNodes.single() as ParadoxParameterizedScopeNode
        val pushParamCtx = ParadoxScopeService.evaluateScopeContextForNode(pushParamKey, pushParamNode, input)
        assertEquals("planet", pushParamCtx.scope.id)
    }

    @Test
    fun evaluateScopeContextForNode_parameterizedScopeNode_unconfiguredFallsBackToAny() {
        configureScript(
            "common/scripted_triggers/00_param_unconfigured.txt",
            """
            param_trigger = {
                <caret>${'$'}UNCONFIGURED_PARAM${'$'} = {
                    any_trigger = yes
                }
            }
            """.trimIndent(),
        )
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val input = ParadoxScopeContext.resolve("country", "country")
        val unconfiguredKey = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        val unconfiguredNode = ParadoxScopeFieldExpression.resolve("${'$'}UNCONFIGURED_PARAM${'$'}", null, configGroup)!!
            .scopeNodes.single() as ParadoxParameterizedScopeNode
        val unconfiguredCtx = ParadoxScopeService.evaluateScopeContextForNode(unconfiguredKey, unconfiguredNode, input)
        assertEquals(ParadoxScopeConstants.anyScope, unconfiguredCtx.scope.id)
    }

    @Test
    fun evaluateScopeContextForNode_dynamicScopeNode_nestedScopeField() {
        configureScript(
            "common/scoped_defs/00_dyn_hidden.txt",
            """
            dyn_node_def = {
                <caret>hidden:to_fleet = {
                    country_effect = yes
                }
            }
            """.trimIndent(),
        )
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val input = ParadoxScopeContext.resolve("country", "country")
        val hiddenKey = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        val hiddenNode = ParadoxScopeFieldExpression.resolve("hidden:to_fleet", null, configGroup)!!
            .scopeNodes.single() as ParadoxDynamicScopeNode
        val hiddenCtx = ParadoxScopeService.evaluateScopeContextForNode(hiddenKey, hiddenNode, input)
        assertEquals("fleet", hiddenCtx.scope.id)
    }

    @Test
    fun evaluateScopeContextForNode_dynamicScopeNode_dynamicValue() {
        configureScript(
            "common/scoped_defs/00_dyn_et.txt",
            """
            dyn_node_def = {
                <caret>event_target:planet_target = {
                    country_effect = yes
                }
            }
            """.trimIndent(),
        )
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val input = ParadoxScopeContext.resolve("country", "country")
        val eventTargetKey = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        val eventTargetNode = ParadoxScopeFieldExpression.resolve("event_target:planet_target", null, configGroup)!!
            .scopeNodes.single() as ParadoxDynamicScopeNode
        val eventTargetCtx = ParadoxScopeService.evaluateScopeContextForNode(eventTargetKey, eventTargetNode, input)
        assertEquals("planet", eventTargetCtx.scope.id)
    }

    @Test
    fun evaluateScopeContextForNode_staticScopeNode() {
        val keyElement = configureSampleKeyElement()
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val input = ParadoxScopeContext.resolve("country", "country")
        val staticNode = ParadoxScopeFieldExpression.resolve("to_fleet", null, configGroup)!!
            .scopeNodes.single() as ParadoxStaticScopeNode
        assertEquals("fleet", ParadoxScopeService.evaluateScopeContextForNode(keyElement, staticNode, input).scope.id)
    }

    @Test
    fun evaluateScopeContextForNode_errorScopeNode() {
        val keyElement = configureSampleKeyElement()
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val input = ParadoxScopeContext.resolve("country", "country")
        val errorNode = ParadoxErrorScopeNode("bad_scope", TextRange.create(0, 9), configGroup)
        assertEquals(ParadoxScopeConstants.unknownScope, ParadoxScopeService.evaluateScopeContextForNode(keyElement, errorNode, input).scope.id)
    }

    @Test
    fun evaluateScopeContextForNode_staticCommandScopeNode_appliesPromotions() {
        val keyElement = configureSampleKeyElement()
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val input = ParadoxScopeContext.resolve("country", "country")
        val cmdExp = ParadoxCommandExpression.resolve("Country.GetCountryName", null, configGroup)!!
        val staticCmdScope = cmdExp.scopeNodes.single() as ParadoxStaticCommandScopeNode
        val cmdScopeCtx = ParadoxScopeService.evaluateScopeContextForNode(keyElement, staticCmdScope, input)
        assertEquals("country", cmdScopeCtx.scope.id)
        assertEquals(setOf("fleet"), cmdScopeCtx.promotions)
    }

    @Test
    fun evaluateScopeContextForNode_staticCommandFieldNode_returnsInput() {
        val keyElement = configureSampleKeyElement()
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val input = ParadoxScopeContext.resolve("country", "country")
        val cmdExp = ParadoxCommandExpression.resolve("Country.GetCountryName", null, configGroup)!!
        val staticCmdField = cmdExp.fieldNode as ParadoxStaticCommandFieldNode
        assertSame(input, ParadoxScopeService.evaluateScopeContextForNode(keyElement, staticCmdField, input))
    }

    @Test
    fun evaluateScopeContextForNode_dynamicCommandScopeNode_returnsAny() {
        val keyElement = configureSampleKeyElement()
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val input = ParadoxScopeContext.resolve("country", "country")
        val dynCmdExp = ParadoxCommandExpression.resolve("event_target:planet_target.GetCountryName", null, configGroup)!!
        val dynCmdScope = dynCmdExp.scopeNodes.single() as ParadoxDynamicCommandScopeNode
        assertEquals(
            ParadoxScopeConstants.anyScope,
            ParadoxScopeService.evaluateScopeContextForNode(keyElement, dynCmdScope, input).scope.id,
        )
    }

    @Test
    fun evaluateScopeContextForNode_errorCommandScopeNode_returnsUnknown() {
        val keyElement = configureSampleKeyElement()
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val input = ParadoxScopeContext.resolve("country", "country")
        val errCmdScope = ParadoxErrorCommandScopeNode("BadCmd", TextRange.create(0, 6), configGroup)
        assertEquals(
            ParadoxScopeConstants.unknownScope,
            ParadoxScopeService.evaluateScopeContextForNode(keyElement, errCmdScope, input).scope.id,
        )
    }

    @Test
    fun evaluateScopeContextForExpression_chainedScopeNodes() {
        configureScript(
            "common/scoped_defs/00_chain.txt",
            """
            chain_def = {
                <caret>to_planet.to_fleet = {
                    country_effect = yes
                }
            }
            """.trimIndent(),
        )
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val keyElement = myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptPropertyKey>(withSelf = true)!!
        val input = ParadoxScopeContext.resolve("country", "country")
        val exp = ParadoxScopeFieldExpression.resolve("to_planet.to_fleet", null, configGroup)!!

        val result = ParadoxScopeService.evaluateScopeContextForExpression(keyElement, exp, input)
        assertEquals("fleet", result.scope.id)
        assertEquals(2, result.links.size)
        assertEquals("planet", result.links[0].second.scope.id)
        assertEquals("fleet", result.links[1].second.scope.id)
    }

    // endregion

    // region evaluateSupportedScopesForNode

    @Test
    fun evaluateSupportedScopesForNode_commandScopeNodes() {
        val keyElement = configureSampleKeyElement()
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val input = ParadoxScopeContext.resolve("country", "country")

        val sysCmdNode = ParadoxCommandExpression.resolve("Root.GetCountryName", null, configGroup)!!
            .scopeNodes.single() as ParadoxSystemCommandScopeNode
        val staticCmdScope = ParadoxCommandExpression.resolve("Planet.GetCountryName", null, configGroup)!!
            .scopeNodes.single() as ParadoxStaticCommandScopeNode
        val dynCmdScope = ParadoxCommandExpression.resolve("event_target:t.GetCountryName", null, configGroup)!!
            .scopeNodes.single() as ParadoxDynamicCommandScopeNode
        val paramCmdScope = ParadoxParameterizedCommandScopeNode("\$P\$", TextRange.create(0, 3), configGroup)
        val errCmdScope = ParadoxErrorCommandScopeNode("Bad", TextRange.create(0, 3), configGroup)

        val cases = listOf(
            "system" to (sysCmdNode to ParadoxScopeConstants.anyScopes),
            "static" to (staticCmdScope to setOf("country")),
            "dynamic" to (dynCmdScope to ParadoxScopeConstants.anyScopes),
            "parameterized" to (paramCmdScope to ParadoxScopeConstants.anyScopes),
            "error" to (errCmdScope to ParadoxScopeConstants.anyScopes),
        )
        collectMatrixFailures {
            for ((name, pair) in cases) {
                runCase("commandScope=$name") {
                    assertEquals(pair.second, ParadoxScopeService.evaluateSupportedScopesForNode(keyElement, pair.first, input))
                }
            }
        }
    }

    @Test
    fun evaluateSupportedScopesForNode_commandFieldNodes() {
        val keyElement = configureSampleKeyElement()
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val input = ParadoxScopeContext.resolve("country", "country")

        val staticCmdField = ParadoxCommandExpression.resolve("Planet.GetCountryName", null, configGroup)!!
            .fieldNode as ParadoxStaticCommandFieldNode
        val paramCmdField = ParadoxParameterizedCommandFieldNode("\$F\$", TextRange.create(0, 3), configGroup)
        val errCmdField = ParadoxErrorCommandFieldNode("BadField", TextRange.create(0, 8), configGroup)

        val cases = listOf(
            "static" to (staticCmdField to setOf("country")),
            "parameterized" to (paramCmdField to ParadoxScopeConstants.anyScopes),
            "error" to (errCmdField to ParadoxScopeConstants.anyScopes),
        )
        collectMatrixFailures {
            for ((name, pair) in cases) {
                runCase("commandField=$name") {
                    assertEquals(pair.second, ParadoxScopeService.evaluateSupportedScopesForNode(keyElement, pair.first, input))
                }
            }
        }
    }

    @Test
    fun evaluateSupportedScopesForNode_nonCommandNode_returnsNull() {
        val keyElement = configureSampleKeyElement()
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val input = ParadoxScopeContext.resolve("country", "country")
        val nonCmdNode = ParadoxScopeFieldExpression.resolve("to_fleet", null, configGroup)!!.scopeNodes.single()
        assertNull(ParadoxScopeService.evaluateSupportedScopesForNode(keyElement, nonCmdNode, input))
    }

    // endregion

    private fun ParadoxScriptBlock.findProperty(name: String): ParadoxScriptProperty? {
        return propertyList.find { it.name.equals(name, ignoreCase = true) }
    }
}
