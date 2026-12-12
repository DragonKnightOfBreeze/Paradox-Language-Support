package icu.windea.pls.lang.manipulation

import com.intellij.openapi.command.WriteCommandAction
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.psi.properties
import icu.windea.pls.script.psi.ParadoxScriptFile
import icu.windea.pls.script.psi.ParadoxScriptNormalConditionalBlock
import icu.windea.pls.script.text.ParadoxScriptTextBuilder.parameter as p
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Assert
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxConditionalStatementManipulationService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxConditionalStatementManipulationServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Predicates

    @Test
    fun testIsPropertyFormAndCanConvertToBlockForm_boundaries() {
        val file = myFixture.configureByText(
            "conditional_prop_boundaries.test.txt",
            """
            k = {
                PARAM_1 = ${p("PARAM_1", "no")}
                PARAM_2=${p("PARAM_2", "no")}
                MISMATCH = ${p("OTHER", "no")}
                DEFAULT_YES = ${p("DEFAULT_YES", "yes")}
                NO_DEFAULT = ${p("NO_DEFAULT")}
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val props = file.properties().first().properties().toList()

        Assert.assertTrue(ParadoxConditionalStatementManipulationService.isPropertyForm(props[0]))
        Assert.assertTrue(ParadoxConditionalStatementManipulationService.canConvertToBlockForm(props[0]))
        Assert.assertTrue(ParadoxConditionalStatementManipulationService.isPropertyForm(props[1]))
        Assert.assertFalse(ParadoxConditionalStatementManipulationService.isPropertyForm(props[2]))
        Assert.assertFalse(ParadoxConditionalStatementManipulationService.canConvertToBlockForm(props[2]))
        Assert.assertFalse(ParadoxConditionalStatementManipulationService.isPropertyForm(props[3]))
        Assert.assertFalse(ParadoxConditionalStatementManipulationService.isPropertyForm(props[4]))
    }

    @Test
    fun testIsBlockFormAndCanConvertToPropertyForm_boundaries() {
        val file = myFixture.configureByText(
            "conditional_block_boundaries.test.txt",
            """
            k = {
                [[PARAM_1] PARAM_1 = ${p("PARAM_1")} ]
                [[PARAM_2]PARAM_2=${p("PARAM_2")}]
                [[MISMATCH] OTHER = ${p("MISMATCH")} ]
                [[EXTRA] EXTRA = ${p("EXTRA")} a = b ]
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val blocks = file.properties().first().block!!.children.filterIsInstance<ParadoxScriptNormalConditionalBlock>()

        Assert.assertTrue(ParadoxConditionalStatementManipulationService.isBlockForm(blocks[0]))
        Assert.assertTrue(ParadoxConditionalStatementManipulationService.canConvertToPropertyForm(blocks[0]))
        Assert.assertTrue(ParadoxConditionalStatementManipulationService.isBlockForm(blocks[1]))
        Assert.assertFalse(ParadoxConditionalStatementManipulationService.isBlockForm(blocks[2]))
        Assert.assertFalse(ParadoxConditionalStatementManipulationService.canConvertToPropertyForm(blocks[2]))
        Assert.assertFalse(ParadoxConditionalStatementManipulationService.isBlockForm(blocks[3]))
    }

    // endregion

    // region Direct Conversions

    @Test
    fun testConvertToPropertyForm_directAndNoOpWhenMismatch() {
        val file = myFixture.configureByText(
            "conditional_convert_prop.test.txt",
            """
            k = {
                [[PARAM] PARAM = ${p("PARAM")} ]
                [[MISMATCH] OTHER = ${p("MISMATCH")} ]
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val root = file.properties().first()
        val blocks = root.block!!.children.filterIsInstance<ParadoxScriptNormalConditionalBlock>()

        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxConditionalStatementManipulationService.convertToPropertyForm(blocks[0], project)
            ParadoxConditionalStatementManipulationService.convertToPropertyForm(blocks[1], project)
        }

        val props = root.properties().toList()
        Assert.assertEquals(1, props.size)
        Assert.assertEquals("PARAM = ${p("PARAM", "no")}", props[0].text)
        Assert.assertEquals(1, root.block!!.children.filterIsInstance<ParadoxScriptNormalConditionalBlock>().size)
    }

    @Test
    fun testConvertToBlockForm_directAndNoOpWhenMismatch() {
        val file = myFixture.configureByText(
            "conditional_convert_block.test.txt",
            """
            k = {
                PARAM = ${p("PARAM", "no")}
                MISMATCH = ${p("OTHER", "no")}
            }
            """.trimIndent()
        ) as ParadoxScriptFile
        val root = file.properties().first()
        val props = root.properties().toList()

        WriteCommandAction.runWriteCommandAction(project) {
            ParadoxConditionalStatementManipulationService.convertToBlockForm(props[0], project)
            ParadoxConditionalStatementManipulationService.convertToBlockForm(props[1], project)
        }

        val remainingProps = root.properties().toList()
        val blocks = root.block!!.children.filterIsInstance<ParadoxScriptNormalConditionalBlock>()
        Assert.assertEquals(1, remainingProps.size)
        Assert.assertEquals("MISMATCH", remainingProps[0].name)
        Assert.assertEquals(1, blocks.size)
        Assert.assertEquals("[[PARAM] PARAM = ${p("PARAM")} ]", blocks[0].text)
        Assert.assertTrue(root.properties(conditional = true).any { it.name == "PARAM" })
    }

    // endregion
}
