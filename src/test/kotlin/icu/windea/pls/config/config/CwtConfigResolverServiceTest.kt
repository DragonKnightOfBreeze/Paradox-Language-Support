package icu.windea.pls.config.config

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.model.ParadoxGameType
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtConfigResolverService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtConfigResolverServiceTest : BasePlatformTestCase() {
    override fun getTestDataPath() = "src/test/testData"

    private val filePath = "common/test/resolver_find_configs_by_path_expression.cwt"

    // region Properties

    @Test
    fun testFindConfigsByPathExpression_exactTopLevelProperty() {
        val (configGroup, file) = prepareConfigGroup()

        val result = CwtConfigResolverService.findConfigsByPathExpression(configGroup, "$filePath@match_a")
        assertNotNull(result)
        val p = result!!.single() as CwtPropertyConfig
        assertEquals("match_a", p.key)
        assertEquals("1", p.value)
        assertNull(p.parentConfig)
        assertSame(file, p.pointer.element!!.containingFile)
    }

    @Test
    fun testFindConfigsByPathExpression_wildcardTopLevelProperties() {
        val (configGroup, file) = prepareConfigGroup()

        val result = CwtConfigResolverService.findConfigsByPathExpression(configGroup, "$filePath@match_*")
        assertNotNull(result)
        val props = result!!.filterIsInstance<CwtPropertyConfig>()
        assertEquals(listOf("match_a", "match_b"), props.map { it.key }.sorted())
        props.forEach {
            assertNull(it.parentConfig)
            assertSame(file, it.pointer.element!!.containingFile)
        }
    }

    @Test
    fun testFindConfigsByPathExpression_nestedPropertyAndParentChain() {
        val (configGroup, file) = prepareConfigGroup()

        val result = CwtConfigResolverService.findConfigsByPathExpression(configGroup, "$filePath@container/child/grand")
        assertNotNull(result)
        val p = result!!.single() as CwtPropertyConfig
        assertEquals("grand", p.key)
        assertEquals("1", p.value)

        val parent = p.parentConfig
        assertTrue(parent is CwtPropertyConfig)
        assertEquals("child", (parent as CwtPropertyConfig).key)
        assertSame(file, p.pointer.element!!.containingFile)
    }

    // endregion

    // region Values

    @Test
    fun testFindConfigsByPathExpression_topLevelValues() {
        val (configGroup, file) = prepareConfigGroup()

        val result = CwtConfigResolverService.findConfigsByPathExpression(configGroup, "$filePath@-")
        assertNotNull(result)
        val values = result!!.filterIsInstance<CwtValueConfig>()
        assertEquals(listOf("top_value1", "top_value2"), values.map { it.value }.sorted())
        values.forEach {
            assertNull(it.parentConfig)
            assertSame(file, it.pointer.element!!.containingFile)
        }
    }

    @Test
    fun testFindConfigsByPathExpression_nestedPropertyValues() {
        val (configGroup, file) = prepareConfigGroup()

        val result = CwtConfigResolverService.findConfigsByPathExpression(configGroup, "$filePath@container/values_holder/-")
        assertNotNull(result)
        val values = result!!.filterIsInstance<CwtValueConfig>()
        assertEquals(listOf("inner_value1", "inner_value2"), values.map { it.value }.sorted())

        val first = values.first()
        val parent = first.parentConfig
        assertTrue(parent is CwtPropertyConfig)
        assertEquals("values_holder", (parent as CwtPropertyConfig).key)
        assertSame(file, first.pointer.element!!.containingFile)
    }

    // endregion

    // region Boundaries & Error Cases

    @Test
    fun testFindConfigsByPathExpression_ignoresKeyCase() {
        val (configGroup, _) = prepareConfigGroup()

        val result = CwtConfigResolverService.findConfigsByPathExpression(configGroup, "$filePath@mixedcase")
        assertNotNull(result)
        val p = result!!.single() as CwtPropertyConfig
        assertEquals("MixedCase", p.key)
        assertEquals("3", p.value)
    }

    @Test
    fun testFindConfigsByPathExpression_navigatesIntoValueBlock() {
        val (configGroup, file) = prepareConfigGroup()

        val result = CwtConfigResolverService.findConfigsByPathExpression(
            configGroup,
            "$filePath@container2/values_block/-/block_value/x",
        )
        assertNotNull(result)
        val p = result!!.single() as CwtPropertyConfig
        assertEquals("x", p.key)
        assertEquals("1", p.value)

        val p1 = p.parentConfig as CwtPropertyConfig
        assertEquals("block_value", p1.key)
        val p2 = p1.parentConfig as CwtValueConfig
        val p3 = p2.parentConfig as CwtPropertyConfig
        assertEquals("values_block", p3.key)
        assertSame(file, p.pointer.element!!.containingFile)
    }

    @Test
    fun testFindConfigsByPathExpression_unmatchedPropertyReturnsEmpty() {
        val (configGroup, _) = prepareConfigGroup()

        val result = CwtConfigResolverService.findConfigsByPathExpression(configGroup, "$filePath@container/not_exists")
        assertNotNull(result)
        assertTrue(result!!.isEmpty())
    }

    @Test
    fun testFindConfigsByPathExpression_emptyRulePathReturnsEmpty() {
        val (configGroup, _) = prepareConfigGroup()

        val result = CwtConfigResolverService.findConfigsByPathExpression(configGroup, "$filePath@")
        assertNotNull(result)
        assertTrue(result!!.isEmpty())
    }

    @Test
    fun testFindConfigsByPathExpression_invalidExpressionReturnsNull() {
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)

        assertNull(CwtConfigResolverService.findConfigsByPathExpression(configGroup, "invalid"))
    }

    @Test
    fun testFindConfigsByPathExpression_missingFilePathReturnsNull() {
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)

        assertNull(CwtConfigResolverService.findConfigsByPathExpression(configGroup, "common/test/not_exists.cwt@match_a"))
    }

    @Test
    fun testFindConfigsByPathExpression_filePathIsCaseSensitive() {
        val (configGroup, _) = prepareConfigGroup()

        assertNull(CwtConfigResolverService.findConfigsByPathExpression(configGroup, "${filePath.uppercase()}@match_a"))
    }

    // endregion

    private fun prepareConfigGroup(): Pair<CwtConfigGroup, CwtFile> {
        myFixture.configureByFile("features/config/resolver_find_configs_by_path_expression.test.cwt")
        val file = myFixture.file as CwtFile
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        configGroup.initializer.fileConfigs[filePath] = CwtFileConfig.resolve(file, configGroup, filePath)
        return configGroup to file
    }
}
