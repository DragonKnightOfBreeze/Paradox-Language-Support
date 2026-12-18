package icu.windea.pls.config.config

import com.intellij.openapi.util.Key
import com.intellij.psi.PsiElement
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.configExpression.CwtDataExpression
import icu.windea.pls.config.configExpression.CwtDataExpressionRole
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.core.children
import icu.windea.pls.core.select.oneBy
import icu.windea.pls.core.util.createKey
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.type.CwtExpressionType
import icu.windea.pls.model.type.CwtSeparatorType
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtPropertyConfig
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtPropertyConfigTest : BasePlatformTestCase() {
    override fun getTestDataPath() = "src/test/testData"

    private val extraKey: Key<String> = createKey("test.extra.property")

    // region Resolve

    @Test
    fun testKeyValueTypes_and_Separators() {
        val (file, group) = prepare()
        val root = file.block!!

        val cQuoted = resolveProperty(root, "quoted key", file, group)
        assertEquals("quoted key", cQuoted.key)
        assertEquals("1", cQuoted.value)
        assertEquals(CwtExpressionType.Int, cQuoted.valueType)
        assertEquals(CwtSeparatorType.Equal, cQuoted.separatorType)

        val cNe1 = resolveProperty(root, "not_equal1", file, group)
        assertEquals(CwtSeparatorType.NotEqual, cNe1.separatorType)
        assertEquals("2", cNe1.value)

        val cNe2 = resolveProperty(root, "not_equal2", file, group)
        assertEquals(CwtSeparatorType.NotEqual, cNe2.separatorType)
        assertEquals("3", cNe2.value)

        val cStr = resolveProperty(root, "str_prop", file, group)
        assertEquals("s v", cStr.value)
        assertEquals(CwtExpressionType.String, cStr.valueType)
    }

    @Test
    fun testBlockProperty_and_ValueConfig() {
        val c = resolveBlockCase()
        assertEquals(CwtExpressionType.Block, c.valueType)
        assertEquals(2, c.configs!!.size)

        val v = c.valueConfig!!
        assertSame(c, v.propertyConfig)
        assertEquals(CwtExpressionType.Block, v.valueType)
        assertEquals(c.configs!!.size, v.configs!!.size)
    }

    @Test
    fun testOptionMetadata_onProperty() {
        val (file, group) = prepare()
        val c = resolveProperty(file.block!!, "opt_prop", file, group)

        assertTrue(c.optionMetadata.required)
        assertEquals("info", c.optionMetadata.severity)
    }

    @Test
    fun testBoundaries_emptyBlockProperty() {
        val (file, group) = prepareBoundaries()
        val c = resolveProperty(file.block!!, "empty_block_prop", file, group)

        assertEquals(CwtExpressionType.Block, c.valueType)
        assertTrue(c.configs!!.isEmpty())
        val v = c.valueConfig!!
        assertNotNull(v.configs)
        assertTrue(v.configs!!.isEmpty())
    }

    @Test
    fun testBoundaries_numberFormats() {
        val (file, group) = prepareBoundaries()
        val root = file.block!!

        val floatNoZero = resolveProperty(root, "prop_float_no_leading_zero", file, group)
        assertEquals(CwtExpressionType.Float, floatNoZero.valueType)
        assertEquals(".5", floatNoZero.value)

        val intZero = resolveProperty(root, "prop_int_leading_zero", file, group)
        assertEquals(CwtExpressionType.Int, intZero.valueType)
        assertEquals("007", intZero.value)

        val intNeg = resolveProperty(root, "prop_int_negative", file, group)
        assertEquals(CwtExpressionType.Int, intNeg.valueType)
        assertEquals("-3", intNeg.value)

        val floatNeg = resolveProperty(root, "prop_float_negative", file, group)
        assertEquals(CwtExpressionType.Float, floatNeg.valueType)
        assertEquals("-0.75", floatNeg.value)
    }

    // endregion

    // region Create, Copy, and Delegated Wrappers

    @Test
    fun testResolver_create_normalizesNullBlockConfigsToEmptyList() {
        val baseCfg = resolveBlockCase().apply { putUserData(extraKey, "v1") }

        val created = CwtPropertyConfig.create(
            baseCfg.pointer,
            baseCfg.configGroup,
            baseCfg.keyExpression,
            baseCfg.valueExpression,
            baseCfg.valueType,
            baseCfg.separatorType,
            null,
        )

        assertEquals(baseCfg.key, created.key)
        assertEquals(baseCfg.value, created.value)
        assertEquals(CwtExpressionType.Block, created.valueType)
        assertNotNull(created.configs)
        assertTrue(created.configs!!.isEmpty())
        assertNull(created.getUserData(extraKey))
    }

    @Test
    fun testResolver_copy_doesNotCopyArbitraryUserData() {
        val baseCfg = resolveBlockCase().apply { putUserData(extraKey, "v1") }

        val copied = CwtPropertyConfig.copy(
            baseCfg,
            keyExpression = CwtDataExpression.resolve(baseCfg.key + "_c", CwtDataExpressionRole.Key),
            valueExpression = baseCfg.valueExpression,
            valueType = baseCfg.valueType,
            separatorType = CwtSeparatorType.Equal,
            configs = baseCfg.configs,
        )

        assertEquals(baseCfg.key + "_c", copied.key)
        assertEquals(baseCfg.value, copied.value)
        assertEquals(baseCfg.valueType, copied.valueType)
        assertEquals(CwtSeparatorType.Equal, copied.separatorType)
        assertEquals(baseCfg.configs?.size, copied.configs?.size)
        assertNull(copied.getUserData(extraKey))
    }

    @Test
    fun testResolver_delegated_inheritsDelegateUserDataAndIsolatesWrapperWrites() {
        val baseCfg = resolveBlockCase().apply { putUserData(extraKey, "v1") }

        val delegated = baseCfg.delegated(configs = emptyList())

        assertNull(delegated.parentConfig)
        assertTrue(delegated.configs!!.isEmpty())
        assertEquals("v1", delegated.getUserData(extraKey))

        val extraKey2: Key<String> = createKey("test.extra.property.2")
        delegated.putUserData(extraKey2, "v2")
        assertEquals("v2", delegated.getUserData(extraKey2))
        assertNull(baseCfg.getUserData(extraKey2))
    }

    @Test
    fun testResolver_delegatedWith_blockOverridesKeyAndValue() {
        val baseCfg = resolveBlockCase()

        val delegated = baseCfg.delegatedWith(key = baseCfg.key + "_d", value = "42")

        assertEquals(baseCfg.key + "_d", delegated.key)
        assertEquals("42", delegated.value)
        assertEquals(CwtDataExpressionRole.Key, delegated.keyExpression.role)
        assertEquals(CwtDataExpressionRole.Value, delegated.valueExpression.role)
    }

    @Test
    fun testResolver_delegatedWith_nonBlock_expressions_and_parent() {
        val (file, group) = prepare()
        val c = resolveProperty(file.block!!, "str_prop", file, group)
        assertEquals(CwtExpressionType.String, c.valueType)

        val d = c.delegatedWith(key = c.key + "_d", value = "x")

        assertNull(d.parentConfig)
        assertEquals(CwtDataExpressionRole.Key, d.keyExpression.role)
        assertEquals(CwtDataExpressionRole.Value, d.valueExpression.role)
    }

    // endregion

    private fun prepare(): Pair<CwtFile, CwtConfigGroup> {
        myFixture.configureByFile("features/config/property_config_cases.test.cwt")
        return myFixture.file as CwtFile to CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
    }

    private fun prepareBoundaries(): Pair<CwtFile, CwtConfigGroup> {
        myFixture.configureByFile("features/config/property_config_boundaries.test.cwt")
        return myFixture.file as CwtFile to CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
    }

    private fun resolveProperty(root: PsiElement, name: String, file: CwtFile, group: CwtConfigGroup): CwtPropertyConfig {
        val prop = root.children().oneBy<CwtProperty> { it.name == name }!!
        return CwtPropertyConfig.resolve(prop, file, group)!!
    }

    private fun resolveBlockCase(): CwtPropertyConfig {
        val (file, group) = prepare()
        return resolveProperty(file.block!!, "block_prop", file, group)
    }
}
