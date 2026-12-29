package icu.windea.pls.lang.codeInsight.hints

import com.intellij.codeInsight.hints.InlayHintsSink
import com.intellij.openapi.progress.ProcessCanceledException
import com.intellij.openapi.project.IndexNotReadyException
import com.intellij.psi.PsiElement
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4
import java.lang.reflect.Proxy

/**
 * 验证 [ParadoxHintsProvider] 收集提示时不会吞掉 [ProcessCanceledException] 与 [IndexNotReadyException]。
 *
 * @see ParadoxHintsProvider
 */
@Suppress("UnstableApiUsage")
@RunWith(JUnit4::class)
class ParadoxHintsProviderErrorHandlingTest : BasePlatformTestCase(), ChronicleTestScope {
    private val emptySink: InlayHintsSink = Proxy.newProxyInstance(
        InlayHintsSink::class.java.classLoader,
        arrayOf(InlayHintsSink::class.java),
    ) { _, _, _ -> Unit } as InlayHintsSink

    @Before
    fun doSetUp() = markIntegrationTest()

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun getCollectorFor_propagatesProcessCanceledException() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test.txt")
        val file = myFixture.configureByText("test.txt", "key = value")
        val provider = throwingProvider { throw ProcessCanceledException() }
        val collector = provider.getCollectorFor(file, myFixture.editor, provider.createSettings(), emptySink)!!
        try {
            collector.collect(file, myFixture.editor, emptySink)
            fail("Expected ProcessCanceledException to propagate")
        } catch (_: ProcessCanceledException) {
            // expected
        }
    }

    @Test
    fun getCollectorFor_propagatesIndexNotReadyException() {
        markFileInfo(ParadoxGameType.Stellaris, "common/test.txt")
        val file = myFixture.configureByText("test.txt", "key = value")
        val provider = throwingProvider { throw IndexNotReadyException.create() }
        val collector = provider.getCollectorFor(file, myFixture.editor, provider.createSettings(), emptySink)!!
        try {
            collector.collect(file, myFixture.editor, emptySink)
            fail("Expected IndexNotReadyException to propagate")
        } catch (_: IndexNotReadyException) {
            // expected
        }
    }

    private fun throwingProvider(block: () -> Unit): ParadoxHintsProvider = object : ParadoxHintsProvider() {
        override val name = "Test"
        override val description = "Test"
        override val key = com.intellij.codeInsight.hints.SettingsKey<ParadoxHintsSettings>("test.hints.throwing")

        context(context: ParadoxHintsContext)
        override fun collectFromElement(element: PsiElement, sink: InlayHintsSink) {
            block()
        }
    }
}
