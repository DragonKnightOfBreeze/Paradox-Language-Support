package icu.windea.pls.script.folding

import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.base.settings.ChronicleSettings
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxScriptFoldingBuilder
 * @see ChronicleSettings
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxScriptFoldingBuilderTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun testCommentFolding_expand_true_whenNotCollapsedByDefault() {
        val folding = ChronicleSettings.getInstance().state.folding
        folding.comments = true
        folding.commentsByDefault = false
        myFixture.testFoldingWithCollapseStatus("$testDataPath/script/folding/folding_comment_expand_true.test.txt")
    }

    @Test
    fun testCommentFolding_expand_false_whenCollapsedByDefault() {
        val folding = ChronicleSettings.getInstance().state.folding
        folding.comments = true
        folding.commentsByDefault = true
        myFixture.testFoldingWithCollapseStatus("$testDataPath/script/folding/folding_comment_expand_false.test.txt")
    }

    @Test
    fun testBlockFolding_expand_true_byDefault() {
        val folding = ChronicleSettings.getInstance().state.folding
        folding.comments = false
        folding.commentsByDefault = false
        myFixture.testFoldingWithCollapseStatus("$testDataPath/script/folding/folding_block_expand_true.test.txt")
    }
}
