package icu.windea.pls.config.config

import com.intellij.openapi.util.Key
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.configExpression.CwtDataExpressionRole
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.core.children
import icu.windea.pls.core.createPointer
import icu.windea.pls.core.select.oneBy
import icu.windea.pls.core.util.createKey
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.cwt.psi.CwtProperty
import icu.windea.pls.cwt.psi.CwtValue
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.model.type.CwtExpressionType
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtValueConfig
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtValueConfigTest : BasePlatformTestCase() {
    override fun getTestDataPath() = "src/test/testData"

    private val extraKey: Key<String> = createKey("test.extra.value")

    // region Resolve

    @Test
    fun testTopLevelValues_and_Options() {
        val (file, group) = prepare()
        val root = file.block!!

        val yes = root.children().oneBy<CwtValue> { it.value == "yes" }!!
        val yesC = CwtValueConfig.resolve(yes, file, group)
        assertEquals("yes", yesC.value)
        assertEquals(CwtExpressionType.Boolean, yesC.valueType)
        assertTrue(yesC.optionMetadata.tag)

        assertEquals(CwtExpressionType.Int, CwtValueConfig.resolve(root.children().oneBy<CwtValue> { it.value == "42" }!!, file, group).valueType)
        assertEquals(CwtExpressionType.Float, CwtValueConfig.resolve(root.children().oneBy<CwtValue> { it.value == "3.14" }!!, file, group).valueType)
        assertEquals(CwtExpressionType.String, CwtValueConfig.resolve(root.children().oneBy<CwtValue> { it.value == "sv" }!!, file, group).valueType)
        assertEquals(CwtExpressionType.String, CwtValueConfig.resolve(root.children().oneBy<CwtValue> { it.value == "ident" }!!, file, group).valueType)
    }

    @Test
    fun testDirectValue_nestedMembers() {
        val (file, group) = prepare()
        val block = file.block!!.children().oneBy<CwtValue> { it.value == "{...}" }!!
        val c = CwtValueConfig.resolve(block, file, group)

        assertEquals(CwtExpressionType.Block, c.valueType)
        assertEquals(2, c.configs!!.size)
    }

    @Test
    fun testBoundaries_numberAndStringFormats() {
        val (file, group) = prepareBoundaries()
        val root = file.block!!

        assertEquals(CwtExpressionType.Int, resolveValue(root, "-7", file, group).valueType)
        assertEquals(CwtExpressionType.Float, resolveValue(root, "-.25", file, group).valueType)
        assertEquals(CwtExpressionType.Float, resolveValue(root, ".5", file, group).valueType)
        assertEquals(CwtExpressionType.Int, resolveValue(root, "007", file, group).valueType)
        assertEquals(CwtExpressionType.String, resolveValue(root, " spaced ", file, group).valueType)
    }

    @Test
    fun testBoundaries_emptyBlockValue() {
        val (file, group) = prepareBoundaries()
        val c = resolveValue(file.block!!, "{...}", file, group)

        assertEquals(CwtExpressionType.Block, c.valueType)
        assertNotNull(c.configs)
        assertTrue(c.configs!!.isEmpty())
    }

    // endregion

    // region Create, Copy, and Delegated Wrappers

    @Test
    fun testResolver_create_normalizesNullBlockConfigsToEmptyList() {
        val baseCfg = resolveBlockCase().apply { putUserData(extraKey, "vv1") }

        val created = CwtValueConfig.create(
            baseCfg.pointer,
            baseCfg.configGroup,
            baseCfg.valueExpression,
            baseCfg.valueType,
            null,
        )

        assertEquals(baseCfg.value, created.value)
        assertEquals(CwtExpressionType.Block, created.valueType)
        assertNotNull(created.configs)
        assertTrue(created.configs!!.isEmpty())
        assertNull(created.getUserData(extraKey))
    }

    @Test
    fun testResolver_copy_doesNotCopyArbitraryUserData() {
        val baseCfg = resolveBlockCase().apply { putUserData(extraKey, "vv1") }

        val copied = CwtValueConfig.copy(
            baseCfg,
            valueExpression = baseCfg.valueExpression,
            valueType = baseCfg.valueType,
            configs = baseCfg.configs,
            propertyConfig = baseCfg.propertyConfig,
        )

        assertEquals(baseCfg.value, copied.value)
        assertEquals(baseCfg.valueType, copied.valueType)
        assertEquals(baseCfg.configs?.size, copied.configs?.size)
        assertNull(copied.getUserData(extraKey))
    }

    @Test
    fun testResolver_delegated_inheritsDelegateUserDataAndIsolatesWrapperWrites() {
        val baseCfg = resolveBlockCase().apply { putUserData(extraKey, "vv1") }

        val delegated = baseCfg.delegated(configs = emptyList())

        assertNull(delegated.parentConfig)
        assertTrue(delegated.configs!!.isEmpty())
        assertEquals("vv1", delegated.getUserData(extraKey))

        val extraKey2: Key<String> = createKey("test.extra.value.2")
        delegated.putUserData(extraKey2, "vv2")
        assertEquals("vv2", delegated.getUserData(extraKey2))
        assertNull(baseCfg.getUserData(extraKey2))
    }

    @Test
    fun testResolver_delegatedWith_blockOverridesValueWithValueExpression() {
        val baseCfg = resolveBlockCase()

        val delegated = baseCfg.delegatedWith(value = "over")

        assertEquals("over", delegated.value)
        assertEquals(CwtDataExpressionRole.Value, delegated.valueExpression.role)
    }

    @Test
    fun testResolver_resolveFromPropertyConfig_valueWrapper_userDataIsolation() {
        myFixture.configureByFile("features/config/property_config_cases.test.cwt")
        val file = myFixture.file as CwtFile
        val group = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        val prop = file.block!!.children().oneBy<CwtProperty> { it.name == "block_prop" }!!
        val pCfg = CwtPropertyConfig.resolve(prop, file, group)!!
        pCfg.putUserData(extraKey, "pv1")

        val vPtr = prop.propertyValue!!.createPointer(file)
        val vCfg = CwtValueConfig.resolveFromPropertyConfig(vPtr, pCfg)

        assertSame(pCfg, vCfg.propertyConfig)
        assertEquals(pCfg.value, vCfg.value)
        assertEquals(pCfg.valueType, vCfg.valueType)
        assertEquals(pCfg.configs?.size, vCfg.configs?.size)
        assertEquals(CwtDataExpressionRole.Value, vCfg.valueExpression.role)
        assertNull(vCfg.getUserData(extraKey))
        vCfg.putUserData(extraKey, "vw1")
        assertEquals("vw1", vCfg.getUserData(extraKey))
        assertEquals("pv1", pCfg.getUserData(extraKey))
    }

    @Test
    fun testResolver_delegatedWith_nonBlock_expressions_forValue() {
        val (file, group) = prepare()
        val v = file.block!!.children().oneBy<CwtValue> { it.value == "42" }!!
        val c = CwtValueConfig.resolve(v, file, group)
        assertEquals(CwtExpressionType.Int, c.valueType)

        val d = c.delegatedWith(value = "100")

        assertNull(d.parentConfig)
        assertEquals("100", d.value)
        assertEquals(CwtDataExpressionRole.Value, d.valueExpression.role)
    }

    // endregion

    private fun prepare(): Pair<CwtFile, CwtConfigGroup> {
        myFixture.configureByFile("features/config/value_config_cases.test.cwt")
        return myFixture.file as CwtFile to CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
    }

    private fun prepareBoundaries(): Pair<CwtFile, CwtConfigGroup> {
        myFixture.configureByFile("features/config/value_config_boundaries.test.cwt")
        return myFixture.file as CwtFile to CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
    }

    private fun resolveValue(root: com.intellij.psi.PsiElement, valueText: String, file: CwtFile, group: CwtConfigGroup): CwtValueConfig {
        val valueElement = root.children().oneBy<CwtValue> { it.value == valueText }!!
        return CwtValueConfig.resolve(valueElement, file, group)
    }

    private fun resolveBlockCase(): CwtValueConfig {
        val (file, group) = prepare()
        return resolveValue(file.block!!, "{...}", file, group)
    }
}
