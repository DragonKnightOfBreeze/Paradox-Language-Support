@file:Suppress("UnstableApiUsage")

package icu.windea.pls.extensions.markdown.psi

import icu.windea.pls.extensions.markdown.MarkdownTestBase
import icu.windea.pls.extensions.markdown.refactoring.rename.MarkdownInlineCodeRenameValidator
import icu.windea.pls.lang.codeInsight.documentation.ParadoxDocumentationTarget
import icu.windea.pls.script.psi.ParadoxScriptScriptedVariable
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see MarkdownInlineCodeSymbol
 * @see MarkdownInlineCodeSymbolReference
 */
@RunWith(JUnit4::class)
class MarkdownInlineCodeSymbolAndReferenceTest : MarkdownTestBase() {
    @Test
    fun symbol_pointerAndCapabilities_preserveTargetAndMetadata() {
        addScriptedVariableFile(
            "common/scripted_variables/00_test.txt",
            "@greeting = \"hello\"",
        )
        com.intellij.testFramework.IndexingTestUtil.waitUntilIndexesAreReady(project)
        configureMarkdown("`@greeting`")

        val symbol = findInlineCodeSymbol()
        val sameSymbol = findInlineCodeSymbol()

        assertEquals(symbol, sameSymbol)
        assertEquals(symbol.hashCode(), sameSymbol.hashCode())
        assertTrue(symbol.element is ParadoxScriptScriptedVariable)
        assertEquals("greeting", symbol.targetName)
        assertNull(symbol.maximalSearchScope)
        assertNotNull(symbol.usageHandler)
        assertNotNull(symbol.presentation())
        assertTrue(symbol.validator() is MarkdownInlineCodeRenameValidator)
        assertTrue(symbol.documentationTarget is ParadoxDocumentationTarget)
        assertEquals(1, symbol.getNavigationTargets(project).size)
        assertEquals(symbol, symbol.createPointer().dereference())
        assertTrue(symbol.toString().startsWith("MarkdownInlineCodeSymbol("))
    }

    @Test
    fun symbolReference_defaultsRangeWhenOmitted_andReturnsEmptyWhenUnresolved() {
        configureMarkdown("`missing_symbol`")
        val codeSpan = findCodeSpan()

        val ref = MarkdownInlineCodeSymbolReference(codeSpan, null, "", "missing_symbol")

        assertSame(codeSpan, ref.element)
        assertEquals(0, ref.rangeInElement.startOffset)
        assertEquals(codeSpan.textLength, ref.rangeInElement.endOffset)
        assertTrue(ref.resolveReference().isEmpty())
    }
}
