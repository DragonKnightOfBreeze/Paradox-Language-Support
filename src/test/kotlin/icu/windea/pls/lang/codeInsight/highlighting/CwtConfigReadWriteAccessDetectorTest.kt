package icu.windea.pls.lang.codeInsight.highlighting

import com.intellij.codeInsight.highlighting.ReadWriteAccessDetector.Access
import com.intellij.psi.util.parentOfType
import com.intellij.testFramework.IndexingTestUtil
import com.intellij.testFramework.TestDataPath
import com.intellij.testFramework.fixtures.BasePlatformTestCase
import icu.windea.pls.cwt.psi.CwtStringExpressionElement
import icu.windea.pls.test.ChronicleTestScope
import org.junit.After
import org.junit.Before
import org.junit.Test
import org.junit.runner.RunWith
import org.junit.runners.JUnit4

/**
 * @see CwtConfigReadWriteAccessDetector
 */
@RunWith(JUnit4::class)
@TestDataPath("\$CONTENT_ROOT/testData")
class CwtConfigReadWriteAccessDetectorTest : BasePlatformTestCase(), ChronicleTestScope {
    override fun getTestDataPath() = "src/test/testData"

    private val detector = CwtConfigReadWriteAccessDetector()

    @Before
    fun doSetUp() {
        markIntegrationTest()
        markRootDirectory("features/codeInsight_extra")
        markConfigDirectory("features/codeInsight_extra/.config")
    }

    @After
    fun doTearDown() = clearIntegrationTest()

    @Test
    fun cwtConfigSymbol_distinguishesWriteAndReadAccess() {
        val file = myFixture.addFileToProject(
            "features/codeInsight_extra/.config/core/rw_test.cwt",
            """
            enums = {
                enum[my_enum] = {
                    val_a
                }
            }
            types = {
                type[my_type] = {
                    path = "common/my_types"
                }
            }
            my_type = {
                kind = enum[my_enum]
            }
            """.trimIndent(),
        )
        myFixture.configureFromExistingVirtualFile(file.virtualFile)
        val caretOffset = myFixture.file.text.lastIndexOf("my_enum]")
        myFixture.editor.caretModel.moveToOffset(caretOffset)
        IndexingTestUtil.waitUntilIndexesAreReady(project)

        val readExpr = myFixture.findElementAtCaret()?.parentOfType<CwtStringExpressionElement>()!!
        val readRef = readExpr.references.firstOrNull { it.resolve() != null }
        assertNotNull(readRef)
        val resolved = readRef!!.resolve()!!

        val writeOffset = myFixture.file.text.indexOf("enum[my_enum]")
        val writeExpr = myFixture.file.findElementAt(writeOffset)?.parentOfType<CwtStringExpressionElement>()!!

        assertTrue(detector.isReadWriteAccessible(resolved))
        assertTrue(detector.isDeclarationWriteAccess(resolved))
        assertEquals(Access.Read, detector.getReferenceAccess(resolved, readRef))
        assertEquals(Access.Read, detector.getExpressionAccess(readExpr))
        assertEquals(Access.Write, detector.getExpressionAccess(writeExpr))
    }

    @Test
    fun nonCwtLightElement_returnsFalseAndReadWrite() {
        myFixture.configureByText("plain.txt", "<caret>a = b")
        val element = myFixture.findElementAtCaret()!!

        assertFalse(detector.isReadWriteAccessible(element))
        assertFalse(detector.isDeclarationWriteAccess(element))
        assertEquals(Access.ReadWrite, detector.getExpressionAccess(element))
    }
}
