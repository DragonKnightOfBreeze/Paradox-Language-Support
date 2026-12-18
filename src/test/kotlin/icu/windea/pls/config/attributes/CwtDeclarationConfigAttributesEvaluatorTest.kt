package icu.windea.pls.config.attributes

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.ChronicleFacade
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtDeclarationConfigAttributesEvaluator
 * @see CwtDeclarationConfigAttributes
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtDeclarationConfigAttributesEvaluatorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/config/attributes")
        markConfigDirectory("features/config/attributes/.config")
        initConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Direct & Expandable Detection

    @Test
    fun testSimpleDeclaration_noInvolvedTypes() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val declarations = configGroup.declarations
        val decl = declarations["test_decl_simple"]
        Assert.assertNotNull(decl)
        decl!!

        val attributes = CwtDeclarationConfigAttributesEvaluator().evaluate(decl)

        // 应该没有任何涉及类型
        Assert.assertTrue(attributes.involvedSubtypes.isEmpty())
        Assert.assertFalse(attributes.involveDynamicValue)
        Assert.assertFalse(attributes.involveParameter)
        Assert.assertFalse(attributes.involveLocalisationParameter)
        Assert.assertEquals(CwtDeclarationConfigAttributes.EMPTY, attributes)
    }

    @Test
    fun testDeclarationWithSubtypes_onlySubtypes() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val declarations = configGroup.declarations
        val decl = declarations["test_decl_with_subtypes"]
        Assert.assertNotNull(decl)
        decl!!

        val attributes = CwtDeclarationConfigAttributesEvaluator().evaluate(decl)

        // 应该包含两个子类型
        Assert.assertEquals(setOf("variant_a", "variant_b"), attributes.involvedSubtypes)
        Assert.assertFalse(attributes.involveDynamicValue)
        Assert.assertFalse(attributes.involveParameter)
        Assert.assertFalse(attributes.involveLocalisationParameter)
    }

    @Test
    fun testDeclarationWithDynamicValue_variousVariants() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val declarations = configGroup.declarations
        val decl = declarations["test_decl_with_dynamic_value"]
        Assert.assertNotNull(decl)
        decl!!

        val attributes = CwtDeclarationConfigAttributesEvaluator().evaluate(decl)

        // 应该检测到动态值涉及（value[x], variable_field, scope_field, value_set[]）
        Assert.assertTrue(attributes.involveDynamicValue)
        Assert.assertFalse(attributes.involveParameter)
        Assert.assertFalse(attributes.involveLocalisationParameter)
    }

    @Test
    fun testDeclarationWithParameter_detected() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val declarations = configGroup.declarations
        val decl = declarations["test_decl_with_parameter"]
        Assert.assertNotNull(decl)
        decl!!

        val attributes = CwtDeclarationConfigAttributesEvaluator().evaluate(decl)

        // 应该检测到参数涉及
        Assert.assertFalse(attributes.involveDynamicValue)
        Assert.assertTrue(attributes.involveParameter)
        Assert.assertFalse(attributes.involveLocalisationParameter)
    }

    @Test
    fun testDeclarationWithLocalisationParameter_detected() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val declarations = configGroup.declarations
        val decl = declarations["test_decl_with_loc_parameter"]
        Assert.assertNotNull(decl)
        decl!!

        val attributes = CwtDeclarationConfigAttributesEvaluator().evaluate(decl)

        // 应该检测到本地化参数涉及
        Assert.assertFalse(attributes.involveDynamicValue)
        Assert.assertFalse(attributes.involveParameter)
        Assert.assertTrue(attributes.involveLocalisationParameter)
    }

    @Test
    fun testDeclarationWithUnion_expandableTypesDetected() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val declarations = configGroup.declarations
        val decl = declarations["test_decl_with_union"]
        Assert.assertNotNull(decl)
        decl!!

        val attributes = CwtDeclarationConfigAttributesEvaluator().evaluate(decl)

        // union 内联后，应该检测到其中的动态值（候选项中有 value[tag]）
        Assert.assertTrue(attributes.involveDynamicValue)
    }

    @Test
    fun testDeclarationWithAlias_expandableTypesDetected() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val declarations = configGroup.declarations
        val decl = declarations["test_decl_with_alias"]
        Assert.assertNotNull(decl)
        decl!!

        val attributes = CwtDeclarationConfigAttributesEvaluator().evaluate(decl)

        // alias_keys_field 内联后，应该检测到其中的动态值和scope（alias 中有 value[x] 和 scope_field）
        Assert.assertTrue(attributes.involveDynamicValue)
    }

    @Test
    fun testDeclarationWithSingleAlias_expandableTypesDetected() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val declarations = configGroup.declarations
        val decl = declarations["test_decl_with_single_alias"]
        Assert.assertNotNull(decl)
        decl!!

        val attributes = CwtDeclarationConfigAttributesEvaluator().evaluate(decl)

        // single_alias 内联后，应该检测到其中的动态值（alias 中有 value[test_check]）
        Assert.assertTrue(attributes.involveDynamicValue)
    }

    @Test
    fun testComplexDeclaration_allTypesDetected() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val declarations = configGroup.declarations
        val decl = declarations["test_decl_complex"]
        Assert.assertNotNull(decl)
        decl!!

        val attributes = CwtDeclarationConfigAttributesEvaluator().evaluate(decl)

        // 应该检测到所有类型
        Assert.assertEquals(setOf("type_a", "type_b"), attributes.involvedSubtypes)
        Assert.assertTrue(attributes.involveDynamicValue)
        Assert.assertTrue(attributes.involveParameter)
        Assert.assertTrue(attributes.involveLocalisationParameter)
    }

    // endregion

    // region Recursive Expanding & Subtype Isolation

    @Test
    fun testExpandableConfigsWithInvolvedTypes_detectedRecursively() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val declarations = configGroup.declarations
        val decl = declarations["test_decl_expandable_involved"]
        Assert.assertNotNull(decl)
        decl!!

        val attributes = CwtDeclarationConfigAttributesEvaluator().evaluate(decl)

        // 虽然直接属性没有动态值，但内联的 single_alias 包含动态值和参数
        Assert.assertTrue(attributes.involveDynamicValue)
        Assert.assertTrue(attributes.involveParameter)
    }

    @Test
    fun testDeepNestedExpanding_detectedRecursively() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val declarations = configGroup.declarations
        val decl = declarations["test_decl_deep_nested"]
        Assert.assertNotNull(decl)
        decl!!

        val attributes = CwtDeclarationConfigAttributesEvaluator().evaluate(decl)

        // 深度嵌套：sa_level1 -> sa_level2 -> value[deep_value]
        Assert.assertTrue(attributes.involveDynamicValue)
    }

    @Test
    fun testSubtypesNotInExpandableConfigs_onlyDirectSubtypes() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val declarations = configGroup.declarations
        val decl = declarations["test_decl_complex"]
        Assert.assertNotNull(decl)
        decl!!

        val attributes = CwtDeclarationConfigAttributesEvaluator().evaluate(decl)

        // involvedSubtypes 应该只包含直接的 subtype[...]，不包含内联配置中的
        Assert.assertEquals(setOf("type_a", "type_b"), attributes.involvedSubtypes)
        // 确保没有来自内联配置的假子类型
        Assert.assertFalse(attributes.involvedSubtypes.contains("simple"))
        Assert.assertFalse(attributes.involvedSubtypes.contains("with_parameter"))
    }

    // endregion

    // region Optimization & Consistency

    @Test
    fun testEmptyAttributesOptimization_returnsSharedInstance() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val declarations = configGroup.declarations
        val decl = declarations["test_decl_simple"]
        Assert.assertNotNull(decl)
        decl!!

        val attributes = CwtDeclarationConfigAttributesEvaluator().evaluate(decl)

        // 当所有属性都为空时，应该返回共享的 EMPTY 实例
        Assert.assertSame(CwtDeclarationConfigAttributes.EMPTY, attributes)
    }

    @Test
    fun testMultipleEvaluations_consistent() {
        val configGroup = ChronicleFacade.getConfigGroup(project, ParadoxGameType.Stellaris)
        val declarations = configGroup.declarations
        val decl = declarations["test_decl_complex"]
        Assert.assertNotNull(decl)
        decl!!

        val attributes1 = CwtDeclarationConfigAttributesEvaluator().evaluate(decl)
        val attributes2 = CwtDeclarationConfigAttributesEvaluator().evaluate(decl)

        // 多次评估应该得到一致的结果
        Assert.assertEquals(attributes1.involvedSubtypes, attributes2.involvedSubtypes)
        Assert.assertEquals(attributes1.involveDynamicValue, attributes2.involveDynamicValue)
        Assert.assertEquals(attributes1.involveParameter, attributes2.involveParameter)
        Assert.assertEquals(attributes1.involveLocalisationParameter, attributes2.involveLocalisationParameter)
    }

    // endregion
}
