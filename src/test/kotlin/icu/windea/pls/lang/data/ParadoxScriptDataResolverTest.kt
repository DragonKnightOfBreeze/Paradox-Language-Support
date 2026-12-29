package icu.windea.pls.lang.data

import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptBlock
import icu.windea.pls.script.psi.ParadoxScriptProperty
import icu.windea.pls.script.psi.ParadoxScriptValue
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScriptDataResolver
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptDataResolverTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/inspections")
        markConfigDirectory("features/inspections/.config")
        initInjectedConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Dispatch & Edge Cases

    @Test
    fun resolve_dispatchesSupportedTypesAndReturnsNullForUnsupported() {
        markFileInfo(gameType, "common/test/01_dispatch.txt")
        myFixture.configureByText(
            "01_dispatch.txt",
            """
            <caret>root_prop = {
                num = 1
            }
            """.trimIndent(),
        )
        val fileData = ParadoxScriptDataResolver.DEFAULT.resolve(myFixture.file)
        Assert.assertNotNull(fileData)
        Assert.assertEquals(1, fileData!!.children!!.size)

        val prop = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptProperty>()!!
        val propData = ParadoxScriptDataResolver.DEFAULT.resolve(prop)
        Assert.assertNotNull(propData)
        Assert.assertEquals("root_prop", propData!!.keyElement?.name)
        Assert.assertEquals(1, propData.children!!.size)

        val block = prop.propertyValue as ParadoxScriptBlock
        val blockData = ParadoxScriptDataResolver.DEFAULT.resolve(block)
        Assert.assertNotNull(blockData)
        Assert.assertSame(block, blockData!!.valueElement)
        Assert.assertEquals(1, blockData.children!!.size)

        val leafValue = block.propertyList.single().propertyValue as ParadoxScriptValue
        val valueData = ParadoxScriptDataResolver.DEFAULT.resolve(leafValue)
        Assert.assertNotNull(valueData)
        Assert.assertNull(valueData!!.children)
        Assert.assertEquals("1", valueData.valueElement?.text)

        myFixture.configureByText("plain.cwt", "foo = bar")
        Assert.assertNull(ParadoxScriptDataResolver.DEFAULT.resolve(myFixture.file))
        Assert.assertNull(ParadoxScriptDataResolver.DEFAULT.resolveFile(myFixture.file))
    }

    @Test
    fun resolveFile_emptyCommentsAndEmptyBlock_returnsEmptyChildren() {
        markFileInfo(gameType, "common/test/01_empty.txt")
        myFixture.configureByText(
            "01_empty.txt",
            """
            # leading comment
            empty_block = {
                # inner comment
            }
            # trailing comment
            """.trimIndent(),
        )
        val fileData = ParadoxScriptDataResolver.DEFAULT.resolveFile(myFixture.file)
        Assert.assertNotNull(fileData)
        Assert.assertEquals(1, fileData!!.children!!.size)

        val blockData = fileData.getData("empty_block")
        Assert.assertNotNull(blockData)
        Assert.assertTrue(blockData!!.children!!.isEmpty())

        markFileInfo(gameType, "common/test/01_only_comments.txt")
        myFixture.configureByText("01_only_comments.txt", "# only comment\n")
        // 仅含注释的脚本文件不存在 ParadoxScriptRootBlock，按契约返回 null
        val commentOnlyData = ParadoxScriptDataResolver.DEFAULT.resolveFile(myFixture.file)
        Assert.assertNull(commentOnlyData)
    }

    @Test
    fun resolveProperty_missingValue_returnsNull() {
        markFileInfo(gameType, "common/test/01_incomplete.txt")
        myFixture.configureByText("01_incomplete.txt", "<caret>broken =")
        val prop = myFixture.findElementAtCaret()!!.parentOfType<ParadoxScriptProperty>()!!
        Assert.assertNull(ParadoxScriptDataResolver.DEFAULT.resolveProperty(prop))
    }

    // endregion

    // region Option Switches (forward / conditional / inline)

    @Test
    fun resolveBlock_forwardFlag_controlsTraversalOrder() {
        markFileInfo(gameType, "common/test/01_order.txt")
        myFixture.configureByText(
            "01_order.txt",
            """
            first = 1
            second = 2
            third = 3
            """.trimIndent(),
        )
        val forwardKeys = ParadoxScriptDataResolver(forward = true)
            .resolveFile(myFixture.file)!!.children!!.mapNotNull { it.keyElement?.name }
        val backwardKeys = ParadoxScriptDataResolver(forward = false)
            .resolveFile(myFixture.file)!!.children!!.mapNotNull { it.keyElement?.name }

        Assert.assertEquals(listOf("first", "second", "third"), forwardKeys)
        Assert.assertEquals(listOf("third", "second", "first"), backwardKeys)
    }

    @Test
    fun resolveBlock_conditionalFlag_controlsConditionalBlockExpansion() {
        markFileInfo(gameType, "common/test/01_cond.txt")
        myFixture.configureByText(
            "01_cond.txt",
            """
            always_present = 1
            [[COND]
                inside_cond = 2
            ]
            """.trimIndent(),
        )
        val withoutConditional = ParadoxScriptDataResolver(conditional = false)
            .resolveFile(myFixture.file)!!.children!!.mapNotNull { it.keyElement?.name }
        val withConditional = ParadoxScriptDataResolver(conditional = true)
            .resolveFile(myFixture.file)!!.children!!.mapNotNull { it.keyElement?.name }

        Assert.assertEquals(listOf("always_present"), withoutConditional)
        Assert.assertEquals(listOf("always_present", "inside_cond"), withConditional)
    }

    @Test
    fun resolveBlock_inlineFlag_controlsInlineScriptExpansion() {
        markFileInfo(gameType, "common/inline_scripts/data_inline.txt")
        myFixture.configureByText(
            "data_inline.txt",
            """
            from_inline = yes
            """.trimIndent(),
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        markFileInfo(gameType, "common/test/01_inline_host.txt")
        myFixture.configureByText(
            "01_inline_host.txt",
            """
            host = {
                before = 1
                inline_script = data_inline
                after = 2
            }
            """.trimIndent(),
        )
        val hostBlock = ParadoxScriptDataResolver.DEFAULT.resolveFile(myFixture.file)!!
        val withoutInline = hostBlock.getData("host")!!.children!!.mapNotNull { it.keyElement?.name }

        val hostBlockWithInline = ParadoxScriptDataResolver.INLINE.resolveFile(myFixture.file)!!
        val withInline = hostBlockWithInline.getData("host")!!.children!!.mapNotNull { it.keyElement?.name }

        Assert.assertEquals(listOf("before", "inline_script", "after"), withoutInline)
        Assert.assertEquals(listOf("before", "inline_script", "from_inline", "after"), withInline)
    }

    // endregion
}
