package icu.windea.pls.config.attributes

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.config.CwtPropertyConfig
import icu.windea.pls.config.config.delegated.CwtTypeConfig
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.model.ParadoxGameType
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtTypeConfigAttributesEvaluator
 * @see CwtTypeConfigAttributes
 */
@RunWith(JUnit4::class)
class CwtTypeConfigAttributesEvaluatorTest : BasePlatformTestCase() {
    private val configGroup: CwtConfigGroup by lazy { CwtConfigGroup.create(project, ParadoxGameType.Stellaris) }

    private fun resolveTypes(): Map<String, CwtTypeConfig> {
        val file = myFixture.configureByText("test.cwt", TYPE_CONFIG) as CwtFile
        val block = file.block!!
        val topProperty = PsiTreeUtil.getChildrenOfTypeAsList(block, CwtProperty::class.java).single { it.name == "types" }
        val topConfig = CwtPropertyConfig.resolve(topProperty, file, configGroup)!!
        return topConfig.properties.orEmpty().mapNotNull { CwtTypeConfig.resolve(it) }.associateBy { it.name }
    }

    @Test
    fun evaluate_plainTypeReturnsEmptyInstance() {
        val attributes = CwtTypeConfigAttributesEvaluator().evaluate(resolveTypes().getValue("plain"))
        Assert.assertSame(CwtTypeConfigAttributes.EMPTY, attributes)
    }

    @Test
    fun evaluate_typePerFileForcesZeroRootKeyDepth() {
        val attributes = CwtTypeConfigAttributesEvaluator().evaluate(resolveTypes().getValue("per_file"))
        Assert.assertEquals(0, attributes.maxRootKeyDepth)
    }

    @Test
    fun evaluate_skipRootKeyComputesMaxDepth() {
        val attributes = CwtTypeConfigAttributesEvaluator().evaluate(resolveTypes().getValue("skip_root"))
        Assert.assertEquals(2, attributes.maxRootKeyDepth)
        Assert.assertTrue(attributes.involvedTypeKeys.isEmpty())
        Assert.assertTrue(attributes.possibleTypeKeys.isEmpty())
    }

    @Test
    fun evaluate_positiveTypeKeyFilterPopulatesInvolvedAndPossible() {
        val attributes = CwtTypeConfigAttributesEvaluator().evaluate(resolveTypes().getValue("filter_pos"))
        Assert.assertEquals(setOf("alpha", "beta"), attributes.involvedTypeKeys)
        Assert.assertEquals(setOf("alpha", "beta"), attributes.possibleTypeKeys)
    }

    @Test
    fun evaluate_negativeTypeKeyFilterPopulatesInvolvedOnly() {
        val attributes = CwtTypeConfigAttributesEvaluator().evaluate(resolveTypes().getValue("filter_neg"))
        Assert.assertEquals(setOf("gamma"), attributes.involvedTypeKeys)
        Assert.assertTrue(attributes.possibleTypeKeys.isEmpty())
    }

    @Test
    fun evaluate_collectsSubtypeTypeKeyFilters() {
        val attributes = CwtTypeConfigAttributesEvaluator().evaluate(resolveTypes().getValue("with_subtype"))
        Assert.assertTrue("parent" in attributes.involvedTypeKeys)
        Assert.assertTrue("subfilter" in attributes.involvedTypeKeys)
        Assert.assertTrue("parent" in attributes.possibleTypeKeys)
        Assert.assertFalse("subfilter" in attributes.possibleTypeKeys)
    }

    companion object {
        private val TYPE_CONFIG = """
            types = {
                ## type_key_filter = { alpha beta }
                type[filter_pos] = {
                    path = "common/pos"
                }
                ## type_key_filter != { gamma }
                type[filter_neg] = {
                    path = "common/neg"
                }
                type[skip_root] = {
                    path = "common/sr"
                    skip_root_key = { a b }
                }
                type[per_file] = {
                    path = "common/pf"
                    type_per_file = yes
                    skip_root_key = { a b c }
                }
                type[plain] = {
                    path = "common/plain"
                }
                ## type_key_filter = { parent }
                type[with_subtype] = {
                    path = "common/sub"
                    ## type_key_filter != { subfilter }
                    subtype[child] = {
                    }
                }
            }
        """.trimIndent()
    }
}
