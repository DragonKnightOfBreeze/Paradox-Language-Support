package icu.windea.pls.lang.intentions.script

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.lang.intentions.ChronicleIntentionBundle
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see PutMembersIntentionBase
 * @see PutMembersOnOneLineIntention
 * @see PutMembersOnSeparateLinesIntention
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class PutMembersIntentionsTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    // region Basic Conversions

    @Test
    fun testPutMembersOnOneLine_basic() {
        val intentionName = ChronicleIntentionBundle.message("intention.putMembersOnOneLine")
        myFixture.configureByText(
            "put_members_on_one_line_basic.test.txt",
            """
            k = {
                <caret>a
                b = c
            }
            """.trimIndent()
        )
        val intention = myFixture.findSingleIntention(intentionName)
        myFixture.launchAction(intention)
        myFixture.checkResult("k = { a b = c }")
    }

    @Test
    fun testPutMembersOnSeparateLines_basic() {
        val intentionName = ChronicleIntentionBundle.message("intention.putMembersOnSeparateLines")
        myFixture.configureByText(
            "put_members_on_separate_lines_basic.test.txt",
            "k = { <caret>a b = c }"
        )
        val intention = myFixture.findSingleIntention(intentionName)
        myFixture.launchAction(intention)
        myFixture.checkResult(
            """
            k = {
                a
                b = c
            }
            """.trimIndent()
        )
    }

    // endregion

    // region Availability Checks

    @Test
    fun testPutMembersOnOneLine_notAvailableWhenAlreadyOneLine() {
        val intentionName = ChronicleIntentionBundle.message("intention.putMembersOnOneLine")
        myFixture.configureByText(
            "put_members_on_one_line_not_available.test.txt",
            "k = { <caret>a b = c }"
        )
        val available = myFixture.availableIntentions
        assertFalse(available.any { it.text == intentionName })
    }

    @Test
    fun testPutMembersOnSeparateLines_notAvailableWhenAlreadySeparateLines() {
        val intentionName = ChronicleIntentionBundle.message("intention.putMembersOnSeparateLines")
        myFixture.configureByText(
            "put_members_on_separate_lines_not_available.test.txt",
            """
            k = {
                <caret>a
                b = c
            }
            """.trimIndent()
        )
        val available = myFixture.availableIntentions
        assertFalse(available.any { it.text == intentionName })
    }

    @Test
    fun testNotAvailableWhenCommentExists() {
        val oneLineName = ChronicleIntentionBundle.message("intention.putMembersOnOneLine")
        val separateLinesName = ChronicleIntentionBundle.message("intention.putMembersOnSeparateLines")
        myFixture.configureByText(
            "put_members_not_available_comment.test.txt",
            """
            k = {
                <caret>a
                # comment
                b = c
            }
            """.trimIndent()
        )
        val available = myFixture.availableIntentions
        assertTrue(available.none { it.text == oneLineName })
        assertTrue(available.none { it.text == separateLinesName })
    }

    // endregion

    // region Single Member, Nested and Conditional Blocks

    @Test
    fun testSingleMemberConversions() {
        val oneLineName = ChronicleIntentionBundle.message("intention.putMembersOnOneLine")
        myFixture.configureByText(
            "put_members_single_member_to_one_line.test.txt",
            """
            k = {
                <caret>a
            }
            """.trimIndent()
        )
        val toOneLine = myFixture.findSingleIntention(oneLineName)
        myFixture.launchAction(toOneLine)
        myFixture.checkResult("k = { a }")

        val separateLinesName = ChronicleIntentionBundle.message("intention.putMembersOnSeparateLines")
        myFixture.configureByText(
            "put_members_single_member_to_separate_lines.test.txt",
            "k = { <caret>a }"
        )
        val toSeparateLines = myFixture.findSingleIntention(separateLinesName)
        myFixture.launchAction(toSeparateLines)
        myFixture.checkResult(
            """
            k = {
                a
            }
            """.trimIndent()
        )
    }

    @Test
    fun testPutMembersOnSeparateLines_nestedBlock() {
        val intentionName = ChronicleIntentionBundle.message("intention.putMembersOnSeparateLines")
        myFixture.configureByText(
            "put_members_on_separate_lines_nested_block.test.txt",
            """
            k = {
                k = { <caret>v1 v2 }
            }
            """.trimIndent()
        )
        val intention = myFixture.findSingleIntention(intentionName)
        myFixture.launchAction(intention)
        myFixture.checkResult(
            """
            k = {
                k = {
                    v1
                    v2
                }
            }
            """.trimIndent()
        )
    }

    @Test
    fun testPutMembersOnOneLine_nestedBlock() {
        val intentionName = ChronicleIntentionBundle.message("intention.putMembersOnOneLine")
        myFixture.configureByText(
            "put_members_on_one_line_nested_block.test.txt",
            """
            k = {
                # comment
                k = {
                    <caret>v1
                    v2
                }
            }
            """.trimIndent()
        )
        val intention = myFixture.findSingleIntention(intentionName)
        myFixture.launchAction(intention)
        myFixture.checkResult(
            """
            k = {
                # comment
                k = { v1 v2 }
            }
            """.trimIndent()
        )
    }

    @Test
    fun testPutMembersOnOneLine_conditionalBlock() {
        val intentionName = ChronicleIntentionBundle.message("intention.putMembersOnOneLine")
        myFixture.configureByText(
            "put_members_on_one_line_conditional_block_block.test.txt",
            """
            k = {
                [[p]
                    <caret>a
                    b = c
                ]
            }
            """.trimIndent()
        )
        val intention = myFixture.findSingleIntention(intentionName)
        myFixture.launchAction(intention)
        myFixture.checkResult(
            """
            k = {
                [[p] a b = c ]
            }
            """.trimIndent()
        )
    }

    @Test
    fun testPutMembersOnSeparateLines_conditionalBlock() {
        val intentionName = ChronicleIntentionBundle.message("intention.putMembersOnSeparateLines")
        myFixture.configureByText(
            "put_members_on_separate_lines_conditional_block_block.test.txt",
            "k = { [[p] <caret>a b = c ] }"
        )
        val intention = myFixture.findSingleIntention(intentionName)
        myFixture.launchAction(intention)
        myFixture.checkResult(
            """
            k = {
                [[p]
                    a
                    b = c
                ]
            }
            """.trimIndent()
        )
    }

    // endregion
}
