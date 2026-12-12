package icu.windea.pls.lang.codeInsight.highlighting

import com.intellij.codeInsight.highlighting.HeavyBraceHighlighter
import com.intellij.openapi.util.TextRange
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see ParadoxHeavyBraceHighlighter
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class ParadoxHeavyBraceHighlighterTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_extra")
        markConfigDirectory("features/codeInsight_extra/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun matchBrace_inScriptScopeExpression_matchesParentheses() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_effects/eff.txt")
        myFixture.configureByText("eff.txt", "eff = {\n    scope_prop = \"root.test_scope<caret>(root, a)\"\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val pair = HeavyBraceHighlighter.match(myFixture.file, myFixture.caretOffset)
        assertNotNull(pair)
        val openIdx = myFixture.file.text.indexOf('(')
        val closeIdx = myFixture.file.text.indexOf(')')
        assertEquals(TextRange.from(openIdx, 1), pair!!.first)
        assertEquals(TextRange.from(closeIdx, 1), pair.second)
    }

    @Test
    fun matchBrace_inNameFormatExpression_matchesMarkers() {
        markFileInfo(ParadoxGameType.Stellaris, "common/name_formats/fmt.txt")
        myFixture.configureByText("fmt.txt", "fmt = {\n    format = \"{<<caret>part> [Root.GetName]}\"\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val pair = HeavyBraceHighlighter.match(myFixture.file, myFixture.caretOffset)
        assertNotNull(pair)
        val openAngle = myFixture.file.text.indexOf('<')
        val closeAngle = myFixture.file.text.indexOf('>')
        assertEquals(TextRange.from(openAngle, 1), pair!!.first)
        assertEquals(TextRange.from(closeAngle, 1), pair.second)
    }

    @Test
    fun matchBrace_inScriptQuotedString_matchesNestedMarkers() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_effects/eff.txt")
        myFixture.configureByText("eff.txt", "eff = {\n    plain_prop = \"outer (<caret>inner)\"\n}")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val pair = HeavyBraceHighlighter.match(myFixture.file, myFixture.caretOffset)
        assertNotNull(pair)
        val openParen = myFixture.file.text.indexOf('(')
        val closeParen = myFixture.file.text.indexOf(')')
        assertEquals(TextRange.from(openParen, 1), pair!!.first)
        assertEquals(TextRange.from(closeParen, 1), pair.second)
    }

    @Test
    fun matchBrace_inLocalisationCommandExpression_matchesParentheses() {
        markFileInfo(ParadoxGameType.Stellaris, "localisation/test_l_english.yml")
        myFixture.configureByText("test_l_english.yml", "l_english:\n KEY:0 \"[Root.test_loc_scope<caret>(root).GetName]\"")
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val pair = HeavyBraceHighlighter.match(myFixture.file, myFixture.caretOffset)
        assertNotNull(pair)
        val openParen = myFixture.file.text.indexOf('(')
        val closeParen = myFixture.file.text.indexOf(')')
        assertEquals(TextRange.from(openParen, 1), pair!!.first)
        assertEquals(TextRange.from(closeParen, 1), pair.second)
    }

    @Test
    fun matchBrace_nonMarkerOrUnsupportedFile_returnsNull() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test_effects/eff.txt")
        myFixture.configureByText("eff.txt", "eff = {\n    plain_prop = \"he<caret>llo\"\n}")
        assertNull(HeavyBraceHighlighter.match(myFixture.file, myFixture.caretOffset))

        markFileInfo(ParadoxGameType.Stellaris, "common/test.csv")
        myFixture.configureByText("test.csv", "a;b\n<caret>(x);y")
        assertNull(HeavyBraceHighlighter.match(myFixture.file, myFixture.caretOffset))
    }
}
