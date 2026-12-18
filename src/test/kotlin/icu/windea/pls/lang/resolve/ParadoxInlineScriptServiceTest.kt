package icu.windea.pls.lang.resolve

import com.intellij.lang.LighterAST
import com.intellij.lang.TreeBackedLighterAST
import com.intellij.psi.impl.source.tree.LightTreeUtil
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.util.ParadoxConfigManager
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.script.psi.ParadoxScriptElementTypes
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariableReference
import icu.windea.pls.script.psi.ParadoxScriptString
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxInlineScriptService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxInlineScriptServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    private val gameType = ParadoxGameType.Stellaris

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/resolve_service")
        markConfigDirectory("features/resolve_service/.config")
        initInjectedConfigGroups(project, gameType)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    // region PSI & LighterAST Extraction

    @Test
    fun getExpressionElement_and_getUsageElement_handleDirectBlockAndNonInlineProperties() {
        val file = myFixture.configureByText(
            "inline_extract.txt",
            """
            @path_var = "common/test_path"
            inline_script = "sub/direct"
            inline_script = {
                script = "sub/block_form"
                P1 = 1
            }
            inline_script = @path_var
            other_prop = "not_inline"
            """.trimIndent(),
        ) as ParadoxScriptFile
        val props = file.block!!.propertyList
        val directUsage = props[0]
        val blockUsage = props[1]
        val varUsage = props[2]
        val otherProp = props[3]

        val directExpr = ParadoxInlineScriptService.getExpressionElement(directUsage)
        assertTrue(directExpr is ParadoxScriptString)
        assertSame(directUsage, ParadoxInlineScriptService.getUsageElement(directExpr!!))

        val blockExpr = ParadoxInlineScriptService.getExpressionElement(blockUsage)
        assertTrue(blockExpr is ParadoxScriptString)
        assertSame(blockUsage, ParadoxInlineScriptService.getUsageElement(blockExpr!!))

        val varExpr = ParadoxInlineScriptService.getExpressionElement(varUsage)
        assertTrue(varExpr is ParadoxScriptScriptedVariableReference)
        assertSame(varUsage, ParadoxInlineScriptService.getUsageElement(varExpr!!))

        assertNull(ParadoxInlineScriptService.getExpressionElement(otherProp))
        assertNull(ParadoxInlineScriptService.getUsageElement(otherProp.propertyValue!!))
        assertNull(ParadoxInlineScriptService.getUsageElement(otherProp))
    }

    @Test
    fun getInlineScriptExpressionFromUsageElement_supportsPsiResolveAndLighterAst() {
        val text = """
            @path_var = "sub/resolved_var"
            inline_script = "sub/direct"
            inline_script = {
                script = "sub/block_form"
                ARG_A = 10
                ARG_B = "quoted"
            }
            inline_script = @path_var
        """.trimIndent()
        val file = myFixture.configureByText("inline_expr.txt", text) as ParadoxScriptFile
        file.virtualFile.injectFileInfo(gameType, "common/any_items/00_expr.txt")
        IndexingTestUtil.waitUntilIndexesAreReady(project)
        val props = file.block!!.propertyList

        // PSI extraction
        assertEquals("sub/direct", ParadoxInlineScriptService.getInlineScriptExpressionFromUsageElement(props[0]))
        assertEquals("sub/block_form", ParadoxInlineScriptService.getInlineScriptExpressionFromUsageElement(props[1]))
        assertNull(ParadoxInlineScriptService.getInlineScriptExpressionFromUsageElement(props[2], resolve = false))
        assertEquals("sub/resolved_var", ParadoxInlineScriptService.getInlineScriptExpressionFromUsageElement(props[2], resolve = true))

        // Argument map excludes "script"
        val args = ParadoxInlineScriptService.getInlineScriptArgumentMapFromUsageElement(props[1])
        assertEquals(mapOf("ARG_A" to "10", "ARG_B" to "\"quoted\""), args)
        assertEquals(emptyMap<String, String>(), ParadoxInlineScriptService.getInlineScriptArgumentMapFromUsageElement(props[0]))

        // LighterAST extraction
        val tree: LighterAST = TreeBackedLighterAST(file.node)
        val rootBlock = LightTreeUtil.firstChildOfType(tree, tree.root, ParadoxScriptElementTypes.ROOT_BLOCK)!!
        val propNodes = LightTreeUtil.getChildrenOfType(tree, rootBlock, ParadoxScriptElementTypes.PROPERTY)
        assertEquals("sub/direct", ParadoxInlineScriptService.getInlineScriptExpressionFromUsageElement(tree, propNodes[0]))
        assertEquals("sub/block_form", ParadoxInlineScriptService.getInlineScriptExpressionFromUsageElement(tree, propNodes[1]))
        assertNull(ParadoxInlineScriptService.getInlineScriptExpressionFromUsageElement(tree, propNodes[2]))
    }

    // endregion

    // region Config & Usage Inference

    @Test
    fun getInferredContextConfigsFromConfig_resolvesExtendedInlineScriptConfigs() {
        markFileInfo(gameType, "common/inline_scripts/ext/known_inline.txt")
        val file = myFixture.configureByText("known_inline.txt", "from_ext = 1") as ParadoxScriptFile
        val context = ParadoxConfigManager.getConfigContext(file)!!

        val configs = ParadoxInlineScriptService.getInferredContextConfigsFromConfig("ext/known_inline", file, context)
        assertTrue(configs.isNotEmpty())
        assertEquals(emptyList<Any>(), ParadoxInlineScriptService.getInferredContextConfigsFromConfig("ext/unknown_inline", file, context))
    }

    @Test
    fun getInferredContextConfigsFromUsages_mergesIdenticalUsagesAndDetectsConflict() {
        markFileInfo(gameType, "common/any_items/00_usages.txt")
        myFixture.configureByText(
            "00_usages.txt",
            """
            item_one = {
                sa_prop = {
                    inline_script = "test/shared"
                }
            }
            item_two = {
                int_prop = 1
                inline_script = "test/conflict"
            }
            item_three = {
                sa_prop = {
                    inline_script = "test/conflict"
                }
            }
            """.trimIndent(),
        )
        markFileInfo(gameType, "common/inline_scripts/test/shared.txt")
        val sharedFile = myFixture.configureByText("shared.txt", "sub_flag = yes") as ParadoxScriptFile
        markFileInfo(gameType, "common/inline_scripts/test/conflict.txt")
        val conflictFile = myFixture.configureByText("conflict.txt", "sub_flag = yes") as ParadoxScriptFile
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val sharedContext = ParadoxConfigManager.getConfigContext(sharedFile)!!
        val sharedConfigs = ParadoxInlineScriptService.getInferredContextConfigsFromUsages("test/shared", sharedFile, sharedContext)
        assertTrue(sharedConfigs.isNotEmpty())
        assertEquals(false, sharedContext.inlineScriptHasConflict)
        assertEquals(false, sharedContext.inlineScriptHasRecursion)

        val conflictContext = ParadoxConfigManager.getConfigContext(conflictFile)!!
        val conflictConfigs = ParadoxInlineScriptService.getInferredContextConfigsFromUsages("test/conflict", conflictFile, conflictContext, fast = false)
        assertEquals(emptyList<Any>(), conflictConfigs)
        assertEquals(true, conflictContext.inlineScriptHasConflict)
    }

    @Test
    fun getInferredContextConfigsFromUsages_detectsRecursion() {
        markFileInfo(gameType, "common/inline_scripts/test/cycle_a.txt")
        val cycleA = myFixture.configureByText("cycle_a.txt", "inline_script = \"test/cycle_b\"") as ParadoxScriptFile
        markFileInfo(gameType, "common/inline_scripts/test/cycle_b.txt")
        myFixture.configureByText("cycle_b.txt", "inline_script = \"test/cycle_a\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val context = ParadoxConfigManager.getConfigContext(cycleA)!!
        assertTrue(ParadoxInlineScriptService.hasRecursion(context))
    }

    // endregion
}
