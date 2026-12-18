package icu.windea.pls.config.manipulation

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.CwtDataType
import icu.windea.pls.config.CwtDataTypes
import icu.windea.pls.config.config.CwtMemberConfig
import icu.windea.pls.config.config.CwtValueConfig
import icu.windea.pls.config.configExpression.CwtDataExpression
import icu.windea.pls.config.configExpression.CwtDataExpressionRole
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.core.emptyPointer
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.type.CwtExpressionType
import icu.windea.pls.test.collectMatrixFailures
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * 覆盖 [CwtConfigManipulationService] 中此前缺失的合并矩阵与子类型表达式工具方法。
 *
 * @see CwtConfigManipulationService
 */
@RunWith(JUnit4::class)
class CwtConfigManipulationServiceMergeTest : BasePlatformTestCase() {
    private val configGroup: CwtConfigGroup by lazy { CwtConfigGroup.create(project, ParadoxGameType.Stellaris) }

    private fun expr(expressionString: String, type: CwtDataType): CwtDataExpression {
        return CwtDataExpression.create(expressionString, type, CwtDataExpressionRole.Value)
    }

    private fun valueConfig(
        expressionString: String,
        type: CwtDataType,
        valueType: CwtExpressionType = CwtExpressionType.String,
        configs: List<CwtMemberConfig<*>>? = null,
    ): CwtValueConfig {
        return CwtValueConfig.create(
            pointer = emptyPointer(),
            configGroup = configGroup,
            valueExpression = expr(expressionString, type),
            valueType = valueType,
            configs = configs,
        )
    }

    // region Subtype Expression

    @Test
    fun mergeSubtypeExpression_emptyExpressionUsesOther() {
        Assert.assertEquals("b", CwtConfigManipulationService.mergeSubtypeExpression("", "b"))
    }

    @Test
    fun mergeSubtypeExpression_emptyOtherUsesExpression() {
        Assert.assertEquals("a", CwtConfigManipulationService.mergeSubtypeExpression("a", ""))
    }

    @Test
    fun mergeSubtypeExpression_equalKeepsSingle() {
        Assert.assertEquals("a", CwtConfigManipulationService.mergeSubtypeExpression("a", "a"))
    }

    @Test
    fun mergeSubtypeExpression_distinctCombinesWithAmpersand() {
        Assert.assertEquals("a&b", CwtConfigManipulationService.mergeSubtypeExpression("a", "b"))
    }

    // endregion

    // region mergeDataExpression Matrix

    @Test
    fun mergeDataExpression_typeCompatibilityMatrix() {
        data class Row(val name: String, val first: CwtDataExpression, val second: CwtDataExpression, val expected: String?)

        val rows = listOf(
            Row("same string", expr("1", CwtDataTypes.Int), expr("1", CwtDataTypes.Int), "1"),
            Row("any vs scalar", expr("a", CwtDataTypes.Any), expr("country", CwtDataTypes.Scalar), "country"),
            Row("literal vs scalar", expr("lit", CwtDataTypes.Literal), expr("scal", CwtDataTypes.Scalar), "scal"),
            Row("literal vs color -> null", expr("lit", CwtDataTypes.Literal), expr("c", CwtDataTypes.ColorField), null),
            Row("int vs float -> int", expr("int", CwtDataTypes.Int), expr("float", CwtDataTypes.Float), "int"),
            Row("int vs value field -> int", expr("int", CwtDataTypes.Int), expr("v", CwtDataTypes.ValueField), "int"),
            Row("float vs variable field -> float", expr("float", CwtDataTypes.Float), expr("var", CwtDataTypes.VariableField), "float"),
            Row("scalar vs color -> null", expr("s", CwtDataTypes.Scalar), expr("c", CwtDataTypes.ColorField), null),
            Row("color vs color -> first", expr("c1", CwtDataTypes.ColorField), expr("c2", CwtDataTypes.ColorField), "c1"),
            Row("int percentage vs percentage -> first", expr("50%", CwtDataTypes.IntPercentageField), expr("pct", CwtDataTypes.PercentageField), "50%"),
            Row("scope field vs scope field -> first", expr("sf1", CwtDataTypes.ScopeField), expr("sf2", CwtDataTypes.ScopeField), "sf1"),
            Row("int value field vs value field", expr("ivf", CwtDataTypes.IntValueField), expr("vf", CwtDataTypes.ValueField), "int_value_field"),
            Row("variable field vs value field", expr("var", CwtDataTypes.VariableField), expr("vf", CwtDataTypes.ValueField), "variable_field"),
            Row("int variable field vs value field", expr("ivf", CwtDataTypes.IntVariableField), expr("vf", CwtDataTypes.ValueField), "int_variable_field"),
            Row("constant case-insensitive -> lowercase", expr("Foo", CwtDataTypes.Constant), expr("foo", CwtDataTypes.Constant), "foo"),
            Row("constant vs non-constant -> null", expr("Foo", CwtDataTypes.Constant), expr("1", CwtDataTypes.Int), null),
            Row("block involved -> null", expr("{}", CwtDataTypes.Block), expr("1", CwtDataTypes.Int), null),
            Row("incompatible ints -> null", expr("1", CwtDataTypes.Int), expr("2", CwtDataTypes.Int), null),
        )

        collectMatrixFailures("mergeDataExpression matrix") {
            rows.forEach { row ->
                runCase(row.name) {
                    Assert.assertEquals(row.expected, CwtConfigManipulationService.mergeDataExpression(row.first, row.second, configGroup))
                }
            }
        }
    }

    // endregion

    // region mergeValueConfig / mergeConfigs / skipMergedConfigs

    @Test
    fun mergeValueConfig_sameReferenceReturnsSame() {
        val config = valueConfig("int", CwtDataTypes.Int)
        Assert.assertSame(config, CwtConfigManipulationService.mergeValueConfig(config, config))
    }

    @Test
    fun mergeValueConfig_intAndFloatMergesToInt() {
        val merged = CwtConfigManipulationService.mergeValueConfig(
            valueConfig("int", CwtDataTypes.Int),
            valueConfig("float", CwtDataTypes.Float),
        )
        Assert.assertNotNull(merged)
        Assert.assertEquals("int", merged!!.configExpression.expressionString)
    }

    @Test
    fun mergeValueConfig_incompatibleReturnsNull() {
        Assert.assertNull(
            CwtConfigManipulationService.mergeValueConfig(
                valueConfig("1", CwtDataTypes.Int),
                valueConfig("2", CwtDataTypes.Int),
            ),
        )
    }

    @Test
    fun mergeConfigs_bothEmptyReturnsEmpty() {
        Assert.assertTrue(CwtConfigManipulationService.mergeConfigs(emptyList(), emptyList()).isEmpty())
    }

    @Test
    fun mergeConfigs_oneSideEmptyReturnsOther() {
        val config = valueConfig("1", CwtDataTypes.Int)
        Assert.assertEquals(listOf(config), CwtConfigManipulationService.mergeConfigs(emptyList(), listOf(config)))
        Assert.assertEquals(listOf(config), CwtConfigManipulationService.mergeConfigs(listOf(config), emptyList()))
    }

    @Test
    fun mergeConfigs_singleValuesMerge() {
        val merged = CwtConfigManipulationService.mergeConfigs(
            listOf(valueConfig("int", CwtDataTypes.Int)),
            listOf(valueConfig("float", CwtDataTypes.Float)),
        )
        Assert.assertEquals(1, merged.size)
        Assert.assertEquals("int", merged.single().configExpression.expressionString)
    }

    @Test
    fun mergeConfigs_singleValueAgainstMultipleValues() {
        val merged = CwtConfigManipulationService.mergeConfigs(
            listOf(valueConfig("int", CwtDataTypes.Int)),
            listOf(valueConfig("float", CwtDataTypes.Float), valueConfig("v", CwtDataTypes.ValueField)),
        )
        Assert.assertEquals(2, merged.size)
        Assert.assertTrue(merged.all { it.configExpression.expressionString == "int" })
    }

    @Test
    fun mergeConfigs_incompatibleSinglesReturnEmpty() {
        val merged = CwtConfigManipulationService.mergeConfigs(
            listOf(valueConfig("1", CwtDataTypes.Int)),
            listOf(valueConfig("2", CwtDataTypes.Int)),
        )
        Assert.assertTrue(merged.isEmpty())
    }

    @Test
    fun skipMergedConfigs_emptyReturnsTrue() {
        Assert.assertTrue(CwtConfigManipulationService.skipMergedConfigs(emptyList()))
    }

    @Test
    fun skipMergedConfigs_nonBlockValueReturnsFalse() {
        Assert.assertFalse(CwtConfigManipulationService.skipMergedConfigs(listOf(valueConfig("1", CwtDataTypes.Int))))
    }

    @Test
    fun skipMergedConfigs_emptyBlockValueReturnsTrue() {
        val config = valueConfig("{}", CwtDataTypes.Block, valueType = CwtExpressionType.Block)
        Assert.assertTrue(CwtConfigManipulationService.skipMergedConfigs(listOf(config)))
    }

    @Test
    fun skipMergedConfigs_nonEmptyBlockValueReturnsFalse() {
        val config = valueConfig(
            "{}",
            CwtDataTypes.Block,
            valueType = CwtExpressionType.Block,
            configs = listOf(valueConfig("1", CwtDataTypes.Int)),
        )
        Assert.assertFalse(CwtConfigManipulationService.skipMergedConfigs(listOf(config)))
    }

    // endregion
}
