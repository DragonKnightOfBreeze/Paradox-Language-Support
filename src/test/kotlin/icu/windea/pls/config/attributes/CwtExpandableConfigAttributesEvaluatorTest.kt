package icu.windea.pls.config.attributes

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.config.CwtPropertyConfig
import icu.windea.pls.config.config.delegated.CwtSingleAliasConfig
import icu.windea.pls.config.config.delegated.CwtUnionConfig
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.model.ParadoxGameType
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtExpandableConfigAttributesEvaluator
 * @see CwtExpandableConfigAttributes
 */
@RunWith(JUnit4::class)
class CwtExpandableConfigAttributesEvaluatorTest : BasePlatformTestCase() {
    private val configGroup: CwtConfigGroup by lazy { CwtConfigGroup.create(project, ParadoxGameType.Stellaris) }

    private fun resolveUnion(name: String): CwtUnionConfig {
        val file = myFixture.configureByText("test.cwt", UNION_CONFIG) as CwtFile
        val block = file.block!!
        val topProperty = PsiTreeUtil.getChildrenOfTypeAsList(block, CwtProperty::class.java).single { it.name == "unions" }
        val topConfig = CwtPropertyConfig.resolve(topProperty, file, configGroup)!!
        return topConfig.properties.orEmpty()
            .mapNotNull { CwtUnionConfig.resolve(it) }
            .single { it.name == name }
    }

    private fun resolveSingleAlias(): CwtSingleAliasConfig {
        val file = myFixture.configureByText("test.cwt", SINGLE_ALIAS_CONFIG) as CwtFile
        val block = file.block!!
        val property = PsiTreeUtil.getChildrenOfTypeAsList(block, CwtProperty::class.java)
            .single { it.name == "single_alias[param_sa]" }
        val config = CwtPropertyConfig.resolve(property, file, configGroup)!!
        return CwtSingleAliasConfig.resolve(config)!!
    }

    @Test
    fun evaluate_plainUnionReturnsEmptyInstance() {
        val attributes = CwtExpandableConfigAttributesEvaluator().evaluate("plain_union", resolveUnion("plain_union"), configGroup)
        Assert.assertSame(CwtExpandableConfigAttributes.EMPTY, attributes)
    }

    @Test
    fun evaluate_dynamicUnionDetectsDynamicValue() {
        val attributes = CwtExpandableConfigAttributesEvaluator().evaluate("dynamic_union", resolveUnion("dynamic_union"), configGroup)
        Assert.assertTrue(attributes.involveDynamicValue)
    }

    @Test
    fun evaluate_singleAliasDetectsParameter() {
        val attributes = CwtExpandableConfigAttributesEvaluator().evaluate("param_sa", resolveSingleAlias(), configGroup)
        Assert.assertTrue(attributes.involveParameter)
    }

    companion object {
        private val UNION_CONFIG = """
            unions = {
                union[plain_union] = {
                    scalar
                }
                union[dynamic_union] = {
                    value[foo]
                }
            }
        """.trimIndent()

        private val SINGLE_ALIAS_CONFIG = """
            single_alias[param_sa] = {
                p = ${'$'}parameter
            }
        """.trimIndent()
    }
}
