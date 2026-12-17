package icu.windea.pls.lang.resolve

import com.intellij.psi.PsiFile
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.CwtDataTypes
import icu.windea.pls.config.config.CwtMemberConfig
import icu.windea.pls.config.config.CwtPropertyConfig
import icu.windea.pls.config.config.CwtValueConfig
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.config.configGroup.mockConfigs
import icu.windea.pls.core.withRecursionGuard
import icu.windea.pls.csv.psi.ParadoxCsvFile
import icu.windea.pls.ep.resolve.config.CwtBaseConfigContextProvider
import icu.windea.pls.ep.resolve.config.CwtConfigContextProvider
import icu.windea.pls.ep.resolve.config.CwtDefineVariableConfigContextProvider
import icu.windea.pls.ep.resolve.config.CwtDefinitionConfigContextProvider
import icu.windea.pls.ep.resolve.config.CwtInlineScriptFileConfigContextProvider
import icu.windea.pls.ep.resolve.config.CwtInlineScriptUsageConfigContextProvider
import icu.windea.pls.ep.resolve.config.CwtSwitchOverriddenConfigProvider
import icu.windea.pls.lang.ParadoxThreadContext
import icu.windea.pls.lang.match.ParadoxMatchOptions
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.paths.ParadoxMemberPath
import icu.windea.pls.model.type.ParadoxMemberRole
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptMember
import icu.windea.pls.script.psi.ParadoxScriptValue
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.util.*
import kotlin.concurrent.getOrSet

/**
 * @see ParadoxConfigService
 * @see CwtConfigContext
 * @see CwtDeclarationConfigContext
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxConfigServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/resolve_service")
        markConfigDirectory("features/resolve_service/.config")
        initInjectedConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun configureScriptFile(relPath: String, text: String): ParadoxScriptFile {
        markFileInfo(gameType, relPath)
        return myFixture.configureByText(relPath.substringAfterLast('/'), text) as ParadoxScriptFile
    }

    // region Config Context & Declaration Context

    @Test
    fun getConfigContext_dispatchesProvidersAcrossFileTypes() {
        val defFile = configureScriptFile("common/any_items/00_ctx.txt", "my_def = { int_prop = 1 }")
        val defProp = defFile.block!!.propertyList[0]
        val innerProp = defProp.block!!.propertyList[0]
        val defRootCtx = ParadoxConfigService.getConfigContext(defProp)!!
        assertTrue(defRootCtx.provider is CwtDefinitionConfigContextProvider)
        assertTrue(defRootCtx.isDeclarationRoot())
        assertTrue(defRootCtx.inDeclarationRoot())
        val innerCtx = ParadoxConfigService.getConfigContext(innerProp)!!
        assertFalse(innerCtx.isDeclarationRoot())
        assertTrue(innerCtx.inDeclarationRoot())

        val defineFile = configureScriptFile("common/defines/00_defines.txt", "NTest = { TEST_INT = 10 }")
        val defineVar = defineFile.block!!.propertyList[0].block!!.propertyList[0]
        val defineCtx = ParadoxConfigService.getConfigContext(defineVar)!!
        assertTrue(defineCtx.provider is CwtDefineVariableConfigContextProvider)
        assertTrue(defineCtx.isDeclarationRoot())

        val usageFile = configureScriptFile("common/any_items/01_usage.txt", "my_def = { inline_script = \"sub/s\" }")
        val usageProp = usageFile.block!!.propertyList[0].block!!.propertyList[0]
        val usageCtx = ParadoxConfigService.getConfigContext(usageProp)!!
        assertTrue(usageCtx.provider is CwtInlineScriptUsageConfigContextProvider)
        assertTrue(usageCtx.isRoot())

        val inlineFile = configureScriptFile("common/inline_scripts/sub/s.txt", "int_prop = 1")
        val inlineCtx = ParadoxConfigService.getConfigContext(inlineFile)!!
        assertTrue(inlineCtx.provider is CwtInlineScriptFileConfigContextProvider)
        assertTrue(inlineCtx.isRoot())

        val miscFile = configureScriptFile("common/misc/00_misc.txt", "foo = bar")
        val miscCtx = ParadoxConfigService.getConfigContext(miscFile.block!!.propertyList[0])!!
        assertTrue(miscCtx.provider is CwtBaseConfigContextProvider)
        assertFalse(miscCtx.inRoot())
        assertEquals(emptyList<CwtMemberConfig<*>>(), miscCtx.getConfigs())

        val uninjectedFile = myFixture.configureByText("no_info.txt", "foo = bar") as ParadoxScriptFile
        // With markIntegrationTest(), plain filename may still infer root; verify getConfigContext handles non-root cleanly
        val uninjectedProp = uninjectedFile.block!!.propertyList[0]
        assertNotNull(ParadoxConfigService.getConfigContext(uninjectedProp))
    }

    @Test
    fun getDeclarationConfigContext_cachesResolvedDeclarationAndSubtypes() {
        val defFile = configureScriptFile(
            "common/test_items/00_decl.txt",
            "alpha_item = { is_special = yes }",
        )
        val defProp = defFile.block!!.propertyList[0]
        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val declConfig = configGroup.declarations["test_item"]!!

        val ctx1 = ParadoxConfigService.getDeclarationConfigContext(defProp, configGroup, "alpha_item", "test_item", listOf("special"))!!
        val propConfig1 = ParadoxConfigService.getConfigForDeclarationConfigContext(ctx1, declConfig)
        assertNotNull(propConfig1.declarationConfigCacheKey)

        val ctx2 = ParadoxConfigService.getDeclarationConfigContext(defProp, configGroup, "alpha_item", "test_item", listOf("special"))!!
        val propConfig2 = ParadoxConfigService.getConfigForDeclarationConfigContext(ctx2, declConfig)
        assertSame(propConfig1, propConfig2)
    }

    // endregion

    // region Dynamic Cache Isolation & Recursion Guard

    @Test
    fun getConfigsForConfigContext_isolatesDynamicContextCacheAndInvalidatesSharedCache() {
        val file = configureScriptFile("common/any_items/00_dyn.txt", "d = { int_prop = 1\nstr_prop = x }")
        val props = file.block!!.propertyList[0].block!!.propertyList
        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        var calls = 0
        val dynamicProvider = object : CwtConfigContextProvider {
            override fun getContext(
                configGroup: CwtConfigGroup,
                element: ParadoxScriptMember,
                file: PsiFile,
                memberRole: ParadoxMemberRole,
                memberPathFromFile: ParadoxMemberPath,
            ): CwtConfigContext? = null

            override fun getCacheKey(context: CwtConfigContext, options: ParadoxMatchOptions?): String = "test-shared-key"

            override fun getConfigs(context: CwtConfigContext, options: ParadoxMatchOptions?): List<CwtMemberConfig<*>> {
                calls++
                context.markDynamic()
                return if (context.element == props[0]) {
                    listOf(configGroup.mockConfigs.anyProperty)
                } else {
                    listOf(configGroup.mockConfigs.wildcardAnyProperty)
                }
            }
        }

        val ctx1 = CwtConfigContext.create(configGroup, ParadoxMemberRole.Property, ParadoxMemberPath.resolve("int_prop"), dynamicProvider).apply {
            element = props[0]
            rootFile = file.virtualFile
        }
        val ctx2 = CwtConfigContext.create(configGroup, ParadoxMemberRole.Property, ParadoxMemberPath.resolve("str_prop"), dynamicProvider).apply {
            element = props[1]
            rootFile = file.virtualFile
        }

        // First call computes ctx1, marks dynamic, invalidates shared cache, and stores in ctx1.configsDynamicCache
        val r1a = ParadoxConfigService.getConfigsForConfigContext(ctx1)
        val r1b = ParadoxConfigService.getConfigsForConfigContext(ctx1)
        assertEquals(listOf(configGroup.mockConfigs.anyProperty), r1a)
        assertSame(r1a, r1b)
        assertEquals(1, calls)

        // ctx2 shares the same cacheKey but must NOT reuse ctx1's invalidated shared entry
        val r2 = ParadoxConfigService.getConfigsForConfigContext(ctx2)
        assertEquals(listOf(configGroup.mockConfigs.wildcardAnyProperty), r2)
        assertEquals(2, calls)
    }

    @Test
    fun getConfigsForConfigContext_truncatesOnRecursionGuardAndMarksInlineScriptRecursion() {
        val file = configureScriptFile("common/inline_scripts/rec/self.txt", "int_prop = 1")
        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val provider = CwtInlineScriptFileConfigContextProvider()
        val ctx = CwtConfigContext.createFromFile(configGroup, ParadoxMemberRole.Other, ParadoxMemberPath.resolveEmpty(), provider).apply {
            element = file
            rootFile = file.virtualFile
            inlineScriptExpression = "rec/self"
        }
        val cacheKey = provider.getCacheKey(ctx, null)!!

        // Pre-seed the recursion guard key to simulate active recursive resolution of the same cacheKey
        var truncated: List<CwtMemberConfig<*>>? = null
        withRecursionGuard("ParadoxConfigService.getConfigsForConfigContext") {
            withRecursionCheck(cacheKey) {
                truncated = ParadoxConfigService.getConfigsForConfigContext(ctx)
            }
        }

        assertEquals(emptyList<CwtMemberConfig<*>>(), truncated)
        assertEquals(true, ctx.inlineScriptHasRecursion)
    }

    @Test
    fun getConfigsForConfigContext_invokesProviderOnConfigsRecursionHookWithResolvingStack() {
        val file = configureScriptFile("common/inline_scripts/rec/cycle_a.txt", "int_prop = 1")
        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val inlineProvider = CwtInlineScriptFileConfigContextProvider()
        val matchingStackCtx = CwtConfigContext.createFromFile(configGroup, ParadoxMemberRole.Other, ParadoxMemberPath.resolveEmpty(), inlineProvider).apply {
            element = file
            rootFile = file.virtualFile
            inlineScriptExpression = "rec/cycle_a"
        }
        val otherStackCtx = CwtConfigContext.createFromFile(configGroup, ParadoxMemberRole.Other, ParadoxMemberPath.resolveEmpty(), inlineProvider).apply {
            element = file
            rootFile = file.virtualFile
            inlineScriptExpression = "rec/cycle_b"
        }
        var capturedStackSize = -1
        val delegatingProvider = object : CwtConfigContextProvider by inlineProvider {
            override fun getConfigs(context: CwtConfigContext, options: ParadoxMatchOptions?): List<CwtMemberConfig<*>> {
                val ctx = CwtConfigContext.createFromFile(configGroup, ParadoxMemberRole.Other, ParadoxMemberPath.resolveEmpty(), this).apply {
                    element = file
                    rootFile = file.virtualFile
                    inlineScriptExpression = "rec/cycle_a"
                }
                return ParadoxConfigService.getConfigsForConfigContext(ctx)
            }

            override fun onConfigsRecursion(context: CwtConfigContext, resolvingStack: Collection<CwtConfigContext>) {
                capturedStackSize = resolvingStack.size
                inlineProvider.onConfigsRecursion(context, resolvingStack)
            }
        }
        val outerCtx = CwtConfigContext.createFromFile(configGroup, ParadoxMemberRole.Other, ParadoxMemberPath.resolveEmpty(), delegatingProvider).apply {
            element = file
            rootFile = file.virtualFile
            inlineScriptExpression = "rec/cycle_a"
        }

        val stack = ParadoxThreadContext.resolvingConfigContextStack.getOrSet { ArrayDeque() }
        stack.addLast(matchingStackCtx)
        stack.addLast(otherStackCtx)
        try {
            val result = ParadoxConfigService.getConfigsForConfigContext(outerCtx)
            assertEquals(emptyList<CwtMemberConfig<*>>(), result)
            assertEquals(3, capturedStackSize)
            assertEquals(true, matchingStackCtx.inlineScriptHasRecursion)
            assertNull(otherStackCtx.inlineScriptHasRecursion)
        } finally {
            stack.removeLast()
            stack.removeLast()
            if (stack.isEmpty()) ParadoxThreadContext.resolvingConfigContextStack.remove()
        }
    }

    // endregion

    // region Flattening, Fallbacks & Match Options

    @Test
    fun getTopConfigsForConfigContext_extractsValueConfigsForPropertyValueRole() {
        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val decl = configGroup.declarations["any_item"]!!.config
        val intPropConfig = decl.configs!!.filterIsInstance<CwtPropertyConfig>().first { it.key == "int_prop" }
        val dummyProvider = CwtBaseConfigContextProvider()

        val propCtx = CwtConfigContext.create(configGroup, ParadoxMemberRole.Property, ParadoxMemberPath.resolve("int_prop"), dummyProvider)
        val valCtx = CwtConfigContext.create(configGroup, ParadoxMemberRole.PropertyValue, ParadoxMemberPath.resolve("int_prop"), dummyProvider)

        assertEquals(emptyList<CwtMemberConfig<*>>(), ParadoxConfigService.getTopConfigsForConfigContext(propCtx, emptyList()))
        assertEquals(listOf(intPropConfig), ParadoxConfigService.getTopConfigsForConfigContext(propCtx, listOf(intPropConfig)))
        assertEquals(listOf(intPropConfig.valueConfig), ParadoxConfigService.getTopConfigsForConfigContext(valCtx, listOf(intPropConfig)))
    }

    @Test
    fun getFlattenedConfigsForConfigContext_handlesDirectValuesAndAnyWildcardAnyFallbacks() {
        val file = configureScriptFile(
            "common/any_items/00_flatten.txt",
            """
            d = {
                list_block = { alpha }
                any_block = {
                    k1 = {
                        sub_k = v1
                        "sub_v"
                    }
                }
                wildcard_block = {
                    k2 = {
                        sub_k2 = v3
                        "sub_v2"
                    }
                }
            }
            """.trimIndent(),
        )
        val configGroup = ChronicleFacade.getConfigGroup(project, gameType)
        val defProps = file.block!!.propertyList[0].block!!.propertyList.associateBy { it.name }

        // Direct value `-` inside list_block resolves enum[test_enum]
        val listItem = defProps["list_block"]!!.block!!.valueList.first()
        val listCtx = ParadoxConfigService.getConfigContext(listItem)!!
        val listConfigs = ParadoxConfigService.getFlattenedConfigsForConfigContext(listCtx)
        assertTrue(listConfigs.any { it is CwtValueConfig && it.configExpression.type == CwtDataTypes.EnumValue })

        // `any` fallback (#386)
        val anyInnerBlock = defProps["any_block"]!!.block!!.propertyList.first().block!!
        val anyProp = anyInnerBlock.propertyList.first()
        val anyVal = anyInnerBlock.valueList.first()
        assertEquals(
            listOf(configGroup.mockConfigs.anyProperty),
            ParadoxConfigService.getFlattenedConfigsForConfigContext(ParadoxConfigService.getConfigContext(anyProp)!!),
        )
        assertEquals(
            listOf(configGroup.mockConfigs.any),
            ParadoxConfigService.getFlattenedConfigsForConfigContext(ParadoxConfigService.getConfigContext(anyVal)!!),
        )

        // `wildcard_any` fallback (#386)
        val wcInnerBlock = defProps["wildcard_block"]!!.block!!.propertyList.first().block!!
        val wcProp = wcInnerBlock.propertyList.first()
        val wcVal = wcInnerBlock.valueList.first()
        assertEquals(
            listOf(configGroup.mockConfigs.wildcardAnyProperty),
            ParadoxConfigService.getFlattenedConfigsForConfigContext(ParadoxConfigService.getConfigContext(wcProp)!!),
        )
        assertEquals(
            listOf(configGroup.mockConfigs.wildcardAny),
            ParadoxConfigService.getFlattenedConfigsForConfigContext(ParadoxConfigService.getConfigContext(wcVal)!!),
        )
    }

    @Test
    fun getConfigs_respectsForDeclarationRootLenientAndForExpressionOptions() {
        val file = configureScriptFile(
            "common/any_items/00_opts.txt",
            """
            d = {
                int_prop = not_an_int
                list_block = { not_in_enum }
            }
            """.trimIndent(),
        )
        val defProp = file.block!!.propertyList[0]
        val intProp = defProp.block!!.propertyList[0]
        val invalidListVal = defProp.block!!.propertyList[1].block!!.valueList[0] as ParadoxScriptValue

        // forDeclarationRoot
        assertEquals(emptyList<CwtMemberConfig<*>>(), ParadoxConfigService.getConfigs(defProp))
        val rootOpts = ParadoxMatchOptions.create().copy(forDeclarationRoot = true)
        assertTrue(ParadoxConfigService.getConfigs(defProp, rootOpts).isNotEmpty())

        // Property value mismatch: strict (lenient=false) returns empty, lenient=true / forExpression=true falls back to key-matched configs
        val strictOpts = ParadoxMatchOptions(lenient = false)
        assertEquals(emptyList<CwtMemberConfig<*>>(), ParadoxConfigService.getConfigs(intProp, strictOpts))
        val lenientOpts = ParadoxMatchOptions(lenient = true)
        val forExprOpts = ParadoxMatchOptions(lenient = false, forExpression = true)
        assertTrue(ParadoxConfigService.getConfigs(intProp, lenientOpts).isNotEmpty())
        assertTrue(ParadoxConfigService.getConfigs(intProp, forExprOpts).isNotEmpty())

        // Direct value mismatch: strict returns empty, lenient=true falls back to value configs
        assertEquals(emptyList<CwtMemberConfig<*>>(), ParadoxConfigService.getConfigs(invalidListVal, strictOpts))
        assertTrue(ParadoxConfigService.getConfigs(invalidListVal, lenientOpts).isNotEmpty())
    }

    // endregion

    // region Related, Overridden & CSV Row Configs

    @Test
    fun getRelatedConfigs_and_getOverriddenConfigs_resolveProviderResults() {
        val file = configureScriptFile(
            "common/any_items/00_overridden.txt",
            """
            d = {
                switch = {
                    trigger = is_valid_flag
                    yes = {}
                }
            }
            """.trimIndent(),
        )
        val switchProp = file.block!!.propertyList[0].block!!.propertyList[0]
        val yesProp = switchProp.block!!.propertyList[1]
        val offset = yesProp.textRange.startOffset + 1

        val related = ParadoxConfigService.getRelatedConfigs(file, offset)
        assertTrue(related.isNotEmpty())

        val inlinedScalarConfig = ParadoxConfigService.getFlattenedConfigsForConfigContext(ParadoxConfigService.getConfigContext(yesProp)!!)
            .filterIsInstance<CwtPropertyConfig>()
            .first { it.key == "scalar" }
        val overridden = ParadoxConfigService.getOverriddenConfigs(yesProp, inlinedScalarConfig)
        assertEquals(1, overridden.size)
        assertSame(inlinedScalarConfig, overridden[0].originalConfig)
        assertTrue(overridden[0].overriddenProvider is CwtSwitchOverriddenConfigProvider)
    }

    @Test
    fun rowAndColumnConfigs_resolveMatchedCsvRowAndValidateColumnValues() {
        markFileInfo(gameType, "common/csv_items/00_rows.csv")
        val csvFile = myFixture.configureByText(
            "00_rows.csv",
            """
            id;count;enum_col;ref_item
            r1;42;e1;x
            r2;not_int;e2;x
            """.trimIndent(),
        ) as ParadoxCsvFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val rowConfig = ParadoxConfigService.resolveRowConfig(csvFile)!!
        assertEquals("test_csv_row", rowConfig.name)

        val headerRow = csvFile.header!!
        val dataRow1 = csvFile.rows[0]
        val dataRow2 = csvFile.rows[1]
        val countColConfig = ParadoxConfigService.getColumnConfig(dataRow1.columnList[1], rowConfig)!!
        assertEquals("count", countColConfig.key)

        // Header column always matches; data columns validate against CwtValueConfig
        assertTrue(ParadoxConfigService.isMatchedColumnConfig(headerRow.columnList[1], countColConfig))
        assertTrue(ParadoxConfigService.isMatchedColumnConfig(dataRow1.columnList[1], countColConfig))
        assertFalse(ParadoxConfigService.isMatchedColumnConfig(dataRow2.columnList[1], countColConfig))
    }

    // endregion
}
