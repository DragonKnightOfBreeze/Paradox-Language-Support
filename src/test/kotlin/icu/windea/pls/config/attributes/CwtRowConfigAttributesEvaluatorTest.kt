package icu.windea.pls.config.attributes

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.config.CwtFileConfig
import icu.windea.pls.config.config.delegated.CwtRowConfig
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.model.ParadoxGameType
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtRowConfigAttributesEvaluator
 * @see CwtRowConfigAttributes
 */
@RunWith(JUnit4::class)
class CwtRowConfigAttributesEvaluatorTest : BasePlatformTestCase() {
    @Test
    fun evaluate_emptyAttributes_returnsSingletonEmpty() {
        val rowConfig = resolveRowConfig(
            """
            rows = {
                row[simple_row] = {
                    columns = {
                        key = scalar
                    }
                }
            }
            """.trimIndent()
        )
        val attributes = CwtRowConfigAttributesEvaluator().evaluate(rowConfig)
        Assert.assertSame(CwtRowConfigAttributes.EMPTY, attributes)
        Assert.assertFalse(attributes.declareComplexEnum)
        Assert.assertFalse(attributes.involveDynamicValue)
    }

    @Test
    fun evaluate_declareComplexEnumAndDynamicValue() {
        val rowConfig = resolveRowConfig(
            """
            rows = {
                row[rich_row] = {
                    columns = {
                        ## declare_complex_enum = my_enum
                        tag = scalar
                        amount = value[my_value]
                    }
                }
            }
            """.trimIndent()
        )
        val attributes = CwtRowConfigAttributesEvaluator().evaluate(rowConfig)
        Assert.assertTrue(attributes.declareComplexEnum)
        Assert.assertTrue(attributes.involveDynamicValue)
    }

    private fun resolveRowConfig(cwtText: String): CwtRowConfig {
        myFixture.configureByText("rows.cwt", cwtText)
        val file = myFixture.file as CwtFile
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        val fileConfig = CwtFileConfig.resolve(file, configGroup, "common/rows.cwt")
        val rowProp = fileConfig.properties.single().properties!!.single()
        return CwtRowConfig.resolve(rowProp)!!
    }
}
