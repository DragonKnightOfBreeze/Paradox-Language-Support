package icu.windea.pls.script.psi

import com.intellij.psi.PsiComment
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.core.commentText
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import kotlin.test.assertNotEquals

/**
 * @see ParadoxScriptPsiService
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptPsiServiceTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    // region findStartElementToExtract + findEndElementToExtract (Block)

    @Test
    fun findElementsToExtract_block_adjacentBracesReturnsNull() {
        val block = configureAtCaret<ParadoxScriptBlock>("trigger_name = <caret>{}")
        assertNull(ParadoxScriptPsiService.findStartElementToExtract(block))
        assertNull(ParadoxScriptPsiService.findEndElementToExtract(block))
    }

    @Test
    fun findElementsToExtract_block_multilineEmptyReturnsNull() {
        val block = configureAtCaret<ParadoxScriptBlock>(
            """
            trigger_name = <caret>{
            }
            """.trimIndent(),
        )
        assertNull(ParadoxScriptPsiService.findStartElementToExtract(block))
        assertNull(ParadoxScriptPsiService.findEndElementToExtract(block))
    }

    @Test
    fun findElementsToExtract_block_multiElementReturnsBoundaryElements() {
        val block = configureAtCaret<ParadoxScriptBlock>(
            """
            trigger_name = <caret>{
                key1 = value1
                key2 = value2
            }
            """.trimIndent(),
        )
        val start = ParadoxScriptPsiService.findStartElementToExtract(block)
        val end = ParadoxScriptPsiService.findEndElementToExtract(block)
        assertNotNull(start)
        assertNotNull(end)
        assertNotEquals(start, end)
    }

    @Test
    fun findElementsToExtract_block_singleElementReturnsSameStartAndEnd() {
        val block = configureAtCaret<ParadoxScriptBlock>(
            """
            trigger_name = <caret>{
                only_key = value
            }
            """.trimIndent(),
        )
        val start = ParadoxScriptPsiService.findStartElementToExtract(block)
        assertNotNull(start)
        assertEquals(start, ParadoxScriptPsiService.findEndElementToExtract(block))
    }

    @Test
    fun findElementsToExtract_block_skipsLeadingAndTrailingBlankLines() {
        val block = configureAtCaret<ParadoxScriptBlock>(
            """
            trigger_name = <caret>{

                only_key = value


            }
            """.trimIndent(),
        )
        val start = ParadoxScriptPsiService.findStartElementToExtract(block)
        assertNotNull(start)
        assertEquals(start, ParadoxScriptPsiService.findEndElementToExtract(block))
    }

    @Test
    fun findElementsToExtract_block_preservesLeadingAndTrailingComments() {
        val block = configureAtCaret<ParadoxScriptBlock>(
            """
            trigger_name = <caret>{
                # comment1
                only_key = value
                # comment2
            }
            """.trimIndent(),
        )
        val start = ParadoxScriptPsiService.findStartElementToExtract(block)
        val end = ParadoxScriptPsiService.findEndElementToExtract(block)
        assertTrue(start is PsiComment && start.commentText == "comment1")
        assertTrue(end is PsiComment && end.commentText == "comment2")
    }

    // endregion

    // region findStartElementToExtract + findEndElementToExtract (ConditionalBlock)

    @Test
    fun findElementsToExtract_conditionalBlock_inlineEmptyReturnsNull() {
        val block = configureAtCaret<ParadoxScriptInlineConditionalBlock>("trigger_name = <caret>[[PARAM]]")
        assertNull(ParadoxScriptPsiService.findStartElementToExtract(block))
        assertNull(ParadoxScriptPsiService.findEndElementToExtract(block))
    }

    @Test
    fun findElementsToExtract_conditionalBlock_multilineEmptyReturnsNull() {
        val block = configureAtCaret<ParadoxScriptNormalConditionalBlock>(
            """
            trigger_name = <caret>[[PARAM]
            ]
            """.trimIndent(),
        )
        assertNull(ParadoxScriptPsiService.findStartElementToExtract(block))
        assertNull(ParadoxScriptPsiService.findEndElementToExtract(block))
    }

    @Test
    fun findElementsToExtract_conditionalBlock_multiElementReturnsBoundaryElements() {
        val block = configureAtCaret<ParadoxScriptNormalConditionalBlock>(
            """
            trigger_name = <caret>[[PARAM]
                key1 = value1
                key2 = value2
            ]
            """.trimIndent(),
        )
        val start = ParadoxScriptPsiService.findStartElementToExtract(block)
        val end = ParadoxScriptPsiService.findEndElementToExtract(block)
        assertNotNull(start)
        assertNotNull(end)
        assertNotEquals(start, end)
    }

    @Test
    fun findElementsToExtract_conditionalBlock_singleElementReturnsSameStartAndEnd() {
        val block = configureAtCaret<ParadoxScriptNormalConditionalBlock>(
            """
            trigger_name = <caret>[[PARAM]
                only_key = value
            ]
            """.trimIndent(),
        )
        val start = ParadoxScriptPsiService.findStartElementToExtract(block)
        assertNotNull(start)
        assertEquals(start, ParadoxScriptPsiService.findEndElementToExtract(block))
    }

    @Test
    fun findElementsToExtract_conditionalBlock_skipsLeadingAndTrailingBlankLines() {
        val block = configureAtCaret<ParadoxScriptNormalConditionalBlock>(
            """
            trigger_name = <caret>[[PARAM]

                only_key = value


            ]
            """.trimIndent(),
        )
        val start = ParadoxScriptPsiService.findStartElementToExtract(block)
        assertNotNull(start)
        assertEquals(start, ParadoxScriptPsiService.findEndElementToExtract(block))
    }

    @Test
    fun findElementsToExtract_conditionalBlock_preservesLeadingAndTrailingComments() {
        val block = configureAtCaret<ParadoxScriptNormalConditionalBlock>(
            """
            trigger_name = <caret>[[PARAM]
                # comment1
                only_key = value
                # comment2
            ]
            """.trimIndent(),
        )
        val start = ParadoxScriptPsiService.findStartElementToExtract(block)
        val end = ParadoxScriptPsiService.findEndElementToExtract(block)
        assertTrue(start is PsiComment && start.commentText == "comment1")
        assertTrue(end is PsiComment && end.commentText == "comment2")
    }

    // endregion

    private inline fun <reified T : com.intellij.psi.PsiElement> configureAtCaret(text: String): T {
        myFixture.configureByText("test.txt", text)
        return myFixture.findElementAtCaret()?.parentOfType<T>()!!
    }
}
