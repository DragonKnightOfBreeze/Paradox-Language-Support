package icu.windea.pls.lang.data

import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.data.ParadoxDefinitionDataBase
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.awt.Color

/**
 * 覆盖 `ParadoxScriptDataImpl` 路径查询与 `ParadoxScriptDataExtensions.kt` 反射委托与缓存契约。
 *
 * @see ParadoxScriptDataImpl
 * @see ParadoxScriptDataValueProvider
 */
@RunWith(JUnit4::class)
class ParadoxScriptDataExtensionsTest : BasePlatformTestCase(), ChronicleTestScope {
    @Before
    fun doSetUp() {
        markIntegrationTest()
    }

    @After
    fun doTearDown() {
        NestedData.resetCounter()
        clearIntegrationTest()
    }

    // region Test Fixtures

    class NestedData(data: ParadoxScriptData) : ParadoxDefinitionDataBase(data) {
        val label: String? by data.get("label")
        val count: Int by data.get("count", -1)

        init {
            constructionCount++
        }

        companion object {
            var constructionCount = 0

            fun resetCounter() {
                constructionCount = 0
            }
        }
    }

    // endregion

    // region Path Lookup (getData / getAllData) Tests

    @Test
    fun getData_nestedPathCaseInsensitiveLeadingSlashAndEmptyPath() {
        myFixture.configureByText(
            "nested.txt",
            """
            Root = {
                Child = {
                    Value = 42
                }
                items = { first second third }
            }
            """.trimIndent(),
        )
        val root = ParadoxScriptDataResolver.DEFAULT.resolveFile(myFixture.file)!!

        Assert.assertSame(root, root.getData(""))
        Assert.assertSame(root, root.getData("/"))
        Assert.assertEquals("42", root.getData("/root/child/value")?.valueElement?.text)
        Assert.assertEquals("42", root.getData("ROOT/CHILD/VALUE")?.valueElement?.text)
        Assert.assertEquals("first", root.getData("root/items/-")?.valueElement?.text)
        Assert.assertNull(root.getData("root/missing/value"))
        Assert.assertNull(root.getData("root/child/value/deeper"))
    }

    @Test
    fun getAllData_duplicateKeysAndUnnamedValues_returnsAllMatchesInOrder() {
        myFixture.configureByText(
            "dups.txt",
            """
            group = {
                tag = alpha
                tag = beta
                values = { 1 2 3 }
            }
            group = {
                tag = gamma
            }
            """.trimIndent(),
        )
        val root = ParadoxScriptDataResolver.DEFAULT.resolveFile(myFixture.file)!!

        Assert.assertEquals(listOf(root), root.getAllData(""))
        Assert.assertEquals(
            listOf("alpha", "beta", "gamma"),
            root.getAllData("group/tag").mapNotNull { it.valueElement?.text },
        )
        Assert.assertEquals(
            listOf("1", "2", "3"),
            root.getAllData("group/values/-").mapNotNull { it.valueElement?.text },
        )
        Assert.assertTrue(root.getAllData("group/absent").isEmpty())
    }

    // endregion

    // region Primitive, Color & Collection Binding Tests

    @Test
    fun delegates_primitivesAndColorAndCollections_bindExpectedTypes() {
        myFixture.configureByText(
            "values.txt",
            """
            flag = yes
            count = 7
            ratio = 1.5
            name = "hello"
            tint = rgb { 255 128 0 }
            nums = { 1 2 3 }
            tags = { a b a }
            entry = x
            entry = y
            """.trimIndent(),
        )
        val root = ParadoxScriptDataResolver.DEFAULT.resolveFile(myFixture.file)!!

        val flag: Boolean? by root.get("flag")
        val count: Int? by root.get("count")
        val ratio: Float? by root.get("ratio")
        val name: String? by root.get("name")
        val anyVal: Any? by root.get("count")
        val tint: Color? by root.get("tint")
        val nums: List<Int>? by root.get("nums")
        val tags: Set<String>? by root.get("tags")
        val entries: List<String> by root.getAll("entry")

        Assert.assertEquals(true, flag)
        Assert.assertEquals(7, count)
        Assert.assertEquals(1.5f, ratio)
        Assert.assertEquals("hello", name)
        Assert.assertEquals("7", anyVal)
        Assert.assertEquals(Color(255, 128, 0), tint)
        Assert.assertEquals(listOf(1, 2, 3), nums)
        Assert.assertEquals(setOf("a", "b"), tags)
        Assert.assertEquals(listOf("x", "y"), entries)
    }

    @Test
    fun delegates_missingFieldsAndTypeMismatch_fallbackGracefully() {
        myFixture.configureByText(
            "mismatch.txt",
            """
            text_val = "not_a_number"
            bad_color = 123
            """.trimIndent(),
        )
        val root = ParadoxScriptDataResolver.DEFAULT.resolveFile(myFixture.file)!!

        val missingNullable: String? by root.get("missing")
        val missingDefault: Int by root.get("missing", 99)
        val mismatchedInt: Int? by root.get("text_val")
        val mismatchedWithDefault: Int by root.get("text_val", 5)
        val mismatchedColor: Color? by root.get("bad_color")
        val missingAll: List<String> by root.getAll("missing")
        val unsupportedType: Map<String, String>? by root.get("text_val")

        Assert.assertNull(missingNullable)
        Assert.assertEquals(99, missingDefault)
        Assert.assertNull(mismatchedInt)
        Assert.assertEquals(5, mismatchedWithDefault)
        Assert.assertNull(mismatchedColor)
        Assert.assertTrue(missingAll.isEmpty())
        Assert.assertNull(unsupportedType)

        // 直接调用 getValue 扩展函数
        val textData = root.getData("text_val")!!
        Assert.assertNull(textData.getValue<Int>())
        Assert.assertEquals(11, textData.getValue(11))
        Assert.assertEquals("not_a_number", textData.getValue<String>())
    }

    // endregion

    // region Nested ParadoxDefinitionData & Cache Tests

    @Test
    fun delegates_nestedDefinitionData_bindsAndCachesByType() {
        NestedData.resetCounter()
        myFixture.configureByText(
            "nested_data.txt",
            """
            nested = {
                label = "core"
                count = 3
            }
            """.trimIndent(),
        )
        val root = ParadoxScriptDataResolver.DEFAULT.resolveFile(myFixture.file)!!

        val first: NestedData? by root.get("nested")
        val second: NestedData? by root.get("nested")

        Assert.assertNotNull(first)
        Assert.assertSame(first, second)
        val nestedVal = requireNotNull(first)
        Assert.assertEquals("core", nestedVal.label)
        Assert.assertEquals(3, nestedVal.count)
        Assert.assertEquals(1, NestedData.constructionCount)
    }

    @Test
    fun delegates_nestedDefinitionDataWithMissingFields_usesDefaults() {
        NestedData.resetCounter()
        myFixture.configureByText(
            "nested_missing.txt",
            """
            nested = {}
            """.trimIndent(),
        )
        val root = ParadoxScriptDataResolver.DEFAULT.resolveFile(myFixture.file)!!
        val nested: NestedData? by root.get("nested")

        val nestedVal = requireNotNull(nested)
        Assert.assertNull(nestedVal.label)
        Assert.assertEquals(-1, nestedVal.count)
        Assert.assertEquals(1, NestedData.constructionCount)
    }

    // endregion
}
