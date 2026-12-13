package icu.windea.pls.lang.match

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.config.config.CwtMemberConfig
import icu.windea.pls.config.config.CwtValueConfig
import icu.windea.pls.config.configExpression.CwtDataExpression
import icu.windea.pls.config.configExpression.CwtDataExpressionRole
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.csv.psi.ParadoxCsvColumn
import icu.windea.pls.ep.match.expression.ParadoxScriptExpressionMatchOptimizer
import icu.windea.pls.lang.ParadoxThreadContext
import icu.windea.pls.lang.resolve.ParadoxConfigService
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.expressions.ParadoxExpression
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import kotlin.concurrent.getOrSet

/**
 * @see ParadoxExpressionMatchService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxExpressionMatchServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/match_service")
        markConfigDirectory("features/match_service/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() {
        ParadoxThreadContext.resolvingConfigContextStack.remove()
        clearIntegrationTest()
    }

    private fun configureProperty(text: String, relPath: String = "common/composite_items/00_expr.txt"): ParadoxScriptProperty {
        markFileInfo(ParadoxGameType.Stellaris, relPath)
        myFixture.configureByText(relPath.substringAfterLast('/'), text)
        return myFixture.findElementAtCaret()?.parentOfType<ParadoxScriptProperty>(withSelf = true)!!
    }

    // region Script & CSV Expression Dispatch

    @Test
    fun matchScriptExpression_dispatchesExactAndMismatchResults() {
        val prop = configureProperty("<caret>flag = yes")
        val valueElement = prop.propertyValue!!
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val context = ParadoxExpressionMatchContext(valueElement, ParadoxExpression.resolve(valueElement), configGroup)

        val boolConfigExpr = CwtDataExpression.resolve("bool", CwtDataExpressionRole.Value)
        val intConfigExpr = CwtDataExpression.resolve("int", CwtDataExpressionRole.Value)

        assertEquals(ParadoxMatchResult.ExactMatch, ParadoxExpressionMatchService.matchScriptExpression(context, boolConfigExpr, null))
        assertEquals(ParadoxMatchResult.NotMatch, ParadoxExpressionMatchService.matchScriptExpression(context, intConfigExpr, null))
    }

    @Test
    fun matchCsvExpression_dispatchesIntAndMismatchResults() {
        markFileInfo(ParadoxGameType.Stellaris, "common/csv_keyed/sample.csv")
        myFixture.configureByText(
            "sample.csv",
            """
            col_a;col_b
            <caret>42;text_val
            """.trimIndent(),
        )
        val column = myFixture.findElementAtCaret()?.parentOfType<ParadoxCsvColumn>(withSelf = true)!!
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val context = ParadoxExpressionMatchContext(column, ParadoxExpression.resolve(column), configGroup)

        val intConfigExpr = CwtDataExpression.resolve("int", CwtDataExpressionRole.Value)
        val boolConfigExpr = CwtDataExpression.resolve("bool", CwtDataExpressionRole.Value)

        assertEquals(ParadoxMatchResult.ExactMatch, ParadoxExpressionMatchService.matchCsvExpression(context, intConfigExpr))
        assertEquals(ParadoxMatchResult.NotMatch, ParadoxExpressionMatchService.matchCsvExpression(context, boolConfigExpr))
    }

    // endregion

    // region Optimize & Dynamic Context Marking

    @Test
    fun optimizeScriptExpression_blockOptimizerFiltersNonBlockWhenValueIsBlock() {
        val prop = configureProperty(
            """
            item_1 = {
                <caret>choice = { tag = 1 }
            }
            """.trimIndent(),
        )
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val context = ParadoxExpressionMatchContext(prop, ParadoxExpression.resolve(prop.propertyKey), configGroup)
        val choiceConfigs = configGroup.declarations["block_opt_def"]!!.rootConfig.properties.orEmpty()
        assertEquals(3, choiceConfigs.size)

        val optimized = ParadoxExpressionMatchService.optimizeScriptExpression(context, choiceConfigs)
        assertEquals(listOf(choiceConfigs[0]), optimized)
    }

    @Test
    fun optimizeScriptExpression_dynamicOptimizerMarksResolvingConfigContextDynamic() {
        val prop = configureProperty("<caret>flag = yes")
        val keyElement = prop.propertyKey
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val context = ParadoxExpressionMatchContext(keyElement, ParadoxExpression.resolve(keyElement), configGroup)
        val configContext = ParadoxConfigService.getConfigContext(prop)!!
        assertFalse(configContext.dynamic)

        val dynamicOptimizer = object : ParadoxScriptExpressionMatchOptimizer {
            override fun isDynamic(context: ParadoxExpressionMatchContext) = true

            override fun <T : CwtMemberConfig<*>> optimize(context: ParadoxExpressionMatchContext, input: List<T>) = input
        }
        val stack = ParadoxThreadContext.resolvingConfigContextStack.getOrSet { java.util.ArrayDeque() }
        stack.addLast(configContext)
        try {
            val originalExtensions = ParadoxScriptExpressionMatchOptimizer.EP_NAME.extensionList
            assertTrue(originalExtensions.isNotEmpty())
            val input = listOf(CwtValueConfig.mock(configGroup, "scalar"))
            // Built-in ParadoxScriptExpressionOverriddenMatchOptimizer returns non-null and has isDynamic() = true.
            val optimized = ParadoxExpressionMatchService.optimizeScriptExpression(context, input)
            assertEquals(input, optimized)
            assertTrue(configContext.dynamic)
            assertFalse(dynamicOptimizer.optimize(context, input).isEmpty())
        } finally {
            stack.pollLast()
            if (stack.isEmpty()) ParadoxThreadContext.resolvingConfigContextStack.remove()
        }
    }

    // endregion

    // region Expression Role & Constant Matching

    @Test
    fun matchesExpressionRole_checksKeyValueAndOtherRoles() {
        val prop = configureProperty("<caret>key_name = val_name")
        val keyExpr = ParadoxExpression.resolve(prop.propertyKey)
        val valExpr = ParadoxExpression.resolve(prop.propertyValue!!)
        val keyCfgExpr = CwtDataExpression.resolve("key_name", CwtDataExpressionRole.Key)
        val valCfgExpr = CwtDataExpression.resolve("val_name", CwtDataExpressionRole.Value)

        assertTrue(ParadoxExpressionMatchService.matchesExpressionRole(keyExpr, keyCfgExpr))
        assertFalse(ParadoxExpressionMatchService.matchesExpressionRole(keyExpr, valCfgExpr))
        assertTrue(ParadoxExpressionMatchService.matchesExpressionRole(valExpr, valCfgExpr))
        assertFalse(ParadoxExpressionMatchService.matchesExpressionRole(valExpr, keyCfgExpr))
    }

    @Test
    fun matchesConstant_handlesConstantEnumAndDynamicValue() {
        val prop = configureProperty("<caret>k = alpha")
        val configGroup: CwtConfigGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val valAlpha = ParadoxExpression.resolve(prop.propertyValue!!)

        assertTrue(ParadoxExpressionMatchService.matchesConstant(valAlpha, CwtDataExpression.resolve("alpha", CwtDataExpressionRole.Value), configGroup))
        assertTrue(ParadoxExpressionMatchService.matchesConstant(valAlpha, CwtDataExpression.resolve("enum[sample_enum]", CwtDataExpressionRole.Value), configGroup))

        val dynProp = configureProperty("<caret>k = dyn_one")
        val valDyn = ParadoxExpression.resolve(dynProp.propertyValue!!)
        assertTrue(ParadoxExpressionMatchService.matchesConstant(valDyn, CwtDataExpression.resolve("value[sample_dyn]", CwtDataExpressionRole.Value), configGroup))

        val otherProp = configureProperty("<caret>k = missing_val")
        val valMissing = ParadoxExpression.resolve(otherProp.propertyValue!!)
        assertFalse(ParadoxExpressionMatchService.matchesConstant(valMissing, CwtDataExpression.resolve("enum[sample_enum]", CwtDataExpressionRole.Value), configGroup))
        assertFalse(ParadoxExpressionMatchService.matchesConstant(valMissing, CwtDataExpression.resolve("value[sample_dyn]", CwtDataExpressionRole.Value), configGroup))
        assertFalse(ParadoxExpressionMatchService.matchesConstant(valMissing, CwtDataExpression.resolve("scalar", CwtDataExpressionRole.Value), configGroup))
    }

    @Test
    fun matchesConstant_expandsUnionValueRecursivelyAndGuardsCycles() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val sampleUnion = CwtDataExpression.resolve("union[sample_union]", CwtDataExpressionRole.Value)
        val recursiveUnion = CwtDataExpression.resolve("union[recursive_union]", CwtDataExpressionRole.Value)
        val cyclicUnion = CwtDataExpression.resolve("union[cyclic_union]", CwtDataExpressionRole.Value)

        val propLiteral = configureProperty("<caret>k = literal_kw")
        assertTrue(ParadoxExpressionMatchService.matchesConstant(ParadoxExpression.resolve(propLiteral.propertyValue!!), sampleUnion, configGroup))

        val propEnum = configureProperty("<caret>k = beta")
        assertTrue(ParadoxExpressionMatchService.matchesConstant(ParadoxExpression.resolve(propEnum.propertyValue!!), recursiveUnion, configGroup))

        val propDyn = configureProperty("<caret>k = dyn_two")
        assertTrue(ParadoxExpressionMatchService.matchesConstant(ParadoxExpression.resolve(propDyn.propertyValue!!), recursiveUnion, configGroup))

        val propMiss = configureProperty("<caret>k = unrelated")
        val missExpr = ParadoxExpression.resolve(propMiss.propertyValue!!)
        assertFalse(ParadoxExpressionMatchService.matchesConstant(missExpr, recursiveUnion, configGroup))
        // Cyclic union terminates cleanly without StackOverflowError.
        assertFalse(ParadoxExpressionMatchService.matchesConstant(missExpr, cyclicUnion, configGroup))
    }

    // endregion
}
