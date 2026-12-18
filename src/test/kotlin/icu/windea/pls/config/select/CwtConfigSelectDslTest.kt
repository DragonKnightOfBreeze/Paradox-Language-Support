package icu.windea.pls.config.select

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.util.containers.TreeTraversal
import icu.windea.pls.config.config.CwtFileConfig
import icu.windea.pls.config.config.members
import icu.windea.pls.config.config.properties
import icu.windea.pls.config.config.values
import icu.windea.pls.config.configGroup.CwtConfigGroup
import icu.windea.pls.core.select.list
import icu.windea.pls.core.select.one
import icu.windea.pls.cwt.psi.CwtFile
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtConfigSelectDsl
 * @see CwtConfigSelectScope
 * @see CwtConfigSelectScopeImpl
 * @see selectConfigScope
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtConfigSelectDslTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Path & Hierarchy Traversal

    @Test
    fun byPath_simple() {
        val fileConfig = resolveFileConfig("features/select/select_test_1.test.cwt")
        val k4 = selectConfigScope { fileConfig.queryBy("k1/k2/k3/k4").one() }
        Assert.assertNotNull(k4)
        val k4List = selectConfigScope { fileConfig.queryBy("k1/k2/k3/k4").list() }
        Assert.assertEquals(3, k4List.size)
    }

    @Test
    fun walkUp_propertyChain() {
        val fileConfig = resolveFileConfig("features/select/select_test_1.test.cwt")
        val k4 = selectConfigScope {
            fileConfig.queryBy("k1/k2/k3/k4").asProperty().one()
        }!!

        val keys = selectConfigScope {
            k4.walkUp().asProperty().map { it.key }.toList()
        }
        Assert.assertEquals(listOf("k4", "k3", "k2", "k1"), keys)
    }

    @Test
    fun walkDown_containsAllDescendants() {
        val fileConfig = resolveFileConfig("features/select/select_test_1.test.cwt")
        val k1 = selectConfigScope { fileConfig.queryBy("k1").asProperty().one() }!!

        val descendants = selectConfigScope { k1.walkDown().toList() }
        Assert.assertEquals(10, descendants.size)

        val k3Count = descendants.count { it is icu.windea.pls.config.config.CwtPropertyConfig && it.key == "k3" }
        val k4Count = descendants.count { it is icu.windea.pls.config.config.CwtPropertyConfig && it.key == "k4" }
        Assert.assertEquals(3, k3Count)
        Assert.assertEquals(3, k4Count)
    }

    // endregion

    // region Member & Key/Value Filters

    @Test
    fun members_properties_values_basic() {
        val fileConfig = resolveFileConfig("features/select/select_test_1.test.cwt")
        val k1 = selectConfigScope { fileConfig.queryBy("k1").asProperty().one() }!!

        val members = selectConfigScope { k1.members().list() }
        Assert.assertEquals(3, members.size)

        val values = selectConfigScope { k1.values().asValue().list() }
        Assert.assertEquals(2, values.size)
        Assert.assertEquals(listOf("v1", "v1"), values.map { it.value })

        val properties = selectConfigScope { k1.properties().list() }
        Assert.assertEquals(1, properties.size)
        Assert.assertEquals("k2", properties.single().key)
    }

    @Test
    fun asBlock_and_dashPathSegment() {
        val fileConfig = resolveFileConfig("features/select/select_blocks.test.cwt")
        val block = selectConfigScope { fileConfig.values().asBlock().one() }
        Assert.assertNotNull(block)

        val a = selectConfigScope { fileConfig.queryBy("-/a").asProperty().one() }
        Assert.assertNotNull(a)
        Assert.assertEquals("a", a!!.key)
    }

    @Test
    fun asBlock_emptyResult() {
        val fileConfig = resolveFileConfig("features/select/select_test_1.test.cwt")
        val block = selectConfigScope { fileConfig.values().asBlock().one() }
        Assert.assertNull(block)
    }

    @Test
    fun ofKey_ignoreCase_and_usePattern() {
        val fileConfig = resolveFileConfig("features/select/select_test_1.test.cwt")
        val k2 = selectConfigScope { fileConfig.queryBy("k1/k2").asProperty().one() }!!

        val k3IgnoreCase = selectConfigScope {
            k2.properties().ofKey("K3", ignoreCase = true, usePattern = false).list()
        }
        Assert.assertEquals(3, k3IgnoreCase.size)

        val k3CaseSensitive = selectConfigScope {
            k2.properties().ofKey("K3", ignoreCase = false, usePattern = false).list()
        }
        Assert.assertEquals(0, k3CaseSensitive.size)

        val k3ByPattern = selectConfigScope {
            k2.properties().ofKey("k*", ignoreCase = false, usePattern = true).list()
        }
        Assert.assertEquals(3, k3ByPattern.size)
    }

    @Test
    fun ofKeys_basic() {
        val fileConfig = resolveFileConfig("features/select/select_test_1.test.cwt")
        val k2 = selectConfigScope { fileConfig.queryBy("k1/k2").asProperty().one() }!!

        val k3List = selectConfigScope {
            k2.properties().ofKeys(listOf("k3", "not_exists"), ignoreCase = true, usePattern = false).list()
        }
        Assert.assertEquals(3, k3List.size)
    }

    // endregion

    // region queryBy Queries & Traversal

    @Test
    fun queryBy_usePattern_and_emptyPath() {
        val fileConfig = resolveFileConfig("features/select/select_test_1.test.cwt")

        val k4ListByPattern = selectConfigScope {
            fileConfig.queryBy("k1/*/k3/k4", ignoreCase = false, usePattern = true).asProperty().list()
        }
        Assert.assertEquals(3, k4ListByPattern.size)
        Assert.assertTrue(k4ListByPattern.all { it.key == "k4" })

        val k4ListByLiteral = selectConfigScope {
            fileConfig.queryBy("k1/*/k3/k4", ignoreCase = false, usePattern = false).list()
        }
        Assert.assertEquals(0, k4ListByLiteral.size)

        val empty = selectConfigScope { fileConfig.queryBy("").list() }
        Assert.assertTrue(empty.isEmpty())
    }

    @Test
    fun queryBy_basic() {
        val fileConfig = resolveFileConfig("features/select/select_test_1.test.cwt")
        val list = selectConfigScope {
            fileConfig.queryBy(listOf("k1/k2/k3/k4", "k1/k2/k3")).asProperty().list()
        }
        val k4Count = list.count { it.key == "k4" }
        val k3Count = list.count { it.key == "k3" }
        Assert.assertEquals(3, k4Count)
        Assert.assertEquals(3, k3Count)
    }

    @Test
    fun queryBy_duplicateKeyOrderIsStable() {
        val fileConfig = resolveFileConfig("features/select/select_test_1.test.cwt")
        val k4List = selectConfigScope { fileConfig.queryBy("k1/k2/k3/k4").asProperty().list() }
        Assert.assertEquals(3, k4List.size)

        val k3Paths = selectConfigScope {
            k4List.mapNotNull { it.parentConfig.asProperty()?.key }
        }
        Assert.assertEquals(listOf("k3", "k3", "k3"), k3Paths)
    }

    @Test
    fun queryBy_usePattern_notMatchedShouldBeEmpty() {
        val fileConfig = resolveFileConfig("features/select/select_test_1.test.cwt")
        val result = selectConfigScope {
            fileConfig.queryBy("k1/*/kx/k4", ignoreCase = false, usePattern = true).list()
        }
        Assert.assertTrue(result.isEmpty())
    }

    @Test
    fun queryBy_shouldIgnoreEmptyOrInvalidPath() {
        val fileConfig = resolveFileConfig("features/select/select_test_1.test.cwt")
        val list = selectConfigScope {
            fileConfig.queryBy(listOf("", "not_exists", "k1/k2/k3/k4"), ignoreCase = false, usePattern = false)
                .asProperty()
                .list()
        }
        Assert.assertEquals(3, list.size)
        Assert.assertTrue(list.all { it.key == "k4" })
    }

    @Test
    fun sequenceOfContainers_queryBy_and_queryBy() {
        val fileConfig = resolveFileConfig("features/select/select_test_1.test.cwt")
        val k1 = selectConfigScope { fileConfig.queryBy("k1").asProperty().one() }!!
        val k2 = selectConfigScope { fileConfig.queryBy("k1/k2").asProperty().one() }!!

        val k4FromContainers = selectConfigScope {
            sequenceOf(k1, k2).queryBy("k3/k4").asProperty().list()
        }
        Assert.assertEquals(3, k4FromContainers.size)

        val listFromContainers = selectConfigScope {
            sequenceOf(k1, k2).queryBy(listOf("k3", "k3/k4")).asProperty().list()
        }
        Assert.assertEquals(6, listFromContainers.size)
    }

    @Test
    fun walkDown_withTraversalParameter() {
        val fileConfig = resolveFileConfig("features/select/select_test_1.test.cwt")
        val k1 = selectConfigScope { fileConfig.queryBy("k1").asProperty().one() }!!

        val preOrder = selectConfigScope { k1.walkDown(TreeTraversal.PRE_ORDER_DFS).toList() }
        val postOrder = selectConfigScope { k1.walkDown(TreeTraversal.POST_ORDER_DFS).toList() }
        Assert.assertEquals(preOrder.size, postOrder.size)
        Assert.assertNotEquals(preOrder.map { it.toString() }, postOrder.map { it.toString() })
    }

    @Test
    fun ofValue_and_ofValues_valueNormalization() {
        val fileConfig = resolveFileConfig("features/select/select_values.test.cwt")

        val stringProp = selectConfigScope { fileConfig.properties().ofKey("string_value").one() }!!
        val blockProp = selectConfigScope { fileConfig.properties().ofKey("block_value").one() }!!
        val numberProp = selectConfigScope { fileConfig.properties().ofKey("number_value").one() }!!
        val booleanProp = selectConfigScope { fileConfig.properties().ofKey("boolean_value").one() }!!

        Assert.assertEquals("Text", stringProp.value)
        Assert.assertEquals("{...}", blockProp.value)
        Assert.assertEquals("1.0", numberProp.value)
        Assert.assertEquals("yes", booleanProp.value)

        val vText = selectConfigScope { fileConfig.properties().ofValue("text", ignoreCase = true).one() }
        Assert.assertNotNull(vText)
        val vTextSensitive = selectConfigScope { fileConfig.properties().ofValue("text", ignoreCase = false).one() }
        Assert.assertNull(vTextSensitive)

        val list1 = selectConfigScope { fileConfig.properties().ofValues(listOf("Text", "1.0", "yes"), ignoreCase = true).list() }
        Assert.assertEquals(3, list1.size) // include properties with literal values

        val list2 = selectConfigScope { fileConfig.properties().ofValues(listOf("Text", "1.0", "yes", "{...}"), ignoreCase = true).list() }
        Assert.assertEquals(3, list2.size) // exclude properties with block-like values
    }

    // endregion

    // region Helpers

    private fun resolveFileConfig(path: String): CwtFileConfig {
        myFixture.configureByFile(path)
        val file = myFixture.file as CwtFile
        val configGroup = CwtConfigGroup.create(project, ParadoxGameType.Stellaris)
        val fileConfig = CwtFileConfig.resolve(file, configGroup, file.name)
        return fileConfig
    }

    // endregion
}
