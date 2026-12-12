package icu.windea.pls.config.manipulation

import com.intellij.psi.util.PsiTreeUtil
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.config.CwtPropertyConfig
import icu.windea.pls.config.config.CwtValueConfig
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.type.CwtExpressionType
import org.junit.Assert
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtConfigInlineService
 */
@RunWith(JUnit4::class)
class CwtConfigInlineServiceTest : BasePlatformTestCase() {
    private val configGroup: CwtConfigGroup by lazy { CwtConfigGroup.create(project, ParadoxGameType.Stellaris) }

    private fun resolveProperties(): Pair<CwtPropertyConfig, CwtPropertyConfig> {
        val file = myFixture.configureByText("test.cwt", "source = 1\ndonor = abc") as CwtFile
        val block = file.block!!
        val properties = PsiTreeUtil.getChildrenOfTypeAsList(block, CwtProperty::class.java)
        val source = CwtPropertyConfig.resolve(properties[0], file, configGroup)!!
        val donor = CwtPropertyConfig.resolve(properties[1], file, configGroup)!!
        return source to donor
    }

    // region inlineWithConfig modes

    @Test
    fun inlineWithConfig_keyToKeyUsesOtherKey() {
        val (source, donor) = resolveProperties()
        val inlined = CwtConfigInlineService.inlineWithConfig(source, donor, CwtConfigInlineMode.KEY_TO_KEY)!!
        Assert.assertEquals("donor", inlined.key)
    }

    @Test
    fun inlineWithConfig_keyToValueUsesOtherKeyAsValue() {
        val (source, donor) = resolveProperties()
        val inlined = CwtConfigInlineService.inlineWithConfig(source, donor, CwtConfigInlineMode.KEY_TO_VALUE)!!
        Assert.assertEquals("donor", inlined.value)
        Assert.assertEquals(CwtExpressionType.String, inlined.valueType)
        Assert.assertNull(inlined.configs)
    }

    @Test
    fun inlineWithConfig_valueToKeyUsesOtherValueAsKey() {
        val (source, donor) = resolveProperties()
        val inlined = CwtConfigInlineService.inlineWithConfig(source, donor.valueConfig!!, CwtConfigInlineMode.VALUE_TO_KEY)!!
        Assert.assertEquals("abc", inlined.key)
    }

    @Test
    fun inlineWithConfig_valueToValueUsesOtherValue() {
        val (source, donor) = resolveProperties()
        val inlined = CwtConfigInlineService.inlineWithConfig(source, donor.valueConfig!!, CwtConfigInlineMode.VALUE_TO_VALUE)!!
        Assert.assertEquals("abc", inlined.value)
    }

    @Test
    fun inlineWithConfig_keyToKeyRejectsNonPropertyConfig() {
        val (source, donor) = resolveProperties()
        Assert.assertNull(CwtConfigInlineService.inlineWithConfig(source, donor.valueConfig!!, CwtConfigInlineMode.KEY_TO_KEY))
    }

    @Test
    fun inlineWithConfig_keyToValueRejectsNonPropertyConfig() {
        val (source, donor) = resolveProperties()
        Assert.assertNull(CwtConfigInlineService.inlineWithConfig(source, donor.valueConfig!!, CwtConfigInlineMode.KEY_TO_VALUE))
    }

    // endregion

    // region inlineForConfig / inlineSingleAlias

    @Test
    fun inlineForConfig_propertyWithoutSingleAliasReturnsSame() {
        val (source, _) = resolveProperties()
        Assert.assertSame(source, CwtConfigInlineService.inlineForConfig(source))
    }

    @Test
    fun inlineForConfig_valueReturnsSame() {
        val (_, donor) = resolveProperties()
        val valueConfig: CwtValueConfig = donor.valueConfig!!
        Assert.assertSame(valueConfig, CwtConfigInlineService.inlineForConfig(valueConfig))
    }

    @Test
    fun inlineSingleAlias_withoutSingleAliasRightReturnsNull() {
        val (source, _) = resolveProperties()
        Assert.assertNull(CwtConfigInlineService.inlineSingleAlias(source))
    }

    // endregion

    // region inlineForContextConfig

    @Test
    fun inlineForContextConfig_buildsBlockValueWithConfigs() {
        val (source, _) = resolveProperties()
        val inlined = CwtConfigInlineService.inlineForContextConfig(null, listOf(source), configGroup)
        Assert.assertEquals(CwtExpressionType.Block, inlined.valueType)
        Assert.assertEquals(listOf(source), inlined.configs)
    }

    // endregion
}
