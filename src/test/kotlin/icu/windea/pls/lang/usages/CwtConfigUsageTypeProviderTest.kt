package icu.windea.pls.lang.usages

import com.intellij.navigation.ItemPresentation
import com.intellij.openapi.editor.Editor
import com.intellij.openapi.fileEditor.FileEditor
import com.intellij.openapi.vfs.VirtualFile
import com.intellij.psi.PsiElement
import com.intellij.psi.PsiFile
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import com.intellij.usages.PsiElementUsageTarget
import com.intellij.usages.UsageTarget
import icu.windea.pls.core.resolveFirst
import icu.windea.pls.cwt.psi.CwtStringExpressionElement
import icu.windea.pls.lang.psi.light.CwtConfigSymbolLightElement
import icu.windea.pls.lang.references.cwt.CwtConfigSymbolPsiReference
import icu.windea.pls.model.ParadoxGameType
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtConfigUsageTypeProvider
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtConfigUsageTypeProviderTest : BasePlatformTestCase(), ChronicleTestScope {
    private val provider = CwtConfigUsageTypeProvider()

    override fun getTestDataPath() = "src/test/testData"

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/navigation_usages")
        markConfigDirectory("features/navigation_usages/.config")
        initInjectedConfigGroups(project, ParadoxGameType.Stellaris)
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    private fun usageTarget(targetElement: PsiElement): PsiElementUsageTarget = object : PsiElementUsageTarget {
        override fun getElement(): PsiElement = targetElement
        override fun findUsages() {}
        override fun findUsagesInEditor(editor: FileEditor) {}
        override fun highlightUsages(file: PsiFile, editor: Editor, clearHighlights: Boolean) {}
        override fun isValid(): Boolean = targetElement.isValid
        override fun isReadOnly(): Boolean = false
        override fun getFiles(): Array<VirtualFile>? = null
        override fun update() {}
        override fun getName(): String = targetElement.text
        override fun getPresentation(): ItemPresentation? = null
        override fun navigate(requestFocus: Boolean) {}
        override fun canNavigate(): Boolean = false
        override fun canNavigateToSource(): Boolean = false
    }

    @Test
    fun getUsageType_nonCwtElement_returnsNull() {
        val scriptFile = myFixture.configureByText("plain.txt", "a = b")
        assertNull(provider.getUsageType(scriptFile))
    }

    @Test
    fun getUsageType_withoutTarget_returnsNull() {
        val cwtFile = myFixture.configureByText("test.cwt", "types = { type[alpha] = {} }")
        val typeKey = cwtFile.findElementAt(cwtFile.text.indexOf("type[alpha]"))!!.parentOfType<CwtStringExpressionElement>(withSelf = true)!!
        assertNull(provider.getUsageType(typeKey))
    }

    @Test
    fun getUsageType_symbolDeclarationAndReference() {
        val cwtFile = myFixture.addFileToProject(
            "features/navigation_usages/.config/core/symbols.cwt",
            """
            types = {
                type[my_type] = {}
            }
            my_holder = {
                ref = <my_type>
            }
            """.trimIndent()
        )
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val declKey = cwtFile.findElementAt(cwtFile.text.indexOf("type[my_type]"))!!.parentOfType<CwtStringExpressionElement>(withSelf = true)!!
        val refVal = cwtFile.findElementAt(cwtFile.text.indexOf("<my_type>"))!!.parentOfType<CwtStringExpressionElement>(withSelf = true)!!

        val declSymbol = declKey.references.filterIsInstance<CwtConfigSymbolPsiReference>()
            .firstNotNullOf { it.resolveFirst() as? CwtConfigSymbolLightElement }
        assertEquals(
            CwtConfigUsageTypes.SYMBOL_DECLARATION,
            provider.getUsageType(declKey, arrayOf<UsageTarget>(usageTarget(declSymbol)))
        )

        val refSymbol = refVal.references.filterIsInstance<CwtConfigSymbolPsiReference>()
            .firstNotNullOf { it.resolveFirst() as? CwtConfigSymbolLightElement }
        assertEquals(
            CwtConfigUsageTypes.SYMBOL_REFERENCE,
            provider.getUsageType(refVal, arrayOf<UsageTarget>(usageTarget(refSymbol)))
        )
    }
}
